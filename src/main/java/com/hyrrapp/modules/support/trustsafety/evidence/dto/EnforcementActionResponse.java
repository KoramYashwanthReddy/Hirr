package com.hyrrapp.modules.support.trustsafety.evidence.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EnforcementActionResponse {

    private Long id;
    private String enforcementReference;
    private Long investigationId;
    private String investigationReference;
    private String targetType;
    private Long targetId;
    private String targetName;
    private String actionType;
    private String policyReasonCode;
    private String factualRationale;
    private String evidenceReferences;
    private String scopeDescription;
    private Integer proposedDurationDays;
    private String status;
    private String requestedById;
    private String requestedByName;
    private LocalDateTime requestedAt;
    private String reviewedById;
    private String reviewedByName;
    private LocalDateTime reviewedAt;
    private String decisionReason;
    private String executedById;
    private String executedByName;
    private LocalDateTime executedAt;
    private String executionOutcome;
    private String executionResultDetails;
    private String idempotencyKey;
    private Integer executionAttempts;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

