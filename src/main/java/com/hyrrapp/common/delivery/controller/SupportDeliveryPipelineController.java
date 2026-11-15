package com.hyrrapp.common.delivery.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.delivery.dto.*;
import com.hyrrapp.common.delivery.service.SupportDeliveryPipelineService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Enterprise Automated CI/CD Pipelines & Independent Service Deployment Controller (Module 111).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/support/delivery")
@RequiredArgsConstructor
public class SupportDeliveryPipelineController {

    private final SupportDeliveryPipelineService deliveryService;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewDeliveryDashboard()")
    public ResponseEntity<ApiResponse<DeliveryCatalogDto>> getCatalog(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested delivery pipeline catalog",
                principal != null ? principal.getUsername() : "system");
        DeliveryCatalogDto catalog = deliveryService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Delivery pipeline catalog retrieved", catalog));
    }

    @GetMapping("/dashboard/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewDeliveryDashboard()")
    public ResponseEntity<ApiResponse<DeliveryDashboardSummaryDto>> getDashboardSummary(
            @AuthenticationPrincipal UserPrincipal principal) {
        DeliveryDashboardSummaryDto summary = deliveryService.getDashboardSummary();
        return ResponseEntity.ok(ApiResponse.success("Delivery dashboard summary retrieved", summary));
    }

    @GetMapping("/pipelines")
    @PreAuthorize("@supportSecurityEvaluator.canViewDeliveryDashboard()")
    public ResponseEntity<ApiResponse<List<DeliveryPipelineDto>>> listPipelines() {
        List<DeliveryPipelineDto> pipelines = deliveryService.listPipelines();
        return ResponseEntity.ok(ApiResponse.success("Delivery pipelines retrieved", pipelines));
    }

    @GetMapping("/pipelines/{pipelineId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewDeliveryDashboard()")
    public ResponseEntity<ApiResponse<DeliveryPipelineDto>> getPipeline(@PathVariable String pipelineId) {
        DeliveryPipelineDto pipeline = deliveryService.getPipeline(pipelineId);
        return ResponseEntity.ok(ApiResponse.success("Delivery pipeline retrieved", pipeline));
    }

    @PostMapping("/pipelines")
    @PreAuthorize("@supportSecurityEvaluator.canManagePipelines()")
    public ResponseEntity<ApiResponse<DeliveryPipelineDto>> createPipeline(
            @Valid @RequestBody CreatePipelineRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        DeliveryPipelineDto created = deliveryService.createPipeline(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Delivery pipeline created successfully", created));
    }

    @PutMapping("/pipelines/{pipelineId}")
    @PreAuthorize("@supportSecurityEvaluator.canManagePipelines()")
    public ResponseEntity<ApiResponse<DeliveryPipelineDto>> updatePipeline(
            @PathVariable String pipelineId,
            @Valid @RequestBody UpdatePipelineRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        DeliveryPipelineDto updated = deliveryService.updatePipeline(pipelineId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Delivery pipeline updated successfully", updated));
    }

    @GetMapping("/artifacts")
    @PreAuthorize("@supportSecurityEvaluator.canViewDeliveryDashboard()")
    public ResponseEntity<ApiResponse<List<BuildArtifactDto>>> listArtifacts(
            @RequestParam(required = false) String targetBranch) {
        List<BuildArtifactDto> artifacts = deliveryService.listArtifacts();
        if (targetBranch != null && !targetBranch.isBlank()) {
            artifacts = artifacts.stream()
                    .filter(a -> targetBranch.equalsIgnoreCase(a.getBranch()))
                    .toList();
        }
        return ResponseEntity.ok(ApiResponse.success("Build artifacts retrieved", artifacts));
    }

    @PostMapping("/artifacts")
    @PreAuthorize("@supportSecurityEvaluator.canManagePipelines()")
    public ResponseEntity<ApiResponse<BuildArtifactDto>> registerArtifact(
            @Valid @RequestBody RegisterArtifactRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        BuildArtifactDto registered = deliveryService.registerArtifact(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Build artifact registered successfully", registered));
    }

    @GetMapping("/deployments")
    @PreAuthorize("@supportSecurityEvaluator.canViewDeliveryDashboard()")
    public ResponseEntity<ApiResponse<List<DeploymentExecutionDto>>> listDeployments(
            @RequestParam(required = false) String environment,
            @RequestParam(required = false) String pipelineId) {
        List<DeploymentExecutionDto> deployments = deliveryService.listDeployments();
        if (environment != null && !environment.isBlank()) {
            deployments = deployments.stream()
                    .filter(d -> environment.equalsIgnoreCase(d.getTargetEnvironment()))
                    .toList();
        }
        if (pipelineId != null && !pipelineId.isBlank()) {
            deployments = deployments.stream()
                    .filter(d -> pipelineId.equalsIgnoreCase(d.getPipelineId()))
                    .toList();
        }
        return ResponseEntity.ok(ApiResponse.success("Deployment executions retrieved", deployments));
    }

    @PostMapping("/deployments/trigger")
    @PreAuthorize("@supportSecurityEvaluator.canTriggerDeployment()")
    public ResponseEntity<ApiResponse<DeploymentExecutionDto>> triggerDeployment(
            @Valid @RequestBody TriggerDeploymentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        DeploymentExecutionDto execution = deliveryService.triggerDeployment(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Deployment triggered successfully", execution));
    }

    @PostMapping("/deployments/{deploymentId}/approve")
    @PreAuthorize("@supportSecurityEvaluator.canApproveProductionDeployment()")
    public ResponseEntity<ApiResponse<DeploymentExecutionDto>> approveDeployment(
            @PathVariable String deploymentId,
            @Valid @RequestBody ApproveDeploymentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String approver = principal != null ? principal.getUsername() : "system";
        DeploymentExecutionDto approved = deliveryService.approveDeployment(deploymentId, request, approver);
        return ResponseEntity.ok(ApiResponse.success("Deployment approval decision recorded", approved));
    }

    @PostMapping("/deployments/rollback")
    @PreAuthorize("@supportSecurityEvaluator.canTriggerRollback()")
    public ResponseEntity<ApiResponse<DeploymentExecutionDto>> triggerRollback(
            @Valid @RequestBody TriggerRollbackRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        DeploymentExecutionDto rollback = deliveryService.triggerRollback(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Rollback deployment initiated successfully", rollback));
    }

    @GetMapping("/deployments/{deploymentId}/verifications")
    @PreAuthorize("@supportSecurityEvaluator.canViewDeliveryDashboard()")
    public ResponseEntity<ApiResponse<List<DeploymentVerificationDto>>> listVerifications(
            @PathVariable String deploymentId) {
        List<DeploymentVerificationDto> verifications = deliveryService.listVerifications(deploymentId);
        return ResponseEntity.ok(ApiResponse.success("Deployment verifications retrieved", verifications));
    }
}

