package cn.parkops.agent.config;

import cn.parkops.agent.domain.AgentTypeEnum;

import java.math.BigDecimal;

/** Core 返回的启用配置快照；不包含密钥等敏感信息。 */
public record AgentRuntimeSnapshot(AgentTypeEnum type, boolean enabled, String modelName,
                                   BigDecimal temperature, Integer maxTokens, String toolMode,
                                   Integer timeoutSeconds, String promptContent) {
}
