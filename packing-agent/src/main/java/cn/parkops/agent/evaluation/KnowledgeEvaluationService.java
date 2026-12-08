package cn.parkops.agent.evaluation;

import cn.parkops.agent.knowledge.KnowledgeRetrievalPolicy;
import cn.parkops.agent.knowledge.KnowledgeSearchResult;
import cn.parkops.agent.knowledge.KnowledgeSnippet;
import cn.parkops.agent.knowledge.LocalKnowledgeBase;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.*;
import java.util.function.BiFunction;

@Service
public class KnowledgeEvaluationService {
    private final LocalKnowledgeBase knowledge;
    public KnowledgeEvaluationService(LocalKnowledgeBase knowledge) { this.knowledge = knowledge; }

    public static List<KnowledgeEvaluationCase> fixedCases() throws IOException {
        try (var input = new ClassPathResource("evaluation/knowledge-evaluation.json").getInputStream()) {
            return List.of(new ObjectMapper().readValue(input, KnowledgeEvaluationCase[].class));
        }
    }

    public KnowledgeEvaluationReport evaluate(List<KnowledgeEvaluationCase> cases, int k) {
        return evaluate(cases, knowledge.all(), knowledge::searchResult, k);
    }

    public static KnowledgeEvaluationReport evaluate(List<KnowledgeEvaluationCase> cases,
            List<KnowledgeSnippet> corpus, BiFunction<String, Integer, KnowledgeSearchResult> search, int k) {
        if (k < 1 || k > 8 || cases.isEmpty()) throw new IllegalArgumentException("评测集不能为空，K必须为1至8");
        Map<String, KnowledgeSnippet> catalog = new HashMap<>();
        corpus.forEach(item -> catalog.put(citation(item), item));
        int answerable = 0, expected = 0, recalled = 0, returned = 0, relevant = 0, valid = 0, abstained = 0, degraded = 0;
        Set<String> ids = new HashSet<>();
        List<KnowledgeEvaluationReport.CaseResult> details = new ArrayList<>();
        for (var test : cases) {
            if (!ids.add(test.id()) || test.question().isBlank() || test.answerable() != !test.expectedCitations().isEmpty()
                    || !catalog.keySet().containsAll(test.expectedCitations())) throw new IllegalArgumentException("评测标签无效: " + test.id());
            var result = search.apply(test.question(), k);
            List<KnowledgeSnippet> matches = result.matches().stream().limit(k).toList();
            Set<String> citations = new LinkedHashSet<>();
            Set<String> correctCitations = new HashSet<>();
            int caseRelevant = 0, caseValid = 0;
            for (var item : matches) {
                boolean unique = citations.add(item.citation());
                var original = catalog.get(item.citation());
                boolean correct = original != null && citation(item).equals(item.citation())
                        && original.content().equals(item.content());
                if (unique && correct) { caseValid++; correctCitations.add(item.citation()); }
                if (unique && correct && test.expectedCitations().contains(item.citation())) caseRelevant++;
            }
            int hits = (int) test.expectedCitations().stream().distinct().filter(correctCitations::contains).count();
            if (test.answerable()) { answerable++; expected += new HashSet<>(test.expectedCitations()).size(); recalled += hits; }
            else if (result.noAnswer()) abstained++;
            if (result.degraded()) degraded++;
            returned += matches.size(); relevant += caseRelevant; valid += caseValid;
            details.add(new KnowledgeEvaluationReport.CaseResult(test.id(), result.retrievalMode(), List.copyOf(citations),
                    test.expectedCitations().size(), hits, caseRelevant, caseValid, result.noAnswer(), result.degraded()));
        }
        int unanswerable = cases.size() - answerable;
        return new KnowledgeEvaluationReport(cases.size(), answerable, unanswerable, expected, recalled, returned,
                relevant, valid, abstained, degraded, ratio(recalled, expected), ratio(relevant, returned),
                ratio(valid, returned), ratio(abstained, unanswerable), List.copyOf(details));
    }

    private static double ratio(int numerator, int denominator) { return denominator == 0 ? 0 : (double) numerator / denominator; }
    private static String citation(KnowledgeSnippet item) {
        return item.title() + " / " + item.section() + " / " + item.version() + " [" + item.source() + "]";
    }
}
