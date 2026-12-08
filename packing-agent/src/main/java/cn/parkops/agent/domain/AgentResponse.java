package cn.parkops.agent.domain;

import java.time.Instant;
import java.util.List;

public record AgentResponse(String sessionId, AgentTypeEnum agentType, List<AgentTypeEnum> routedAgents,
                            String content, List<String> missingParameters, Instant completedAt,
                            cn.parkops.agent.fastpath.FastPathResult fastPath,
                            cn.parkops.agent.monitor.RequestUsage.Snapshot statistics) {
    public AgentResponse(String sessionId, AgentTypeEnum agentType, List<AgentTypeEnum> routedAgents,
                         String content, List<String> missingParameters, Instant completedAt,
                         cn.parkops.agent.fastpath.FastPathResult fastPath) {
        this(sessionId, agentType, routedAgents, content, missingParameters, completedAt, fastPath, null);
    }
    public AgentResponse(String sessionId, AgentTypeEnum agentType, List<AgentTypeEnum> routedAgents,
                         String content, List<String> missingParameters, Instant completedAt) {
        this(sessionId, agentType, routedAgents, content, missingParameters, completedAt, null, null);
    }
    public AgentResponse {
        routedAgents = routedAgents == null ? List.of() : List.copyOf(routedAgents);
        missingParameters = missingParameters == null ? List.of() : List.copyOf(missingParameters);
    }
}
