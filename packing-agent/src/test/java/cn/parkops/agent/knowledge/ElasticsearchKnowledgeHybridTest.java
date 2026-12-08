package cn.parkops.agent.knowledge;

import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import org.springframework.mock.env.MockEnvironment;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import static org.assertj.core.api.Assertions.*;

class ElasticsearchKnowledgeHybridTest {
    final ObjectMapper mapper = new ObjectMapper();
    final KnowledgeSnippet evidence = new KnowledgeSnippet("设备规程", "device.md", "v1", "道闸无法抬杆", "检查控制器急停安全装置", 0, List.of(), "");
    final List<JsonNode> queries = new CopyOnWriteArrayList<>();
    final List<String> paths = new CopyOnWriteArrayList<>();
    HttpServer es;
    boolean empty, failLexical, tampered, lowVector;
    ElasticsearchKnowledgeVectorStore store;

    @BeforeEach void setup() throws Exception {
        es = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        es.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            paths.add(exchange.getRequestMethod() + " " + path);
            String output = "{}"; int status = 200;
            if (exchange.getRequestMethod().equals("GET")) status = 404;
            else if (path.endsWith("/_search")) {
                JsonNode query = mapper.readTree(exchange.getRequestBody()); queries.add(query);
                if (failLexical && query.has("query")) status = 503;
                var root = mapper.createObjectNode(); var hits = root.putObject("hits").putArray("hits");
                if (!empty) {
                    var hit = hits.addObject(); hit.put("_score", query.has("knn") ? (lowVector ? 0.65 : 0.92) : 10);
                    var source = hit.putObject("_source");
                    source.put("title", evidence.title()); source.put("source", evidence.source());
                    source.put("version", evidence.version()); source.put("section", evidence.section());
                    source.put("content", tampered ? "伪造内容" : evidence.content());
                    source.put("citation", LocalKnowledgeBase.citation(evidence));
                }
                output = root.toString();
            } else if (path.equals("/_bulk")) output = "{\"errors\":false}";
            byte[] bytes = output.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes); exchange.close();
        });
        es.start();
        var env = new MockEnvironment().withProperty("parkops.agent.knowledge.elasticsearch.url", "http://127.0.0.1:" + es.getAddress().getPort())
                .withProperty("parkops.agent.knowledge.elasticsearch.index", "parkops-test");
        store = new ElasticsearchKnowledgeVectorStore(mapper,
                texts -> texts.stream().map(text -> new float[]{1, 0}).toList(), env);
    }
    @AfterEach void cleanup() { es.stop(0); }

    @Test void separateBm25AndKnnRecallFuseWithoutDeletingSharedIndex() {
        var result = store.searchResult(List.of(evidence), "道闸无法抬杆", 4);
        assertThat(result.retrievalMode()).isEqualTo("ES_HYBRID");
        assertThat(result.degraded()).isFalse(); assertThat(result.matches()).hasSize(1);
        assertThat(queries).hasSize(2);
        assertThat(paths.stream().filter(path -> path.startsWith("PUT /parkops-test-rag-v2-")).findFirst()).isPresent();
        assertThat(queries.stream().filter(q -> q.has("knn")).findFirst().orElseThrow().path("knn").path("similarity").asDouble()).isEqualTo(0.65);
        assertThat(queries.stream().filter(q -> q.has("query")).findFirst().orElseThrow().path("query").path("multi_match").path("fields").toString()).contains("section^4");
        assertThat(paths).noneMatch(path -> path.startsWith("DELETE"));
    }

    @Test void emptySuccessfulRetrievalAndInvalidEvidenceAreNoAnswer() {
        empty = true;
        var result = store.searchResult(List.of(evidence), "道闸无法抬杆", 4);
        assertThat(result.noAnswer()).isTrue(); assertThat(result.degraded()).isFalse();
        empty = false; tampered = true;
        assertThat(store.searchResult(List.of(evidence), "道闸无法抬杆", 4).noAnswer()).isTrue();
    }

    @Test void singleLaneFailureKeepsGoodVectorEvidenceAndRawCosineGateRejectsLowScores() {
        failLexical = true;
        var result = store.searchResult(List.of(evidence), "道闸无法抬杆", 4);
        assertThat(result.retrievalMode()).isEqualTo("ES_KNN");
        assertThat(result.degraded()).isTrue(); assertThat(result.matches()).hasSize(1);
        lowVector = true;
        assertThat(store.searchResult(List.of(evidence), "道闸无法抬杆", 4).noAnswer()).isTrue();
    }

    @Test void missingEmbeddingsStillPermitBm25Retrieval() {
        var env = new MockEnvironment().withProperty("parkops.agent.knowledge.elasticsearch.url", "http://127.0.0.1:" + es.getAddress().getPort());
        var noEmbedding = new ElasticsearchKnowledgeVectorStore(mapper, texts -> List.of(), env);
        assertThat(noEmbedding.searchResult(List.of(evidence), "道闸无法抬杆", 4).retrievalMode()).isEqualTo("ES_BM25");
        assertThat(queries).allMatch(q -> q.has("query"));
    }
}
