package cn.parkops.agent.knowledge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class DashScopeKnowledgeEmbeddingClient implements KnowledgeEmbeddingClient {
    private static final Logger log = LoggerFactory.getLogger(DashScopeKnowledgeEmbeddingClient.class);
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String apiKey;
    private final String model;
    private final String endpoint;
    private final Duration timeout;

    public DashScopeKnowledgeEmbeddingClient(ObjectMapper objectMapper,
                                             org.springframework.core.env.Environment environment) {
        this.objectMapper = objectMapper;
        this.apiKey = environment.getProperty("AI_DASHSCOPE_API_KEY", "");
        this.model = environment.getProperty("PARKOPS_EMBEDDING_MODEL",
                environment.getProperty("parkops.agent.knowledge.embedding-model", "text-embedding-v4"));
        this.endpoint = environment.getProperty("PARKOPS_EMBEDDING_URL",
                "https://dashscope.aliyuncs.com/api/v1/services/embeddings/text-embedding/text-embedding");
        long timeoutSeconds = environment.getProperty("PARKOPS_EMBEDDING_TIMEOUT_SECONDS", Long.class,
                environment.getProperty("parkops.agent.knowledge.embedding-timeout-seconds", Long.class, 8L));
        this.timeout = Duration.ofSeconds(Math.max(1, Math.min(timeoutSeconds, 30)));
        this.httpClient = HttpClient.newBuilder().connectTimeout(timeout).build();
    }

    @Override
    public List<float[]> embed(List<String> texts) {
        if (texts == null || texts.isEmpty() || !StringUtils.hasText(apiKey)
                || apiKey.startsWith("configure-")) return List.of();
        try {
            Map<String, Object> input = new HashMap<>();
            input.put("texts", texts);
            String body = objectMapper.writeValueAsString(Map.of("model", model, "input", input));
            HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                    .timeout(timeout)
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.warn("Knowledge embedding request failed: HTTP {}", response.statusCode());
                return List.of();
            }
            return parseEmbeddings(objectMapper.readTree(response.body()));
        }
        catch (Exception exception) {
            log.warn("Knowledge embedding unavailable; lexical fallback will be used: {}", exception.getMessage());
            return List.of();
        }
    }

    private static List<float[]> parseEmbeddings(JsonNode root) {
        JsonNode embeddings = root.path("output").path("embeddings");
        if (!embeddings.isArray()) return List.of();
        List<float[]> result = new ArrayList<>();
        for (JsonNode item : embeddings) {
            JsonNode values = item.path("embedding");
            if (!values.isArray() || values.isEmpty()) return List.of();
            float[] vector = new float[values.size()];
            for (int index = 0; index < values.size(); index++) vector[index] = (float) values.get(index).asDouble();
            result.add(vector);
        }
        return result;
    }
}
