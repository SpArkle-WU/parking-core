package cn.wolfcode.business.domain;

import lombok.Data;

import java.math.BigDecimal;

/** Agent 服务启动或刷新时读取的公开运行配置快照。 */
@Data
public class AgentRuntimeSnapshot {
    private String agentType;
    private Integer enabled;
    private String modelName;
    private BigDecimal temperature;
    private Integer maxTokens;
    private String toolMode;
    private Integer timeoutSeconds;
    private String promptContent;
}
