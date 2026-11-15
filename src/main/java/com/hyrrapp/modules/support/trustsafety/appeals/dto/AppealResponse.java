package com.hyrrapp.modules.support.trustsafety.appeals.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppealResponse {

    private Long id;
    private String appealReference;
    private Long enforcementActionId;
    private String enforcementReference;
    private Long investigationId;
    private String investigationReference;
    private Long appellantUserId;
    private String appellantEmail;
    private String appellantRole;
    private String appealCategory;
    private String appealReason;
    private String supportingContext;
    private String supportingEvidenceReferences;
    private String status;
    private String assignedReviewerId;
    private String assignedReviewerName;
    private LocalDateTime assignedAt;
    private LocalDateTime reviewStartedAt;
    private String finalOutcome;
    private String outcomeRationale;
    private String decidedById;
    private String decidedByName;
    private LocalDateTime decidedAt;
    private String followUpActionType;
    private String followUpStatus;
    private String followUpDetails;
    private LocalDateTime followUpExecutedAt;
    private String idempotencyKey;
    private String withdrawalReason;
    private LocalDateTime withdrawnAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

