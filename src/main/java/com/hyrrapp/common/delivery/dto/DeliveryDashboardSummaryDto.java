package com.hyrrapp.common.delivery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeliveryDashboardSummaryDto {
    private Long totalPipelines;
    private Long activePipelines;
    private Long totalArtifacts;
    private Long recentDeploymentsCount;
    private Double deploymentSuccessRate;
    private Double averageDeploymentDurationSeconds;
    private String lastDeploymentTime;
    private String lastRollbackTime;
    private String stagingStatus;
    private String productionStatus;
    private List<DeploymentExecutionDto> recentDeployments;
    private List<BuildArtifactDto> recentArtifacts;
}

