package com.hyrrapp.modules.recommendation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Recruiter productivity overview metrics DTO (Module 19).
 * Grounded strictly in active database records with zero fabricated numbers.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class HiringActionOverviewDto {

    private Long companyId;
    private String companyName;
    private long totalPending;
    private long criticalCount;
    private long highCount;
    private long mediumCount;
    private long lowCount;

    // Specific operational buckets
    private long pendingReviewsCount;
    private long pendingFeedbackCount;
    private long pendingSchedulingCount;
    private long pendingEvaluationsCount;
    private long upcomingDeadlinesCount;
    private long blockedWorkflowsCount;
    private long completedTodayCount;

    private LocalDateTime calculatedAt;
}
