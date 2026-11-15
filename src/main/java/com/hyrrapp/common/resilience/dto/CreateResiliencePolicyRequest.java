package com.hyrrapp.common.resilience.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateResiliencePolicyRequest {
    @NotBlank
    private String policyId;
    @NotBlank
    private String dependencyId;
    private String operationCategory;
    @NotNull
    private Integer connectTimeoutMs;
    @NotNull
    private Integer responseTimeoutMs;
    @NotNull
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

