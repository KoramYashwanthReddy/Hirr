package com.hyrrapp.modules.recommendation.event.service;

import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.recommendation.event.RecommendationFeedbackEvent;
import com.hyrrapp.modules.recommendation.event.dto.RecommendationEventMetricsDto;
import com.hyrrapp.modules.recommendation.event.dto.RecommendationEventProcessingResult;
import com.hyrrapp.modules.recommendation.event.dto.TriggerRecommendationRefreshRequest;

/**
 * Service contract for Module 27: Event-Driven Recommendation Updates & Domain Event Integration.
 * Orchestrates event deduplication, business-to-recommendation dependency mapping,
 * targeted Redis cache invalidations, and candidate matching reconciliations.
 */
public interface RecommendationEventUpdateService {

    /**
     * Consumes an internal DomainEvent, maps affected recommendation populations,
     * evicts stale caches, and synchronizes matching state.
     */
    RecommendationEventProcessingResult processDomainEvent(DomainEvent event);

    /**
     * Handles recommendation feedback and dismissal events.
     */
    RecommendationEventProcessingResult processFeedbackEvent(RecommendationFeedbackEvent event);

    /**
     * Manually triggers or schedules a targeted recommendation refresh for an authorized scope.
     */
    RecommendationEventProcessingResult triggerManualRefresh(TriggerRecommendationRefreshRequest request);

    /**
     * Verifies if a domain event has already been processed to prevent duplicate side effects.
     */
    boolean isEventProcessed(String eventId);

    /**
     * Retrieves live operational observability metrics.
     */
    RecommendationEventMetricsDto getMetrics();

    /**
     * Resets operational metrics counters (for testing and administrative maintenance).
     */
    void resetMetrics();
}
