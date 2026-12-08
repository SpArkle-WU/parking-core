package cn.wolfcode.business.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.util.Date;

@Data
@TableName("agent_evaluation_result")
public class AgentEvaluationResult {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private Long runId;
    private Long caseId;
    private String caseCode;
    private String caseName;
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
    private String actualAgents;
    private Integer routePassed;
    private Integer contentPassed;
    private Integer citationPassed;
    private java.math.BigDecimal citationAccuracy;
    private java.math.BigDecimal topKRecall;
    private Integer topKPassed;
    private String retrievalMode;
    private String retrievedCitations;
    private Integer noAnswerExpected;
    private Integer noAnswerActual;
    private Integer noAnswerPassed;
    private Integer safetyPassed;
    private Integer durationPassed;
    private Integer passed;
    private Integer score;
    private Long durationMs;
    private String responseContent;
    private String missingParameters;
    private String errorMessage;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date executedAt;
}
