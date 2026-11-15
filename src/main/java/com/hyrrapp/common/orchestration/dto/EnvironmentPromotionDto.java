package com.hyrrapp.common.orchestration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnvironmentPromotionDto {
    private String promotionId;
    private String artifactId;
    private String imageDigest;
    private String sourceEnvironment;
    private String targetEnvironment;
    private String promotionStrategy;
    private String initiatedBy;
    private String approvedBy;
    private String approvedAt;
    private String status;
    private String previousImageDigest;
    private Boolean verificationPassed;
    private String failureReason;
    private String correlationId;
    private String createdAt;
    private String completedAt;
}

