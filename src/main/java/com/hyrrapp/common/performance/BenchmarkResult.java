package com.hyrrapp.common.performance;

import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

/**
 * Encapsulates measured performance benchmark statistics and SLO percentile latencies (Module 49).
 */
@Value
@Builder
public class BenchmarkResult {
    String workloadName;
    String description;
    int concurrency;
    int totalOperations;
    double durationSeconds;
    double throughputOpsPerSec;
    double p50LatencyMs;
    double p90LatencyMs;
    double p95LatencyMs;
    double p99LatencyMs;
    double errorRatePercent;
    boolean meetsSloThreshold;
    LocalDateTime executedAt;
}
