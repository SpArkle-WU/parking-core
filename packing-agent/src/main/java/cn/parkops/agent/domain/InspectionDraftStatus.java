package cn.parkops.agent.domain;

import java.time.Instant;

public record InspectionDraftStatus(String state, InspectionDraft draft, Instant expiresAt, Long orderId) { }
