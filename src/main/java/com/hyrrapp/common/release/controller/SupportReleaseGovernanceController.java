package com.hyrrapp.common.release.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.release.dto.*;
import com.hyrrapp.common.release.service.SupportReleaseGovernanceService;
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
 * Enterprise Deployment Safety, Rollback Procedures & Release Governance Controller (Module 115).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/support/release-governance")
@CrossOrigin(origins = "*", allowedHeaders = "*")
@RequiredArgsConstructor
public class SupportReleaseGovernanceController {

    private final SupportReleaseGovernanceService releaseGovernanceService;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewReleaseDashboard()")
    public ResponseEntity<ApiResponse<ReleaseCatalogDto>> getCatalog(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested release governance catalog",
                principal != null ? principal.getUsername() : "system");
        ReleaseCatalogDto catalog = releaseGovernanceService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Release governance catalog loaded", catalog));
    }

    @GetMapping("/dashboard/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewReleaseDashboard()")
    public ResponseEntity<ApiResponse<ReleaseDashboardSummaryDto>> getDashboardSummary(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested release dashboard summary",
                principal != null ? principal.getUsername() : "system");
        ReleaseDashboardSummaryDto summary = releaseGovernanceService.getDashboardSummary();
        return ResponseEntity.ok(ApiResponse.success("Release dashboard summary loaded", summary));
    }

    @GetMapping("/releases")
    @PreAuthorize("@supportSecurityEvaluator.canViewReleaseDashboard()")
    public ResponseEntity<ApiResponse<List<ReleaseDefinitionDto>>> getAllReleases(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested all releases",
                principal != null ? principal.getUsername() : "system");
        List<ReleaseDefinitionDto> releases = releaseGovernanceService.getAllReleases();
        return ResponseEntity.ok(ApiResponse.success("Releases retrieved", releases));
    }

    @GetMapping("/releases/{releaseId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewReleaseDashboard()")
    public ResponseEntity<ApiResponse<ReleaseDefinitionDto>> getRelease(
            @PathVariable String releaseId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested release: {}",
                principal != null ? principal.getUsername() : "system", releaseId);
        ReleaseDefinitionDto release = releaseGovernanceService.getRelease(releaseId);
        return ResponseEntity.ok(ApiResponse.success("Release details retrieved", release));
    }

    @PostMapping("/releases")
    @PreAuthorize("@supportSecurityEvaluator.canManageReleases()")
    public ResponseEntity<ApiResponse<ReleaseDefinitionDto>> createRelease(
            @Valid @RequestBody CreateReleaseRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "sre-lead";
        log.info("User [{}] creating release version {} for env {}",
                actor, request.getVersion(), request.getTargetEnvironment());
        ReleaseDefinitionDto release = releaseGovernanceService.createRelease(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Release definition created successfully", release));
    }

    @PostMapping("/releases/{releaseId}/evaluate-readiness")
    @PreAuthorize("@supportSecurityEvaluator.canViewReleaseDashboard()")
    public ResponseEntity<ApiResponse<ReleaseReadinessEvaluationDto>> evaluateReadiness(
            @PathVariable String releaseId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] evaluating readiness for release {}",
                principal != null ? principal.getUsername() : "system", releaseId);
        ReleaseReadinessEvaluationDto evaluation = releaseGovernanceService.evaluateReadiness(releaseId);
        return ResponseEntity.ok(ApiResponse.success("Readiness evaluation completed", evaluation));
    }

    @PostMapping("/releases/{releaseId}/approve")
    @PreAuthorize("@supportSecurityEvaluator.canApproveRelease()")
    public ResponseEntity<ApiResponse<ReleaseDefinitionDto>> approveRelease(
            @PathVariable String releaseId,
            @Valid @RequestBody ApproveReleaseRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "sre-approver";
        log.info("User [{}] approving release {} with primary approver {}",
                actor, releaseId, request.getApprover());
        ReleaseDefinitionDto release = releaseGovernanceService.approveRelease(releaseId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Release approved successfully", release));
    }

    @PostMapping("/releases/{releaseId}/deploy")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteDeployment()")
    public ResponseEntity<ApiResponse<DeploymentExecutionDto>> executeDeployment(
            @PathVariable String releaseId,
            @RequestBody(required = false) TriggerDeploymentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "sre-operator";
        log.info("User [{}] executing deployment for release {}", actor, releaseId);
        DeploymentExecutionDto deployment = releaseGovernanceService.executeDeployment(releaseId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Deployment executed and verified healthy", deployment));
    }

    @GetMapping("/releases/{releaseId}/deployments")
    @PreAuthorize("@supportSecurityEvaluator.canViewReleaseDashboard()")
    public ResponseEntity<ApiResponse<List<DeploymentExecutionDto>>> getDeployments(
            @PathVariable String releaseId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested deployments for release {}",
                principal != null ? principal.getUsername() : "system", releaseId);
        List<DeploymentExecutionDto> deployments = releaseGovernanceService.getDeployments(releaseId);
        return ResponseEntity.ok(ApiResponse.success("Deployments retrieved", deployments));
    }

    @PostMapping("/releases/{releaseId}/assess-rollback")
    @PreAuthorize("@supportSecurityEvaluator.canViewReleaseDashboard()")
    public ResponseEntity<ApiResponse<RollbackEligibilityDto>> assessRollbackEligibility(
            @PathVariable String releaseId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] assessing rollback eligibility for release {}",
                principal != null ? principal.getUsername() : "system", releaseId);
        RollbackEligibilityDto eligibility = releaseGovernanceService.assessRollbackEligibility(releaseId);
        return ResponseEntity.ok(ApiResponse.success("Rollback eligibility assessed", eligibility));
    }

    @PostMapping("/releases/{releaseId}/rollback")
    @PreAuthorize("@supportSecurityEvaluator.canTriggerReleaseRollback()")
    public ResponseEntity<ApiResponse<ReleaseRollbackDto>> executeRollback(
            @PathVariable String releaseId,
            @Valid @RequestBody TriggerRollbackRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "sre-incident-lead";
        log.info("User [{}] triggering rollback for release {}", actor, releaseId);
        ReleaseRollbackDto rollback = releaseGovernanceService.executeRollback(releaseId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Rollback executed successfully", rollback));
    }

    @GetMapping("/releases/{releaseId}/rollbacks")
    @PreAuthorize("@supportSecurityEvaluator.canViewReleaseDashboard()")
    public ResponseEntity<ApiResponse<List<ReleaseRollbackDto>>> getRollbacks(
            @PathVariable String releaseId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested rollbacks for release {}",
                principal != null ? principal.getUsername() : "system", releaseId);
        List<ReleaseRollbackDto> rollbacks = releaseGovernanceService.getRollbacks(releaseId);
        return ResponseEntity.ok(ApiResponse.success("Rollbacks retrieved", rollbacks));
    }

    @GetMapping("/audit-events")
    @PreAuthorize("@supportSecurityEvaluator.canViewReleaseDashboard()")
    public ResponseEntity<ApiResponse<List<ReleaseAuditDto>>> getAuditEvents(
            @RequestParam(required = false) String releaseId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested audit events for release: {}",
                principal != null ? principal.getUsername() : "system", releaseId);
        List<ReleaseAuditDto> events = (releaseId != null && !releaseId.isBlank() && !"ALL".equalsIgnoreCase(releaseId.trim()))
                ? releaseGovernanceService.getAuditEvents(releaseId.trim())
                : releaseGovernanceService.getAllAuditEvents();
        return ResponseEntity.ok(ApiResponse.success("Release audit trail retrieved", events));
    }
}
