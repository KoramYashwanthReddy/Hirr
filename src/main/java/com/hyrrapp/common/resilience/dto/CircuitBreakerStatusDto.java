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
public class CircuitBreakerStatusDto {
    private String dependencyId;
    private String state;
    private Integer consecutiveFailures;
    private Long totalCalls;
    private Long successfulCalls;
    private Long failedCalls;
    private Long rejectedCalls;
    private Double failureRatePct;
    private Integer availableBulkheadPermits;
    private Integer maxBulkheadPermits;
    private OffsetDateTime lastStateTransitionAt;
    private OffsetDateTime lastFailureAt;
    private OffsetDateTime lastSuccessAt;
    private String overrideState;
    private String overrideReason;
}

