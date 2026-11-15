package com.hyrrapp.modules.support.technical.verification.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateVerificationCriterionRequest {

    private Integer criterionOrder;

    private String category;

    @NotBlank(message = "Title is required")
    private String title;

    private String description;

    @NotBlank(message = "Procedure steps are required")
    private String procedureSteps;

    @NotBlank(message = "Expected outcome is required")
    private String expectedOutcome;

    @Builder.Default
    private Boolean isMandatory = true;

    @Builder.Default
    private Boolean requiresEvidence = false;
}

