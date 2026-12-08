package cn.wolfcode.business.util;

import cn.wolfcode.business.domain.BusBillingRule;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

/**
 * 停车计费工具类
 * 支持免费时长、基础费、按时计费、跨日阶梯计费、日封顶、夜间优惠
 */
public class ParkingFeeUtil {

    private static final SimpleDateFormat TIME_FMT = new SimpleDateFormat("HH:mm");
    private static final SimpleDateFormat DATE_TIME_FMT = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

    /**
     * 计算停车费用
     *
     * @param entryTime  入场时间
     * @param exitTime   出场时间
     * @param rule       计费规则
     * @return 费用明细
     */
    public static FeeResult calculateFee(Date entryTime, Date exitTime, BusBillingRule rule) {
        FeeResult result = new FeeResult();

        long diffMillis = exitTime.getTime() - entryTime.getTime();
        int totalMinutes = (int) (diffMillis / (1000 * 60));
        result.setTotalMinutes(totalMinutes);
        result.setDurationText(formatDuration(totalMinutes));

        if (totalMinutes <= 0) {
            result.setFee(BigDecimal.ZERO);
            result.setDetail("停车时长异常，费用为0");
            return result;
        }

        if (rule.getFreeMinutes() != null && totalMinutes <= rule.getFreeMinutes()) {
            result.setFee(BigDecimal.ZERO);
            result.setDetail("免费时长内，免收费");
            return result;
        }

        int chargeableMinutes = totalMinutes;
        if (rule.getFreeMinutes() != null && rule.getFreeMinutes() > 0) {
            chargeableMinutes = totalMinutes - rule.getFreeMinutes();
        }

        List<DaySegment> segments = splitByDay(entryTime, exitTime, rule.getFreeMinutes());
        BigDecimal totalFee = BigDecimal.ZERO;
        StringBuilder detail = new StringBuilder();

        for (int i = 0; i < segments.size(); i++) {
            DaySegment seg = segments.get(i);
            BigDecimal dayFee = calculateDayFee(seg, rule);
            if (rule.getDailyMax() != null && rule.getDailyMax().compareTo(BigDecimal.ZERO) > 0) {
                if (dayFee.compareTo(rule.getDailyMax()) > 0) {
                    dayFee = rule.getDailyMax();
                }
            }
            totalFee = totalFee.add(dayFee);
            detail.append(String.format("第%d天[%s-%s]: %s元; ",
                    i + 1,
                    DATE_TIME_FMT.format(seg.start),
                    DATE_TIME_FMT.format(seg.end),
                    dayFee));
        }

        result.setFee(totalFee.setScale(2, RoundingMode.HALF_UP));
        result.setDetail(detail.toString());
        return result;
    }

    private static BigDecimal calculateDayFee(DaySegment seg, BusBillingRule rule) {
        long segmentMinutes = (seg.end.getTime() - seg.start.getTime()) / (1000 * 60);
        if (segmentMinutes <= 0) {
            return BigDecimal.ZERO;
        }

        BigDecimal fee = BigDecimal.ZERO;

        if (rule.getBaseFee() != null && rule.getBaseFee().compareTo(BigDecimal.ZERO) > 0
                && rule.getBaseHours() != null && rule.getBaseHours() > 0) {
            int baseMinutes = rule.getBaseHours() * 60;
            if (segmentMinutes <= baseMinutes) {
                return rule.getBaseFee();
            }
            fee = rule.getBaseFee();
            segmentMinutes -= baseMinutes;
        }

        BigDecimal hourlyRate = rule.getHourlyRate() != null ? rule.getHourlyRate() : BigDecimal.ZERO;
        BigDecimal nightRate = rule.getNightRate() != null ? rule.getNightRate() : BigDecimal.ZERO;

        if (nightRate.compareTo(BigDecimal.ZERO) > 0) {
            fee = fee.add(calculateMixedRate(seg.start, seg.end, hourlyRate, nightRate,
                    rule.getNightStart(), rule.getNightEnd()));
        } else {
            BigDecimal hours = new BigDecimal(segmentMinutes).divide(new BigDecimal(60), 2, RoundingMode.UP);
            fee = fee.add(hourlyRate.multiply(hours));
        }

        return fee;
    }

    private static BigDecimal calculateMixedRate(Date start, Date end,
                                                  BigDecimal dayRate, BigDecimal nightRate,
                                                  String nightStart, String nightEnd) {
        BigDecimal fee = BigDecimal.ZERO;
        Calendar cal = Calendar.getInstance();
        cal.setTime(start);
        Calendar endCal = Calendar.getInstance();
        endCal.setTime(end);

        try {
            Date nightStartTime = TIME_FMT.parse(nightStart);
            Date nightEndTime = TIME_FMT.parse(nightEnd);
            Calendar nightStartCal = Calendar.getInstance();
            nightStartCal.setTime(nightStartTime);
            Calendar nightEndCal = Calendar.getInstance();
            nightEndCal.setTime(nightEndTime);

            while (cal.before(endCal)) {
                Calendar slotEnd = (Calendar) cal.clone();
                slotEnd.add(Calendar.MINUTE, 30);
                if (slotEnd.after(endCal)) {
                    slotEnd = (Calendar) endCal.clone();
                }

                int hour = cal.get(Calendar.HOUR_OF_DAY);
                int minute = cal.get(Calendar.MINUTE);
                int timeMinutes = hour * 60 + minute;

                int nightStartMinutes = nightStartCal.get(Calendar.HOUR_OF_DAY) * 60
                        + nightStartCal.get(Calendar.MINUTE);
                int nightEndMinutes = nightEndCal.get(Calendar.HOUR_OF_DAY) * 60
                        + nightEndCal.get(Calendar.MINUTE);

                boolean isNight;
                if (nightStartMinutes < nightEndMinutes) {
                    isNight = timeMinutes >= nightStartMinutes && timeMinutes < nightEndMinutes;
                } else {
                    isNight = timeMinutes >= nightStartMinutes || timeMinutes < nightEndMinutes;
                }

                long slotMinutes = (slotEnd.getTimeInMillis() - cal.getTimeInMillis()) / (1000 * 60);
                BigDecimal slotHours = new BigDecimal(slotMinutes).divide(new BigDecimal(60), 2, RoundingMode.UP);
                BigDecimal rate = isNight ? nightRate : dayRate;
                fee = fee.add(rate.multiply(slotHours));

                cal = slotEnd;
            }
        } catch (ParseException e) {
            BigDecimal totalMinutes = new BigDecimal((end.getTime() - start.getTime()) / (1000 * 60));
            fee = dayRate.multiply(totalMinutes.divide(new BigDecimal(60), 2, RoundingMode.UP));
        }

        return fee;
    }

    private static List<DaySegment> splitByDay(Date entryTime, Date exitTime, int freeMinutes) {
        List<DaySegment> segments = new ArrayList<>();
        Calendar start = Calendar.getInstance();
        start.setTime(entryTime);

        Calendar end = Calendar.getInstance();
        end.setTime(exitTime);

        Calendar dayEnd = Calendar.getInstance();
        dayEnd.setTime(entryTime);
        dayEnd.set(Calendar.HOUR_OF_DAY, 23);
        dayEnd.set(Calendar.MINUTE, 59);
        dayEnd.set(Calendar.SECOND, 59);

        boolean isFirstDay = true;

        while (start.before(end)) {
            Calendar segEnd;
            if (end.before(dayEnd)) {
                segEnd = (Calendar) end.clone();
            } else {
                segEnd = (Calendar) dayEnd.clone();
            }

            DaySegment seg = new DaySegment();
            seg.start = start.getTime();
            seg.end = segEnd.getTime();
            seg.isFirstDay = isFirstDay;
            segments.add(seg);

            start.add(Calendar.DAY_OF_MONTH, 1);
            start.set(Calendar.HOUR_OF_DAY, 0);
            start.set(Calendar.MINUTE, 0);
            start.set(Calendar.SECOND, 0);

            dayEnd.add(Calendar.DAY_OF_MONTH, 1);
            isFirstDay = false;
        }

        return segments;
    }

    public static String formatDuration(int totalMinutes) {
        int days = totalMinutes / (24 * 60);
        int hours = (totalMinutes % (24 * 60)) / 60;
        int mins = totalMinutes % 60;
        StringBuilder sb = new StringBuilder();
        if (days > 0) sb.append(days).append("天");
        if (hours > 0) sb.append(hours).append("小时");
        if (mins > 0 || sb.length() == 0) sb.append(mins).append("分钟");
        return sb.toString();
    }

    public static int calculateMinutes(Date entryTime, Date exitTime) {
        if (entryTime == null || exitTime == null) {
            return 0;
        }
        long diff = exitTime.getTime() - entryTime.getTime();
        return (int) (diff / (1000 * 60));
    }

    public static String generateOrderNo() {
        return "PK" + System.currentTimeMillis() + (int) (Math.random() * 1000);
    }

    public static String generateInspectionNo() {
        return "INS" + System.currentTimeMillis() + (int) (Math.random() * 1000);
    }

    public static class DaySegment {
        public Date start;
        public Date end;
        public boolean isFirstDay;
    }

    public static class FeeResult {
        private int totalMinutes;
        private String durationText;
        private BigDecimal fee;
        private String detail;

        public int getTotalMinutes() { return totalMinutes; }
        public void setTotalMinutes(int totalMinutes) { this.totalMinutes = totalMinutes; }
        public String getDurationText() { return durationText; }
        public void setDurationText(String durationText) { this.durationText = durationText; }
        public BigDecimal getFee() { return fee; }
        public void setFee(BigDecimal fee) { this.fee = fee; }
        public String getDetail() { return detail; }
        public void setDetail(String detail) { this.detail = detail; }
    }
}
