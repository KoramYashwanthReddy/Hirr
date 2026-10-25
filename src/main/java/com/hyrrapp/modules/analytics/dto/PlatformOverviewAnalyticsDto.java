package com.hyrrapp.modules.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlatformOverviewAnalyticsDto {
    private long totalUsers;
    private long activeUsers;
    private long candidateCount;
    private long recruiterCount;
    private long adminCount;
    private long totalCompanies;
    private long verifiedCompanies;
    private long pendingCompanies;
    private long totalJobs;
    private long activeJobs;
    private long totalApplications;
    private long totalInterviews;

    @Builder.Default
    private BigDecimal totalSettledRevenueInr = BigDecimal.ZERO;
    private long successfulPaymentsCount;
    private long failedPaymentsCount;
    private long pendingPaymentsCount;

    private Map<String, Long> subscriptionDistribution;
    private Map<String, Object> meteringOperationalStats;
}
