package com.hyrrapp.modules.support.technical.verification.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerificationExecutionResponse {

    private Long id;
    private String executionReference;
    private Long planId;
    private Long criterionId;
    private Long resolutionId;
    private Integer attemptNumber;
    private String executedById;
    private String executedByName;
    private LocalDateTime executedAt;
    private String environment;
    private String targetVersion;
    private String outcome;
    private String actualResult;
    private String notes;
    private String blockerDetails;
    private String justification;
    private String evidenceReferences;
    private LocalDateTime createdAt;
}

