package cn.wolfcode.business.domain;

import cn.wolfcode.common.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Persisted daily report generated from the deterministic operations facts. */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ops_daily_report")
public class OperationsDailyReport extends BaseEntity {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private Long garageId;
    private LocalDate statisticDate;
    private String garageName;
    private String factsJson;
    private String reportContent;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime observedAt;
    private String generatedBy;
}
