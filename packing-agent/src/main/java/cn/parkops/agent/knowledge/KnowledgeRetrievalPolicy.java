package cn.parkops.agent.knowledge;

import org.springframework.core.env.Environment;

import java.util.*;
import java.util.regex.Pattern;

/** Shared lexical relevance gate and deterministic RRF/rerank policy. No model calls. */
public final class KnowledgeRetrievalPolicy {
    private static final Pattern VERSION = Pattern.compile("(?i)(?<![a-z0-9])v\\d+(?:\\.\\d+)*(?![a-z0-9.])");
    private static final Pattern TOKENS = Pattern.compile("[a-z0-9]+(?:[-_.][a-z0-9]+)*|[\\p{IsHan}]+");
    private static final List<String> STOP = List.of("请问", "请", "如何", "怎么", "为什么", "什么", "哪些", "是否", "可以",
            "需要", "应该", "进行", "当前", "这个", "那个", "一下", "查询", "告诉我", "的", "了", "吗", "呢");
    private static final Map<String, List<String>> SYNONYMS = Map.of(
            "烟感", List.of("烟雾"), "烟雾", List.of("烟感"), "抬杆", List.of("道闸"),
            "故障", List.of("异常"), "异常", List.of("故障"), "停车位", List.of("车位"));
    private static final List<List<String>> EQUIPMENT = List.of(List.of("烟感", "烟雾"),
            List.of("红外"), List.of("道闸", "抬杆"));
    private final double minimumCoverage;
    private final double minimumCosine;
    private final double minimumBm25;
    private final double lexicalWeight;
    private final double vectorWeight;
    private final int rrfConstant;
    private final int window;
    private final boolean hybrid;

    public KnowledgeRetrievalPolicy(Environment environment) {
        minimumCoverage = number(environment, "min-lexical-coverage", 0.25, 0, 1);
        minimumCosine = number(environment, "min-vector-similarity", 0.65, -1, 1);
        minimumBm25 = number(environment, "min-bm25-score", 1.0, 0, Double.MAX_VALUE);
        lexicalWeight = number(environment, "lexical-weight", 0.35, 0, 1);
        vectorWeight = number(environment, "vector-weight", 0.65, 0, 1);
        if (lexicalWeight + vectorWeight <= 0) throw new IllegalArgumentException("检索融合权重不能同时为零");
        rrfConstant = (int) number(environment, "rrf-constant", 60, 1, 1000);
        window = (int) number(environment, "rerank-window", 16, 2, 100);
        hybrid = environment.getProperty("parkops.agent.knowledge.hybrid-enabled", Boolean.class, true);
    }

    private static double number(Environment env, String key, double fallback, double min, double max) {
        double value = env.getProperty("parkops.agent.knowledge." + key, Double.class, fallback);
        if (!Double.isFinite(value) || value < min || value > max) throw new IllegalArgumentException("无效的检索参数: " + key);
        return value;
    }
    public int window() { return window; }
    public double minimumCosine() { return minimumCosine; }
    public double minimumBm25() { return minimumBm25; }

    public static List<String> terms(String question) {
        String clean = question == null ? "" : question.toLowerCase(Locale.ROOT);
        for (String stop : STOP) clean = clean.replace(stop, " ");
        Set<String> terms = new LinkedHashSet<>();
        var versionMatcher = VERSION.matcher(clean);
        while (versionMatcher.find()) terms.add(versionMatcher.group().toLowerCase(Locale.ROOT));
        var matcher = TOKENS.matcher(clean);
        while (matcher.find()) {
            String token = matcher.group();
            if (token.matches("[\\p{IsHan}]+")) {
                for (int i = 0; i + 1 < token.length(); i++) terms.add(token.substring(i, i + 2));
            } else if (token.length() >= 2) terms.add(token);
        }
        return List.copyOf(terms);
    }

    public static List<String> expandedTerms(String question) {
        Set<String> result = new LinkedHashSet<>(terms(question));
        terms(question).forEach(term -> result.addAll(SYNONYMS.getOrDefault(term, List.of())));
        return List.copyOf(result);
    }

    public static String key(KnowledgeSnippet item) { return item.source() + "|" + item.version() + "|" + item.section(); }
    public static String text(KnowledgeSnippet item) { return (item.title() + " " + item.section() + " " + item.content()).toLowerCase(Locale.ROOT); }
    public static double coverage(KnowledgeSnippet item, String question) {
        List<String> terms = terms(question);
        if (terms.isEmpty()) return 0;
        String text = text(item);
        long count = terms.stream().filter(term -> text.contains(term)
                || SYNONYMS.getOrDefault(term, List.of()).stream().anyMatch(text::contains)).count();
        return (double) count / terms.size();
    }

    public boolean eligible(KnowledgeSnippet item, String question) {
        if (item.source().isBlank() || item.section().isBlank() || item.version().isBlank() || item.content().isBlank()) return false;
        var version = VERSION.matcher(question);
        if (version.find() && !version.group().equalsIgnoreCase(item.version())) return false;
        String normalizedQuestion = question.toLowerCase(Locale.ROOT);
        String heading = (item.title() + " " + item.section()).toLowerCase(Locale.ROOT);
        for (var equipment : EQUIPMENT) {
            if (equipment.stream().anyMatch(normalizedQuestion::contains) && equipment.stream().noneMatch(text(item)::contains)) return false;
            if (equipment.stream().noneMatch(normalizedQuestion::contains) && equipment.stream().anyMatch(heading::contains)
                    && EQUIPMENT.stream().filter(group -> group != equipment).flatMap(Collection::stream).anyMatch(normalizedQuestion::contains)) return false;
        }
        return true;
    }

    public boolean lexicalRelevant(KnowledgeSnippet item, String question) {
        return eligible(item, question) && coverage(item, question) >= minimumCoverage && coverage(item, question) > 0;
    }

    public List<KnowledgeSnippet> fuse(String question, List<KnowledgeSnippet> lexical, List<KnowledgeSnippet> vectors, int limit) {
        Map<String, Candidate> candidates = new LinkedHashMap<>();
        add(candidates, lexical, hybrid || vectors.isEmpty() ? lexicalWeight : 0);
        add(candidates, vectors, vectorWeight);
        return candidates.values().stream().filter(c -> eligible(c.item, question))
                .peek(c -> {
                    String heading = (c.item.title() + " " + c.item.section()).toLowerCase(Locale.ROOT);
                    List<String> queryTerms = terms(question);
                    double tokenCoverage = coverage(c.item, question);
                    double headingCoverage = queryTerms.stream().filter(heading::contains).count() / (double) Math.max(1, queryTerms.size());
                    // Keep RRF recall intact; the lexical/vector gates already reject weak evidence.
                    c.score *= 1 + 0.20 * headingCoverage + 0.15 * tokenCoverage;
                })
                .sorted(Comparator.comparingDouble((Candidate c) -> c.score).reversed().thenComparing(c -> key(c.item)))
                .limit(Math.max(1, Math.min(limit, 8))).map(c -> new KnowledgeSnippet(c.item.title(), c.item.source(), c.item.version(),
                        c.item.section(), c.item.content(), (int) Math.round(c.score * 10000), List.copyOf(c.matched), LocalKnowledgeBase.citation(c.item))).toList();
    }

    private void add(Map<String, Candidate> candidates, List<KnowledgeSnippet> list, double weight) {
        if (weight <= 0) return;
        Set<String> seen = new HashSet<>();
        for (int rank = 0; rank < list.size(); rank++) {
            var item = list.get(rank);
            if (!seen.add(key(item))) continue;
            var candidate = candidates.computeIfAbsent(key(item), ignored -> new Candidate(item));
            candidate.score += weight / (rrfConstant + rank + 1.0);
            candidate.matched.addAll(item.matchedTerms());
        }
    }
    private static final class Candidate {
        final KnowledgeSnippet item;
        double score;
        final Set<String> matched = new LinkedHashSet<>();
        Candidate(KnowledgeSnippet item) { this.item = item; }
    }
}
