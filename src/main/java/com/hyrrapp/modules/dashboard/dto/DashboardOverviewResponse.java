package com.hyrrapp.modules.dashboard.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardOverviewResponse {

    private DashboardSummaryResponse summary;
    private ApplicationAnalyticsResponse applications;
    private InterviewAnalyticsResponse interviews;
    private ConversionAnalyticsResponse conversion;
    private List<UpcomingInterviewResponse> upcomingInterviews;
    private List<RecentActivityResponse> recentActivity;
}
