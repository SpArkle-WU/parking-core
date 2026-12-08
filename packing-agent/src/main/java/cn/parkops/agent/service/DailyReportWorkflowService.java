package cn.parkops.agent.service;

import cn.parkops.agent.agent.DailyReportAgent;
import cn.parkops.agent.client.ParkingBusinessOperations;
import cn.parkops.agent.domain.DailyReportRequest;
import cn.parkops.agent.domain.DailyReportResponse;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class DailyReportWorkflowService {
    private final ParkingBusinessOperations business;
    private final DailyReportAgent reportAgent;

    public DailyReportWorkflowService(ParkingBusinessOperations business, DailyReportAgent reportAgent) {
        this.business = business;
        this.reportAgent = reportAgent;
    }

    public DailyReportResponse generate(DailyReportRequest request, String authorization) {
        LocalDate.parse(request.date());
        JsonNode facts = business.dailySummary(authorization, request.garageId(), request.date());
        String report = reportAgent.generate(facts, request.focus());
        Instant generatedAt = Instant.now();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("garageId", request.garageId());
        body.put("date", request.date());
        body.put("garageName", facts.path("garageName").asText(""));
        body.put("facts", facts);
        body.put("reportContent", report);
        body.put("observedAt", facts.path("observedAt").asText(generatedAt.toString()));
        body.put("generatedBy", "daily-report-agent");
        JsonNode saved = business.saveDailyReport(authorization, body);
        return new DailyReportResponse(saved.path("id").isNumber() ? saved.path("id").asLong() : null,
                facts, report, generatedAt);
    }
}
