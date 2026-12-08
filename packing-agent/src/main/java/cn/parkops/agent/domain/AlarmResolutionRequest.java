package cn.parkops.agent.domain;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record AlarmResolutionRequest(
        @NotNull @Positive Long alarmId,
        @Size(max = 2000) String question) {
}
