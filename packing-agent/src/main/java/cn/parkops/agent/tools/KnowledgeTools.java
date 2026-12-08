package cn.parkops.agent.tools;

import cn.parkops.agent.knowledge.KnowledgeSnippet;
import cn.parkops.agent.knowledge.LocalKnowledgeBase;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import cn.parkops.agent.monitor.AgentRuntimeMetrics;
import cn.parkops.agent.monitor.RequestUsage;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Component
public class KnowledgeTools {
    private final LocalKnowledgeBase knowledgeBase;
    private final ObjectMapper objectMapper;
    private final AgentRuntimeMetrics metrics;

    public KnowledgeTools(LocalKnowledgeBase knowledgeBase, ObjectMapper objectMapper, AgentRuntimeMetrics metrics) {
        this.knowledgeBase = knowledgeBase;
        this.objectMapper = objectMapper;
        this.metrics = metrics;
    }

    @Tool(description = "检索停车运营制度、设备操作规程和告警处置资料。返回稳定引用、来源、版本、章节、命中词和相关段落；没有命中时不得补造资料。")
    public ToolResult searchKnowledge(@ToolParam(description = "用户要查询的规程或制度问题") String question) {
        metrics.recordToolCall();
        var result = knowledgeBase.searchResult(question, 4);
        List<KnowledgeSnippet> matches = result.matches();
        RequestUsage usage = RequestUsage.current();
        if (usage != null) usage.knowledge(result.retrievalMode(), matches.stream().map(KnowledgeSnippet::citation).toList(),
                result.noAnswer(), result.degraded());
        JsonNode data = objectMapper.valueToTree(Map.of(
                "query", question == null ? "" : question,
                "matches", matches,
                "empty", matches.isEmpty(),
                "noAnswer", result.noAnswer(),
                "retrievalMode", result.retrievalMode(),
                "degraded", result.degraded(),
                "reason", result.noAnswer() ? "NO_RELEVANT_EVIDENCE" : result.reason()));
        return new ToolResult("knowledge-base", Instant.now().toString(), data);
    }
}
