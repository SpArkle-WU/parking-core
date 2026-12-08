package cn.parkops.agent.client;

import cn.parkops.agent.config.AgentProperties;
import cn.parkops.agent.config.AgentRuntimeSnapshot;
import cn.parkops.agent.domain.AgentTypeEnum;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** 从 Core 读取启用配置；读取失败时由上层保留 classpath 默认值。 */
@Component
public class AgentConfigurationClient {
    private final RestClient client;
    private final String configToken;

    public AgentConfigurationClient(RestClient.Builder builder, AgentProperties properties,
                                    @Value("${parkops.agent.config-token:}") String configToken) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.connectTimeout());
        requestFactory.setReadTimeout(properties.responseTimeout());
        this.client = builder.baseUrl(properties.coreBaseUrl())
                .requestFactory(requestFactory)
                .defaultHeader("Accept", MediaType.APPLICATION_JSON_VALUE).build();
        this.configToken = configToken == null ? "" : configToken;
    }

    public List<AgentRuntimeSnapshot> fetch() {
        try {
            var request = client.get().uri("/business/agentConfig/runtime/public");
            if (!configToken.isBlank()) request.header("X-ParkOps-Agent-Key", configToken);
            JsonNode response = request.retrieve().body(JsonNode.class);
            if (response == null || response.path("code").asInt(500) != 200 || !response.path("data").isArray()) return List.of();
            List<AgentRuntimeSnapshot> result = new ArrayList<>();
            for (JsonNode item : response.path("data")) {
                AgentTypeEnum type = AgentTypeEnum.fromModelValue(item.path("agentType").asText()).orElse(null);
                if (type == null) continue;
                String temperature = item.path("temperature").isNumber() ? item.path("temperature").asText() : null;
                result.add(new AgentRuntimeSnapshot(type, item.path("enabled").asInt(1) == 1,
                        text(item, "modelName"), number(temperature), integer(item, "maxTokens"),
                        text(item, "toolMode"), integer(item, "timeoutSeconds"), text(item, "promptContent")));
            }
            return result;
        } catch (Exception ignored) {
            return List.of();
        }
    }

    private static String text(JsonNode node, String field) {
        return node.path(field).isMissingNode() || node.path(field).isNull() ? null : node.path(field).asText();
    }

    private static Integer integer(JsonNode node, String field) {
        return node.path(field).isNumber() ? node.path(field).asInt() : null;
    }

    private static BigDecimal number(String value) {
        return value == null || value.isBlank() ? null : new BigDecimal(value);
    }
}
