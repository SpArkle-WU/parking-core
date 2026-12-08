package cn.parkops.agent.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record InspectionDraftRequest(
        @NotBlank @Size(max = 2000) String question,
        @NotNull @Positive Long garageId,
        @NotNull @Positive Long deviceId,
        @Size(max = 1) String inspectionType,
        @Size(max = 1) String priority,
        @Size(max = 500) String description) {
}
