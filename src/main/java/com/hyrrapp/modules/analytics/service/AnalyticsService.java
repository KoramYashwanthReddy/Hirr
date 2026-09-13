package com.hyrrapp.modules.analytics.service;

import com.hyrrapp.modules.analytics.dto.*;

import java.time.LocalDate;
import java.util.List;

public interface AnalyticsService {

    AnalyticsOverviewResponse getOverview(String userEmail);

    ApplicationFunnelResponse getFunnel(String userEmail);

    ConversionRateResponse getConversionMetrics(String userEmail);

    List<TrendPointResponse> getApplicationTrend(String period, String userEmail);

    List<StatusAnalyticsResponse> getStatusAnalytics(String userEmail);

    List<CompanyAnalyticsResponse> getCompanyAnalytics(String userEmail, Integer limit);

    List<JobTitleAnalyticsResponse> getJobTitleAnalytics(String userEmail, Integer limit);

    List<LocationAnalyticsResponse> getLocationAnalytics(String userEmail, Integer limit);

    List<EmploymentTypeAnalyticsResponse> getEmploymentTypeAnalytics(String userEmail);

    InterviewAnalyticsSummaryResponse getInterviewAnalytics(String userEmail);

    TimeToStageResponse getTimeToStageMetrics(String userEmail);
}
