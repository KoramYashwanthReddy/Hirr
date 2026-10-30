package com.hyrrapp.modules.recruitment.fairhiring.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateFairHiringConfigRequest {

    @NotNull(message = "enabled flag is required")
    private Boolean enabled;

    private List<String> maskedStages;

    private List<String> maskedFields;

    private List<String> unmaskedRoles;

    private Boolean evaluationRequiredBeforeReveal;

    private List<String> revealPermittedStages;

    private Boolean requireStructuredCriteria;
}
