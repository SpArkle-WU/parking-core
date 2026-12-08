package cn.parkops.agent.domain;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DailyReportRequest(@Positive long garageId,
                                 @NotBlank @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}") String date,
                                 @Size(max = 500) String focus) {
}
