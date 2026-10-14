package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.modules.featureflag.dto.*;

import java.time.Instant;
import java.util.List;

public interface FeatureAnalyticsService {

    FeatureAnalyticsSummaryResponse getSummary(Instant start, Instant end, String environmentKey, Long companyId);

    FeatureDetailAnalyticsResponse getFeatureAnalytics(Long featureId, Instant start, Instant end, String environmentKey);

    List<EvaluationTimeSeriesPointResponse> getTimeSeries(
            Instant start,
            Instant end,
            String granularity,
            String featureKey,
            String environmentKey,
            Long companyId
    );

    List<EnvironmentAnalyticsResponse> getEnvironmentAnalytics(Instant start, Instant end);

    RolloutAnalyticsResponse getRolloutAnalytics(Long rolloutId, Instant start, Instant end);

    DependencyFailureAnalyticsResponse getDependencyAnalytics(Instant start, Instant end, String environmentKey);

    EvaluationErrorAnalyticsResponse getErrorAnalytics(Instant start, Instant end, String environmentKey);

    List<EvaluationEventItemDto> getRecentEvents(String featureKey, String environmentKey, String outcome, Long companyId, int limit);

    List<TopFeatureMetricResponse> getTopFeatures(Instant start, Instant end, String environmentKey, Long companyId, int limit);

    EvaluationOperationalHealthResponse getOperationalHealth();

    int cleanupOldEvents(int retentionDays);
}
