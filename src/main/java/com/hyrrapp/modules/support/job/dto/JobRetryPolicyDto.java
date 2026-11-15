package com.hyrrapp.modules.support.job.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobRetryPolicyDto {
    private String policyId;
    private String name;
    private Integer maxAttempts;
    private Long initialDelaySeconds;
    private Double backoffMultiplier;
    private Long maxDelaySeconds;
    private Double jitterPercent;
    private List<String> retryableErrorCategories;
    private String status;
    private Integer version;
    private String description;
    private Instant createdAt;
    private Instant updatedAt;
    private String createdBy;
    private String updatedBy;
}

