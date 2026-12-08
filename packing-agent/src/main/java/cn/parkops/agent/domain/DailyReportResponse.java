package cn.parkops.agent.domain;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;

public record DailyReportResponse(Long reportId, JsonNode facts, String report, Instant generatedAt) {
}
