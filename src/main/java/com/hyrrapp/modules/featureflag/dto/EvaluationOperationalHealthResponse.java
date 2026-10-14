package com.hyrrapp.modules.featureflag.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluationOperationalHealthResponse {

    private String status;
    private int bufferQueueSize;
    private int bufferQueueCapacity;
    private long droppedEventsCount;
    private long totalEvaluationsRecorded;
    private long totalErrorsRecorded;
    private double averageLatencyMs;
    private Instant lastFlushTimestamp;
    private boolean metricsEnabled;
}
