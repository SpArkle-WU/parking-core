package cn.parkops.agent.evaluation;

import java.util.List;

public record KnowledgeEvaluationCase(String id, String question, List<String> expectedCitations,
                                      List<String> expectedTerms, boolean answerable) {
    public KnowledgeEvaluationCase {
        expectedCitations = List.copyOf(expectedCitations);
        expectedTerms = List.copyOf(expectedTerms);
    }
}
