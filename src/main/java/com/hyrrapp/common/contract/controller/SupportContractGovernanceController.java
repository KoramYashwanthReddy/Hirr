package com.hyrrapp.common.contract.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.contract.dto.*;
import com.hyrrapp.common.contract.service.SupportContractGovernanceService;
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
 * Enterprise API & Event Contract Testing & Backward Compatibility Verification Controller (Module 113).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/support/contract-governance")
@RequiredArgsConstructor
public class SupportContractGovernanceController {

    private final SupportContractGovernanceService contractGovernanceService;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
    public ResponseEntity<ApiResponse<ContractCatalogDto>> getCatalog(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User [{}] requested contract governance catalog",
                principal != null ? principal.getUsername() : "system");
        ContractCatalogDto catalog = contractGovernanceService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Contract governance catalog retrieved", catalog));
    }

    @GetMapping("/dashboard/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
    public ResponseEntity<ApiResponse<ContractDashboardSummaryDto>> getDashboardSummary(
            @AuthenticationPrincipal UserPrincipal principal) {
        ContractDashboardSummaryDto summary = contractGovernanceService.getDashboardSummary();
        return ResponseEntity.ok(ApiResponse.success("Contract dashboard summary retrieved", summary));
    }

    @GetMapping("/api-contracts")
    @PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
    public ResponseEntity<ApiResponse<List<ApiContractDto>>> getAllApiContracts(
            @AuthenticationPrincipal UserPrincipal principal) {
        List<ApiContractDto> list = contractGovernanceService.getAllApiContracts();
        return ResponseEntity.ok(ApiResponse.success("API contracts retrieved successfully", list));
    }

    @GetMapping("/api-contracts/{contractId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
    public ResponseEntity<ApiResponse<ApiContractDto>> getApiContract(
            @PathVariable String contractId,
            @AuthenticationPrincipal UserPrincipal principal) {
        ApiContractDto dto = contractGovernanceService.getApiContract(contractId);
        return ResponseEntity.ok(ApiResponse.success("API contract retrieved successfully", dto));
    }

    @PostMapping("/api-contracts")
    @PreAuthorize("@supportSecurityEvaluator.canManageContracts()")
    public ResponseEntity<ApiResponse<ApiContractDto>> registerApiContract(
            @Valid @RequestBody CreateApiContractRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system-admin";
        ApiContractDto created = contractGovernanceService.registerApiContract(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("API contract registered successfully", created));
    }

    @GetMapping("/event-contracts")
    @PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
    public ResponseEntity<ApiResponse<List<EventContractDto>>> getAllEventContracts(
            @AuthenticationPrincipal UserPrincipal principal) {
        List<EventContractDto> list = contractGovernanceService.getAllEventContracts();
        return ResponseEntity.ok(ApiResponse.success("Event contracts retrieved successfully", list));
    }

    @GetMapping("/event-contracts/{contractId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
    public ResponseEntity<ApiResponse<EventContractDto>> getEventContract(
            @PathVariable String contractId,
            @AuthenticationPrincipal UserPrincipal principal) {
        EventContractDto dto = contractGovernanceService.getEventContract(contractId);
        return ResponseEntity.ok(ApiResponse.success("Event contract retrieved successfully", dto));
    }

    @PostMapping("/event-contracts")
    @PreAuthorize("@supportSecurityEvaluator.canManageContracts()")
    public ResponseEntity<ApiResponse<EventContractDto>> registerEventContract(
            @Valid @RequestBody CreateEventContractRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system-admin";
        EventContractDto created = contractGovernanceService.registerEventContract(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Event contract registered successfully", created));
    }

    @GetMapping("/verifications")
    @PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
    public ResponseEntity<ApiResponse<List<ContractVerificationDto>>> getAllVerifications(
            @AuthenticationPrincipal UserPrincipal principal) {
        List<ContractVerificationDto> list = contractGovernanceService.getAllVerifications();
        return ResponseEntity.ok(ApiResponse.success("Contract verifications retrieved successfully", list));
    }

    @PostMapping("/verifications/trigger")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteContractVerification()")
    public ResponseEntity<ApiResponse<ContractVerificationDto>> triggerVerification(
            @Valid @RequestBody TriggerVerificationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "system-runner";
        ContractVerificationDto result = contractGovernanceService.triggerVerification(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Contract verification executed successfully", result));
    }

    @GetMapping("/baselines")
    @PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
    public ResponseEntity<ApiResponse<List<ContractBaselineDto>>> getAllBaselines(
            @AuthenticationPrincipal UserPrincipal principal) {
        List<ContractBaselineDto> list = contractGovernanceService.getAllBaselines();
        return ResponseEntity.ok(ApiResponse.success("Contract baselines retrieved successfully", list));
    }

    @PostMapping("/baselines/{baselineId}/approve")
    @PreAuthorize("@supportSecurityEvaluator.canApproveContractBaseline()")
    public ResponseEntity<ApiResponse<ContractBaselineDto>> approveBaseline(
            @PathVariable String baselineId,
            @RequestBody(required = false) ApproveBaselineRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getUsername() : "lead-architect";
        ContractBaselineDto approved = contractGovernanceService.approveBaseline(baselineId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Contract baseline approved successfully", approved));
    }

    @PostMapping("/compatibility/analyze")
    @PreAuthorize("@supportSecurityEvaluator.canViewContractDashboard()")
    public ResponseEntity<ApiResponse<CompatibilityAnalysisResultDto>> analyzeCompatibility(
            @Valid @RequestBody CompatibilityAnalysisRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        CompatibilityAnalysisResultDto result = contractGovernanceService.analyzeCompatibility(request);
        return ResponseEntity.ok(ApiResponse.success("Compatibility analysis completed", result));
    }
}

