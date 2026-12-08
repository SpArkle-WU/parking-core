package cn.wolfcode.business.domain;

import cn.wolfcode.common.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/** 可发布的智能体系统提示词版本。 */
@Data
@TableName("agent_prompt_config")
public class AgentPromptConfig extends BaseEntity {
    public static final String DRAFT = "DRAFT";
    public static final String ENABLED = "ENABLED";
    public static final String DISABLED = "DISABLED";

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String agentType;
    private String promptName;
    private String promptContent;
    private Integer version;
    private String status;
    private Integer defaultFlag;
}
