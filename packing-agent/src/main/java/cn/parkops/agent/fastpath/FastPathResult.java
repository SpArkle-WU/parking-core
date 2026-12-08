package cn.parkops.agent.fastpath;

import cn.parkops.agent.domain.AgentTypeEnum;
import java.time.Instant;

public record FastPathResult(String source, FastPathCommand.Intent intent, AgentTypeEnum agentType,
                             String content, Instant observedAt, boolean usedModel) {
    public FastPathResult(FastPathCommand command, AgentTypeEnum type, String content, Instant observedAt) {
        this("FAST_PATH", command.intent(), type, content, observedAt, false);
    }
}
