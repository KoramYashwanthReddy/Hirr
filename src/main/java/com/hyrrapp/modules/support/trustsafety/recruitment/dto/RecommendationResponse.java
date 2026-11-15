package com.hyrrapp.modules.support.trustsafety.recruitment.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationResponse {

    private Long id;
    private Long investigationId;
    private String investigationReference;
    private String recommendationType;
    private String targetEntityType;
    private String targetEntityId;
    private String targetEntityName;
    private String rationale;
    private String status; // DRAFT, SUBMITTED_FOR_REVIEW, APPROVED, REJECTED, WITHDRAWN, EXECUTED
    private String requestedById;
    private String requestedByName;
    private LocalDateTime requestedAt;
    private String reviewedById;
    private String reviewedByName;
    private LocalDateTime reviewedAt;
    private String reviewDecisionNotes;
    private String executionActorId;
    private LocalDateTime executionTimestamp;
    private String executionReference;
    private String executionOutcome;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

