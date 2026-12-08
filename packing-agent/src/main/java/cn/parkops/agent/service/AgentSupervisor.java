package cn.parkops.agent.service;

import cn.parkops.agent.agent.Agent;
import cn.parkops.agent.agent.ReviewAgent;
import cn.parkops.agent.domain.AgentInvocation;
import cn.parkops.agent.domain.AgentStreamEvent;
import cn.parkops.agent.domain.AgentTaskContext;
import cn.parkops.agent.domain.AgentTypeEnum;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;
import reactor.util.retry.Retry;
import cn.parkops.agent.monitor.AgentRuntimeMetrics;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Coordinates specialist agents for one routed request. It keeps execution ordered so
 * later agents can be replaced with context-aware or parallel workers without changing
 * the HTTP contract.
 */
@Service
public class AgentSupervisor {
    private final Map<AgentTypeEnum, Agent> agents;
    private final ReviewAgent reviewAgent;
    private final AgentRuntimeMetrics metrics;

    public AgentSupervisor(List<Agent> agentList, ReviewAgent reviewAgent, AgentRuntimeMetrics metrics) {
        EnumMap<AgentTypeEnum, Agent> mapped = new EnumMap<>(AgentTypeEnum.class);
        for (Agent agent : agentList) {
            if (agent.type().isRoutable()) mapped.put(agent.type(), agent);
        }
        this.agents = Map.copyOf(mapped);
        this.reviewAgent = reviewAgent;
        this.metrics = metrics;
    }

    public String process(List<AgentTypeEnum> types, AgentInvocation invocation) {
        AgentTaskContext context = new AgentTaskContext(invocation);
        StringBuilder result = new StringBuilder();
        for (AgentTypeEnum type : types) {
            Agent agent = require(type);
            String content = agent.process(context.invocationFor(type));
            context.complete(type, content);
            if (result.length() > 0) result.append("\n\n");
            result.append("【").append(label(type)).append("】\n")
                    .append(content);
        }
        if (requiresReview(types)) {
            String review = reviewAgent.process(context.invocationFor(AgentTypeEnum.REVIEW));
            metrics.recordReview(review);
            context.complete(AgentTypeEnum.REVIEW, review);
            result.append("\n\n【").append(label(AgentTypeEnum.REVIEW)).append("】\n").append(review);
        }
        return result.toString();
    }

    public Flux<AgentStreamEvent> processStream(List<AgentTypeEnum> types, AgentInvocation invocation) {
        AgentTaskContext context = new AgentTaskContext(invocation);
        Flux<AgentStreamEvent> specialists = Flux.fromIterable(types).concatMap(type -> Flux.defer(() -> {
            Agent agent = require(type);
            return stream(agent, type, context);
        }));
        return requiresReview(types)
                ? specialists.concatWith(Flux.defer(() -> stream(reviewAgent, AgentTypeEnum.REVIEW, context)))
                : specialists;
    }

    private Flux<AgentStreamEvent> stream(Agent agent, AgentTypeEnum type, AgentTaskContext context) {
        StringBuilder content = new StringBuilder();
        AtomicBoolean contentEmitted = new AtomicBoolean();
        long startedAt = System.nanoTime();
        Flux<AgentStreamEvent> output = agent.processStream(context.invocationFor(type))
                .filter(StringUtils::hasText)
                .doOnNext(value -> contentEmitted.set(true))
                .retryWhen(Retry.max(1).filter(error -> !contentEmitted.get()
                        && isTransientConnectionError(error)))
                .doOnNext(content::append)
                .map(value -> AgentStreamEvent.content(type, value))
                .doOnComplete(() -> {
                    context.complete(type, content.toString());
                    if (type == AgentTypeEnum.REVIEW) metrics.recordReview(content.toString());
                });
        return Flux.concat(Flux.just(AgentStreamEvent.status(type, status(type))), output,
                Flux.just(AgentStreamEvent.done(type, elapsedMs(startedAt))))
                .onErrorResume(error -> Flux.just(AgentStreamEvent.error(type, safeMessage(error), elapsedMs(startedAt))));
    }

    private static long elapsedMs(long startedAt) {
        return Math.max(0, (System.nanoTime() - startedAt) / 1_000_000);
    }

    static String safeMessage(Throwable error) {
        if (isTransientConnectionError(error)) {
            return "连接暂时中断，自动重试后仍未恢复，请稍后重试";
        }
        String message = error.getMessage();
        return StringUtils.hasText(message) ? message : "该 Agent 执行失败，请稍后重试";
    }

    static boolean isTransientConnectionError(Throwable error) {
        for (Throwable current = error; current != null; current = current.getCause()) {
            String message = current.getMessage();
            if (!StringUtils.hasText(message)) continue;
            String normalized = message.toLowerCase(java.util.Locale.ROOT);
            if (normalized.contains("connection reset") || normalized.contains("connection refused")
                    || normalized.contains("premature close") || normalized.contains("broken pipe")) {
                return true;
            }
        }
        return false;
    }

    private static boolean requiresReview(List<AgentTypeEnum> types) {
        return types.size() > 1 || types.contains(AgentTypeEnum.DEVICE_DIAGNOSIS)
                || types.contains(AgentTypeEnum.INSPECTION);
    }

    private Agent require(AgentTypeEnum type) {
        Agent agent = agents.get(type);
        if (agent == null) throw new IllegalArgumentException("未注册的业务 Agent: " + type);
        return agent;
    }

    private static String label(AgentTypeEnum type) {
        return switch (type) {
            case OPERATION_QUERY -> "运营数据查询";
            case DEVICE_DIAGNOSIS -> "设备诊断";
            case KNOWLEDGE -> "运营知识检索";
            case INSPECTION -> "巡检工单草稿";
            case REVIEW -> "结果审核";
            default -> "智能处理";
        };
    }

    private static String status(AgentTypeEnum type) {
        return switch (type) {
            case OPERATION_QUERY -> "正在查询停车业务数据";
            case DEVICE_DIAGNOSIS -> "正在分析设备诊断证据";
            case KNOWLEDGE -> "正在检索运营规程资料";
            case INSPECTION -> "正在整理巡检工单草稿";
            case REVIEW -> "正在审核证据与权限边界";
            default -> "正在处理请求";
        };
    }
}
