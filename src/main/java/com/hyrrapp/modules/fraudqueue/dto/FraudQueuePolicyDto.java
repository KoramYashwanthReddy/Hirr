package com.hyrrapp.modules.fraudqueue.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FraudQueuePolicyDto {
    private Long id;
    private String policyCode;
    private String policyName;
    private String description;
    private Integer minRiskScoreThreshold;
    private Boolean requireDualControlEnforcement;
    private Boolean autoCaseCreationEnabled;
    private String priorityLevel;
    private Integer slaHours;
    private Boolean active;
    private LocalDateTime createdAt;
}

