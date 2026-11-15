package com.hyrrapp.common.delivery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeploymentExecutionDto {
    private String deploymentId;
    private String pipelineId;
    private String artifactId;
    private String targetEnvironment;
    private String status;
    private String initiatedBy;
    private String approvedBy;
    private String approvedAt;
    private String startedAt;
    private String completedAt;
    private Long durationMs;
    private String rollbackTargetArtifactId;
    private String failureReason;
    private String correlationId;
    private String createdAt;
}

