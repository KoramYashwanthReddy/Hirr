package com.hyrrapp.search.reliability;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Externalized configuration properties for HUSP search resilience, circuit breaking,
 * bounded retries, and bulkhead concurrency controls (Module 48).
 */
@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.search.resilience")
public class SearchResilienceProperties {

    private RetryProperties retry = new RetryProperties();
    private CircuitBreakerProperties circuitBreaker = new CircuitBreakerProperties();
    private BulkheadProperties bulkhead = new BulkheadProperties();

    @Data
    public static class RetryProperties {
        private boolean enabled = true;
        private int maxAttempts = 3;
        private long initialBackoffMs = 50L;
        private long maxBackoffMs = 500L;
        private double backoffMultiplier = 2.0;
        private double jitterFactor = 0.25;
        private long totalBudgetMs = 2000L;

        public BoundedRetryPolicy toPolicy() {
            return BoundedRetryPolicy.builder()
                    .maxAttempts(maxAttempts)
                    .initialBackoffMs(initialBackoffMs)
                    .maxBackoffMs(maxBackoffMs)
                    .backoffMultiplier(backoffMultiplier)
                    .jitterFactor(jitterFactor)
                    .totalBudgetMs(totalBudgetMs)
                    .build();
        }
    }

    @Data
    public static class CircuitBreakerProperties {
        private boolean enabled = true;
        private int consecutiveFailureThreshold = 5;
        private double failureRateThresholdPercentage = 50.0;
        private int minimumCalls = 5;
        private long resetTimeoutMs = 10000L;
        private int halfOpenPermittedCalls = 3;
    }

    @Data
    public static class BulkheadProperties {
        private boolean enabled = true;
        private int maxConcurrentCalls = 50;
        private long acquireTimeoutMs = 100L;
    }
}

