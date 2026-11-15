package com.hyrrapp.common.orchestration.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.orchestration.dto.*;
import com.hyrrapp.common.orchestration.service.SupportContainerOrchestrationService;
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
 * Enterprise Container Orchestration, Service Networking & Environment Promotion Controller (Module 112).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/support/orchestration")
@RequiredArgsConstructor
public class SupportContainerOrchestrationController {

    private final SupportContainerOrchestrationService orchestrationService;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewOrchestrationDashboard()")
    public ResponseEntity<ApiResponse<OrchestrationCatalogDto>> getCatalog(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested orchestration catalog",
                principal != null ? principal.getUsername() : "system");
        OrchestrationCatalogDto catalog = orchestrationService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Orchestration and networking catalog retrieved", catalog));
    }

    @GetMapping("/dashboard/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewOrchestrationDashboard()")
    public ResponseEntity<ApiResponse<OrchestrationDashboardSummaryDto>> getDashboardSummary(
            @AuthenticationPrincipal UserPrincipal principal) {
        OrchestrationDashboardSummaryDto summary = orchestrationService.getDashboardSummary();
        return ResponseEntity.ok(ApiResponse.success("Orchestration dashboard summary retrieved", summary));
    }

    @GetMapping("/clusters")
    @PreAuthorize("@supportSecurityEvaluator.canViewOrchestrationDashboard()")
    public ResponseEntity<ApiResponse<List<OrchestrationClusterDto>>> listClusters() {
        List<OrchestrationClusterDto> clusters = orchestrationService.listClusters();
        return ResponseEntity.ok(ApiResponse.success("Orchestration clusters retrieved", clusters));
    }

    @GetMapping("/clusters/{clusterId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewOrchestrationDashboard()")
    public ResponseEntity<ApiResponse<OrchestrationClusterDto>> getCluster(@PathVariable String clusterId) {
        OrchestrationClusterDto cluster = orchestrationService.getCluster(clusterId);
        return ResponseEntity.ok(ApiResponse.success("Orchestration cluster retrieved", cluster));
    }

    @GetMapping("/services")
    @PreAuthorize("@supportSecurityEvaluator.canViewOrchestrationDashboard()")
    public ResponseEntity<ApiResponse<List<ContainerServiceDto>>> listServices(
            @RequestParam(required = false) String targetEnvironment) {
        List<ContainerServiceDto> services = orchestrationService.listServices(targetEnvironment);
        return ResponseEntity.ok(ApiResponse.success("Container services retrieved", services));
    }

    @GetMapping("/services/{serviceId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewOrchestrationDashboard()")
    public ResponseEntity<ApiResponse<ContainerServiceDto>> getService(@PathVariable String serviceId) {
        ContainerServiceDto service = orchestrationService.getService(serviceId);
        return ResponseEntity.ok(ApiResponse.success("Container service retrieved", service));
    }

    @PostMapping("/services")
    @PreAuthorize("@supportSecurityEvaluator.canManageContainerServices()")
    public ResponseEntity<ApiResponse<ContainerServiceDto>> createService(
            @Valid @RequestBody CreateContainerServiceRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        ContainerServiceDto created = orchestrationService.createService(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Container service created successfully", created));
    }

    @PutMapping("/services/{serviceId}")
    @PreAuthorize("@supportSecurityEvaluator.canManageContainerServices()")
    public ResponseEntity<ApiResponse<ContainerServiceDto>> updateService(
            @PathVariable String serviceId,
            @Valid @RequestBody UpdateContainerServiceRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        ContainerServiceDto updated = orchestrationService.updateService(serviceId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Container service updated successfully", updated));
    }

    @GetMapping("/network-policies")
    @PreAuthorize("@supportSecurityEvaluator.canViewOrchestrationDashboard()")
    public ResponseEntity<ApiResponse<List<NetworkPolicyDto>>> listNetworkPolicies() {
        List<NetworkPolicyDto> policies = orchestrationService.listNetworkPolicies();
        return ResponseEntity.ok(ApiResponse.success("Network policies retrieved", policies));
    }

    @GetMapping("/network-policies/{policyId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewOrchestrationDashboard()")
    public ResponseEntity<ApiResponse<NetworkPolicyDto>> getNetworkPolicy(@PathVariable String policyId) {
        NetworkPolicyDto policy = orchestrationService.getNetworkPolicy(policyId);
        return ResponseEntity.ok(ApiResponse.success("Network policy retrieved", policy));
    }

    @PostMapping("/network-policies")
    @PreAuthorize("@supportSecurityEvaluator.canUpdateNetworkPolicies()")
    public ResponseEntity<ApiResponse<NetworkPolicyDto>> createNetworkPolicy(
            @Valid @RequestBody CreateNetworkPolicyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        NetworkPolicyDto created = orchestrationService.createNetworkPolicy(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Network policy created successfully", created));
    }

    @PutMapping("/network-policies/{policyId}")
    @PreAuthorize("@supportSecurityEvaluator.canUpdateNetworkPolicies()")
    public ResponseEntity<ApiResponse<NetworkPolicyDto>> updateNetworkPolicy(
            @PathVariable String policyId,
            @Valid @RequestBody UpdateNetworkPolicyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        NetworkPolicyDto updated = orchestrationService.updateNetworkPolicy(policyId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Network policy updated successfully", updated));
    }

    @GetMapping("/promotions")
    @PreAuthorize("@supportSecurityEvaluator.canViewOrchestrationDashboard()")
    public ResponseEntity<ApiResponse<List<EnvironmentPromotionDto>>> listPromotions() {
        List<EnvironmentPromotionDto> promotions = orchestrationService.listPromotions();
        return ResponseEntity.ok(ApiResponse.success("Environment promotions retrieved", promotions));
    }

    @PostMapping("/promotions/trigger")
    @PreAuthorize("@supportSecurityEvaluator.canPromoteEnvironment()")
    public ResponseEntity<ApiResponse<EnvironmentPromotionDto>> triggerPromotion(
            @Valid @RequestBody TriggerPromotionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        EnvironmentPromotionDto triggered = orchestrationService.triggerPromotion(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Environment promotion triggered successfully", triggered));
    }

    @PostMapping("/promotions/{promotionId}/approve")
    @PreAuthorize("@supportSecurityEvaluator.canApproveProductionPromotion()")
    public ResponseEntity<ApiResponse<EnvironmentPromotionDto>> approvePromotion(
            @PathVariable String promotionId,
            @Valid @RequestBody ApprovePromotionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String approver = principal != null ? principal.getUsername() : "system";
        EnvironmentPromotionDto approved = orchestrationService.approvePromotion(promotionId, request, approver);
        return ResponseEntity.ok(ApiResponse.success("Environment promotion approval decision recorded", approved));
    }

    @PostMapping("/promotions/rollback")
    @PreAuthorize("@supportSecurityEvaluator.canTriggerOrchestrationRollback()")
    public ResponseEntity<ApiResponse<EnvironmentPromotionDto>> rollbackPromotion(
            @RequestParam String targetEnvironment,
            @RequestParam(required = false) String reason,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system";
        EnvironmentPromotionDto rollback = orchestrationService.rollbackPromotion(targetEnvironment, reason, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Environment promotion rollback initiated successfully", rollback));
    }
}

