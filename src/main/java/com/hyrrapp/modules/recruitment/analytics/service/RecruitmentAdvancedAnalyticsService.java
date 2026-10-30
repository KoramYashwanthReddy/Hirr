package com.hyrrapp.modules.recruitment.analytics.service;

import com.hyrrapp.modules.recruitment.analytics.dto.*;

import java.time.LocalDate;

public interface RecruitmentAdvancedAnalyticsService {

    RecruitmentFunnelAnalyticsDto getFunnelAnalytics(Long companyId, LocalDate startDate, LocalDate endDate, Long jobId);

    RecruitmentOfferAnalyticsDto getOfferAnalytics(Long companyId, LocalDate startDate, LocalDate endDate, boolean includeCompensation);

    RecruitmentInterviewAnalyticsDto getInterviewAnalytics(Long companyId, LocalDate startDate, LocalDate endDate, Long jobId);

    RecruitmentDurationMetricsDto getDurationMetrics(Long companyId, LocalDate startDate, LocalDate endDate);

    RecruiterOperationalAnalyticsDto getOperationalAnalytics(Long companyId);

    RecruitmentAnalyticsSummaryDto getRecruiterSummary(Long companyId, String period);

    byte[] exportAnalyticsCsv(Long companyId, String reportType, LocalDate startDate, LocalDate endDate, Long actorId, String actorEmail);

    void reconcileDailyMetrics(Long companyId, LocalDate date);
}

