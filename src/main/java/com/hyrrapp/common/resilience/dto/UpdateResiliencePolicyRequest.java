package com.hyrrapp.common.resilience.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateResiliencePolicyRequest {
    private String operationCategory;
    private Integer connectTimeoutMs;
    private Integer responseTimeoutMs;
    private Integer overallDeadlineMs;
    private Boolean retryEnabled;
    private Integer maxAttempts;
    private Integer initialBackoffMs;
    private Integer maxBackoffMs;
    private Boolean circuitBreakerEnabled;
    private Double failureRateThreshold;
    private Integer slowCallThresholdMs;
    private Integer openDurationSeconds;
    private Integer halfOpenPermits;
    private Integer bulkheadMaxConcurrent;
    private String fallbackStrategy;
    private Boolean enabled;
    private String description;
}

