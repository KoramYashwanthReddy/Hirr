package com.hyrrapp.modules.featureflag.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.service.FeatureAnalyticsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@Slf4j
@RestController
@RequestMapping({"/api/v1/system-roles/feature-analytics", "/api/system-admin/feature-analytics", "/api/super-admin/feature-analytics"})
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
@RequiredArgsConstructor
public class SuperAdminFeatureAnalyticsController {

    private final FeatureAnalyticsService analyticsService;

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<FeatureAnalyticsSummaryResponse>> getSummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant end,
            @RequestParam(required = false) String environmentKey,
            @RequestParam(required = false) Long companyId
    ) {
        FeatureAnalyticsSummaryResponse summary = analyticsService.getSummary(start, end, environmentKey, companyId);
        return ResponseEntity.ok(ApiResponse.success(summary));
    }

    @GetMapping("/features/{featureId}")
    public ResponseEntity<ApiResponse<FeatureDetailAnalyticsResponse>> getFeatureAnalytics(
            @PathVariable Long featureId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant end,
            @RequestParam(required = false) String environmentKey
    ) {
        FeatureDetailAnalyticsResponse response = analyticsService.getFeatureAnalytics(featureId, start, end, environmentKey);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/timeseries")
    public ResponseEntity<ApiResponse<List<EvaluationTimeSeriesPointResponse>>> getTimeSeries(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant end,
            @RequestParam(defaultValue = "AUTO") String granularity,
            @RequestParam(required = false) String featureKey,
            @RequestParam(required = false) String environmentKey,
            @RequestParam(required = false) Long companyId
    ) {
        List<EvaluationTimeSeriesPointResponse> points = analyticsService.getTimeSeries(start, end, granularity, featureKey, environmentKey, companyId);
        return ResponseEntity.ok(ApiResponse.success(points));
    }

    @GetMapping("/environments")
    public ResponseEntity<ApiResponse<List<EnvironmentAnalyticsResponse>>> getEnvironmentAnalytics(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant end
    ) {
        List<EnvironmentAnalyticsResponse> envs = analyticsService.getEnvironmentAnalytics(start, end);
        return ResponseEntity.ok(ApiResponse.success(envs));
    }

    @GetMapping("/rollouts/{rolloutId}")
    public ResponseEntity<ApiResponse<RolloutAnalyticsResponse>> getRolloutAnalytics(
            @PathVariable Long rolloutId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant end
    ) {
        RolloutAnalyticsResponse response = analyticsService.getRolloutAnalytics(rolloutId, start, end);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/dependencies")
    public ResponseEntity<ApiResponse<DependencyFailureAnalyticsResponse>> getDependencyAnalytics(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant end,
            @RequestParam(required = false) String environmentKey
    ) {
        DependencyFailureAnalyticsResponse response = analyticsService.getDependencyAnalytics(start, end, environmentKey);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/errors")
    public ResponseEntity<ApiResponse<EvaluationErrorAnalyticsResponse>> getErrorAnalytics(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant end,
            @RequestParam(required = false) String environmentKey
    ) {
        EvaluationErrorAnalyticsResponse response = analyticsService.getErrorAnalytics(start, end, environmentKey);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/events")
    public ResponseEntity<ApiResponse<List<EvaluationEventItemDto>>> getRecentEvents(
            @RequestParam(required = false) String featureKey,
            @RequestParam(required = false) String environmentKey,
            @RequestParam(required = false) String outcome,
            @RequestParam(required = false) Long companyId,
            @RequestParam(defaultValue = "25") int limit
    ) {
        List<EvaluationEventItemDto> events = analyticsService.getRecentEvents(featureKey, environmentKey, outcome, companyId, limit);
        return ResponseEntity.ok(ApiResponse.success(events));
    }

    @GetMapping("/top-features")
    public ResponseEntity<ApiResponse<List<TopFeatureMetricResponse>>> getTopFeatures(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant end,
            @RequestParam(required = false) String environmentKey,
            @RequestParam(required = false) Long companyId,
            @RequestParam(defaultValue = "10") int limit
    ) {
        List<TopFeatureMetricResponse> top = analyticsService.getTopFeatures(start, end, environmentKey, companyId, limit);
        return ResponseEntity.ok(ApiResponse.success(top));
    }

    @GetMapping("/health")
    public ResponseEntity<ApiResponse<EvaluationOperationalHealthResponse>> getOperationalHealth() {
        EvaluationOperationalHealthResponse health = analyticsService.getOperationalHealth();
        return ResponseEntity.ok(ApiResponse.success(health));
    }

    @PostMapping("/cleanup")
    public ResponseEntity<ApiResponse<Integer>> cleanupOldEvents(
            @RequestParam(defaultValue = "30") int retentionDays
    ) {
        int deleted = analyticsService.cleanupOldEvents(retentionDays);
        return ResponseEntity.ok(ApiResponse.success("Purged " + deleted + " old analytics events", deleted));
    }
}
