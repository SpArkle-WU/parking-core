package cn.wolfcode.business.util;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;

public class DateUtil {

    /**
     * 日期时间加减
     * @param date 时间对象
     * @param type 时间类型
     * @param amount  数量
     * @return 时间对象
     */
    public static Date changeDate(Date date, Integer type, Integer amount) {
        if (date == null || type == null || amount == null) {
            throw new RuntimeException("参数不能为空");
        }
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(date);
        calendar.add(type, amount);
        return calendar.getTime();
    }

    /**
     * 将字符串类型转换成日期
     * @param src 时间字符串
     * @param regex 转换规则
     * @return 转换后的日期对象
     */
    public static Date parseDate(String src, String regex) {
        if (src == null || regex == null) {
            return null;
        }
        SimpleDateFormat sdf = new SimpleDateFormat(regex);
        try {
            return sdf.parse(src);
        } catch (ParseException e) {
            throw new RuntimeException("日期解析失败: " + src + ", 格式: " + regex, e);
        }
    }

    /**
     * 将日期类型转换成字符串
     * @param date 日期对象
     * @param regex 转换规则
     * @return 格式化后的日期字符串
     */
    public static String parseString(Date date, String regex) {
        if (date == null || regex == null) {
            return null;
        }
        SimpleDateFormat sdf = new SimpleDateFormat(regex);
        return sdf.format(date);
    }

    /**
     * 判断两个日期是否是同一天
     * @param date1 日期对象
     * @param date2 日期对象
     * @return true表示是同一天，false表示不是同一天
     */
    public static boolean isSameDay(Date date1, Date date2) {
        //参数合理化验证
        if (date1 == null || date2 == null) {
            return false;
        }
        //通过getInstance()方法获取日期实例
        Calendar cal1 = Calendar.getInstance();
        cal1.setTime(date1);
        Calendar cal2 = Calendar.getInstance();
        cal2.setTime(date2);
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR)
                && cal1.get(Calendar.MONTH) == cal2.get(Calendar.MONTH)
                && cal1.get(Calendar.DAY_OF_MONTH) == cal2.get(Calendar.DAY_OF_MONTH);
    }


    /**
     * 获取当前日期时间字符串（默认格式：yyyy-MM-dd HH:mm:ss）
     */
    public static String getCurrentDateTime() {
        return parseString(new Date(), "yyyy-MM-dd HH:mm:ss");
    }

    /**
     * 获取当前日期字符串（默认格式：yyyy-MM-dd）
     */
    public static String getCurrentDate() {
        return parseString(new Date(), "yyyy-MM-dd");
    }

    /**
     * 获取当前时间字符串（默认格式：HH:mm:ss）
     */
    public static String getCurrentTime() {
        return parseString(new Date(), "HH:mm:ss");
    }

    /**
     * 使用默认格式（yyyy-MM-dd HH:mm:ss）解析日期
     */
    public static Date parseDate(String src) {
        return parseDate(src, "yyyy-MM-dd HH:mm:ss");
    }

    /**
     * 使用默认格式（yyyy-MM-dd HH:mm:ss）格式化日期
     */
    public static String parseString(Date date) {
        return parseString(date, "yyyy-MM-dd HH:mm:ss");
    }

    /**
     * 安全解析日期，解析失败时返回null而不是抛异常
     */
    public static Date parseDateSafe(String src, String regex) {
        if (src == null || regex == null) {
            return null;
        }
        SimpleDateFormat sdf = new SimpleDateFormat(regex);
        try {
            return sdf.parse(src);
        } catch (ParseException e) {
            return null;
        }
    }

    /**
     * 验证日期字符串是否符合指定格式
     * @param src 日期字符串
     * @param regex 格式规则（如：yyyy-MM-dd）
     * @return true表示格式正确，false表示格式错误
     */
    public static boolean isValidDate(String src, String regex) {
        if (src == null || regex == null || src.isEmpty()) {
            return false;
        }
        SimpleDateFormat sdf = new SimpleDateFormat(regex);
        sdf.setLenient(false); // 严格模式，不允许宽松解析
        try {
            sdf.parse(src);
            return true;
        } catch (ParseException e) {
            return false;
        }
    }

    /**
     * 使用默认格式（yyyy-MM-dd HH:mm:ss）验证日期字符串
     * @param src 日期字符串
     * @return true表示格式正确，false表示格式错误
     */
    public static boolean isValidDate(String src) {
        return isValidDate(src, "yyyy-MM-dd HH:mm:ss");
    }

    /**
     * 验证日期字符串是否符合 yyyy-MM-dd 格式
     * @param src 日期字符串
     * @return true表示格式正确，false表示格式错误
     */
    public static boolean isValidDateYYYYMMDD(String src) {
        return isValidDate(src, "yyyy-MM-dd");
    }

    /**
     * 验证日期字符串是否符合 yyyy-MM-dd HH:mm:ss 格式
     * @param src 日期字符串
     * @return true表示格式正确，false表示格式错误
     */
    public static boolean isValidDateTime(String src) {
        return isValidDate(src, "yyyy-MM-dd HH:mm:ss");
    }

    /**
     * 将日期的时间部分清零（设置为00:00:00）
     * @param date 日期对象
     * @return 时间部分清零后的日期对象
     */
    public static Date clearTime(Date date) {
        if (date == null) {
            return null;
        }
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(date);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTime();
    }

    /**
     * 获取当天日期（时间部分为00:00:00）
     * @return 当天日期对象
     */
    public static Date getTodayStart() {
        return clearTime(new Date());
    }

    /**
     * 获取当天日期字符串（格式：yyyy-MM-dd）
     * @return 当天日期字符串
     */
    public static String getTodayStr() {
        return parseString(new Date(), "yyyy-MM-dd");
    }

    /**
     * 判断日期是否在今天或之后（支持当天）
     * @param date 日期对象
     * @return true表示日期在今天或之后，false表示日期在今天之前
     */
    public static boolean isTodayOrAfter(Date date) {
        if (date == null) {
            return false;
        }
        Date todayStart = getTodayStart();
        Date dateStart = clearTime(date);
        return !dateStart.before(todayStart);
    }

    /**
     * 判断日期是否在今天之前
     * @param date 日期对象
     * @return true表示日期在今天之前，false表示日期在今天或之后
     */
    public static boolean isBeforeToday(Date date) {
        return !isTodayOrAfter(date);
    }

    /**
     * 判断结束日期是否不早于开始日期（支持同一天）
     * @param startDate 开始日期
     * @param endDate 结束日期
     * @return true表示结束日期不早于开始日期，false表示结束日期早于开始日期
     */
    public static boolean isValidDateRange(Date startDate, Date endDate) {
        if (startDate == null || endDate == null) {
            return false;
        }
        Date start = clearTime(startDate);
        Date end = clearTime(endDate);
        return !end.before(start);
    }

    /**
     * 验证请假日期范围是否合理
     * - 开始时间不能早于今天（支持当天请假）
     * - 结束时间不能早于开始时间（支持同一天）
     *
     * @param startDate 开始日期
     * @param endDate 结束日期
     * @throws RuntimeException 验证失败时抛出异常
     */
    public static void validateLeaveDateRange(Date startDate, Date endDate) {
        // 参数验证
        if (startDate == null) {
            throw new RuntimeException("开始时间不能为空");
        }
        if (endDate == null) {
            throw new RuntimeException("结束时间不能为空");
        }

        // 开始时间不能早于今天
        if (isBeforeToday(startDate)) {
            throw new RuntimeException("开始时间不能早于今天");
        }

        // 结束时间不能早于开始时间
        if (!isValidDateRange(startDate, endDate)) {
            throw new RuntimeException("结束时间不能早于开始时间");
        }
    }

    /**
     * 计算两个日期之间的天数（包含起止日期）
     *
     * @param startDate 开始日期
     * @param endDate 结束日期
     * @return 天数（同一天返回1，跨天返回实际天数）
     */
    public static int calculateDays(Date startDate, Date endDate) {
        if (startDate == null || endDate == null) {
            return 0;
        }

        Date start = clearTime(startDate);
        Date end = clearTime(endDate);

        // 计算天数差（结束日期 - 开始日期 + 1）
        // 例如：2024-01-01 到 2024-01-01 = 1天
        //      2024-01-01 到 2024-01-02 = 2天
        long diffMillis = end.getTime() - start.getTime();
        long diffDays = diffMillis / (1000L * 60 * 60 * 24);

        return (int) diffDays + 1;
    }
}