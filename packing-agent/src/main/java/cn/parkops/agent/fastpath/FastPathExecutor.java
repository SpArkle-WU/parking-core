package cn.parkops.agent.fastpath;

import cn.parkops.agent.client.ParkingBusinessClient;
import cn.parkops.agent.client.ParkingBusinessOperations;
import cn.parkops.agent.domain.AgentTypeEnum;
import cn.parkops.agent.knowledge.KnowledgeSnippet;
import cn.parkops.agent.knowledge.LocalKnowledgeBase;
import cn.parkops.agent.monitor.AgentRuntimeMetrics;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
public class FastPathExecutor {
    private final ParkingBusinessOperations business;
    private final LocalKnowledgeBase knowledge;
    private final DeterministicResponseFormatter formatter;
    private final AgentRuntimeMetrics metrics;

    public FastPathExecutor(ParkingBusinessOperations business, LocalKnowledgeBase knowledge,
                            DeterministicResponseFormatter formatter, AgentRuntimeMetrics metrics) {
        this.business = business;
        this.knowledge = knowledge;
        this.formatter = formatter;
        this.metrics = metrics;
    }

    public FastPathResult execute(FastPathCommand command, String authorization) {
        return execute(command, authorization, null);
    }

    public FastPathResult execute(FastPathCommand command, String authorization, cn.parkops.agent.monitor.RequestUsage usage) {
        ParkingBusinessClient.requireBearer(authorization);
        metrics.recordToolCall();
        if (usage != null) usage.toolCall();
        String source;
        String answer;
        AgentTypeEnum type = AgentTypeEnum.OPERATION_QUERY;
        switch (command.intent()) {
            case ACCESSIBLE_GARAGES -> {
                source = "parking-core:/business/parkingGarage/list";
                answer = formatter.garages(business.accessibleGarages(authorization));
            }
            case PARKING_SPOT_SUMMARY -> {
                source = "parking-core:/business/parkingSpot/available/" + command.garageId();
                answer = formatter.parkingSummary(command.garageId(), business.parkingSpotSummary(authorization, command.garageId()));
            }
            case DEVICE_COUNT -> {
                source = "parking-core:/business/device/list";
                answer = formatter.count(command.garageId(), "台设备", business.deviceCount(authorization, command.garageId()));
            }
            case ACTIVE_ALARM_COUNT -> {
                source = "parking-core:/business/alarmEvent?status=ACTIVE";
                answer = formatter.count(command.garageId(), "条活动告警", business.activeAlarmCount(authorization, command.garageId()));
            }
            case DEVICE_STATUS -> {
                source = "parking-core:/business/device/" + command.deviceId();
                answer = formatter.device(command.garageId(), command.deviceId(), business.deviceDetail(authorization, command.deviceId()));
            }
            default -> {
                type = AgentTypeEnum.KNOWLEDGE;
                source = "local-knowledge-base:exact-document";
                answer = knowledge(command);
            }
        }
        Instant observedAt = Instant.now();
        String content = answer + "\n\n来源：" + source + "\n查询时间：" + observedAt;
        metrics.recordFastPath();
        return new FastPathResult(command, type, content, observedAt);
    }

    /** Exact metadata lookup avoids both chat and embedding calls, and never guesses a document version. */
    private String knowledge(FastPathCommand command) {
        List<KnowledgeSnippet> matches = knowledge.all().stream()
                .filter(item -> item.title().equals(command.document()) || item.source().equals(command.document())).toList();
        if (matches.isEmpty()) return "当前知识库未找到《" + command.document() + "》。请使用完整标题或来源文件名。";
        long variants = matches.stream().map(item -> item.source() + "|" + item.version()).distinct().count();
        if (variants != 1) {
            return "该标题对应多个来源或版本，请使用完整来源文件名明确选择：\n"
                    + String.join("\n", matches.stream().map(item -> "- " + item.source() + "（" + item.version() + "）").distinct().toList());
        }
        KnowledgeSnippet first = matches.get(0);
        if (command.intent() == FastPathCommand.Intent.KNOWLEDGE_VERSION) {
            return "《" + first.title() + "》版本：" + first.version() + "。\n来源：" + first.source()
                    + "\n该版本来自当前已加载资料，未判断其他来源是否存在更新版本。";
        }
        if (command.intent() == FastPathCommand.Intent.KNOWLEDGE_SECTIONS) {
            return "《" + first.title() + "》（" + first.version() + "）章节：\n"
                    + String.join("\n", matches.stream().map(item -> "- " + item.section() + " [" + citation(item) + "]").toList());
        }
        List<KnowledgeSnippet> selected = matches.stream()
                .filter(item -> command.section() == null || item.section().equals(command.section())).toList();
        if (selected.isEmpty()) return "该文档没有名为“" + command.section() + "”的章节。请先查询章节列表。";
        return "以下为知识库已加载的章节原文：\n\n" + String.join("\n\n", selected.stream()
                .map(item -> "## " + item.section() + "\n" + item.content() + "\n引用：" + citation(item)).toList());
    }

    private static String citation(KnowledgeSnippet item) {
        return item.title() + " / " + item.section() + " / " + item.version() + " [" + item.source() + "]";
    }
}
