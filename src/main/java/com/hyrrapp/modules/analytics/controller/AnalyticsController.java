package com.hyrrapp.modules.analytics.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.analytics.dto.*;
import com.hyrrapp.modules.analytics.service.AnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsService analyticsService;
    private final com.hyrrapp.modules.featureflag.service.FeatureEvaluationEngine featureEvaluationEngine;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<AnalyticsOverviewResponse>> getOverview(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        AnalyticsOverviewResponse response = analyticsService.getOverview(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Analytics overview retrieved successfully", response));
    }

    @GetMapping("/funnel")
    public ResponseEntity<ApiResponse<ApplicationFunnelResponse>> getFunnel(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        ApplicationFunnelResponse response = analyticsService.getFunnel(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Application funnel retrieved successfully", response));
    }

    @GetMapping("/conversions")
    public ResponseEntity<ApiResponse<ConversionRateResponse>> getConversions(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        ConversionRateResponse response = analyticsService.getConversionMetrics(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Conversion rates retrieved successfully", response));
    }

    @GetMapping("/applications/trend")
    public ResponseEntity<ApiResponse<List<TrendPointResponse>>> getApplicationTrend(
            @RequestParam(defaultValue = "30d") String period,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<TrendPointResponse> response = analyticsService.getApplicationTrend(period, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Application trend retrieved successfully", response));
    }

    @GetMapping("/applications/status")
    public ResponseEntity<ApiResponse<List<StatusAnalyticsResponse>>> getStatusAnalytics(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<StatusAnalyticsResponse> response = analyticsService.getStatusAnalytics(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Status analytics retrieved successfully", response));
    }

    @GetMapping("/applications/companies")
    public ResponseEntity<ApiResponse<List<CompanyAnalyticsResponse>>> getCompanyAnalytics(
            @RequestParam(required = false, defaultValue = "10") Integer limit,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<CompanyAnalyticsResponse> response = analyticsService.getCompanyAnalytics(userDetails.getUsername(), limit);
        return ResponseEntity.ok(ApiResponse.success("Company analytics retrieved successfully", response));
    }

    @GetMapping("/applications/job-titles")
    public ResponseEntity<ApiResponse<List<JobTitleAnalyticsResponse>>> getJobTitleAnalytics(
            @RequestParam(required = false, defaultValue = "10") Integer limit,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<JobTitleAnalyticsResponse> response = analyticsService.getJobTitleAnalytics(userDetails.getUsername(), limit);
        return ResponseEntity.ok(ApiResponse.success("Job title analytics retrieved successfully", response));
    }

    @GetMapping("/applications/locations")
    public ResponseEntity<ApiResponse<List<LocationAnalyticsResponse>>> getLocationAnalytics(
            @RequestParam(required = false, defaultValue = "10") Integer limit,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<LocationAnalyticsResponse> response = analyticsService.getLocationAnalytics(userDetails.getUsername(), limit);
        return ResponseEntity.ok(ApiResponse.success("Location analytics retrieved successfully", response));
    }

    @GetMapping("/applications/employment-types")
    public ResponseEntity<ApiResponse<List<EmploymentTypeAnalyticsResponse>>> getEmploymentTypeAnalytics(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<EmploymentTypeAnalyticsResponse> response = analyticsService.getEmploymentTypeAnalytics(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Employment type analytics retrieved successfully", response));
    }

    @GetMapping("/interviews")
    public ResponseEntity<ApiResponse<InterviewAnalyticsSummaryResponse>> getInterviewAnalytics(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        InterviewAnalyticsSummaryResponse response = analyticsService.getInterviewAnalytics(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interview analytics retrieved successfully", response));
    }

    @GetMapping("/time-to-stage")
    public ResponseEntity<ApiResponse<TimeToStageResponse>> getTimeToStageMetrics(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        TimeToStageResponse response = analyticsService.getTimeToStageMetrics(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Time to stage metrics retrieved successfully", response));
    }

    @GetMapping("/advanced-v2")
    public ResponseEntity<ApiResponse<AnalyticsOverviewResponse>> getAdvancedAnalyticsV2(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        boolean featureEnabled = featureEvaluationEngine.isEnabled("ADVANCED_ANALYTICS_V2");
        if (!featureEnabled) {
            throw new com.hyrrapp.common.exception.BadRequestException(
                    "Feature 'ADVANCED_ANALYTICS_V2' is not enabled for your account or environment."
            );
        }
        AnalyticsOverviewResponse response = analyticsService.getOverview(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Advanced analytics V2 retrieved successfully", response));
    }
}
