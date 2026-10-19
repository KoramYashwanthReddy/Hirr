package com.hyrrapp.modules.recommendation.cache.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Operational telemetry DTO capturing cache hit/miss ratios, latencies,
 * stampede lock contention, and Redis error metrics.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecommendationCacheMetricsDto {

    private long totalRequests;
    private long totalHits;
    private long totalMisses;
    private double hitRatioPercent;

    private long totalWrites;
    private long totalEvictions;
    private long totalRedisErrors;

    private long totalStampedeLocksAcquired;
    private long totalStampedeLocksContended;

    private double averageReadLatencyMs;
    private double averageWriteLatencyMs;

    private Map<String, Long> categoryHits;
    private Map<String, Long> categoryMisses;
    private Map<String, Long> categoryWrites;

    private LocalDateTime recordedAt;
}
