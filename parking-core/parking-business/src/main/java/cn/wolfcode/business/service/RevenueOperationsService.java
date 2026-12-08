package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.BusBillingRule;
import cn.wolfcode.business.domain.BusParkingOrder;
import cn.wolfcode.business.domain.OperationsIncident;
import cn.wolfcode.business.domain.RevenueReconciliationCase;
import cn.wolfcode.business.dto.IncidentActionRequest;
import cn.wolfcode.business.dto.RevenueOverview;
import cn.wolfcode.business.mapper.BusBillingRuleMapper;
import cn.wolfcode.business.mapper.BusParkingOrderMapper;
import cn.wolfcode.business.mapper.RevenueReconciliationCaseMapper;
import cn.wolfcode.business.security.GarageAccess;
import cn.wolfcode.business.util.ParkingFeeUtil;
import cn.wolfcode.common.utils.SecurityUtils;
import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class RevenueOperationsService extends ServiceImpl<RevenueReconciliationCaseMapper, RevenueReconciliationCase> {
    private final GarageAccess garageAccess;
    private final BusParkingOrderMapper orders;
    private final BusBillingRuleMapper billingRules;
    private final OperationsIncidentService incidents;
    private final IncidentDispatchRuleService dispatchRules;
    @Value("${parkops.revenue.auto-incident-enabled:false}")
    private boolean autoIncidentEnabled;

    public RevenueOperationsService(GarageAccess garageAccess, BusParkingOrderMapper orders,
                                    BusBillingRuleMapper billingRules, OperationsIncidentService incidents,
                                    IncidentDispatchRuleService dispatchRules) {
        this.garageAccess = garageAccess;
        this.orders = orders;
        this.billingRules = billingRules;
        this.incidents = incidents;
        this.dispatchRules = dispatchRules;
    }

    public RevenueOverview overview(Long garageId, LocalDate startDate, LocalDate endDate) {
        validateRange(garageId, startDate, endDate);
        List<BusParkingOrder> values = completedOrders(garageId, startDate, endDate);
        RevenueOverview result = new RevenueOverview();
        result.setGarageId(garageId);
        result.setStartDate(startDate);
        result.setEndDate(endDate);
        Map<LocalDate, RevenueOverview.DailyRevenue> daily = initializeDays(startDate, endDate);
        Map<String, BigDecimal> paymentTypes = new LinkedHashMap<>();
        paymentTypes.put("WECHAT", BigDecimal.ZERO);
        paymentTypes.put("ALIPAY", BigDecimal.ZERO);
        paymentTypes.put("CASH", BigDecimal.ZERO);
        paymentTypes.put("OTHER", BigDecimal.ZERO);

        for (BusParkingOrder order : values) {
            result.setCompletedOrderCount(result.getCompletedOrderCount() + 1);
            result.setReceivableAmount(result.getReceivableAmount().add(amount(order.getTotalFee())));
            if (BusParkingOrder.PAY_PAID.equals(order.getPayStatus())) {
                result.setPaidOrderCount(result.getPaidOrderCount() + 1);
                result.setPaidAmount(result.getPaidAmount().add(amount(order.getPaidFee())));
                paymentTypes.compute(paymentType(order.getPayType()), (key, value) -> value.add(amount(order.getPaidFee())));
                LocalDate paidDate = toLocalDate(order.getPayTime() == null ? order.getExitTime() : order.getPayTime());
                RevenueOverview.DailyRevenue point = daily.get(paidDate);
                if (point != null) {
                    point.setPaidOrderCount(point.getPaidOrderCount() + 1);
                    point.setPaidAmount(point.getPaidAmount().add(amount(order.getPaidFee())));
                }
            } else if (BusParkingOrder.PAY_REFUNDED.equals(order.getPayStatus())) {
                result.setRefundedAmount(result.getRefundedAmount().add(amount(order.getPaidFee())));
            } else {
                result.setUnpaidCompletedCount(result.getUnpaidCompletedCount() + 1);
            }
        }
        result.setPaymentTypeAmounts(paymentTypes);
        result.setDaily(new ArrayList<>(daily.values()));
        if (result.getPaidOrderCount() > 0) {
            result.setAveragePaidOrderAmount(result.getPaidAmount()
                    .divide(BigDecimal.valueOf(result.getPaidOrderCount()), 2, RoundingMode.HALF_UP));
        }
        result.setForecast(forecast(result.getDaily(), endDate));
        return result;
    }

    public List<RevenueReconciliationCase> cases(Long garageId, String status) {
        garageAccess.require(garageId);
        return list(new LambdaQueryWrapper<RevenueReconciliationCase>()
                .eq(RevenueReconciliationCase::getGarageId, garageId)
                .eq(status != null && !status.trim().isEmpty(), RevenueReconciliationCase::getStatus, status)
                .orderByDesc(RevenueReconciliationCase::getCreateTime));
    }

    @Transactional(rollbackFor = Exception.class)
    public int reconcile(Long garageId, LocalDate startDate, LocalDate endDate) {
        validateRange(garageId, startDate, endDate);
        int created = 0;
        for (BusParkingOrder order : completedOrders(garageId, startDate, endDate)) {
            if (!BusParkingOrder.PAY_PAID.equals(order.getPayStatus())) {
                created += createCase(order, "EXIT_UNSETTLED", amount(order.getTotalFee()), amount(order.getPaidFee()),
                        "已完成订单未处于已支付状态");
            }
            BusBillingRule rule = order.getRuleId() == null ? null : billingRules.selectById(order.getRuleId());
            if (rule != null && order.getEntryTime() != null && order.getExitTime() != null) {
                BigDecimal expected = ParkingFeeUtil.calculateFee(order.getEntryTime(), order.getExitTime(), rule).getFee();
                if (expected.compareTo(amount(order.getTotalFee())) != 0) {
                    created += createCase(order, "EXPECTED_AMOUNT_MISMATCH", expected, amount(order.getTotalFee()),
                            "按订单计费规则和实际停车时段重新计算");
                }
            }
            if (BusParkingOrder.PAY_PAID.equals(order.getPayStatus())
                    && amount(order.getPaidFee()).compareTo(amount(order.getTotalFee())) != 0) {
                created += createCase(order, "PAID_AMOUNT_MISMATCH", amount(order.getTotalFee()), amount(order.getPaidFee()),
                        "实付金额与订单应收金额不一致");
            }
        }
        return created;
    }

    @Transactional(rollbackFor = Exception.class)
    public OperationsIncident createIncident(Long caseId, IncidentActionRequest request) {
        RevenueReconciliationCase value = getById(caseId);
        if (value == null) throw new IllegalArgumentException("对账异常不存在");
        garageAccess.require(value.getGarageId());
        OperationsIncident incident = incidents.createFromRevenueCase(value, request);
        if (OperationsIncident.OPEN.equals(incident.getStatus())) {
            cn.wolfcode.business.domain.IncidentDispatchRule rule = dispatchRules.findBest(
                    incident.getGarageId(), incident.getIncidentType(), incident.getLevel());
            if (rule != null) incident = incidents.autoAssign(incident.getId(), rule);
        }
        if (!RevenueReconciliationCase.INCIDENT_CREATED.equals(value.getStatus())) {
            value.setStatus(RevenueReconciliationCase.INCIDENT_CREATED);
            value.setIncidentId(incident.getId());
            value.setUpdateBy(SecurityUtils.getUsername());
            value.setUpdateTime(new Date());
            updateById(value);
        }
        return incident;
    }

    private int createCase(BusParkingOrder order, String type, BigDecimal expected, BigDecimal actual, String evidence) {
        Long count = count(new LambdaQueryWrapper<RevenueReconciliationCase>()
                .eq(RevenueReconciliationCase::getOrderId, order.getId())
                .eq(RevenueReconciliationCase::getAnomalyType, type));
        if (count != null && count > 0) return 0;
        RevenueReconciliationCase value = new RevenueReconciliationCase();
        value.setGarageId(order.getGarageId());
        value.setOrderId(order.getId());
        value.setOrderNo(order.getOrderNo());
        value.setAnomalyType(type);
        value.setExpectedAmount(expected);
        value.setActualAmount(actual);
        value.setDifferenceAmount(actual.subtract(expected));
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("evidence", evidence);
        snapshot.put("payStatus", order.getPayStatus());
        snapshot.put("payType", order.getPayType());
        snapshot.put("ruleId", order.getRuleId());
        snapshot.put("entryTime", order.getEntryTime());
        snapshot.put("exitTime", order.getExitTime());
        value.setEvidenceJson(JSON.toJSONString(snapshot));
        value.setStatus(RevenueReconciliationCase.OPEN);
        value.setCreateBy(SecurityUtils.getUsername());
        value.setCreateTime(new Date());
        if (!save(value)) return 0;
        if (autoIncidentEnabled) {
            IncidentActionRequest request = new IncidentActionRequest();
            request.setRequestId("revenue-auto-" + value.getId());
            createIncident(value.getId(), request);
        }
        return 1;
    }

    private List<BusParkingOrder> completedOrders(Long garageId, LocalDate startDate, LocalDate endDate) {
        return orders.selectList(new LambdaQueryWrapper<BusParkingOrder>()
                .eq(BusParkingOrder::getGarageId, garageId)
                .eq(BusParkingOrder::getStatus, BusParkingOrder.STATUS_COMPLETED)
                .ge(BusParkingOrder::getExitTime, dateStart(startDate))
                .lt(BusParkingOrder::getExitTime, dateStart(endDate.plusDays(1)))
                .orderByAsc(BusParkingOrder::getExitTime));
    }

    private void validateRange(Long garageId, LocalDate startDate, LocalDate endDate) {
        if (garageId == null || garageId <= 0) throw new IllegalArgumentException("车库ID必须为正数");
        if (startDate == null || endDate == null || endDate.isBefore(startDate)) throw new IllegalArgumentException("日期范围无效");
        if (startDate.plusDays(366).isBefore(endDate)) throw new IllegalArgumentException("单次最多查询367天");
        garageAccess.require(garageId);
    }

    private static Map<LocalDate, RevenueOverview.DailyRevenue> initializeDays(LocalDate start, LocalDate end) {
        Map<LocalDate, RevenueOverview.DailyRevenue> result = new LinkedHashMap<>();
        for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
            RevenueOverview.DailyRevenue point = new RevenueOverview.DailyRevenue();
            point.setDate(date);
            result.put(date, point);
        }
        return result;
    }

    private static RevenueOverview.Forecast forecast(List<RevenueOverview.DailyRevenue> daily, LocalDate endDate) {
        RevenueOverview.Forecast result = new RevenueOverview.Forecast();
        result.setAlgorithm("历史日营收均值 + 最小二乘线性趋势，负值按0截断");
        result.setSampleDays(daily.size());
        if (daily.isEmpty()) {
            result.setHistoricalDailyAverage(BigDecimal.ZERO);
            return result;
        }
        double sum = 0, sumX = 0, sumY = 0, sumXX = 0, sumXY = 0;
        for (int i = 0; i < daily.size(); i++) {
            double y = daily.get(i).getPaidAmount().doubleValue();
            sum += y;
            sumX += i;
            sumY += y;
            sumXX += i * (double) i;
            sumXY += i * y;
        }
        double denominator = daily.size() * sumXX - sumX * sumX;
        double slope = denominator == 0 ? 0 : (daily.size() * sumXY - sumX * sumY) / denominator;
        double intercept = (sumY - slope * sumX) / daily.size();
        result.setHistoricalDailyAverage(BigDecimal.valueOf(sum / daily.size()).setScale(2, RoundingMode.HALF_UP));
        for (int i = 1; i <= 7; i++) {
            RevenueOverview.ForecastPoint point = new RevenueOverview.ForecastPoint();
            point.setDate(endDate.plusDays(i));
            point.setPredictedAmount(BigDecimal.valueOf(Math.max(0, intercept + slope * (daily.size() - 1 + i)))
                    .setScale(2, RoundingMode.HALF_UP));
            result.getNextDays().add(point);
        }
        return result;
    }

    private static BigDecimal amount(BigDecimal value) { return value == null ? BigDecimal.ZERO : value; }
    private static Date dateStart(LocalDate date) { return Date.from(date.atStartOfDay(ZoneId.systemDefault()).toInstant()); }
    private static LocalDate toLocalDate(Date date) { return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate(); }
    private static String paymentType(String value) {
        if ("1".equals(value)) return "WECHAT";
        if ("2".equals(value)) return "ALIPAY";
        if ("3".equals(value)) return "CASH";
        return "OTHER";
    }
}
