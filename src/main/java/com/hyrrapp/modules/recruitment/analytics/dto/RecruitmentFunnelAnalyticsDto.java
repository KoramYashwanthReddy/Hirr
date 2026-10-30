package com.hyrrapp.modules.recruitment.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruitmentFunnelAnalyticsDto {

    private Long companyId;
    private Long jobId;
    private LocalDate startDate;
    private LocalDate endDate;

    private int totalApplications;
    private int distinctCandidates;

    /**
     * Distinct applications currently in each status/stage.
     */
    private Map<String, Integer> currentStageCounts;

    /**
     * Historical stage entry counts over the period.
     */
    private Map<String, Integer> historicalStageEntries;

    /**
     * Stage conversion rates (percentage, 0.0 - 100.0).
     */
    private Double applicationToScreeningRate;
    private Double screeningToInterviewRate;
    private Double interviewToOfferRate;
    private Double offerToHireRate;
    private Double overallHireConversionRate;

    /**
     * Drop-off and attrition metrics.
     */
    private int dropOffCount;
    private Double dropOffRate;
    private int rejectionsCount;
    private int withdrawalsCount;

    /**
     * Durations.
     */
    private Double avgDaysToScreen;
    private Double avgDaysToHire;

    /**
     * Metadata & freshness.
     */
    private LocalDateTime calculatedAt;
    private long dataFreshnessSeconds;
}

