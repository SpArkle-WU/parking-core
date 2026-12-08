package cn.wolfcode.business.domain;

import cn.wolfcode.common.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.util.Date;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ops_reconciliation_case")
public class RevenueReconciliationCase extends BaseEntity {
    public static final String OPEN = "OPEN";
    public static final String INCIDENT_CREATED = "INCIDENT_CREATED";

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private Long garageId;
    private Long orderId;
    private String orderNo;
    private String anomalyType;
    private BigDecimal expectedAmount;
    private BigDecimal actualAmount;
    private BigDecimal differenceAmount;
    private String evidenceJson;
    private String status;
    private Long incidentId;
    private Long reviewedBy;
    private Date reviewedAt;
    private String reviewNote;
}
