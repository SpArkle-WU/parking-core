package cn.parkops.agent.web;

import cn.parkops.agent.client.ParkingBusinessOperations;
import cn.parkops.agent.monitor.RequestUsage;
import cn.parkops.agent.monitor.RequestUsageStore;
import jakarta.validation.constraints.Pattern;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/agent/request-statistics")
@Validated
public class RequestStatisticsController {
    private final ParkingBusinessOperations business;
    private final RequestUsageStore statistics;

    public RequestStatisticsController(ParkingBusinessOperations business, RequestUsageStore statistics) {
        this.business = business;
        this.statistics = statistics;
    }

    @GetMapping
    public List<RequestUsage.Snapshot> recent(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(required = false) @Pattern(regexp = "[A-Za-z0-9_-]{1,64}") String sessionId) {
        return statistics.recent(business.currentUser(authorization).userId(), sessionId);
    }
}
