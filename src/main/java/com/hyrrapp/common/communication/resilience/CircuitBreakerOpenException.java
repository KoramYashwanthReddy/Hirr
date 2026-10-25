package com.hyrrapp.common.communication.resilience;

import lombok.Getter;

import java.time.Duration;

/**
 * Thrown when an internal HTTP request is rejected because the circuit breaker for the target service is OPEN.
 */
@Getter
public class CircuitBreakerOpenException extends RuntimeException {

    private final String targetService;
    private final Duration remainingOpenDuration;

    public CircuitBreakerOpenException(String targetService, Duration remainingOpenDuration) {
        super(String.format("Circuit breaker for target service '%s' is OPEN. Fast-failing request (retry in %ds)",
                targetService, remainingOpenDuration != null ? remainingOpenDuration.toSeconds() : 0));
        this.targetService = targetService;
        this.remainingOpenDuration = remainingOpenDuration;
    }

    public Duration getRemainingDuration() {
        return remainingOpenDuration;
    }
}
