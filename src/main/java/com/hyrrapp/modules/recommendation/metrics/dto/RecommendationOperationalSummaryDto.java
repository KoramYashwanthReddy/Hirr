package com.hyrrapp.modules.recommendation.metrics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Enterprise Operational Telemetry Summary DTO (Module 39).
 * Summarizes application throughput, cache efficiency, error rates,
 * background task queue depths, and circuit breaker health for authorized SRE operators.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecommendationOperationalSummaryDto {

    private LocalDateTime timestamp;
    private String subsystem;
    private String operationalStatus;

    // API & Engine Metrics
    private double totalRequests;
    private Map<String, Double> requestsByCategory;
    private double totalErrors;
    private Map<String, Double> emptyResultsByCategory;

    // Cache Telemetry
    private double cacheHitsTotal;
    private double cacheMissesTotal;
    private double cacheHitRatio;
    private double cacheErrorsTotal;
    private double fallbackInvocationsTotal;
    private double redisCommandFailuresTotal;

    // Background Processing Telemetry
    private double tasksQueuedTotal;
    private double tasksCompletedTotal;
    private double tasksFailedTotal;
    private int currentPendingTasks;

    // Resilience & Circuit Breaker Telemetry
    private int circuitBreakerStateCode; // 0 = CLOSED/HEALTHY, 1 = HALF_OPEN, 2 = OPEN/DEGRADED
    private String circuitBreakerStateName;
    private Map<String, String> circuitBreakerStates;

    // Database Indicators
    private double slowQueriesTotal;
}
