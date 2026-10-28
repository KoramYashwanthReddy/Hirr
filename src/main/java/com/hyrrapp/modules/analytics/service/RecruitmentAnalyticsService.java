package com.hyrrapp.modules.analytics.service;

import com.hyrrapp.modules.analytics.dto.*;

import java.time.LocalDate;

public interface RecruitmentAnalyticsService {

    RecruitmentOverviewMetricsDto getRecruitmentOverview(Long companyId, String period, LocalDate from, LocalDate to);

    CompanyDashboardAnalyticsDto getCompanyDashboard(Long companyId, String period, LocalDate from, LocalDate to);

    JobPerformanceMetricsDto getJobPerformance(Long companyId, Long jobId);

    CandidateActivitySummaryDto getCandidateActivitySummary(Long userId);

    PlatformOverviewAnalyticsDto getPlatformOverview(String period, LocalDate from, LocalDate to);

    CompanyUsageMetricsDto getCompanyUsageMetrics(Long companyId);

    RecruiterWorkloadOverviewDto getRecruiterWorkload(Long companyId, Long recruiterUserId, String period, LocalDate from, LocalDate to);

    org.springframework.data.domain.Page<SuperAdminUsageAggregateItemDto> getAggregatedUsage(int page, int size, String status);

    RecruitmentOverviewMetricsDto getUserRecruitmentOverview(Long userId, String period, LocalDate from, LocalDate to);
}
