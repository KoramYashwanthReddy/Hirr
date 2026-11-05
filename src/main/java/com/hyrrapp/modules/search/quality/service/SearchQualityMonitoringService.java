package com.hyrrapp.modules.search.quality.service;

import com.hyrrapp.modules.search.quality.dto.SearchQualityDtos.*;

import java.util.List;

/**
 * Service interface for HUSP Module 82: Search Quality Monitoring and Continuous Evaluation.
 */
public interface SearchQualityMonitoringService {

    /**
     * Retrieves aggregated search quality KPIs and overall health signals.
     */
    SearchQualityOverviewDto getQualityOverview();

    /**
     * Retrieves Information Retrieval (IR) relevance metrics for a specific category or across all categories.
     */
    RelevanceMetricsDto getRelevanceMetrics(String category);

    /**
     * Retrieves IR relevance metrics across all categories for a dataset version.
     */
    List<RelevanceMetricsDto> getAllCategoryRelevanceMetrics(String datasetVersion);

    /**
     * Triggers continuous quality evaluation over a specified dataset version and verifies regressions.
     */
    ContinuousEvaluationResultDto runContinuousEvaluation(String datasetVersion);

    /**
     * Retrieves active and historical search quality regression alerts.
     */
    List<SearchQualityRegressionDto> getQualityRegressions(String status);

    /**
     * Evaluates ranking consistency and score stability over identical queries.
     */
    RankingConsistencyDto getRankingConsistency(String category);

    /**
     * Retrieves user search interaction, refinement, and recovery acceptance metrics.
     */
    SearchExperienceMetricsDto getSearchExperienceMetrics(String timeRange);

    /**
     * Asynchronously records a search outcome or user interaction event without blocking search execution.
     */
    void recordQualityEvent(SearchQualityEventDto event);

    /**
     * Retrieves historical continuous evaluation executions.
     */
    List<ContinuousEvaluationResultDto> getEvaluationHistory(int limit);

    /**
     * Retrieves available versioned evaluation datasets.
     */
    List<EvaluationDatasetDto> getEvaluationDatasets();
}

