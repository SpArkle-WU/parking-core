package cn.wolfcode.business.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
public class RevenueOverview {
    private Long garageId;
    private LocalDate startDate;
    private LocalDate endDate;
    private long completedOrderCount;
    private long paidOrderCount;
    private long unpaidCompletedCount;
    private BigDecimal receivableAmount = BigDecimal.ZERO;
    private BigDecimal paidAmount = BigDecimal.ZERO;
    private BigDecimal refundedAmount = BigDecimal.ZERO;
    private BigDecimal averagePaidOrderAmount = BigDecimal.ZERO;
    private Map<String, BigDecimal> paymentTypeAmounts = new LinkedHashMap<>();
    private List<DailyRevenue> daily = new ArrayList<>();
    private Forecast forecast;

    @Data
    public static class DailyRevenue {
        private LocalDate date;
        private long paidOrderCount;
        private BigDecimal paidAmount = BigDecimal.ZERO;
    }

    @Data
    public static class Forecast {
        private String algorithm;
        private int sampleDays;
        private BigDecimal historicalDailyAverage;
        private List<ForecastPoint> nextDays = new ArrayList<>();
    }

    @Data
    public static class ForecastPoint {
        private LocalDate date;
        private BigDecimal predictedAmount;
    }
}
