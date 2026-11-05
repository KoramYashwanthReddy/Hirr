package com.hyrrapp.modules.search.performance.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.performance.dto.SearchPerformanceDtos.*;
import com.hyrrapp.modules.search.performance.service.SearchPerformanceProfilingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST Controller for HUSP Module 81: Advanced Search Performance Profiling and Query Optimization.
 * Accessible to authorized platform administrators, company admins, and recruiters.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/performance-profiling")
@RequiredArgsConstructor
public class SearchPerformanceProfilingController {

    private final SearchPerformanceProfilingService profilingService;

    @GetMapping("/overview")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<SearchLatencyMetricsSummaryDto>> getPerformanceOverview(
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        log.info("Search performance overview requested by user [{}]", userPrincipal != null ? userPrincipal.getId() : "anon");
        SearchLatencyMetricsSummaryDto summary = profilingService.getPerformanceOverview();
        return ResponseEntity.ok(ApiResponse.success("Search performance overview retrieved successfully", summary));
    }

    @GetMapping("/dependencies")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<Map<String, Map<String, Double>>>> getDependencyBreakdown(
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        Map<String, Map<String, Double>> breakdown = profilingService.getDependencyBreakdown();
        return ResponseEntity.ok(ApiResponse.success("Dependency latency breakdown retrieved successfully", breakdown));
    }

    @GetMapping("/slow-queries")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<List<SearchPerformanceProfileDto>>> getSlowQueries(
            @RequestParam(required = false, defaultValue = "20") int limit,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        List<SearchPerformanceProfileDto> slowQueries = profilingService.getSlowQueries(limit);
        return ResponseEntity.ok(ApiResponse.success("Slow search queries retrieved successfully", slowQueries));
    }

    @PostMapping("/analyze-complexity")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<QueryComplexityAnalysisDto>> analyzeQueryComplexity(
            @RequestBody(required = false) Map<String, String> request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        String query = request != null ? request.get("query") : "";
        QueryComplexityAnalysisDto analysis = profilingService.analyzeQueryComplexity(query);
        return ResponseEntity.ok(ApiResponse.success("Query complexity analyzed successfully", analysis));
    }

    @GetMapping("/findings")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<List<OptimizationFindingDto>>> getOptimizationFindings(
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        List<OptimizationFindingDto> findings = profilingService.getOptimizationFindings();
        return ResponseEntity.ok(ApiResponse.success("Active optimization findings retrieved successfully", findings));
    }

    @PostMapping("/benchmark")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<List<SearchBenchmarkResultDto>>> runSearchBenchmarks(
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        log.info("Search benchmarks triggered by administrator [{}]", userPrincipal != null ? userPrincipal.getId() : "system");
        List<SearchBenchmarkResultDto> benchmarks = profilingService.runSearchBenchmarks();
        return ResponseEntity.ok(ApiResponse.success("Search benchmarks executed successfully", benchmarks));
    }

    @GetMapping("/config")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<SearchProfilingConfigDto>> getConfig(
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        SearchProfilingConfigDto config = profilingService.getConfig();
        return ResponseEntity.ok(ApiResponse.success("Search profiling configuration retrieved successfully", config));
    }

    @PutMapping("/config")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<SearchProfilingConfigDto>> updateConfig(
            @RequestBody SearchProfilingConfigDto config,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        SearchProfilingConfigDto updated = profilingService.updateConfig(config);
        return ResponseEntity.ok(ApiResponse.success("Search profiling configuration updated successfully", updated));
    }
}

