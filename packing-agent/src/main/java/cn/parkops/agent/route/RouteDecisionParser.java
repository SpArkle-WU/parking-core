package cn.parkops.agent.route;

import cn.parkops.agent.domain.AgentTypeEnum;
import cn.parkops.agent.domain.RouteDecision;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

@Component
public class RouteDecisionParser {
    private static final String FALLBACK = "请说明您要查询车库运营数据、诊断设备、查询巡检，还是咨询操作规程。";
    private final ObjectMapper objectMapper;

    public RouteDecisionParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public RouteDecision parse(String output, int maxIntents) {
        if (output == null || output.isBlank()) return RouteDecision.clarify(FALLBACK);
        try {
            JsonNode root = objectMapper.readTree(stripFence(output));
            if (!root.isObject()) return RouteDecision.clarify(FALLBACK);
            LinkedHashSet<AgentTypeEnum> intents = new LinkedHashSet<>();
            JsonNode values = root.path("intents");
            if (!values.isArray()) return RouteDecision.clarify(FALLBACK);
            for (JsonNode value : values) {
                AgentTypeEnum type = AgentTypeEnum.fromModelValue(value.asText()).orElse(null);
                if (type == null || !type.isRoutable()) return RouteDecision.clarify(FALLBACK);
                intents.add(type);
                if (intents.size() > maxIntents) return RouteDecision.clarify("一次最多处理 " + maxIntents + " 个意图，请拆分问题。");
            }
            List<String> missing = new ArrayList<>();
            JsonNode missingNode = root.path("missingParameters");
            if (missingNode.isArray()) {
                for (JsonNode value : missingNode) {
                    String name = value.asText().strip();
                    if (!name.isEmpty() && name.length() <= 64) missing.add(name);
                }
            }
            String clarification = text(root.path("clarification"));
            if (intents.isEmpty() && clarification == null) clarification = FALLBACK;
            return new RouteDecision(List.copyOf(intents), missing, clarification);
        } catch (Exception ignored) {
            return RouteDecision.clarify(FALLBACK);
        }
    }

    private static String stripFence(String output) {
        String value = output.strip();
        if (value.startsWith("```") && value.endsWith("```") && value.length() >= 6) {
            value = value.substring(3, value.length() - 3).strip();
            if (value.startsWith("json")) value = value.substring(4).strip();
        }
        return value;
    }

    private static String text(JsonNode node) {
        if (!node.isTextual()) return null;
        String value = node.asText().strip();
        return value.isEmpty() ? null : value.substring(0, Math.min(value.length(), 300));
    }
}
