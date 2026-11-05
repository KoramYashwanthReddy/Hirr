package com.hyrrapp.notification.capacity.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CapacityBenchmarkResultDto {

    private String benchmarkName;
    private int targetConcurrency;
    private int totalRequests;
    private int successfulRequests;
    private int failedRequests;
    private long durationMs;
    private double throughputRps;
    private double p50LatencyMs;
    private double p95LatencyMs;
    private double p99LatencyMs;
    private double errorRatePercent;
    private double peakHeapUsedMb;
    private Instant timestamp;
}

