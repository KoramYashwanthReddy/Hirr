package com.hyrrapp.common.slo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateSliRequest {
    @NotBlank(message = "SLI Name is required")
    private String name;

    @NotBlank(message = "Workflow is required")
    private String workflow;

    @Builder.Default
    private String measurementType = "AVAILABILITY";

    @NotBlank(message = "Numerator source is required")
    private String numeratorSource;

    @NotBlank(message = "Denominator source is required")
    private String denominatorSource;

    @NotBlank(message = "Success criteria is required")
    private String successCriteria;

    @Builder.Default
    private String targetUnit = "PERCENTAGE";

    @Builder.Default
    private Integer aggregationIntervalSeconds = 300;

    @Builder.Default
    private String ownerTeam = "SRE_PLATFORM";
}

