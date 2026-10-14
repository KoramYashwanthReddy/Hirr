package com.hyrrapp.modules.integration.resilience;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Duration;

/**
 * Configuration options for an integration circuit breaker.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CircuitBreakerConfig {

    @Builder.Default
    private int failureThreshold = 5;

    @Builder.Default
    private Duration openDuration = Duration.ofSeconds(30);

    @Builder.Default
    private int halfOpenPermits = 3;

    @Builder.Default
    private Duration slidingWindowDuration = Duration.ofMinutes(1);

    public static CircuitBreakerConfig defaultConfig() {
        return CircuitBreakerConfig.builder().build();
    }
}
