package com.hyrrapp.common.release.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeploymentExecutionDto {
    private Long id;
    private String deploymentId;
    private String releaseId;
    private String targetEnvironment;
    private String strategy;
    private String status;
    private String healthCheckStatus;
    private String smokeTestStatus;
    private Long durationMs;
    private String deployedBy;
    private OffsetDateTime startedAt;
    private OffsetDateTime completedAt;
    private String executionLogs;
}

