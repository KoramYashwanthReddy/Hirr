package com.hyrrapp.modules.search.performance.service;

import com.hyrrapp.modules.search.performance.dto.SearchPerformanceDtos.*;

import java.util.List;
import java.util.Map;

public interface SearchPerformanceProfilingService {

    SearchLatencyMetricsSummaryDto getPerformanceOverview();

    Map<String, Map<String, Double>> getDependencyBreakdown();

    List<SearchPerformanceProfileDto> getSlowQueries(int limit);

    QueryComplexityAnalysisDto analyzeQueryComplexity(String query);

    List<OptimizationFindingDto> getOptimizationFindings();

    List<SearchBenchmarkResultDto> runSearchBenchmarks();

    SearchProfilingConfigDto getConfig();

    SearchProfilingConfigDto updateConfig(SearchProfilingConfigDto config);
}

