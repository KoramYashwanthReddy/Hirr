package com.hyrrapp.modules.support.improvement.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FollowUpAssessmentDto {
    private String assessmentId;
    private String planId;
    private String assessmentPeriod;
    private String baselineSummary;
    private String observedResultSummary;
    private String overallOutcome; // ACHIEVED, PARTIALLY_ACHIEVED, NOT_ACHIEVED, INSUFFICIENT_DATA, NOT_APPLICABLE
    private String explanation;
    private String limitations;
    private String followUpRecommendation;
    private Long assessorId;
    private LocalDateTime assessedAt;
    private Long verifiedById;
    private LocalDateTime verifiedAt;
    private String verificationStatus; // UNVERIFIED, VERIFIED, REJECTED
    private LocalDateTime createdAt;
}

