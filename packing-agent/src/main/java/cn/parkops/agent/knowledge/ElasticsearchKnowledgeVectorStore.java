package cn.parkops.agent.knowledge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

@Component
@ConditionalOnProperty(prefix = "parkops.agent.knowledge", name = "mode", havingValue = "ELASTICSEARCH")
public class ElasticsearchKnowledgeVectorStore implements KnowledgeVectorStore {
    private static final Logger log = LoggerFactory.getLogger(ElasticsearchKnowledgeVectorStore.class);
    private final ObjectMapper objectMapper;
    private final KnowledgeEmbeddingClient embeddingClient;
    private final HttpClient httpClient;
    private final String baseUrl;
    private final String index;
    private final String username;
    private final String password;
    private final String apiKey;
    private final Duration timeout;
    private final KnowledgeRetrievalPolicy policy;
    private final String embeddingModel;
    private volatile IndexSnapshot snapshot;

    public ElasticsearchKnowledgeVectorStore(ObjectMapper objectMapper,
                                             KnowledgeEmbeddingClient embeddingClient,
                                             Environment environment) {
        this.objectMapper = objectMapper;
        this.embeddingClient = embeddingClient;
        this.baseUrl = trimTrailingSlash(environment.getProperty("PARKOPS_ELASTICSEARCH_URL",
                environment.getProperty("parkops.agent.knowledge.elasticsearch.url", "http://127.0.0.1:9200")));
        this.index = environment.getProperty("PARKOPS_ELASTICSEARCH_INDEX",
                environment.getProperty("parkops.agent.knowledge.elasticsearch.index", "parkops-knowledge"));
        this.username = environment.getProperty("PARKOPS_ELASTICSEARCH_USERNAME",
                environment.getProperty("parkops.agent.knowledge.elasticsearch.username", ""));
        this.password = environment.getProperty("PARKOPS_ELASTICSEARCH_PASSWORD",
                environment.getProperty("parkops.agent.knowledge.elasticsearch.password", ""));
        this.apiKey = environment.getProperty("PARKOPS_ELASTICSEARCH_API_KEY",
                environment.getProperty("parkops.agent.knowledge.elasticsearch.api-key", ""));
        long timeoutSeconds = environment.getProperty("PARKOPS_ELASTICSEARCH_TIMEOUT_SECONDS", Long.class,
                environment.getProperty("parkops.agent.knowledge.elasticsearch.timeout-seconds", Long.class, 5L));
        this.timeout = Duration.ofSeconds(Math.max(1, Math.min(timeoutSeconds, 30)));
        if (!index.matches("[a-z0-9][a-z0-9_-]{0,100}")) throw new IllegalArgumentException("无效知识索引前缀");
        this.policy = new KnowledgeRetrievalPolicy(environment);
        this.embeddingModel = environment.getProperty("PARKOPS_EMBEDDING_MODEL",
                environment.getProperty("parkops.agent.knowledge.embedding-model", "text-embedding-v4"));
        this.httpClient = HttpClient.newBuilder().connectTimeout(timeout).build();
    }

    @Override
    public List<KnowledgeSnippet> search(List<KnowledgeSnippet> snippets, String question, int limit) {
        return searchResult(snippets, question, limit).matches();
    }

    @Override
    public KnowledgeSearchResult searchResult(List<KnowledgeSnippet> snippets, String question, int limit) {
        if (snippets == null || snippets.isEmpty() || question == null || question.isBlank())
            return new KnowledgeSearchResult(List.of(), "ES_HYBRID", false, "EMPTY_QUERY_OR_CORPUS");
        try {
            List<float[]> queryVectors = safeEmbed(List.of(question));
            float[] query = queryVectors.size() == 1 && validVector(queryVectors.get(0)) ? queryVectors.get(0) : null;
            IndexSnapshot active = ensureIndex(snippets, query == null ? 0 : query.length);
            Map<String, KnowledgeSnippet> corpus = new LinkedHashMap<>();
            snippets.forEach(item -> corpus.put(KnowledgeRetrievalPolicy.key(item), item));
            var lexical = CompletableFuture.supplyAsync(() -> recall(active.name(), bm25Body(question), question, corpus, false));
            var vector = query != null && active.dimensions() == query.length
                    ? CompletableFuture.supplyAsync(() -> recall(active.name(), knnBody(query), question, corpus, true))
                    : CompletableFuture.completedFuture(new Recall(List.of(), false));
            Recall bm25 = lexical.join();
            Recall knn = vector.join();
            if (!bm25.available() && !knn.available())
                return new KnowledgeSearchResult(List.of(), "UNAVAILABLE", true, "ES_UNAVAILABLE");
            String mode = bm25.available() && knn.available() ? "ES_HYBRID" : bm25.available() ? "ES_BM25" : "ES_KNN";
            return new KnowledgeSearchResult(policy.fuse(question, bm25.matches(), knn.matches(), limit), mode,
                    !bm25.available() || !knn.available(), mode.equals("ES_HYBRID") ? "" : "PARTIAL_RECALL");
        } catch (Exception exception) {
            log.warn("Elasticsearch knowledge retrieval unavailable; using local lexical fallback");
            return new KnowledgeSearchResult(List.of(), "UNAVAILABLE", true, "ES_UNAVAILABLE");
        }
    }

    private List<float[]> safeEmbed(List<String> texts) {
        try { return embeddingClient.embed(texts); }
        catch (RuntimeException failure) { return List.of(); }
    }

    private synchronized IndexSnapshot ensureIndex(List<KnowledgeSnippet> snippets, int requestedDimensions) throws Exception {
        String fingerprint = digest(objectMapper.writeValueAsString(snippets.stream().map(item -> List.of(
                item.source(), item.title(), item.version(), item.section(), item.content())).toList()) + embeddingModel);
        if (snapshot != null && snapshot.fingerprint().equals(fingerprint)
                && (requestedDimensions == 0 || snapshot.dimensions() == requestedDimensions)) return snapshot;
        List<float[]> vectors = requestedDimensions == 0 ? List.of() : safeEmbed(snippets.stream().map(ElasticsearchKnowledgeVectorStore::searchText).toList());
        boolean usable = vectors.size() == snippets.size() && vectors.stream().allMatch(v -> validVector(v) && v.length == requestedDimensions);
        int dimensions = usable ? requestedDimensions : 0;
        // Immutable generation names: never DELETE the configured/shared index during retrieval.
        String activeIndex = index + "-rag-v2-" + digest(fingerprint + "|" + dimensions).substring(0, 24);
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("title", Map.of("type", "text", "analyzer", "parkops_cjk"));
        properties.put("section", Map.of("type", "text", "analyzer", "parkops_cjk"));
        properties.put("content", Map.of("type", "text", "analyzer", "parkops_cjk"));
        properties.put("source", Map.of("type", "keyword"));
        properties.put("version", Map.of("type", "keyword"));
        properties.put("citation", Map.of("type", "keyword"));
        if (usable) properties.put("embedding", Map.of("type", "dense_vector", "dims", dimensions, "index", true, "similarity", "cosine"));
        if (request("GET", "/" + activeIndex, Map.of(), true).isEmpty())
            request("PUT", "/" + activeIndex, Map.of("settings", Map.of("analysis", Map.of("analyzer",
                    Map.of("parkops_cjk", Map.of("type", "custom", "tokenizer", "standard",
                            "filter", List.of("lowercase", "cjk_bigram"))))),
                    "mappings", Map.of("properties", properties)), false);
        StringBuilder bulk = new StringBuilder();
        for (int item = 0; item < snippets.size(); item++) {
            KnowledgeSnippet snippet = snippets.get(item);
            bulk.append(objectMapper.writeValueAsString(Map.of("index", Map.of("_index", activeIndex,
                    "_id", digest(KnowledgeRetrievalPolicy.key(snippet)))))).append('\n');
            Map<String, Object> source = new LinkedHashMap<>();
            source.put("title", snippet.title());
            source.put("section", snippet.section());
            source.put("content", snippet.content());
            source.put("source", snippet.source());
            source.put("version", snippet.version());
            source.put("citation", LocalKnowledgeBase.citation(snippet));
            if (usable) source.put("embedding", toList(vectors.get(item)));
            bulk.append(objectMapper.writeValueAsString(source)).append('\n');
        }
        JsonNode bulkResponse = request("POST", "/_bulk?refresh=wait_for", bulk.toString(), "application/x-ndjson", false);
        if (bulkResponse.path("errors").asBoolean(false)) {
            throw new IllegalStateException("Elasticsearch bulk indexing returned item errors");
        }
        snapshot = new IndexSnapshot(activeIndex, fingerprint, dimensions);
        log.info("Indexed {} knowledge snippets into Elasticsearch generation {}", snippets.size(), activeIndex);
        return snapshot;
    }

    private Map<String, Object> bm25Body(String question) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("size", policy.window());
        body.put("_source", List.of("title", "section", "content", "source", "version", "citation"));
        body.put("min_score", policy.minimumBm25());
        body.put("query", Map.of("multi_match", Map.of("query", String.join(" ", LocalKnowledgeBase.expandedTerms(question)),
                "fields", List.of("title^2", "section^4", "content"), "type", "best_fields")));
        return body;
    }

    private Map<String, Object> knnBody(float[] query) {
        return Map.of("size", policy.window(), "_source", List.of("title", "section", "content", "source", "version", "citation"),
                "knn", Map.of("field", "embedding", "query_vector", toList(query), "k", policy.window(),
                        "num_candidates", Math.max(100, policy.window() * 4), "similarity", policy.minimumCosine()));
    }

    private Recall recall(String activeIndex, Map<String, Object> body, String question,
                          Map<String, KnowledgeSnippet> corpus, boolean vector) {
        try {
            JsonNode root = request("POST", "/" + activeIndex + "/_search", body, false);
            if (root.path("timed_out").asBoolean(false) || root.path("_shards").path("failed").asInt() > 0
                    || !root.path("hits").path("hits").isArray()) return new Recall(List.of(), false);
            return new Recall(parseHits(root, question, corpus, vector), true);
        } catch (Exception failure) { return new Recall(List.of(), false); }
    }

    private List<KnowledgeSnippet> parseHits(JsonNode root, String question, Map<String, KnowledgeSnippet> corpus, boolean vector) {
        List<KnowledgeSnippet> result = new ArrayList<>();
        JsonNode hits = root.path("hits").path("hits");
        if (!hits.isArray()) return result;
        List<String> terms = LocalKnowledgeBase.expandedTerms(question);
        for (JsonNode hit : hits) {
            JsonNode source = hit.path("_source");
            String title = source.path("title").asText("");
            String section = source.path("section").asText("");
            String content = source.path("content").asText("");
            String file = source.path("source").asText("");
            String version = source.path("version").asText("v1.0");
            KnowledgeSnippet original = corpus.get(file + "|" + version + "|" + section);
            // Ignore stale or tampered evidence, even if the ES score is high.
            if (original == null || !original.title().equals(title) || !original.content().equals(content)
                    || !LocalKnowledgeBase.citation(original).equals(source.path("citation").asText())
                    || !policy.eligible(original, question)) continue;
            double scoreValue = hit.path("_score").asDouble(Double.NaN);
            if (!Double.isFinite(scoreValue) || (vector ? 2 * scoreValue - 1 < policy.minimumCosine()
                    : scoreValue < policy.minimumBm25() || !policy.lexicalRelevant(original, question))) continue;
            List<String> matched = LocalKnowledgeBase.matchingTerms(original, terms);
            int score = Math.round(hit.path("_score").floatValue() * 100);
            result.add(new KnowledgeSnippet(title, file, version, section, content, score, matched,
                    source.path("citation").asText(LocalKnowledgeBase.citation(
                            new KnowledgeSnippet(title, file, version, section, content, 0, List.of(), "")))));
        }
        return result;
    }

    private JsonNode request(String method, String path, Object body, boolean ignore404) throws Exception {
        return request(method, path, objectMapper.writeValueAsString(body), "application/json", ignore404);
    }

    private JsonNode request(String method, String path, String body, String contentType, boolean ignore404) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path)).timeout(timeout)
                .header("Content-Type", contentType);
        if (!apiKey.isBlank()) builder.header("Authorization", "ApiKey " + apiKey);
        else if (!username.isBlank()) builder.header("Authorization", "Basic " + java.util.Base64.getEncoder()
                .encodeToString((username + ":" + password).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        HttpRequest request = builder.method(method, HttpRequest.BodyPublishers.ofString(body)).build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (ignore404 && response.statusCode() == 404) return objectMapper.createObjectNode();
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("HTTP " + response.statusCode() + " from Elasticsearch");
        }
        return response.body().isBlank() ? objectMapper.createObjectNode() : objectMapper.readTree(response.body());
    }

    private static List<Float> toList(float[] vector) {
        List<Float> result = new ArrayList<>(vector.length);
        for (float value : vector) result.add(value);
        return result;
    }

    private static boolean validVector(float[] vector) {
        if (vector == null || vector.length == 0) return false;
        double norm = 0;
        for (float value : vector) { if (!Float.isFinite(value)) return false; norm += (double) value * value; }
        return norm > 0;
    }

    private static String digest(String value) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
    }

    private record IndexSnapshot(String name, String fingerprint, int dimensions) { }
    private record Recall(List<KnowledgeSnippet> matches, boolean available) { }

    private static String searchText(KnowledgeSnippet item) {
        return item.title() + "\n" + item.section() + "\n" + item.content();
    }

    private static String trimTrailingSlash(String value) {
        return value == null ? "" : value.replaceAll("/+$", "");
    }
}
