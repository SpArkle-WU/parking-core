package cn.parkops.agent.domain;

import java.time.Instant;

public record AgentStreamEvent(String type, AgentTypeEnum agentType, String content, Instant time,
                               Long durationMs, cn.parkops.agent.fastpath.FastPathResult fastPath,
                               cn.parkops.agent.monitor.RequestUsage.Snapshot statistics) {
    public AgentStreamEvent(String type, AgentTypeEnum agentType, String content, Instant time, Long durationMs,
                            cn.parkops.agent.fastpath.FastPathResult fastPath) {
        this(type, agentType, content, time, durationMs, fastPath, null);
    }
    public AgentStreamEvent(String type, AgentTypeEnum agentType, String content, Instant time, Long durationMs) {
        this(type, agentType, content, time, durationMs, null, null);
    }
    public static AgentStreamEvent status(AgentTypeEnum type, String content) {
        return new AgentStreamEvent("status", type, content, Instant.now(), null);
    }

    public static AgentStreamEvent content(AgentTypeEnum type, String content) {
        return new AgentStreamEvent("content", type, content, Instant.now(), null);
    }

    public static AgentStreamEvent done(AgentTypeEnum type) {
        return done(type, null);
    }

    public static AgentStreamEvent done(AgentTypeEnum type, long durationMs) {
        return done(type, Long.valueOf(durationMs));
    }

    private static AgentStreamEvent done(AgentTypeEnum type, Long durationMs) {
        return new AgentStreamEvent("done", type, "", Instant.now(), durationMs);
    }

    public static AgentStreamEvent error(AgentTypeEnum type, String message, long durationMs) {
        return new AgentStreamEvent("error", type, message, Instant.now(), durationMs);
    }
}
