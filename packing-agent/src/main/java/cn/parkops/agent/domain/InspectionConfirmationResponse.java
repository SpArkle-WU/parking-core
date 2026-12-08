package cn.parkops.agent.domain;

import com.fasterxml.jackson.databind.JsonNode;

public record InspectionConfirmationResponse(String message, Long orderId, JsonNode businessResponse) {
}
