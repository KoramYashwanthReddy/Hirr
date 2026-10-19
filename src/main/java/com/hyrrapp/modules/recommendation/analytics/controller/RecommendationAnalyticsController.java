package com.hyrrapp.modules.recommendation.analytics.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.analytics.dto.*;
import com.hyrrapp.modules.recommendation.analytics.entity.RecommendationMetricSnapshot;
import com.hyrrapp.modules.recommendation.analytics.model.MetricTimeWindow;
import com.hyrrapp.modules.recommendation.analytics.service.RecommendationQualityAnalyticsService;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * REST API Controller for Module 24: Recommendation Quality Evaluation & Performance Analytics.
 * Exposes platform-level and tenant-isolated recommendation metrics, offline/online evaluations,
 * ranking version comparisons, and the authoritative metric catalog.
 */
@RestController
@RequestMapping("/api/v1/recommendations/analytics")
@RequiredArgsConstructor
@Slf4j
public class RecommendationAnalyticsController {

    private final RecommendationQualityAnalyticsService analyticsService;

    /**
     * Executive overview of recommendation exposure, engagement, quality, and latency.
     */
    @GetMapping("/overview")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<RecommendationMetricsSummaryDto>> getOverview(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false, defaultValue = "LAST_7_DAYS") MetricTimeWindow timeWindow,
            @RequestParam(required = false) RecommendationCategory category,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(required = false, defaultValue = "10") int minSampleSize
    ) {
        RecommendationAnalyticsFilterDto filter = RecommendationAnalyticsFilterDto.builder()
                .timeWindow(timeWindow)
                .category(category)
                .customStartDate(startDate)
                .customEndDate(endDate)
                .minSampleSize(minSampleSize)
                .build();

        RecommendationMetricsSummaryDto overview = analyticsService.getOverviewMetrics(principal, filter);
        return ResponseEntity.ok(ApiResponse.success("Recommendation overview analytics retrieved", overview));
    }

    /**
     * Detailed engagement breakdown across clicks, saves, dismissals, applications, and feedback.
     */
    @GetMapping("/engagement")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<EngagementMetricsDto>> getEngagement(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false, defaultValue = "LAST_7_DAYS") MetricTimeWindow timeWindow,
            @RequestParam(required = false) RecommendationCategory category,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(required = false, defaultValue = "10") int minSampleSize
    ) {
        RecommendationAnalyticsFilterDto filter = RecommendationAnalyticsFilterDto.builder()
                .timeWindow(timeWindow)
                .category(category)
                .customStartDate(startDate)
                .customEndDate(endDate)
                .minSampleSize(minSampleSize)
                .build();

        EngagementMetricsDto engagement = analyticsService.getEngagementMetrics(principal, filter);
        return ResponseEntity.ok(ApiResponse.success("Recommendation engagement metrics retrieved", engagement));
    }

    /**
     * Downstream business outcomes (attributed applications, interviews, hires, SLA completions).
     */
    @GetMapping("/outcomes")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<OutcomeMetricsDto>> getOutcomes(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false, defaultValue = "LAST_30_DAYS") MetricTimeWindow timeWindow,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(required = false, defaultValue = "10") int minSampleSize
    ) {
        RecommendationAnalyticsFilterDto filter = RecommendationAnalyticsFilterDto.builder()
                .timeWindow(timeWindow)
                .customStartDate(startDate)
                .customEndDate(endDate)
                .minSampleSize(minSampleSize)
                .build();

        OutcomeMetricsDto outcomes = analyticsService.getOutcomeMetrics(principal, filter);
        return ResponseEntity.ok(ApiResponse.success("Recommendation outcome metrics retrieved", outcomes));
    }

    /**
     * Recommendation quality evaluations: Precision@K, MRR, NDCG@K, catalog coverage, and diversity.
     */
    @GetMapping("/quality")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<QualityEvaluationMetricsDto>> getQuality(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false, defaultValue = "LAST_7_DAYS") MetricTimeWindow timeWindow,
            @RequestParam(required = false) RecommendationCategory category,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(required = false, defaultValue = "10") int minSampleSize
    ) {
        RecommendationAnalyticsFilterDto filter = RecommendationAnalyticsFilterDto.builder()
                .timeWindow(timeWindow)
                .category(category)
                .customStartDate(startDate)
                .customEndDate(endDate)
                .minSampleSize(minSampleSize)
                .build();

        QualityEvaluationMetricsDto quality = analyticsService.getQualityEvaluationMetrics(principal, filter);
        return ResponseEntity.ok(ApiResponse.success("Recommendation quality evaluation retrieved", quality));
    }

    /**
     * Latency percentiles, throughput, error rate, and Redis cache hit/miss statistics.
     */
    @GetMapping("/performance")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PerformanceReliabilityMetricsDto>> getPerformance(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false, defaultValue = "LAST_24_HOURS") MetricTimeWindow timeWindow
    ) {
        RecommendationAnalyticsFilterDto filter = RecommendationAnalyticsFilterDto.builder()
                .timeWindow(timeWindow)
                .build();

        PerformanceReliabilityMetricsDto perf = analyticsService.getPerformanceReliabilityMetrics(principal, filter);
        return ResponseEntity.ok(ApiResponse.success("Recommendation performance metrics retrieved", perf));
    }

    /**
     * Compares metrics across two known ranking algorithm versions.
     */
    @GetMapping("/comparison")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<RankingVersionComparisonDto>> compareVersions(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false, defaultValue = "v21.0-default") String baselineVersion,
            @RequestParam(required = false, defaultValue = "v21.1-experimental") String candidateVersion,
            @RequestParam(required = false, defaultValue = "LAST_30_DAYS") MetricTimeWindow timeWindow
    ) {
        RankingVersionComparisonDto comparison = analyticsService.compareRankingVersions(
                principal,
                baselineVersion,
                candidateVersion,
                timeWindow
        );
        return ResponseEntity.ok(ApiResponse.success("Ranking version comparison retrieved", comparison));
    }

    /**
     * Authoritative metric catalog defining business meaning, formulas, and limitations.
     */
    @GetMapping("/catalog")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<MetricDefinitionDto>>> getCatalog() {
        List<MetricDefinitionDto> catalog = analyticsService.getMetricCatalog();
        return ResponseEntity.ok(ApiResponse.success("Metric catalog retrieved", catalog));
    }

    /**
     * Tenant-isolated job recommendation analytics for a specific company.
     */
    @GetMapping("/company/{companyId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CompanyRecommendationMetricsDto>> getCompanyMetrics(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long companyId,
            @RequestParam(required = false, defaultValue = "LAST_30_DAYS") MetricTimeWindow timeWindow
    ) {
        RecommendationAnalyticsFilterDto filter = RecommendationAnalyticsFilterDto.builder()
                .timeWindow(timeWindow)
                .companyId(companyId)
                .build();

        CompanyRecommendationMetricsDto metrics = analyticsService.getCompanyRecommendationMetrics(principal, companyId, filter);
        return ResponseEntity.ok(ApiResponse.success("Company recommendation analytics retrieved", metrics));
    }

    /**
     * Manually triggers or schedules a daily metric snapshot capture.
     */
    @PostMapping("/snapshot")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<RecommendationMetricSnapshot>> createSnapshot(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate snapshotDate,
            @RequestParam(required = false, defaultValue = "ALL") String category,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false, defaultValue = "v21.0-default") String rankingVersion
    ) {
        RecommendationMetricSnapshot snapshot = analyticsService.captureDailySnapshot(
                principal,
                snapshotDate,
                category,
                companyId,
                rankingVersion
        );
        return ResponseEntity.ok(ApiResponse.success("Metric snapshot captured successfully", snapshot));
    }

    /**
     * Clears cached recommendation analytics.
     */
    @PostMapping("/cache/clear")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> clearCache(
            @RequestParam(required = false, defaultValue = "global") String scope
    ) {
        analyticsService.evictAnalyticsCache(scope);
        return ResponseEntity.ok(ApiResponse.success("Recommendation analytics cache cleared successfully", null));
    }
}
