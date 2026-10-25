package com.hyrrapp.modules.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyDashboardAnalyticsDto {
    private Long companyId;
    private String companyName;
    private RecruitmentOverviewMetricsDto overview;
    private List<FunnelStageResponse> funnelStages;
    private List<JobPerformanceMetricsDto> topPerformingJobs;
    private List<TrendPointResponse> dailyApplicationsTrend;
    private InterviewAnalyticsSummaryResponse interviewSummary;
    private CompanyUsageMetricsDto usageSummary;
}
