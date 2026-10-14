package com.hyrrapp.modules.integration.resilience;

import com.hyrrapp.common.exception.BusinessException;
import lombok.Getter;

import java.time.Duration;

/**
 * Thrown when an outbound call is rejected because the target circuit breaker is OPEN.
 */
@Getter
public class CircuitBreakerOpenException extends BusinessException {

    private final String circuitKey;
    private final Duration remainingOpenDuration;

    public CircuitBreakerOpenException(String circuitKey, Duration remainingOpenDuration) {
        super(String.format("Circuit breaker '%s' is OPEN. Outbound calls are temporarily blocked to prevent cascading failure. Retry after %d seconds.",
                circuitKey, remainingOpenDuration != null ? remainingOpenDuration.toSeconds() : 30));
        this.circuitKey = circuitKey;
        this.remainingOpenDuration = remainingOpenDuration;
    }
}
