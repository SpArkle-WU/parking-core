package cn.parkops.agent.service;

import cn.parkops.agent.domain.DiagnosisEvidence;
import cn.parkops.agent.domain.InspectionItem;
import cn.parkops.agent.knowledge.KnowledgeSnippet;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Fails closed: malformed analysis cannot silently become a truncated work order. */
@Component
public class DiagnosisEvidenceParser {
    private final ObjectMapper mapper;
    public DiagnosisEvidenceParser(ObjectMapper mapper) { this.mapper = mapper; }

    public DiagnosisEvidence parse(String output, List<KnowledgeSnippet> references) {
        if (output == null || output.length() > 30_000) throw new IllegalArgumentException("诊断输出为空或过长");
        String json = output.strip();
        if (json.startsWith("```json\n") && json.endsWith("```")) json = json.substring(8, json.length() - 3).strip();
        JsonNode root;
        try { root = mapper.readTree(json); }
        catch (Exception error) { throw new IllegalArgumentException("诊断未返回有效结构化结果，请重试", error); }
        if (root == null || !root.isObject()) throw new IllegalArgumentException("诊断格式错误");
        List<String> observations = texts(root.get("observations"), 10, 500);
        List<String> causes = texts(root.get("possibleCauses"), 10, 500);
        JsonNode checks = root.get("verificationItems");
        if (checks == null || !checks.isArray() || checks.size() > 10) throw new IllegalArgumentException("诊断验证项格式错误");
        Set<String> allowed = references.stream().map(KnowledgeSnippet::citation).collect(Collectors.toSet());
        List<InspectionItem> items = new ArrayList<>();
        for (JsonNode check : checks) {
            List<String> citations = texts(check.get("citationIds"), 8, 1000);
            if (!allowed.containsAll(citations)) throw new IllegalArgumentException("诊断引用不在实际召回资料中");
            items.add(new InspectionItem("V" + (items.size() + 1), text(check.get("action"), 180),
                    text(check.get("expectedResult"), 180), citations));
        }
        return new DiagnosisEvidence(observations, causes, items);
    }

    private static List<String> texts(JsonNode node, int limit, int maxLength) {
        if (node == null || !node.isArray() || node.size() > limit) throw new IllegalArgumentException("诊断列表格式错误");
        List<String> result = new ArrayList<>();
        node.forEach(value -> result.add(text(value, maxLength)));
        return List.copyOf(result);
    }

    private static String text(JsonNode value, int maxLength) {
        if (value == null || !value.isTextual() || value.asText().isBlank() || value.asText().length() > maxLength)
            throw new IllegalArgumentException("诊断字段为空或超过长度限制");
        return value.asText().strip();
    }
}
