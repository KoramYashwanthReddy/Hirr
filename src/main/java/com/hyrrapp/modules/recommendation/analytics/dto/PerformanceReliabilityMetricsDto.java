package com.hyrrapp.modules.recommendation.analytics.dto;

import com.hyrrapp.modules.recommendation.analytics.model.SampleStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * System performance, API response latency, Redis cache efficiency, and error rates.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PerformanceReliabilityMetricsDto {

    private long totalApiRequests;
    private double throughputRps;

    // Latency Percentiles (ms)
    private double p50LatencyMs;
    private double p95LatencyMs;
    private double p99LatencyMs;
    private double avgLatencyMs;

    // Reliability & Errors
    private long totalErrors;
    private double errorRate;          // %
    private long timeoutCount;
    private double generationFailureRate;

    // Redis Cache Efficiency
    private long cacheHits;
    private long cacheMisses;
    private double cacheHitRate;       // %
    private double cacheMissRate;      // %

    // Latency by Category
    private Map<String, Double> categoryAvgLatencyMsMap;

    private SampleStatus sampleStatus;
    private String healthStatus;       // HEALTHY, DEGRADED, CRITICAL
}
