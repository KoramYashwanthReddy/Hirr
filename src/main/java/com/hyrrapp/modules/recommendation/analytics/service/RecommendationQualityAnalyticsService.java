package com.hyrrapp.modules.recommendation.analytics.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.analytics.dto.*;
import com.hyrrapp.modules.recommendation.analytics.entity.RecommendationMetricSnapshot;
import com.hyrrapp.modules.recommendation.analytics.model.MetricTimeWindow;

import java.time.LocalDate;
import java.util.List;

/**
 * Service contract for Module 24: Recommendation Quality Evaluation & Performance Analytics.
 * Evaluates recommendation relevance, user engagement, downstream outcomes, offline/online ranking metrics,
 * diversity, freshness, latency percentiles, and cache reliability.
 */
public interface RecommendationQualityAnalyticsService {

    /**
     * Retrieves high-level executive overview metrics across exposure, engagement, quality, and performance.
     */
    RecommendationMetricsSummaryDto getOverviewMetrics(UserPrincipal principal, RecommendationAnalyticsFilterDto filter);

    /**
     * Retrieves detailed user engagement metrics (CTR, save rate, dismissal rate, application start/completion).
     */
    EngagementMetricsDto getEngagementMetrics(UserPrincipal principal, RecommendationAnalyticsFilterDto filter);

    /**
     * Retrieves downstream outcome metrics (attributed applications, interviews, hires, and recruiter action completions).
     */
    OutcomeMetricsDto getOutcomeMetrics(UserPrincipal principal, RecommendationAnalyticsFilterDto filter);

    /**
     * Calculates offline and online recommendation quality evaluation metrics:
     * Precision@K, Mean Reciprocal Rank (MRR), NDCG@K, Catalog Coverage, Diversity, and Freshness.
     */
    QualityEvaluationMetricsDto getQualityEvaluationMetrics(UserPrincipal principal, RecommendationAnalyticsFilterDto filter);

    /**
     * Measures system performance, latency percentiles (P50/P95/P99), error rates, and Redis cache hit/miss rates.
     */
    PerformanceReliabilityMetricsDto getPerformanceReliabilityMetrics(UserPrincipal principal, RecommendationAnalyticsFilterDto filter);

    /**
     * Observational comparison between two ranking configuration versions.
     */
    RankingVersionComparisonDto compareRankingVersions(
            UserPrincipal principal,
            String baselineVersion,
            String candidateVersion,
            MetricTimeWindow timeWindow
    );

    /**
     * Retrieves the authoritative metric catalog with definitions, formulas, data sources, and limitations.
     */
    List<MetricDefinitionDto> getMetricCatalog();

    /**
     * Retrieves tenant-isolated recommendation metrics for a specific company (for Company Owners/Admins).
     */
    CompanyRecommendationMetricsDto getCompanyRecommendationMetrics(
            UserPrincipal principal,
            Long companyId,
            RecommendationAnalyticsFilterDto filter
    );

    /**
     * Aggregates and records a daily metric snapshot into durable storage for fast historical trending.
     */
    RecommendationMetricSnapshot captureDailySnapshot(
            UserPrincipal principal,
            LocalDate snapshotDate,
            String category,
            Long companyId,
            String rankingVersion
    );

    /**
     * Evicts cached analytics results across scopes.
     */
    void evictAnalyticsCache(String scope);
}
