package com.hyrrapp.search.capacity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Operational capacity and scaling thresholds for HUSP search platform.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchCapacityThresholds {

    /**
     * Warning threshold for search queries per second (QPS) per application pod.
     */
    @Builder.Default
    private double warningQpsThreshold = 150.0;

    /**
     * Critical threshold for search queries per second (QPS) per application pod.
     */
    @Builder.Default
    private double criticalQpsThreshold = 300.0;

    /**
     * Warning threshold for p95 search latency in milliseconds.
     */
    @Builder.Default
    private long warningLatencyP95Ms = 250;

    /**
     * Critical threshold for p95 search latency in milliseconds.
     */
    @Builder.Default
    private long criticalLatencyP95Ms = 500;

    /**
     * Warning threshold for JVM heap usage ratio (0.0 - 1.0).
     */
    @Builder.Default
    private double warningHeapUsageRatio = 0.75;

    /**
     * Critical threshold for JVM heap usage ratio (0.0 - 1.0).
     */
    @Builder.Default
    private double criticalHeapUsageRatio = 0.85;

    /**
     * Warning threshold for bulkhead concurrency permit saturation ratio.
     */
    @Builder.Default
    private double warningBulkheadSaturationRatio = 0.80;

    /**
     * Critical threshold for bulkhead concurrency permit saturation ratio.
     */
    @Builder.Default
    private double criticalBulkheadSaturationRatio = 0.95;

    /**
     * Maximum recommended horizontal application instances before PostgreSQL connection pool saturation.
     * Calculation: Database max_connections (100) / Hikari pool per instance (10) = 10 instances.
     */
    @Builder.Default
    private int maxRecommendedInstances = 10;
}

