package cn.parkops.agent.tools;

import com.fasterxml.jackson.databind.JsonNode;

public record ToolResult(String source, String observedAt, JsonNode data) {
}
