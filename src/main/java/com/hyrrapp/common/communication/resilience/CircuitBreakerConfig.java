package com.hyrrapp.common.communication.resilience;

import lombok.Builder;
import lombok.Getter;

import java.time.Duration;

/**
 * Immutable configuration for an internal service circuit breaker (Module 06).
 */
@Getter
@Builder
public class CircuitBreakerConfig {

    public static final int DEFAULT_FAILURE_THRESHOLD = 5;
    public static final Duration DEFAULT_OPEN_DURATION = Duration.ofSeconds(10);
    public static final int DEFAULT_HALF_OPEN_PERMITS = 3;
    public static final Duration DEFAULT_SLOW_CALL_THRESHOLD = Duration.ofSeconds(3);

    @Builder.Default
    private final int failureThreshold = DEFAULT_FAILURE_THRESHOLD;

    @Builder.Default
    private final Duration openDuration = DEFAULT_OPEN_DURATION;

    @Builder.Default
    private final int halfOpenPermits = DEFAULT_HALF_OPEN_PERMITS;

    @Builder.Default
    private final Duration slowCallThreshold = DEFAULT_SLOW_CALL_THRESHOLD;

    @Builder.Default
    private final java.util.function.Predicate<Throwable> recordFailurePredicate = null;

    public static CircuitBreakerConfig defaultConfig() {
        return CircuitBreakerConfig.builder().build();
    }
}
