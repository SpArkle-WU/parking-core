package cn.parkops.agent.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record InspectionAuditRequest(@NotNull @Positive Long orderId,
                                     @NotNull @Positive Long assigneeId) {
}
