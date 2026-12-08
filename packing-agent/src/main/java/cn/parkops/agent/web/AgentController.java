package cn.parkops.agent.web;

import cn.parkops.agent.domain.AgentResponse;
import cn.parkops.agent.domain.AgentStreamEvent;
import cn.parkops.agent.monitor.AgentRuntimeMetrics;
import cn.parkops.agent.service.ParkingWorkflowOrchestrator;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.concurrent.atomic.AtomicBoolean;

@RestController
@RequestMapping("/api/agent")
public class AgentController {
    private final ParkingWorkflowOrchestrator orchestrator;
    private final AgentRuntimeMetrics metrics;

    public AgentController(ParkingWorkflowOrchestrator orchestrator, AgentRuntimeMetrics metrics) {
        this.orchestrator = orchestrator;
        this.metrics = metrics;
    }

    @PostMapping("/chat")
    public AgentResponse chat(@Valid @RequestBody ChatRequest request,
                              @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        AgentRuntimeMetrics.RequestTimer timer = metrics.startRequest();
        try {
            AgentResponse response = orchestrator.chat(request.question(), request.sessionId(), authorization, request.deepAnalysis(), request.requestId());
            timer.success();
            return response;
        } catch (RuntimeException error) {
            timer.failure();
            throw error;
        }
    }

    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<AgentStreamEvent>> stream(
            @Valid @RequestBody ChatRequest request,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        AgentRuntimeMetrics.RequestTimer timer = metrics.startRequest();
        AtomicBoolean failed = new AtomicBoolean();
        return orchestrator.chatStream(request.question(), request.sessionId(), authorization, request.deepAnalysis(), request.requestId())
                .doOnNext(event -> {
                    if ("error".equals(event.type())) failed.set(true);
                })
                .map(event -> ServerSentEvent.<AgentStreamEvent>builder(event).event(event.type()).build())
                .doOnComplete(() -> {
                    if (failed.get()) timer.failure();
                    else timer.success();
                })
                .doOnError(error -> timer.failure())
                .doOnCancel(timer::failure);
    }
}
