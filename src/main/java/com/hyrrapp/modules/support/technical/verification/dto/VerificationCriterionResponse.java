package com.hyrrapp.modules.support.technical.verification.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerificationCriterionResponse {

    private Long id;
    private String criterionReference;
    private Long planId;
    private Integer criterionOrder;
    private String category;
    private String title;
    private String description;
    private String procedureSteps;
    private String expectedOutcome;
    private Boolean isMandatory;
    private Boolean requiresEvidence;
    private String status;
    private String actualOutcome;
    private String executionNotes;
    private LocalDateTime lastExecutedAt;
    private String lastExecutedById;
    private String lastExecutedByName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

