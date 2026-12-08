package cn.parkops.agent.domain;

import java.time.Instant;

public record InspectionDraftResponse(String confirmationToken, InspectionDraft draft, Instant expiresAt, String state) {
    public InspectionDraftResponse(String token, InspectionDraft draft, Instant expiresAt) {
        this(token, draft, expiresAt, "DRAFT");
    }
}
