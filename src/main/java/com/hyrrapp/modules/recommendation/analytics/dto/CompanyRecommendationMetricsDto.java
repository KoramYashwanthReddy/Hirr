package com.hyrrapp.modules.recommendation.analytics.dto;

import com.hyrrapp.modules.recommendation.analytics.model.SampleStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Tenant-scoped recommendation analytics for Company Admins and Company Owners.
 * Displays recommendation performance strictly for the company's own job postings and candidate discovery.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyRecommendationMetricsDto {

    private Long companyId;
    private String companyName;

    private long totalJobImpressions;
    private long totalJobClicks;
    private double clickThroughRate;

    private long totalApplicationsAttributed;
    private double applicationConversionRate;

    private long activeJobsInCatalog;
    private long jobsWithRecommendationExposure;
    private double companyCatalogCoverage;

    private double avgJobFreshnessDays;

    private List<CompanyJobPerformanceRow> topPerformingJobs;

    private SampleStatus sampleStatus;
    private String tenantIsolationNotice;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CompanyJobPerformanceRow {
        private Long jobId;
        private String jobTitle;
        private long impressions;
        private long clicks;
        private double ctr;
        private long applications;
        private double matchScoreAvg;
    }
}
