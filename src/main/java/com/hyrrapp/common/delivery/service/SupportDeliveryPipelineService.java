package com.hyrrapp.common.delivery.service;

import com.hyrrapp.common.delivery.dto.*;

import java.util.List;

public interface SupportDeliveryPipelineService {
    DeliveryCatalogDto getCatalog();
    DeliveryDashboardSummaryDto getDashboardSummary();
    List<DeliveryPipelineDto> listPipelines();
    DeliveryPipelineDto getPipeline(String pipelineId);
    DeliveryPipelineDto createPipeline(CreatePipelineRequest request, String actor);
    DeliveryPipelineDto updatePipeline(String pipelineId, UpdatePipelineRequest request, String actor);
    List<BuildArtifactDto> listArtifacts();
    BuildArtifactDto registerArtifact(RegisterArtifactRequest request);
    List<DeploymentExecutionDto> listDeployments();
    DeploymentExecutionDto triggerDeployment(TriggerDeploymentRequest request, String actor);
    DeploymentExecutionDto approveDeployment(String deploymentId, ApproveDeploymentRequest request, String approver);
    DeploymentExecutionDto triggerRollback(TriggerRollbackRequest request, String actor);
    List<DeploymentVerificationDto> listVerifications(String deploymentId);
}

