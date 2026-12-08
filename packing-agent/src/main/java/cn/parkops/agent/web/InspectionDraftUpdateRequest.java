package cn.parkops.agent.web;

import cn.parkops.agent.domain.InspectionItem;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record InspectionDraftUpdateRequest(@NotBlank String confirmationToken,
        @NotBlank @Size(max = 500) String description,
        @Pattern(regexp = "[0123]") String priority,
        @Size(max = 10) List<InspectionItem> inspectionItems) { }
