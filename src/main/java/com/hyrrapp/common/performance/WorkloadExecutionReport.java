package com.hyrrapp.common.performance;

import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

/**
 * Encapsulates measured performance results, percentiles, error rates, and resource utilization (Module 55).
 */
@Value
@Builder
public class WorkloadExecutionReport {

    String workloadName;
    WorkloadProfileType profileType;
    UserJourneyType journeyType;
    int concurrency;
    int totalOperations;
    int successfulOperations;
    int failedOperations;
    int timeoutCount;
    double durationSeconds;
    double throughputRps;
    double p50LatencyMs;
    double p90LatencyMs;
    double p95LatencyMs;
    double p99LatencyMs;
    double maxLatencyMs;
    double errorRatePercent;
    double timeoutRatePercent;
    long heapMemoryUsedBeforeMb;
    long heapMemoryUsedAfterMb;
    boolean meetsSloThreshold;
    boolean stopConditionTriggered;
    String stopReason;
    LocalDateTime executedAt;

    /**
     * Invariant check verifying sorted percentile progression:
     * P50 <= P90 <= P95 <= P99 <= Max
     */
    public boolean isPercentileMonotonic() {
        return p50LatencyMs <= p90LatencyMs
                && p90LatencyMs <= p95LatencyMs
                && p95LatencyMs <= p99LatencyMs
                && p99LatencyMs <= maxLatencyMs;
    }
}
