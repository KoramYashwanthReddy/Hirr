package com.hyrrapp.common.observability.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ObservabilityMetricsSummaryDto {
    private Instant timestamp;
    private long httpRequestsTotal;
    private long httpErrorsTotal;
    private double errorRatePercent;
    private double p95LatencyMs;
    private long jvmHeapUsedBytes;
    private long jvmHeapMaxBytes;
    private double jvmHeapUsedPercent;
    private int jvmThreadCount;
    private int dbActiveConnections;
    private int dbMaxConnections;
    private double dbPoolUtilizationPercent;
    private long redisOperationsTotal;
    private boolean redisFallbackActive;
    private long outboxEventsLag;
    private int activeAlertsCount;
}

