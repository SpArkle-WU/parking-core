package cn.parkops.agent.service;

import cn.parkops.agent.agent.RouteAgent;
import cn.parkops.agent.client.ParkingBusinessOperations;
import cn.parkops.agent.client.ParkingPrincipal;
import cn.parkops.agent.domain.*;
import cn.parkops.agent.fastpath.*;
import cn.parkops.agent.monitor.RequestUsage;
import cn.parkops.agent.monitor.RequestUsageStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class ParkingWorkflowOrchestrator {
    private final ParkingBusinessOperations business;
    private final RouteAgent routeAgent;
    private final AgentSupervisor supervisor;
    private final SessionConversationService conversations;
    private final SessionTitleGenerationService titles;
    private final DeterministicQueryRouter deterministicRouter;
    private final FastPathExecutor fastPathExecutor;
    private final boolean fastPathEnabled;
    private final RequestUsageStore statistics;

    public ParkingWorkflowOrchestrator(ParkingBusinessOperations business, RouteAgent routeAgent,
                                       AgentSupervisor supervisor, SessionConversationService conversations,
                                       SessionTitleGenerationService titles,
                                       DeterministicQueryRouter deterministicRouter, FastPathExecutor fastPathExecutor,
                                       @Value("${parkops.agent.fast-path-enabled:true}") boolean fastPathEnabled,
                                       RequestUsageStore statistics) {
        this.business = business;
        this.routeAgent = routeAgent;
        this.supervisor = supervisor;
        this.conversations = conversations;
        this.titles = titles;
        this.deterministicRouter = deterministicRouter;
        this.fastPathExecutor = fastPathExecutor;
        this.fastPathEnabled = fastPathEnabled;
        this.statistics = statistics;
    }

    public AgentResponse chat(String question, String sessionId, String authorization) {
        return chat(question, sessionId, authorization, false);
    }

    public AgentResponse chat(String question, String sessionId, String authorization, boolean deepAnalysis) {
        return chat(question, sessionId, authorization, deepAnalysis, null);
    }

    public AgentResponse chat(String question, String sessionId, String authorization, boolean deepAnalysis, String requestId) {
        RequestUsage usage = new RequestUsage(requestId, sessionId);
        AgentResponse response;
        try {
            response = executeChat(question, sessionId, authorization, deepAnalysis, usage);
        } catch (RuntimeException error) {
            statistics.record(usage, "failed");
            throw error;
        }
        return new AgentResponse(response.sessionId(), response.agentType(), response.routedAgents(), response.content(),
                response.missingParameters(), response.completedAt(), response.fastPath(), statistics.record(usage, "completed"));
    }

    private AgentResponse executeChat(String question, String sessionId, String authorization, boolean deepAnalysis, RequestUsage usage) {
        RequestContext context = prepare(question, sessionId, authorization, deepAnalysis, usage);
        if (context.fastPath() != null) {
            conversations.append(context.principal().userId(), sessionId, "user", question, "completed");
            FastPathResult result = fastPathExecutor.execute(context.fastPath(), authorization, usage);
            saveFastPath(context.principal(), sessionId, question, result.content(), "completed");
            return new AgentResponse(sessionId, result.agentType(), List.of(), result.content(), List.of(),
                    result.observedAt(), result);
        }
        if (context.decision().intents().isEmpty() || !context.decision().missingParameters().isEmpty()) {
            String clarification = clarification(context.decision());
            conversations.append(context.principal().userId(), sessionId, "user", question, "completed");
            conversations.append(context.principal().userId(), sessionId, "assistant", clarification, "completed");
            return new AgentResponse(sessionId, AgentTypeEnum.ROUTE, context.decision().intents(), clarification,
                    context.decision().missingParameters(), Instant.now());
        }
        String contextualQuestion = context.routedQuestion();
        conversations.append(context.principal().userId(), sessionId, "user", question, "completed");
        AgentInvocation invocation = invocation(contextualQuestion, sessionId, authorization, context.principal(), deepAnalysis, usage);
        List<AgentTypeEnum> types = context.decision().intents();
        AgentTypeEnum responseType = types.size() == 1 ? types.get(0) : AgentTypeEnum.ROUTE;
        String content = supervisor.process(types, invocation);
        conversations.append(context.principal().userId(), sessionId, "assistant", content, "completed");
        titles.schedule(String.valueOf(context.principal().userId()), sessionId, conversations.promptWithHistory(context.principal().userId(), sessionId, ""));
        return new AgentResponse(sessionId, responseType, types, content,
                List.of(), Instant.now());
    }

    public Flux<AgentStreamEvent> chatStream(String question, String sessionId, String authorization) {
        return chatStream(question, sessionId, authorization, false);
    }

    public Flux<AgentStreamEvent> chatStream(String question, String sessionId, String authorization, boolean deepAnalysis) {
        return chatStream(question, sessionId, authorization, deepAnalysis, null);
    }

    public Flux<AgentStreamEvent> chatStream(String question, String sessionId, String authorization, boolean deepAnalysis, String requestId) {
        return Flux.defer(() -> {
            RequestUsage usage = new RequestUsage(requestId, sessionId);
            AtomicBoolean failed = new AtomicBoolean();
            return executeStream(question, sessionId, authorization, deepAnalysis, usage)
                    .doOnNext(event -> { if ("error".equals(event.type())) failed.set(true); })
                    .concatWith(Flux.defer(() -> Flux.just(new AgentStreamEvent("statistics", null, "", Instant.now(), null, null,
                            usage.snapshot(failed.get() ? "failed" : "completed")))))
                    .doOnError(error -> failed.set(true))
                    .doFinally(signal -> statistics.record(usage, signal == reactor.core.publisher.SignalType.CANCEL
                            ? "cancelled" : failed.get() ? "failed" : "completed"));
        });
    }

    private Flux<AgentStreamEvent> executeStream(String question, String sessionId, String authorization, boolean deepAnalysis, RequestUsage usage) {
        return Mono.fromCallable(() -> prepare(question, sessionId, authorization, deepAnalysis, usage))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMapMany(context -> {
                    if (context.fastPath() != null) return fastPathStream(context, question, sessionId, authorization, usage);
                    RouteDecision decision = context.decision();
                    if (decision.intents().isEmpty() || !decision.missingParameters().isEmpty()) {
                        String clarification = clarification(decision);
                        conversations.append(context.principal().userId(), sessionId, "user", question, "completed");
                        conversations.append(context.principal().userId(), sessionId, "assistant", clarification, "completed");
                        return Flux.just(AgentStreamEvent.content(AgentTypeEnum.ROUTE, clarification),
                                AgentStreamEvent.done(AgentTypeEnum.ROUTE));
                    }
                    String contextualQuestion = context.routedQuestion();
                    conversations.append(context.principal().userId(), sessionId, "user", question, "streaming");
                    AgentInvocation invocation = invocation(contextualQuestion, sessionId, authorization, context.principal(), deepAnalysis, usage);
                    StringBuilder assistant = new StringBuilder();
                    AtomicBoolean failed = new AtomicBoolean();
                    return supervisor.processStream(decision.intents(), invocation)
                            .doOnNext(event -> {
                                if ("content".equals(event.type())) assistant.append(event.content());
                                if ("error".equals(event.type())) failed.set(true);
                            })
                            .doFinally(signal -> {
                                String status = signal == reactor.core.publisher.SignalType.CANCEL ? "cancelled"
                                        : (failed.get() ? "failed" : "completed");
                                String content = assistant.length() > 0 ? assistant.toString()
                                        : ("cancelled".equals(status) ? "生成已取消" : "");
                                conversations.append(context.principal().userId(), sessionId, "assistant", content, status);
                                titles.schedule(String.valueOf(context.principal().userId()), sessionId,
                                        conversations.promptWithHistory(context.principal().userId(), sessionId, ""));
                            });
                });
    }

    private RequestContext prepare(String question, String sessionId, String authorization, boolean deepAnalysis, RequestUsage usage) {
        validate(question, sessionId);
        ParkingPrincipal principal = business.currentUser(authorization);
        usage.authenticate(principal.userId());
        usage.fastPath(!fastPathEnabled ? "DISABLED" : deepAnalysis ? "DEEP_ANALYSIS" : "MISS", null);
        if (fastPathEnabled && !deepAnalysis) {
            var command = deterministicRouter.route(question);
            if (command.isPresent()) {
                usage.fastPath("HIT", command.get().intent().name());
                return new RequestContext(principal, null, question, command.get());
            }
        }
        String contextualQuestion = conversations.promptWithHistory(principal.userId(), sessionId, question);
        RouteDecision decision = routeAgent.route(contextualQuestion, usage);
        return new RequestContext(principal, decision, contextualQuestion, null);
    }

    private Flux<AgentStreamEvent> fastPathStream(RequestContext context, String question, String sessionId, String authorization, RequestUsage usage) {
        conversations.append(context.principal().userId(), sessionId, "user", question, "completed");
        StringBuilder assistant = new StringBuilder();
        AtomicBoolean failed = new AtomicBoolean();
        return Flux.defer(() -> {
            long started = System.nanoTime();
            FastPathResult result = fastPathExecutor.execute(context.fastPath(), authorization, usage);
            return Flux.just(AgentStreamEvent.status(result.agentType(), "正在查询数据"),
                    new AgentStreamEvent("content", result.agentType(), result.content(), Instant.now(), null, result),
                    AgentStreamEvent.done(result.agentType(), (System.nanoTime() - started) / 1_000_000L));
        }).doOnNext(event -> {
            if ("content".equals(event.type())) assistant.append(event.content());
        }).doOnError(error -> failed.set(true)).doFinally(signal -> {
            String status = signal == reactor.core.publisher.SignalType.CANCEL ? "cancelled"
                    : failed.get() ? "failed" : "completed";
            String content = assistant.length() > 0 ? assistant.toString()
                    : "cancelled".equals(status) ? "查询已取消" : "查询失败，未获得有效结果";
            saveFastPath(context.principal(), sessionId, question, content, status);
        });
    }

    private void saveFastPath(ParkingPrincipal principal, String sessionId, String question, String content, String status) {
        conversations.append(principal.userId(), sessionId, "assistant", content, status);
        // A deterministic request must not secretly invoke the asynchronous title model.
        conversations.generatedSummary(String.valueOf(principal.userId()), sessionId,
                question.substring(0, Math.min(30, question.length())),
                content.substring(0, Math.min(120, content.length())));
    }

    private static void validate(String question, String sessionId) {
        if (!StringUtils.hasText(question) || question.length() > 2000) {
            throw new IllegalArgumentException("问题不能为空且不能超过2000字符");
        }
        if (!StringUtils.hasText(sessionId) || !sessionId.matches("[A-Za-z0-9_-]{1,64}")) {
            throw new IllegalArgumentException("sessionId格式错误");
        }
    }

    private static AgentInvocation invocation(String question, String sessionId, String authorization,
                                              ParkingPrincipal principal, boolean deepAnalysis, RequestUsage usage) {
        return new AgentInvocation(question, principal.userId() + ":" + sessionId, authorization, deepAnalysis, usage);
    }

    private static String clarification(RouteDecision decision) {
        return StringUtils.hasText(decision.clarification()) ? decision.clarification()
                : "请补充以下信息：" + String.join("、", decision.missingParameters());
    }

    private record RequestContext(ParkingPrincipal principal, RouteDecision decision, String routedQuestion,
                                  FastPathCommand fastPath) {}
}
