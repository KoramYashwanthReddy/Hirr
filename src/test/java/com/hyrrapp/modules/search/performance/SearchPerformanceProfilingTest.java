package com.hyrrapp.modules.search.performance;

import com.hyrrapp.modules.search.performance.dto.SearchPerformanceDtos.*;
import com.hyrrapp.modules.search.performance.profiler.SearchPerformanceProfiler;
import com.hyrrapp.modules.search.performance.service.SearchPerformanceProfilingService;
import com.hyrrapp.modules.search.performance.service.impl.SearchPerformanceProfilingServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("HUSP Module 81 — Advanced Search Performance Profiling and Query Optimization Tests")
class SearchPerformanceProfilingTest {

    private SearchPerformanceProfiler profiler;
    private SearchPerformanceProfilingService profilingService;

    @BeforeEach
    void setUp() {
        profiler = new SearchPerformanceProfiler();
        profilingService = new SearchPerformanceProfilingServiceImpl(profiler);
    }

    @Test
    @DisplayName("1. Profile execution stages, monotonic timing, and Server-Timing header generation")
    void testProfileLifecycleAndServerTiming() {
        SearchPerformanceProfiler.ProfileContext ctx = profiler.startProfile("CANDIDATE", "Senior Java Engineer", "corr_test_001");
        assertNotNull(ctx.getProfileId());
        assertEquals("CANDIDATE", ctx.getDomain());
        assertEquals("Senior Java Engineer", ctx.getQueryFingerprint());

        // Record stages
        profiler.recordStage(ctx, SearchExecutionStage.REQUEST_VALIDATION, 2_000_000L, "Validated query and filters");
        profiler.recordStage(ctx, SearchExecutionStage.DATABASE_QUERY, 15_000_000L, "Executed optimized batch query");
        profiler.recordStage(ctx, SearchExecutionStage.RESULT_ENRICHMENT, 5_000_000L, "Enriched profiles and skills");
        profiler.recordStage(ctx, SearchExecutionStage.RANKING_AND_SCORING, 3_000_000L, "Computed candidate relevance score");

        SearchPerformanceProfileDto profile = profiler.completeProfile(ctx, 25, null);
        assertNotNull(profile);
        assertTrue(profile.getTotalDurationMs() >= 0.0);
        assertEquals(4, profile.getStageTimings().size());

        // Check dependency breakdown
        Map<String, Double> breakdown = profile.getDependencyBreakdown();
        assertNotNull(breakdown);
        assertEquals(15.0, breakdown.get("databaseMs"));
        assertEquals(5.0, breakdown.get("enrichmentMs"));
        assertEquals(3.0, breakdown.get("rankingMs"));

        // Check W3C Server-Timing header
        String serverTiming = profile.getServerTimingHeader();
        assertNotNull(serverTiming);
        assertTrue(serverTiming.contains("db;dur=15.0"));
        assertTrue(serverTiming.contains("enrich;dur=5.0"));
        assertTrue(serverTiming.contains("rank;dur=3.0"));
        assertTrue(serverTiming.contains("total;dur="));
    }

    @Test
    @DisplayName("2. Slow query detection, threshold alarming, and reason identification")
    void testSlowQueryDetection() {
        // Configure threshold to 50ms for testing
        profiler.updateConfig(SearchProfilingConfigDto.builder()
                .profilingEnabled(true)
                .samplingRate(1.0)
                .slowQueryThresholdMs(50L)
                .maxAstDepth(5)
                .maxTerms(30)
                .serverTimingHeaderEnabled(true)
                .build());

        SearchPerformanceProfiler.ProfileContext ctx = profiler.startProfile("JOB", "SELECT * FROM jobs", "corr_slow_001");
        // Simulate slow database query (75ms)
        profiler.recordStage(ctx, SearchExecutionStage.DATABASE_QUERY, 75_000_000L, "Full table scan on jobs");

        SearchPerformanceProfileDto profile = profiler.completeProfile(ctx, 100, null);
        assertNotNull(profile);
        assertTrue(profile.isSlowOperationDetected(), "Query >= 50ms must be flagged as slow");
        assertNotNull(profile.getSlowReason());
        assertTrue(profile.getSlowReason().contains("PostgreSQL query execution latency"));

        List<SearchPerformanceProfileDto> slowQueries = profiler.getRecentSlowQueries(10);
        assertFalse(slowQueries.isEmpty());
        assertEquals(profile.getProfileId(), slowQueries.get(0).getProfileId());
    }

    @Test
    @DisplayName("3. Latency distribution percentiles (p50, p75, p90, p95, p99, max, avg)")
    void testLatencyPercentilesCalculation() {
        // Run 20 simulated search profiles with varied durations
        for (int i = 1; i <= 20; i++) {
            SearchPerformanceProfiler.ProfileContext ctx = profiler.startProfile("PEOPLE", "query_" + i, "corr_" + i);
            long simDurationNanos = (long) i * 5_000_000L; // 5ms, 10ms, ... 100ms
            profiler.recordStage(ctx, SearchExecutionStage.DATABASE_QUERY, simDurationNanos, "DB Query");
            profiler.completeProfile(ctx, i * 2, null);
        }

        SearchLatencyMetricsSummaryDto summary = profilingService.getPerformanceOverview();
        assertNotNull(summary);
        assertEquals(20, summary.getTotalRequests());
        assertTrue(summary.getP50Ms() > 0.0);
        assertTrue(summary.getP95Ms() >= summary.getP50Ms());
        assertTrue(summary.getP99Ms() >= summary.getP95Ms());
        assertTrue(summary.getMaxMs() >= summary.getP99Ms());
        assertTrue(summary.getAvgMs() > 0.0);

        Map<String, Map<String, Double>> depPercentiles = summary.getDependencyPercentiles();
        assertNotNull(depPercentiles);
        assertTrue(depPercentiles.containsKey("databaseMs"));
        assertTrue(depPercentiles.get("databaseMs").get("p95") > 0.0);
    }

    @Test
    @DisplayName("4. Query complexity analysis, AST depth, wildcard safeguards, and pathological query detection")
    void testQueryComplexityAnalysis() {
        // Simple benign query
        QueryComplexityAnalysisDto benign = profilingService.analyzeQueryComplexity("Java Spring Boot Developer");
        assertFalse(benign.isPathological());
        assertEquals(4, benign.getTermCount());
        assertEquals(1, benign.getMaxAstDepth());
        assertEquals(0, benign.getWildcardCount());

        // Pathological query with excessive boolean depth and wildcards
        String pathologicalQuery = "((((((skills:Java* OR skills:Spring*) AND (location:*gal* OR location:*bad*)) AND (role:Lead* OR role:Architect*)))))";
        QueryComplexityAnalysisDto complex = profilingService.analyzeQueryComplexity(pathologicalQuery);
        assertTrue(complex.isPathological(), "Deeply nested query with wildcards must be flagged pathological");
        assertTrue(complex.getMaxAstDepth() > 5);
        assertTrue(complex.getWildcardCount() >= 5);
        assertNotNull(complex.getWarningMessage());
    }

    @Test
    @DisplayName("5. Active optimization findings and repeatable benchmark executions")
    void testOptimizationFindingsAndBenchmarks() {
        List<OptimizationFindingDto> findings = profilingService.getOptimizationFindings();
        assertNotNull(findings);
        assertFalse(findings.isEmpty());

        // Verify N+1 candidate profile optimization finding
        boolean hasNPlusOne = findings.stream().anyMatch(f -> "OPT-81-01".equals(f.getFindingId()) && "CRITICAL".equals(f.getSeverity()));
        assertTrue(hasNPlusOne, "Must contain OPT-81-01 N+1 profile loading optimization");

        // Verify repeatable benchmark results
        List<SearchBenchmarkResultDto> benchmarks = profilingService.runSearchBenchmarks();
        assertNotNull(benchmarks);
        assertEquals(4, benchmarks.size());

        SearchBenchmarkResultDto peopleBenchmark = benchmarks.get(0);
        assertEquals("Candidate People Search (Page Size 20)", peopleBenchmark.getWorkloadName());
        assertEquals(41, peopleBenchmark.getDbQueriesBefore());
        assertEquals(3, peopleBenchmark.getDbQueriesAfter());
        assertTrue(peopleBenchmark.getImprovementPercentage() > 70.0);
        assertEquals("OPTIMIZED", peopleBenchmark.getStatus());
    }
}

