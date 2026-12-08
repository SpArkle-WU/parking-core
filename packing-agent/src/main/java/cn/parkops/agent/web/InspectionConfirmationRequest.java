package cn.parkops.agent.web;

import jakarta.validation.constraints.NotBlank;

public record InspectionConfirmationRequest(@NotBlank String confirmationToken) {
}
