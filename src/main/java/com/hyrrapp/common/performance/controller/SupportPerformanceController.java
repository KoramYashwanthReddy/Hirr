package com.hyrrapp.common.performance.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.performance.dto.*;
import com.hyrrapp.common.performance.service.SupportPerformanceOptimizationService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Enterprise Performance Optimization, Concurrency Control & Scalability Verification Controller (Module 109).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/support/performance")
@RequiredArgsConstructor
public class SupportPerformanceController {

    private final SupportPerformanceOptimizationService performanceService;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewPerformanceDashboard()")
    public ResponseEntity<ApiResponse<PerformanceCatalogDto>> getCatalog(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested performance catalog",
                principal != null ? principal.getUsername() : "system");
        PerformanceCatalogDto catalog = performanceService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Performance architecture catalog retrieved", catalog));
    }

    @GetMapping("/dashboard/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewPerformanceDashboard()")
    public ResponseEntity<ApiResponse<PerformanceDashboardSummaryDto>> getDashboardSummary(
            @AuthenticationPrincipal UserPrincipal principal) {
        PerformanceDashboardSummaryDto summary = performanceService.getDashboardSummary();
        return ResponseEntity.ok(ApiResponse.success("Performance dashboard summary retrieved", summary));
    }

    @GetMapping("/slos")
    @PreAuthorize("@supportSecurityEvaluator.canViewPerformanceDashboard()")
    public ResponseEntity<ApiResponse<List<PerformanceSloDto>>> listSlos() {
        List<PerformanceSloDto> slos = performanceService.listSlos();
        return ResponseEntity.ok(ApiResponse.success("Performance SLO definitions retrieved", slos));
    }

    @GetMapping("/slos/{sloId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewPerformanceDashboard()")
    public ResponseEntity<ApiResponse<PerformanceSloDto>> getSlo(@PathVariable String sloId) {
        PerformanceSloDto slo = performanceService.getSlo(sloId);
        return ResponseEntity.ok(ApiResponse.success("Performance SLO retrieved", slo));
    }

    @PostMapping("/slos")
    @PreAuthorize("@supportSecurityEvaluator.canManagePerformanceSlo()")
    public ResponseEntity<ApiResponse<PerformanceSloDto>> createSlo(
            @Valid @RequestBody CreatePerformanceSloRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        PerformanceSloDto created = performanceService.createSlo(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Performance SLO created successfully", created));
    }

    @PutMapping("/slos/{sloId}")
    @PreAuthorize("@supportSecurityEvaluator.canManagePerformanceSlo()")
    public ResponseEntity<ApiResponse<PerformanceSloDto>> updateSlo(
            @PathVariable String sloId,
            @Valid @RequestBody UpdatePerformanceSloRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        PerformanceSloDto updated = performanceService.updateSlo(sloId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Performance SLO updated successfully", updated));
    }

    @GetMapping("/benchmarks")
    @PreAuthorize("@supportSecurityEvaluator.canViewPerformanceDashboard()")
    public ResponseEntity<ApiResponse<List<BenchmarkResultDto>>> listBenchmarks() {
        List<BenchmarkResultDto> benchmarks = performanceService.listBenchmarks();
        return ResponseEntity.ok(ApiResponse.success("Recent performance benchmark executions retrieved", benchmarks));
    }

    @PostMapping("/benchmarks/run")
    @PreAuthorize("@supportSecurityEvaluator.canExecutePerformanceTesting()")
    public ResponseEntity<ApiResponse<BenchmarkResultDto>> runBenchmark(
            @Valid @RequestBody RunBenchmarkRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        BenchmarkResultDto result = performanceService.runBenchmark(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Synthetic workload benchmark completed", result));
    }

    @PostMapping("/concurrency/simulate")
    @PreAuthorize("@supportSecurityEvaluator.canExecutePerformanceTesting()")
    public ResponseEntity<ApiResponse<ConcurrencyExecutionResultDto>> simulateConcurrency(
            @Valid @RequestBody SimulateConcurrencyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        ConcurrencyExecutionResultDto result = performanceService.executeConcurrentQuotaConsumption(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Concurrency simulation executed", result));
    }

    @GetMapping("/concurrency/locks")
    @PreAuthorize("@supportSecurityEvaluator.canViewPerformanceDashboard()")
    public ResponseEntity<ApiResponse<List<ConcurrencyLockDto>>> listConcurrencyLocks() {
        List<ConcurrencyLockDto> locks = performanceService.listConcurrencyLocks();
        return ResponseEntity.ok(ApiResponse.success("Active concurrency locks retrieved", locks));
    }
}

