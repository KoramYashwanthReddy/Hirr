package com.hyrrapp.common.performance.service;

import com.hyrrapp.common.performance.dto.*;

import java.util.List;

public interface SupportPerformanceOptimizationService {
    PerformanceCatalogDto getCatalog();
    PerformanceDashboardSummaryDto getDashboardSummary();
    List<PerformanceSloDto> listSlos();
    PerformanceSloDto getSlo(String sloId);
    PerformanceSloDto createSlo(CreatePerformanceSloRequest request, String actor);
    PerformanceSloDto updateSlo(String sloId, UpdatePerformanceSloRequest request, String actor);
    List<BenchmarkResultDto> listBenchmarks();
    BenchmarkResultDto runBenchmark(RunBenchmarkRequest request, String actor);
    ConcurrencyExecutionResultDto executeConcurrentQuotaConsumption(SimulateConcurrencyRequest request, String actor);
    List<ConcurrencyLockDto> listConcurrencyLocks();
}

