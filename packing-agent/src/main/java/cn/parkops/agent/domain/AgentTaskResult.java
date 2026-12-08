package cn.parkops.agent.domain;

import java.time.Instant;

public record AgentTaskResult(AgentTypeEnum agentType, String content, Instant completedAt) {
}
