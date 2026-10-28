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
public class RecruitmentOverviewMetricsDto {
    private long totalJobs;
    private long activeJobs;
    private long draftJobs;
    private long closedJobs;
    private long totalApplications;
    private long appliedCount;
    private long screeningCount;
    private long interviewCount;
    private long completedInterviewsCount;
    private long offerCount;
    private long hiredCount;
    private long rejectedCount;
    private long withdrawnCount;

    @Builder.Default
    private BigDecimal applicationToInterviewRate = BigDecimal.ZERO;
    @Builder.Default
    private BigDecimal interviewToOfferRate = BigDecimal.ZERO;
    @Builder.Default
    private BigDecimal offerAcceptanceRate = BigDecimal.ZERO;
    @Builder.Default
    private BigDecimal overallConversionRate = BigDecimal.ZERO;

    @Builder.Default
    private Double averageTimeToInterviewDays = 0.0;
    @Builder.Default
    private Double averageTimeToHireDays = 0.0;

    private long pausedJobs;
    private long expiredJobs;
    private long totalJobViews;
    private long totalJobSaves;

    private Long previousPeriodApplications;
    @Builder.Default
    private BigDecimal applicationsGrowthRate = BigDecimal.ZERO;

    private Long previousPeriodHires;
    @Builder.Default
    private BigDecimal hiresGrowthRate = BigDecimal.ZERO;

    private String periodLabel;
}
