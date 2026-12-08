package cn.parkops.agent.web;

import cn.parkops.agent.client.ParkingBusinessOperations;
import cn.parkops.agent.client.ParkingPrincipal;
import cn.parkops.agent.domain.InspectionConfirmationResponse;
import cn.parkops.agent.domain.InspectionDraftResponse;
import cn.parkops.agent.monitor.AgentRuntimeMetrics;
import cn.parkops.agent.service.InspectionWorkflowService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@RestController
@RequestMapping("/api/agent/inspection")
public class InspectionController {
    private final ParkingBusinessOperations business;
    private final InspectionWorkflowService workflow;
    private final AgentRuntimeMetrics metrics;

    public InspectionController(ParkingBusinessOperations business, InspectionWorkflowService workflow,
                                AgentRuntimeMetrics metrics) {
        this.business = business;
        this.workflow = workflow;
        this.metrics = metrics;
    }

    @PostMapping("/draft/status")
    public cn.parkops.agent.domain.InspectionDraftStatus status(@Valid @RequestBody InspectionConfirmationRequest request,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return workflow.status(request.confirmationToken(), business.currentUser(authorization));
    }

    @PostMapping("/draft/update")
    public InspectionDraftResponse update(@Valid @RequestBody InspectionDraftUpdateRequest request,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return workflow.update(request, business.currentUser(authorization));
    }

    @PostMapping("/draft/cancel")
    public java.util.Map<String, String> cancel(@Valid @RequestBody InspectionConfirmationRequest request,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        workflow.cancel(request.confirmationToken(), business.currentUser(authorization));
        return java.util.Map.of("state", "CANCELLED");
    }

    @GetMapping("/{orderId}/progress")
    public com.fasterxml.jackson.databind.JsonNode progress(@PathVariable long orderId,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        business.currentUser(authorization);
        return business.inspectionProgress(authorization, orderId);
    }

    @PostMapping("/draft")
    public InspectionDraftResponse draft(@Valid @RequestBody InspectionDraftRequest request,
                                          @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        AgentRuntimeMetrics.RequestTimer timer = metrics.startRequest();
        try {
            ParkingPrincipal principal = business.currentUser(authorization);
            InspectionDraftResponse response = workflow.createDraft(request, principal);
            timer.success();
            return response;
        } catch (RuntimeException error) {
            timer.failure();
            throw error;
        }
    }

    @PostMapping("/confirm")
    public InspectionConfirmationResponse confirm(@Valid @RequestBody InspectionConfirmationRequest request,
                                                   @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        AgentRuntimeMetrics.RequestTimer timer = metrics.startRequest();
        try {
            ParkingPrincipal principal = business.currentUser(authorization);
            InspectionConfirmationResponse response = workflow.confirm(request.confirmationToken(), principal, authorization);
            timer.success();
            return response;
        } catch (RuntimeException error) {
            timer.failure();
            throw error;
        }
    }

    @PostMapping("/submit-audit")
    public InspectionConfirmationResponse submitAudit(@Valid @RequestBody InspectionAuditRequest request,
                                                      @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        AgentRuntimeMetrics.RequestTimer timer = metrics.startRequest();
        try {
            business.currentUser(authorization);
            InspectionConfirmationResponse response = workflow.submitAudit(request.orderId(), request.assigneeId(), authorization);
            timer.success();
            return response;
        } catch (RuntimeException error) {
            timer.failure();
            throw error;
        }
    }
}
