package cn.parkops.agent.knowledge;

import org.springframework.core.io.Resource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import cn.parkops.agent.monitor.AgentRuntimeMetrics;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class LocalKnowledgeBase {
    private static final Logger log = LoggerFactory.getLogger(LocalKnowledgeBase.class);
    private static final Pattern TITLE = Pattern.compile("^title:\\s*(.+)$", Pattern.MULTILINE);
    private static final Pattern VERSION = Pattern.compile("^version:\\s*(.+)$", Pattern.MULTILINE);
    private static final Pattern SECTION = Pattern.compile("(?m)^##\\s+(.+)$");
    private volatile List<KnowledgeSnippet> snippets;
    private final ObjectProvider<KnowledgeEmbeddingClient> embeddingClient;
    private final ObjectProvider<KnowledgeVectorStore> vectorStore;
    private final Path externalDirectory;
    private volatile String externalFingerprint;
    private volatile VectorIndex vectorIndex;
    private final AgentRuntimeMetrics metrics;
    private final KnowledgeRetrievalPolicy policy;
    private final boolean localVectorsEnabled;

    public LocalKnowledgeBase(ObjectProvider<KnowledgeEmbeddingClient> embeddingClient,
                              ObjectProvider<KnowledgeVectorStore> vectorStore,
                              Environment environment,
                              AgentRuntimeMetrics metrics) throws IOException {
        this.embeddingClient = embeddingClient;
        this.vectorStore = vectorStore;
        this.metrics = metrics;
        String configuredPath = environment.getProperty("parkops.agent.knowledge.external-path", "").trim();
        this.externalDirectory = configuredPath.isBlank() ? null : Path.of(configuredPath).toAbsolutePath().normalize();
        this.policy = new KnowledgeRetrievalPolicy(environment);
        this.localVectorsEnabled = "VECTOR".equalsIgnoreCase(environment.getProperty("parkops.agent.knowledge.mode", "LEXICAL"));
        reload();
    }

    public synchronized void reload() throws IOException {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] resources = resolver.getResources("classpath*:knowledge/*.md");
        List<KnowledgeSnippet> loaded = new ArrayList<>();
        for (Resource resource : resources) loaded.addAll(parse(resource, resource.getFilename()));
        if (externalDirectory != null && Files.isDirectory(externalDirectory)) {
            try (var files = Files.list(externalDirectory)) {
                files.filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".md"))
                        .sorted()
                        .forEach(path -> loaded.addAll(parse(new FileSystemResource(path),
                                "external/" + path.getFileName())));
            }
        }
        if (loaded.isEmpty()) throw new IllegalStateException("知识库未加载到任何条目");
        this.snippets = List.copyOf(loaded);
        this.externalFingerprint = fingerprint();
        this.vectorIndex = null;
    }

    public List<KnowledgeSnippet> search(String question, int limit) {
        return searchResult(question, limit).matches();
    }

    public KnowledgeSearchResult searchResult(String question, int limit) {
        if (question == null || question.isBlank()) return new KnowledgeSearchResult(List.of(), "NONE", false, "EMPTY_QUERY");
        refreshIfExternalChanged();
        int resultLimit = Math.max(1, Math.min(limit, 8));
        KnowledgeVectorStore externalStore = vectorStore.getIfAvailable();
        if (externalStore != null) {
            try {
                var result = externalStore.searchResult(snippets, question, resultLimit);
                if (!"UNAVAILABLE".equals(result.retrievalMode())) return result;
            } catch (RuntimeException exception) {
                log.warn("External knowledge retrieval unavailable; using local lexical baseline");
            }
            metrics.recordEsFallback();
            return new KnowledgeSearchResult(lexicalSearch(question, resultLimit), "LOCAL_LEXICAL", true, "ES_UNAVAILABLE");
        }
        List<KnowledgeSnippet> lexicalMatches = lexicalSearch(question, policy.window());
        if (!localVectorsEnabled) return new KnowledgeSearchResult(lexicalMatches.stream().limit(resultLimit).toList(), "LOCAL_LEXICAL", false, "");
        List<KnowledgeSnippet> vectorMatches = vectorSearch(question, policy.window());
        return new KnowledgeSearchResult(policy.fuse(question, lexicalMatches, vectorMatches, resultLimit),
                vectorMatches.isEmpty() ? "LOCAL_LEXICAL" : "LOCAL_HYBRID", vectorMatches.isEmpty(),
                vectorMatches.isEmpty() ? "NO_VECTOR_EVIDENCE" : "");
    }

    public List<KnowledgeSnippet> all() {
        refreshIfExternalChanged();
        return snippets;
    }

    private void refreshIfExternalChanged() {
        if (externalDirectory == null) return;
        String current = fingerprint();
        if (current.equals(externalFingerprint)) return;
        synchronized (this) {
            if (!current.equals(externalFingerprint)) {
                try {
                    reload();
                    log.info("Knowledge base reloaded after external Markdown change");
                } catch (IOException exception) {
                    log.warn("Knowledge base refresh failed; keeping previous index: {}", exception.getMessage());
                }
            }
        }
    }

    private List<KnowledgeSnippet> lexicalSearch(String question, int limit) {
        String normalized = question.toLowerCase(Locale.ROOT).trim();
        List<String> terms = expandedTerms(question);
        return snippets.stream()
                .map(item -> score(item, normalized, terms))
                .filter(item -> item.score >= 4 && policy.lexicalRelevant(item.item, question))
                .sorted(Comparator.comparingInt((Scored item) -> item.score).reversed()
                        .thenComparing(item -> item.item.source())
                        .thenComparing(item -> item.item.section()))
                .limit(Math.max(1, Math.min(limit, policy.window())))
                .map(item -> new KnowledgeSnippet(item.item.title(), item.item.source(), item.item.version(),
                        item.item.section(), item.item.content(), item.score, item.matchedTerms,
                        citation(item.item)))
                .toList();
    }

    private List<KnowledgeSnippet> vectorSearch(String question, int limit) {
        KnowledgeEmbeddingClient client = embeddingClient.getIfAvailable();
        if (client == null) return List.of();
        try {
            List<KnowledgeSnippet> activeSnippets = snippets;
            VectorIndex cached = vectorIndex;
            if (cached == null || cached.snippets() != activeSnippets) {
                List<float[]> built = client.embed(activeSnippets.stream().map(LocalKnowledgeBase::searchText).toList());
                if (built.size() != activeSnippets.size()) return List.of();
                cached = new VectorIndex(activeSnippets, built);
                vectorIndex = cached;
            }
            List<float[]> query = client.embed(List.of(question));
            if (query.size() != 1) return List.of();
            float[] queryVector = query.get(0);
            List<KnowledgeSnippet> indexedSnippets = cached.snippets();
            List<float[]> activeIndex = cached.vectors();
            List<String> terms = expandedTerms(question);
            return java.util.stream.IntStream.range(0, indexedSnippets.size())
                    .mapToObj(indexValue -> new VectorScored(indexedSnippets.get(indexValue),
                            cosine(queryVector, activeIndex.get(indexValue)), matchingTerms(indexedSnippets.get(indexValue), terms)))
                    .filter(item -> item.similarity >= policy.minimumCosine() && policy.eligible(item.item, question))
                    .sorted(Comparator.comparingDouble((VectorScored item) -> item.similarity).reversed()
                            .thenComparing(item -> item.item.source())
                            .thenComparing(item -> item.item.section()))
                    .limit(Math.max(1, Math.min(limit, policy.window())))
                    .map(item -> new KnowledgeSnippet(item.item.title(), item.item.source(), item.item.version(),
                            item.item.section(), item.item.content(), Math.round(item.similarity * 100),
                            item.matchedTerms, citation(item.item)))
                    .toList();
        }
        catch (RuntimeException exception) {
            log.warn("Knowledge vector search failed; lexical fallback will be used: {}", exception.getMessage());
            return List.of();
        }
    }

    private static String searchText(KnowledgeSnippet item) {
        return item.title() + "\n" + item.section() + "\n" + item.content();
    }


    private static float cosine(float[] left, float[] right) {
        if (left.length != right.length || left.length == 0) return -1;
        double dot = 0;
        double leftNorm = 0;
        double rightNorm = 0;
        for (int index = 0; index < left.length; index++) {
            dot += left[index] * right[index];
            leftNorm += left[index] * left[index];
            rightNorm += right[index] * right[index];
        }
        if (leftNorm == 0 || rightNorm == 0) return -1;
        return (float) (dot / Math.sqrt(leftNorm * rightNorm));
    }

    static List<String> matchingTerms(KnowledgeSnippet item, List<String> terms) {
        String text = searchText(item).toLowerCase(Locale.ROOT);
        return terms.stream().filter(text::contains).distinct().toList();
    }

    private static Scored score(KnowledgeSnippet item, String question, List<String> terms) {
        String text = (item.title() + " " + item.section() + " " + item.content()).toLowerCase(Locale.ROOT);
        String heading = (item.title() + " " + item.section()).toLowerCase(Locale.ROOT);
        int score = text.contains(question) ? 10 : 0;
        Set<String> matched = new LinkedHashSet<>();
        for (String term : terms) {
            if (text.contains(term)) {
                matched.add(term);
                score += heading.contains(term) ? 4 : 2;
            }
        }
        return new Scored(item, score, List.copyOf(matched));
    }

    static List<String> expandedTerms(String question) {
        return KnowledgeRetrievalPolicy.expandedTerms(question);
    }

    static String citation(KnowledgeSnippet item) {
        return item.title() + " / " + item.section() + " / " + item.version()
                + " [" + item.source() + "]";
    }

    private static List<KnowledgeSnippet> parse(Resource resource, String sourceName) {
        try {
        String text = resource.getContentAsString(StandardCharsets.UTF_8);
        String title = first(TITLE, text, sourceName);
        String version = first(VERSION, text, "v1.0");
        List<KnowledgeSnippet> result = new ArrayList<>();
        Matcher matcher = SECTION.matcher(text);
        List<SectionBoundary> sections = new ArrayList<>();
        while (matcher.find()) {
            sections.add(new SectionBoundary(matcher.start(), matcher.end(), matcher.group(1).trim()));
        }
        for (int index = 0; index < sections.size(); index++) {
            SectionBoundary section = sections.get(index);
            int start = section.contentStart();
            int end = index + 1 < sections.size() ? sections.get(index + 1).headerStart() : text.length();
            String content = text.substring(start, end).replaceFirst("^\\s*", "").trim();
            if (!content.isBlank()) {
                KnowledgeSnippet item = new KnowledgeSnippet(title, sourceName, version,
                        section.title(), content, 0, List.of(), "");
                result.add(item);
            }
        }
        return result;
        } catch (IOException exception) {
            throw new IllegalStateException("无法读取知识文件: " + sourceName, exception);
        }
    }

    private String fingerprint() {
        if (externalDirectory == null || !Files.isDirectory(externalDirectory)) return "";
        try (var files = Files.list(externalDirectory)) {
            return files.filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".md"))
                    .sorted()
                    .map(path -> path.getFileName() + ":" + fileStamp(path))
                    .reduce((left, right) -> left + "|" + right).orElse("");
        } catch (IOException exception) {
            return "unavailable";
        }
    }

    private static String fileStamp(Path path) {
        try {
            return Files.size(path) + ":" + Files.getLastModifiedTime(path).toMillis();
        } catch (IOException exception) {
            return "unavailable";
        }
    }

    private static String first(Pattern pattern, String text, String fallback) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? matcher.group(1).trim() : fallback;
    }

    private record Scored(KnowledgeSnippet item, int score, List<String> matchedTerms) {}

    private record VectorScored(KnowledgeSnippet item, float similarity, List<String> matchedTerms) {}

    private record VectorIndex(List<KnowledgeSnippet> snippets, List<float[]> vectors) {}

    private record SectionBoundary(int headerStart, int contentStart, String title) {}

}
