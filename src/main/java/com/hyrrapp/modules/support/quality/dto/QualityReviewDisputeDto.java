package com.hyrrapp.modules.support.quality.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QualityReviewDisputeDto {
    private String disputeId;
    private String reviewId;
    private String ticketReference;
    private Long disputingAgentId;
    private String disputingAgentName;
    private String disputeReason;
    private String supportingEvidence;
    private String status;
    private Long adjudicatorId;
    private String adjudicatorName;
    private String adjudicationOutcome;
    private String adjudicationNotes;
    private LocalDateTime submittedAt;
    private LocalDateTime adjudicatedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

