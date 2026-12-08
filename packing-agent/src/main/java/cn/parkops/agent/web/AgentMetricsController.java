package cn.parkops.agent.web;

import cn.parkops.agent.client.ParkingBusinessOperations;
import cn.parkops.agent.monitor.AgentMetricsSnapshot;
import cn.parkops.agent.monitor.AgentRuntimeMetrics;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/agent/metrics")
public class AgentMetricsController {
    private final ParkingBusinessOperations business;
    private final AgentRuntimeMetrics metrics;

    public AgentMetricsController(ParkingBusinessOperations business, AgentRuntimeMetrics metrics) {
        this.business = business;
        this.metrics = metrics;
    }

    @GetMapping
    public AgentMetricsSnapshot snapshot(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        business.currentUser(authorization);
        return metrics.snapshot();
    }
}
