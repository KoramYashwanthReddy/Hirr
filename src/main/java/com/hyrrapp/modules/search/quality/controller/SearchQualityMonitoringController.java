package com.hyrrapp.modules.search.quality.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.quality.dto.SearchQualityDtos.*;
import com.hyrrapp.modules.search.quality.service.SearchQualityMonitoringService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for HUSP Module 82: Search Quality Monitoring and Continuous Evaluation.
 * Exposes endpoints for search quality KPIs, Information Retrieval (IR) metrics,
 * continuous evaluation executions, regression alerts, and search interaction event telemetry.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/search/quality", "/api/v1/search/admin/quality"})
@RequiredArgsConstructor
public class SearchQualityMonitoringController {

    private final SearchQualityMonitoringService qualityService;

    @GetMapping("/overview")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<SearchQualityOverviewDto>> getQualityOverview(
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        log.info("Search quality overview requested by user [{}]", userPrincipal != null ? userPrincipal.getId() : "anon");
        SearchQualityOverviewDto overview = qualityService.getQualityOverview();
        return ResponseEntity.ok(ApiResponse.success("Search quality overview retrieved successfully", overview));
    }

    @GetMapping("/relevance")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<List<RelevanceMetricsDto>>> getRelevanceMetrics(
            @RequestParam(required = false, defaultValue = "eval_v2026_q4") String datasetVersion,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        List<RelevanceMetricsDto> metrics = qualityService.getAllCategoryRelevanceMetrics(datasetVersion);
        return ResponseEntity.ok(ApiResponse.success("Search relevance metrics retrieved successfully", metrics));
    }

    @GetMapping("/datasets")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<List<EvaluationDatasetDto>>> getEvaluationDatasets(
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        List<EvaluationDatasetDto> datasets = qualityService.getEvaluationDatasets();
        return ResponseEntity.ok(ApiResponse.success("Evaluation datasets retrieved successfully", datasets));
    }

    @PostMapping("/evaluate")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<ContinuousEvaluationResultDto>> runEvaluation(
            @RequestParam(required = false, defaultValue = "eval_v2026_q4") String datasetVersion,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        log.info("Continuous search quality evaluation triggered by admin [{}] on dataset [{}]",
                userPrincipal != null ? userPrincipal.getId() : "anon", datasetVersion);
        ContinuousEvaluationResultDto result = qualityService.runContinuousEvaluation(datasetVersion);
        return ResponseEntity.ok(ApiResponse.success("Continuous search quality evaluation completed successfully", result));
    }

    @GetMapping("/regressions")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<List<SearchQualityRegressionDto>>> getQualityRegressions(
            @RequestParam(required = false, defaultValue = "ALL") String status,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        List<SearchQualityRegressionDto> regressions = qualityService.getQualityRegressions(status);
        return ResponseEntity.ok(ApiResponse.success("Search quality regressions retrieved successfully", regressions));
    }

    @GetMapping("/ranking-consistency")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<RankingConsistencyDto>> getRankingConsistency(
            @RequestParam(required = false, defaultValue = "ALL") String category,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        RankingConsistencyDto consistency = qualityService.getRankingConsistency(category);
        return ResponseEntity.ok(ApiResponse.success("Ranking consistency telemetry retrieved successfully", consistency));
    }

    @GetMapping("/experience")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<SearchExperienceMetricsDto>> getSearchExperience(
            @RequestParam(required = false, defaultValue = "24h") String timeRange,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        SearchExperienceMetricsDto experience = qualityService.getSearchExperienceMetrics(timeRange);
        return ResponseEntity.ok(ApiResponse.success("Search experience metrics retrieved successfully", experience));
    }

    @PostMapping("/events")
    public ResponseEntity<ApiResponse<Void>> recordSearchQualityEvent(
            @RequestBody SearchQualityEventDto event,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        if (event != null && userPrincipal != null) {
            event.setUserId(userPrincipal.getId());
        }
        qualityService.recordQualityEvent(event);
        return ResponseEntity.ok(ApiResponse.success("Search quality event recorded successfully", null));
    }

    @GetMapping("/history")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<List<ContinuousEvaluationResultDto>>> getEvaluationHistory(
            @RequestParam(required = false, defaultValue = "10") int limit,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        List<ContinuousEvaluationResultDto> history = qualityService.getEvaluationHistory(limit);
        return ResponseEntity.ok(ApiResponse.success("Continuous evaluation history retrieved successfully", history));
    }
}

