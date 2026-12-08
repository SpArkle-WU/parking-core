package cn.parkops.agent.domain;

import com.fasterxml.jackson.databind.JsonNode;

public record InspectionAuditResponse(String message, JsonNode businessResponse) {
}
