package cn.parkops.agent.evaluation;

import java.util.List;

/** Measures retrieval evidence, not unmeasured generated-answer faithfulness. */
public record KnowledgeEvaluationReport(int cases, int answerableCases, int unanswerableCases,
        int expectedEvidence, int recalledEvidence, int returnedEvidence, int relevantCitations,
        int validCitations, int correctlyAbstained, int degradedCases, double topKRecall,
        double citationAccuracy, double citationValidity, double noAnswerAccuracy, List<CaseResult> details) {
    public record CaseResult(String id, String mode, List<String> citations, int expected, int recalled,
                             int relevant, int valid, boolean noAnswer, boolean degraded) { }
}
