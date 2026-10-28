package com.hyrrapp.modules.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruiterWorkloadSummaryDto {
    private Long recruiterId;
    private String recruiterName;
    private String recruiterEmail;
    private long assignedJobsCount;
    private long activeJobsCount;
    private long assignedApplicationsCount;
    private long pendingReviewCount; // APPLIED + SCREENING
    private long interviewCount;
    private long offerCount;
    private long hiredCount;
    private long scheduledInterviewsCount;

    @Builder.Default
    private Double averageTimeToStageDays = 0.0;
    @Builder.Default
    private BigDecimal conversionRate = BigDecimal.ZERO;
}
