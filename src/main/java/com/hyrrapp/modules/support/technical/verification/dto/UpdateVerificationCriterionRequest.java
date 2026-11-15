package com.hyrrapp.modules.support.technical.verification.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateVerificationCriterionRequest {

    private String category;

    private String title;

    private String description;

    private String procedureSteps;

    private String expectedOutcome;

    private Boolean isMandatory;

    private Boolean requiresEvidence;
}

