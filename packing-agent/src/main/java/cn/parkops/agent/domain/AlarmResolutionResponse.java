package cn.parkops.agent.domain;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;

public record AlarmResolutionResponse(Long resolutionRecordId, JsonNode alarm, String analysis,
                                      InspectionDraftResponse inspectionDraft,
                                      String nextAction, Instant completedAt,
                                      DiagnosisEvidence diagnosis, java.util.List<cn.parkops.agent.knowledge.KnowledgeSnippet> knowledgeReferences) {
}
