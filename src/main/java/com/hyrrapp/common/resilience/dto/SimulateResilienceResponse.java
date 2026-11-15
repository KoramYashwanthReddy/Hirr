package com.hyrrapp.common.resilience.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SimulateResilienceResponse {
    private String policyId;
    private String dependencyId;
    private String scenario;
    private String outcome; // SUCCESS, DEGRADED_FALLBACK, FAST_FAILED, TIMEOUT_EXCEEDED, CIRCUIT_REJECTED
    private Long executionDurationMs;
    private Integer attemptsExecuted;
    private String circuitStateAfter;
    private String fallbackApplied;
    private String failureClassification;
    private String message;
    private String correlationId;
    private OffsetDateTime timestamp;
}

