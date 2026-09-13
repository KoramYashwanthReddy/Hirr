package com.hyrrapp.modules.dashboard.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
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
import com.hyrrapp.modules.dashboard.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping
    public ResponseEntity<ApiResponse<DashboardOverviewResponse>> getDashboard(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        DashboardOverviewResponse response = dashboardService.getDashboardOverview(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Dashboard overview retrieved successfully", response));
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<DashboardSummaryResponse>> getDashboardSummary(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        DashboardSummaryResponse response = dashboardService.getDashboardSummary(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Dashboard summary retrieved successfully", response));
    }

    @GetMapping("/applications")
    public ResponseEntity<ApiResponse<ApplicationAnalyticsResponse>> getApplicationAnalytics(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        ApplicationAnalyticsResponse response = dashboardService.getApplicationAnalytics(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Application analytics retrieved successfully", response));
    }

    @GetMapping("/applications/status-distribution")
    public ResponseEntity<ApiResponse<List<ApplicationStatusCountResponse>>> getApplicationStatusDistribution(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<ApplicationStatusCountResponse> response = dashboardService.getApplicationStatusDistribution(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Application status distribution retrieved successfully", response));
    }

    @GetMapping("/applications/trend")
    public ResponseEntity<ApiResponse<List<ApplicationTrendResponse>>> getApplicationTrend(
            @RequestParam(required = false, defaultValue = "30d") String period,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<ApplicationTrendResponse> response = dashboardService.getApplicationTrend(period, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Application trend retrieved successfully", response));
    }

    @GetMapping("/interviews")
    public ResponseEntity<ApiResponse<InterviewAnalyticsResponse>> getInterviewAnalytics(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        InterviewAnalyticsResponse response = dashboardService.getInterviewAnalytics(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interview analytics retrieved successfully", response));
    }

    @GetMapping("/interviews/status-distribution")
    public ResponseEntity<ApiResponse<List<InterviewStatusCountResponse>>> getInterviewStatusDistribution(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<InterviewStatusCountResponse> response = dashboardService.getInterviewStatusDistribution(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interview status distribution retrieved successfully", response));
    }

    @GetMapping("/interviews/upcoming")
    public ResponseEntity<ApiResponse<List<UpcomingInterviewResponse>>> getUpcomingInterviews(
            @RequestParam(required = false, defaultValue = "5") Integer limit,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<UpcomingInterviewResponse> response = dashboardService.getUpcomingInterviews(limit, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Upcoming interviews retrieved successfully", response));
    }

    @GetMapping("/recent-activity")
    public ResponseEntity<ApiResponse<List<RecentActivityResponse>>> getRecentActivity(
            @RequestParam(required = false, defaultValue = "10") Integer limit,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<RecentActivityResponse> response = dashboardService.getRecentActivity(limit, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Recent activity retrieved successfully", response));
    }

    @GetMapping("/conversion")
    public ResponseEntity<ApiResponse<ConversionAnalyticsResponse>> getConversionMetrics(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        ConversionAnalyticsResponse response = dashboardService.getConversionMetrics(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Conversion metrics retrieved successfully", response));
    }

    @GetMapping("/activity-summary")
    public ResponseEntity<ApiResponse<ActivitySummaryResponse>> getActivitySummary(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        ActivitySummaryResponse response = dashboardService.getActivitySummary(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Activity summary retrieved successfully", response));
    }
}
