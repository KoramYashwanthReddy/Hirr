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
public class ResiliencePolicyDto {
    private String policyId;
    private String dependencyId;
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
    private String createdBy;
    private String updatedBy;
    private OffsetDateTime updatedAt;
}

