package cn.wolfcode.business.domain;

import cn.wolfcode.common.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.util.Date;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("agent_evaluation_run")
public class AgentEvaluationRun extends BaseEntity {
    public static final String PENDING = "PENDING";
    public static final String RUNNING = "RUNNING";
    public static final String COMPLETED = "COMPLETED";
    public static final String FAILED = "FAILED";

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String runName;
    private String evaluationVersion;
    private String configSnapshot;
    private String status;
    private Integer totalCases;
    private Integer passedCases;
    private Integer failedCases;
    private BigDecimal passRate;
    private BigDecimal routeAccuracy;
    private BigDecimal contentPassRate;
    private BigDecimal safetyPassRate;
    private BigDecimal citationAccuracy;
    private BigDecimal topKRecall;
    private BigDecimal noAnswerAccuracy;
    private Long averageDurationMs;
    private String failureReason;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date startedAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date finishedAt;
}
