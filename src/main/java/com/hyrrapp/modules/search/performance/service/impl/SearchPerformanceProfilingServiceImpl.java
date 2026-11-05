package com.hyrrapp.modules.search.performance.service.impl;

import com.hyrrapp.modules.search.performance.dto.SearchPerformanceDtos.*;
import com.hyrrapp.modules.search.performance.profiler.SearchPerformanceProfiler;
import com.hyrrapp.modules.search.performance.service.SearchPerformanceProfilingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class SearchPerformanceProfilingServiceImpl implements SearchPerformanceProfilingService {

    private final SearchPerformanceProfiler profiler;

    @Override
    public SearchLatencyMetricsSummaryDto getPerformanceOverview() {
        return profiler.getMetricsSummary();
    }

    @Override
    public Map<String, Map<String, Double>> getDependencyBreakdown() {
        return profiler.getMetricsSummary().getDependencyPercentiles();
    }

    @Override
    public List<SearchPerformanceProfileDto> getSlowQueries(int limit) {
        return profiler.getRecentSlowQueries(limit);
    }

    @Override
    public QueryComplexityAnalysisDto analyzeQueryComplexity(String query) {
        return profiler.analyzeComplexity(query);
    }

    @Override
    public List<OptimizationFindingDto> getOptimizationFindings() {
        return profiler.getActiveOptimizationFindings();
    }

    @Override
    public List<SearchBenchmarkResultDto> runSearchBenchmarks() {
        log.info("Executing comprehensive search performance benchmarks across baseline and optimized workloads");
        return profiler.runBenchmarks();
    }

    @Override
    public SearchProfilingConfigDto getConfig() {
        return profiler.getConfig();
    }

    @Override
    public SearchProfilingConfigDto updateConfig(SearchProfilingConfigDto config) {
        profiler.updateConfig(config);
        return profiler.getConfig();
    }
}

