package cn.parkops.agent.web;

import cn.parkops.agent.client.ParkingBusinessOperations;
import cn.parkops.agent.domain.AlarmResolutionRequest;
import cn.parkops.agent.domain.AlarmResolutionResponse;
import cn.parkops.agent.domain.DailyReportRequest;
import cn.parkops.agent.domain.DailyReportResponse;
import cn.parkops.agent.monitor.AgentRuntimeMetrics;
import cn.parkops.agent.service.AlarmResolutionWorkflowService;
import cn.parkops.agent.service.DailyReportWorkflowService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/agent")
public class P2BusinessController {
    private final ParkingBusinessOperations business;
    private final AlarmResolutionWorkflowService alarmWorkflow;
    private final DailyReportWorkflowService reportWorkflow;
    private final AgentRuntimeMetrics metrics;

    public P2BusinessController(ParkingBusinessOperations business, AlarmResolutionWorkflowService alarmWorkflow,
                                DailyReportWorkflowService reportWorkflow, AgentRuntimeMetrics metrics) {
        this.business = business;
        this.alarmWorkflow = alarmWorkflow;
        this.reportWorkflow = reportWorkflow;
        this.metrics = metrics;
    }

    @PostMapping("/alarm-resolution")
    public AlarmResolutionResponse resolve(@Valid @RequestBody AlarmResolutionRequest request,
                                           @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        AgentRuntimeMetrics.RequestTimer timer = metrics.startRequest();
        try {
            AlarmResolutionResponse result = alarmWorkflow.resolve(request, authorization);
            timer.success();
            return result;
        } catch (RuntimeException error) {
            timer.failure();
            throw error;
        }
    }

    @GetMapping("/alarm-resolution/{resolutionId}/progress")
    public com.fasterxml.jackson.databind.JsonNode progress(@PathVariable long resolutionId,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        business.currentUser(authorization);
        return business.resolutionProgress(authorization, resolutionId);
    }

    @PostMapping("/report/daily")
    public DailyReportResponse daily(@Valid @RequestBody DailyReportRequest request,
                                     @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        AgentRuntimeMetrics.RequestTimer timer = metrics.startRequest();
        try {
            business.currentUser(authorization);
            DailyReportResponse result = reportWorkflow.generate(request, authorization);
            timer.success();
            return result;
        } catch (RuntimeException error) {
            timer.failure();
            throw error;
        }
    }
}
