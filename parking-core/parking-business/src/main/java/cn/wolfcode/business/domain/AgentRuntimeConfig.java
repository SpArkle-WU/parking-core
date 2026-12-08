package cn.wolfcode.business.domain;

import cn.wolfcode.common.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/** 智能体运行参数和启停状态。 */
@Data
@TableName("agent_runtime_config")
public class AgentRuntimeConfig extends BaseEntity {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String agentType;
    private Integer enabled;
    private String modelName;
    private BigDecimal temperature;
    private Integer maxTokens;
    private String toolMode;
    private Integer timeoutSeconds;
}
