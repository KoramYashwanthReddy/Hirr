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
public class CapacityModelDto {

    private int activeWorkers;
    private double avgProcessingRatePerWorkerSec;
    private double totalTheoreticalCapacityPerSec;
    private double measuredArrivalRatePerSec;
    private double netProcessingRatePerSec;
    private long pendingQueueDepth;
    private long oldestQueuedAgeSeconds;
    private double estimatedQueueDrainTimeSeconds;
    private boolean backlogGrowing;
    private double cpuUtilizationPercent;
    private double memoryUtilizationPercent;
    private int activeDbConnections;
    private int maxDbConnections;
    private double dbPoolUtilizationPercent;
    private double redisLatencyMs;
    private Instant evaluatedAt;
}

