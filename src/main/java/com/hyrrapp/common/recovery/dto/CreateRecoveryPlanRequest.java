package com.hyrrapp.common.recovery.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateRecoveryPlanRequest {

    @NotBlank(message = "planId is required")
    private String planId;

    @NotBlank(message = "title is required")
    private String title;

    private String incidentReference;

    private String targetEnvironment; // e.g. ISOLATED_SANDBOX, STAGING, PRODUCTION

    private String selectedRecoveryPoint;

    private String executionStepsJson;

    private String postValidationChecksJson;
}

