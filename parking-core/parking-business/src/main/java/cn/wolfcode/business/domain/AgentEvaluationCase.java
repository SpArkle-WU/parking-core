package cn.wolfcode.business.domain;

import cn.wolfcode.common.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("agent_evaluation_case")
public class AgentEvaluationCase extends BaseEntity {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String caseCode;
    private String caseName;
    private String category;
    private String question;
    private String expectedAgents;
    private String expectedKeywords;
    private String forbiddenKeywords;
    private String expectedMissingParameters;
    private String expectedCitations;
    private Integer minCitationCount;
    private String expectedSources;
    private Integer expectedNoAnswer;
    private Integer topK;
    private java.math.BigDecimal minTopKRecall;
    private Integer maxDurationMs;
    private Integer enabled;
}
