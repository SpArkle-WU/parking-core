package cn.parkops.agent.fastpath;

import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static cn.parkops.agent.fastpath.FastPathCommand.Intent.*;

/** Whole-question allowlist: unmatched modifiers, follow-ups and compound requests go to the model. */
@Component
public class DeterministicQueryRouter {
    private static final String GARAGE = "(?:([0-9]+)号(?:车库|停车场)|(?:车库|停车场)(?:ID|编号)?[:：]?([0-9]+))";
    private static final Pattern GARAGE_QUERY = Pattern.compile(GARAGE
            + "(?:的)?(?:当前|现在|今天)?(?:有多少(?:个|台|条)?(车位|设备|活动告警)|"
            + "(车位|设备|活动告警)(?:数量|总数)|车位(?:状态汇总|汇总|状态统计))");
    private static final Pattern DEVICE_QUERY = Pattern.compile(GARAGE
            + "(?:的)?设备(?:ID|编号)?[:：]?([0-9]+)(?:的)?(?:当前|现在)?状态(?:是什么|如何)?");
    private static final Pattern KNOWLEDGE_QUERY = Pattern.compile("《([^《》]+)》(?:的)?"
            + "(?:(?:当前|最新)?(?:版本(?:是什么|号)?|章节(?:列表|有哪些)?)|"
            + "(?:[“\"]([^“”\"]+)[”\"](?:章节)?(?:的)?)?原文)");

    public Optional<FastPathCommand> route(String question) {
        if (question == null) return Optional.empty();
        String text = question.trim().replaceAll("\\s+", "");
        text = text.replaceFirst("^(?:请帮我|请|帮我)?(?:查询|查看|列出|告诉我|返回)?", "")
                .replaceFirst("[？?。]$", "");
        if (text.matches("(?:我(?:当前)?(?:可以|能|有权限)?访问的|可访问的|有权限的)车库(?:有哪些|列表)?")) {
            return Optional.of(new FastPathCommand(ACCESSIBLE_GARAGES, null, null, null, null));
        }
        Matcher device = DEVICE_QUERY.matcher(text);
        if (device.matches()) {
            return Optional.of(new FastPathCommand(DEVICE_STATUS, garageId(device), id(device.group(3)), null, null));
        }
        Matcher garage = GARAGE_QUERY.matcher(text);
        if (garage.matches()) {
            String kind = garage.group(3) == null ? garage.group(4) : garage.group(3);
            var intent = "设备".equals(kind) ? DEVICE_COUNT
                    : "活动告警".equals(kind) ? ACTIVE_ALARM_COUNT : PARKING_SPOT_SUMMARY;
            return Optional.of(new FastPathCommand(intent, garageId(garage), null, null, null));
        }
        Matcher knowledge = KNOWLEDGE_QUERY.matcher(text);
        if (knowledge.matches()) {
            String suffix = text.substring(text.indexOf('》') + 1);
            var intent = suffix.endsWith("原文") ? KNOWLEDGE_ORIGINAL
                    : suffix.contains("版本") ? KNOWLEDGE_VERSION : KNOWLEDGE_SECTIONS;
            return Optional.of(new FastPathCommand(intent, null, null, knowledge.group(1), knowledge.group(2)));
        }
        return Optional.empty();
    }

    private static long garageId(Matcher matcher) {
        return id(matcher.group(1) == null ? matcher.group(2) : matcher.group(1));
    }

    private static long id(String value) {
        try { return Long.parseLong(value); }
        catch (NumberFormatException error) { throw new IllegalArgumentException("ID超出有效范围"); }
    }
}
