package com.hyrrapp.search.ranking.benchmark;

import com.hyrrapp.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Privileged Administrative Controller for HUSP Relevance Benchmarking and Evaluation (Module 31).
 *
 * <p>Protected by Spring Security: requires {@code ROLE_ADMIN}, {@code ROLE_SUPERADMIN}, or {@code ROLE_SUPER_ADMIN}.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/admin/ranking/benchmark")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class SearchRelevanceBenchmarkAdminController {

    private final SearchRelevanceBenchmarkEngine benchmarkEngine;

    /**
     * Executes the canonical relevance benchmark suite and returns the machine-readable evaluation report.
     */
    @PostMapping("/run")
    public ResponseEntity<ApiResponse<BenchmarkSuiteEvaluationReport>> runBenchmark() {
        log.info("Received administrative request to run canonical HUSP relevance benchmark");
        BenchmarkSuiteEvaluationReport report = benchmarkEngine.executeCanonicalBenchmark();
        return ResponseEntity.ok(ApiResponse.success("Relevance benchmark executed successfully", report));
    }

    /**
     * Retrieves the latest cached relevance benchmark evaluation report.
     */
    @GetMapping("/latest")
    public ResponseEntity<ApiResponse<BenchmarkSuiteEvaluationReport>> getLatestReport() {
        BenchmarkSuiteEvaluationReport report = benchmarkEngine.getLatestReport();
        return ResponseEntity.ok(ApiResponse.success("Latest relevance benchmark report retrieved successfully", report));
    }
}

