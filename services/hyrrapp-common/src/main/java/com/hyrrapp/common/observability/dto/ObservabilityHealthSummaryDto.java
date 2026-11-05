package com.hyrrapp.common.observability.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ObservabilityHealthSummaryDto {
    private String status; // UP, DOWN, DEGRADED
    private Instant timestamp;
    private String databaseStatus;
    private String cacheSubsystem;
    private String tracingStatus;
    private String traceExporter;
    private double traceSampleRate;
    private int inMemorySpansCount;
    private int activeAlertsCount;
    private int totalAlertRulesCount;
    private Map<String, Object> details;
}

