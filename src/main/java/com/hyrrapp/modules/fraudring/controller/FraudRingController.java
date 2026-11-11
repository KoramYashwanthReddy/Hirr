package com.hyrrapp.modules.fraudring.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.fraudring.dto.*;
import com.hyrrapp.modules.fraudring.model.ClusterSeverity;
import com.hyrrapp.modules.fraudring.model.ClusterStatus;
import com.hyrrapp.modules.fraudring.model.FraudRingPatternCategory;
import com.hyrrapp.modules.fraudring.service.FraudRingAnalysisService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/admin/referral-fraud-rings")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class FraudRingController {

    private final FraudRingAnalysisService analysisService;

    // =========================================================================
    // 1. TRIGGER ANALYSIS
    // =========================================================================

    @PostMapping("/analyze")
    public ResponseEntity<ApiResponse<FraudRingAnalysisRunDto>> triggerAnalysis(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody(required = false) TriggerAnalysisRequest request) {

        log.info("Triggering fraud ring analysis for companyId={}", companyId);
        FraudRingAnalysisRunDto run = analysisService.triggerAnalysis(authentication, companyId, request);
        return ResponseEntity.ok(ApiResponse.success("Fraud ring analysis completed successfully", run));
    }

    // =========================================================================
    // 2. CLUSTER QUERIES & DETAIL
    // =========================================================================

    @GetMapping("/clusters")
    public ResponseEntity<ApiResponse<Page<FraudRingClusterDto>>> getClusters(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) ClusterSeverity severity,
            @RequestParam(required = false) ClusterStatus status,
            @RequestParam(required = false) FraudRingPatternCategory pattern,
            @PageableDefault(size = 20) Pageable pageable) {

        Page<FraudRingClusterDto> clusters = analysisService.getClusters(
                authentication, companyId, severity, status, pattern, pageable);
        return ResponseEntity.ok(ApiResponse.success("Fraud ring clusters retrieved successfully", clusters));
    }

    @GetMapping("/clusters/{id}")
    public ResponseEntity<ApiResponse<FraudRingClusterDetailDto>> getClusterDetail(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable Long id) {

        FraudRingClusterDetailDto detail = analysisService.getClusterDetail(authentication, companyId, id);
        return ResponseEntity.ok(ApiResponse.success("Cluster details retrieved successfully", detail));
    }

    @PatchMapping("/clusters/{id}/status")
    public ResponseEntity<ApiResponse<FraudRingClusterDto>> updateClusterStatus(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable Long id,
            @Valid @RequestBody UpdateClusterStatusRequest request) {

        FraudRingClusterDto updated = analysisService.updateClusterStatus(authentication, companyId, id, request);
        return ResponseEntity.ok(ApiResponse.success("Cluster status updated successfully", updated));
    }

    // =========================================================================
    // 3. RUNS & METRICS
    // =========================================================================

    @GetMapping("/runs")
    public ResponseEntity<ApiResponse<Page<FraudRingAnalysisRunDto>>> getAnalysisRuns(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PageableDefault(size = 10) Pageable pageable) {

        Page<FraudRingAnalysisRunDto> runs = analysisService.getAnalysisRuns(authentication, companyId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Analysis runs retrieved successfully", runs));
    }

    @GetMapping("/runs/{runRef}")
    public ResponseEntity<ApiResponse<FraudRingAnalysisRunDto>> getAnalysisRun(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable String runRef) {

        FraudRingAnalysisRunDto run = analysisService.getAnalysisRun(authentication, companyId, runRef);
        return ResponseEntity.ok(ApiResponse.success("Analysis run retrieved successfully", run));
    }

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<FraudRingMetricsDto>> getMetrics(
            Authentication authentication,
            @RequestParam(required = false) Long companyId) {

        FraudRingMetricsDto metrics = analysisService.getMetrics(authentication, companyId);
        return ResponseEntity.ok(ApiResponse.success("Fraud ring metrics retrieved successfully", metrics));
    }
}

