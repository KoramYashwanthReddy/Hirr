package com.hyrrapp.modules.integration.resilience;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Metric and status snapshot of a circuit breaker.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CircuitBreakerMetricsDto {
    private String key;
    private CircuitState state;
    private long totalCalls;
    private long successfulCalls;
    private long failedCalls;
    private long rejectedCalls;
    private int consecutiveFailures;
    private int halfOpenSuccesses;
    private Instant lastStateTransition;
    private Instant lastFailureTime;
    private Long remainingOpenSeconds;
}
