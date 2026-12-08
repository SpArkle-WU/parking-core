package cn.wolfcode.business.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.math.BigDecimal;

/** Deterministic daily operating facts; narrative generation belongs to the Agent service. */
@Data
public class OperationsDailySummary {
    private Long garageId;
    private String garageName;
    private LocalDate statisticDate;
    private LocalDateTime observedAt;
    private long parkingOrderCount;
    private long entryVehicleCount;
    private long exitVehicleCount;
    private long totalSpotCount;
    private long occupiedSpotCount;
    private long availableSpotCount;
    private long maintenanceSpotCount;
    private long reservedSpotCount;
    private long activeAlarmCount;
    private long newAlarmCount;
    private long recoveredAlarmCount;
    private long inspectionOrderCount;
    private long pendingInspectionCount;
    private long inProgressInspectionCount;
    private long normalDeviceCount;
    private long abnormalDeviceCount;
    private long totalDeviceCount;
    private BigDecimal receivableAmount = BigDecimal.ZERO;
    private BigDecimal paidAmount = BigDecimal.ZERO;
    private BigDecimal refundedAmount = BigDecimal.ZERO;
    private long paidOrderCount;
    private long unpaidCompletedCount;
    private BigDecimal averagePaidOrderAmount = BigDecimal.ZERO;
}
