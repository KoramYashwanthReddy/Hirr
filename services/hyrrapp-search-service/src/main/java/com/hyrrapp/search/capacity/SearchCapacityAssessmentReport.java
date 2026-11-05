package com.hyrrapp.search.capacity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

/**
 * Diagnostic assessment report capturing runtime capacity telemetry,
 * saturation metrics, and horizontal scaling readiness for HUSP.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchCapacityAssessmentReport {

    private long jvmTotalMemoryBytes;
    private long jvmFreeMemoryBytes;
    private long jvmUsedMemoryBytes;
    private long jvmMaxMemoryBytes;
    private double jvmHeapUsageRatio;

    private int activeThreadCount;
    private int peakThreadCount;

    private int bulkheadAvailablePermits;
    private int bulkheadMaxPermits;
    private double bulkheadSaturationRatio;

    private int kafkaIngestionConcurrency;
    private int maxRecommendedInstances;

    private SearchCapacityStatus overallStatus;
    private List<String> identifiedBottlenecks;
    private List<String> scalingRecommendations;
    private Instant evaluatedAt;
}

