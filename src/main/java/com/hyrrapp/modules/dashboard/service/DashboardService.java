package com.hyrrapp.modules.dashboard.service;

import com.hyrrapp.modules.dashboard.dto.ActivitySummaryResponse;
import com.hyrrapp.modules.dashboard.dto.ApplicationAnalyticsResponse;
import com.hyrrapp.modules.dashboard.dto.ApplicationStatusCountResponse;
import com.hyrrapp.modules.dashboard.dto.ApplicationTrendResponse;
import com.hyrrapp.modules.dashboard.dto.ConversionAnalyticsResponse;
import com.hyrrapp.modules.dashboard.dto.DashboardOverviewResponse;
import com.hyrrapp.modules.dashboard.dto.DashboardSummaryResponse;
import com.hyrrapp.modules.dashboard.dto.InterviewAnalyticsResponse;
import com.hyrrapp.modules.dashboard.dto.InterviewStatusCountResponse;
import com.hyrrapp.modules.dashboard.dto.RecentActivityResponse;
import com.hyrrapp.modules.dashboard.dto.UpcomingInterviewResponse;

import java.util.List;

public interface DashboardService {

    DashboardSummaryResponse getDashboardSummary(String userEmail);

    ApplicationAnalyticsResponse getApplicationAnalytics(String userEmail);

    List<ApplicationStatusCountResponse> getApplicationStatusDistribution(String userEmail);

    List<ApplicationTrendResponse> getApplicationTrend(String period, String userEmail);

    InterviewAnalyticsResponse getInterviewAnalytics(String userEmail);

    List<InterviewStatusCountResponse> getInterviewStatusDistribution(String userEmail);

    List<UpcomingInterviewResponse> getUpcomingInterviews(Integer limit, String userEmail);

    List<RecentActivityResponse> getRecentActivity(Integer limit, String userEmail);

    ConversionAnalyticsResponse getConversionMetrics(String userEmail);

    ActivitySummaryResponse getActivitySummary(String userEmail);

    DashboardOverviewResponse getDashboardOverview(String userEmail);
}
