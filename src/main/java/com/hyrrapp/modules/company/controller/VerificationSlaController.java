package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.service.VerificationSlaPolicyService;
import com.hyrrapp.modules.company.service.VerificationSlaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping({"/api/v1/company-verification/sla", "/api/admin/verifications/sla"})
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR')")
@RequiredArgsConstructor
public class VerificationSlaController {

    private final VerificationSlaService slaService;
    private final VerificationSlaPolicyService policyService;
    private final UserRepository userRepository;

    @GetMapping("/policies")
    @PreAuthorize("@verificationSecurity.hasPermission('verification.policy.read')")
    public ResponseEntity<ApiResponse<List<VerificationSlaPolicyDto>>> getPolicies() {
        List<VerificationSlaPolicyDto> policies = policyService.getAllPolicies();
        return ResponseEntity.ok(ApiResponse.success("SLA policies retrieved successfully", policies));
    }

    @PostMapping("/policies")
    @PreAuthorize("@verificationSecurity.hasPermission('verification.policy.manage')")
    public ResponseEntity<ApiResponse<VerificationSlaPolicyDto>> createOrUpdatePolicy(
            @Valid @RequestBody VerificationSlaPolicyDto request,
            Authentication authentication) {
        User actor = getCurrentUser(authentication);
        VerificationSlaPolicyDto saved = policyService.savePolicy(request, actor);
        return ResponseEntity.ok(ApiResponse.success("SLA policy saved successfully", saved));
    }

    @GetMapping("/dashboard")
    @PreAuthorize("@verificationSecurity.hasPermission('verification.sla.manage') or hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<SlaDashboardSummaryResponse>> getDashboardSummary() {
        SlaDashboardSummaryResponse summary = slaService.getSlaDashboardSummary();
        return ResponseEntity.ok(ApiResponse.success("SLA dashboard summary retrieved successfully", summary));
    }

    @GetMapping("/cases/{caseId}")
    @PreAuthorize("@verificationSecurity.canAccessCase(#caseId, 'verification.application.read')")
    public ResponseEntity<ApiResponse<CaseSlaDetailResponse>> getCaseSla(
            @PathVariable Long caseId) {
        CaseSlaDetailResponse response = slaService.getCaseSla(caseId);
        return ResponseEntity.ok(ApiResponse.success("Case SLA details retrieved successfully", response));
    }

    @GetMapping("/cases/{caseId}/escalations")
    @PreAuthorize("@verificationSecurity.canAccessCase(#caseId, 'verification.application.read')")
    public ResponseEntity<ApiResponse<List<EscalationHistoryDto>>> getCaseEscalations(
            @PathVariable Long caseId) {
        List<EscalationHistoryDto> history = slaService.getCaseEscalationHistory(caseId);
        return ResponseEntity.ok(ApiResponse.success("Case escalation history retrieved successfully", history));
    }

    @PostMapping("/cases/{caseId}/escalate")
    @PreAuthorize("@verificationSecurity.hasPermission('verification.escalation.manage')")
    public ResponseEntity<ApiResponse<CaseSlaDetailResponse>> manualEscalate(
            @PathVariable Long caseId,
            @Valid @RequestBody ManualEscalationRequest request,
            Authentication authentication) {
        User actor = getCurrentUser(authentication);
        CaseSlaDetailResponse response = slaService.manualEscalateCase(caseId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Verification case escalated successfully", response));
    }

    @PostMapping("/cases/{caseId}/pause")
    public ResponseEntity<ApiResponse<CaseSlaDetailResponse>> pauseSla(
            @PathVariable Long caseId,
            @RequestParam(required = false, defaultValue = "Manual pause by admin") String reason,
            Authentication authentication) {
        User actor = getCurrentUser(authentication);
        CaseSlaDetailResponse response = slaService.pauseSla(caseId, reason, actor);
        return ResponseEntity.ok(ApiResponse.success("Case SLA paused successfully", response));
    }

    @PostMapping("/cases/{caseId}/resume")
    public ResponseEntity<ApiResponse<CaseSlaDetailResponse>> resumeSla(
            @PathVariable Long caseId,
            Authentication authentication) {
        User actor = getCurrentUser(authentication);
        CaseSlaDetailResponse response = slaService.resumeSla(caseId, actor);
        return ResponseEntity.ok(ApiResponse.success("Case SLA resumed successfully", response));
    }

    @PostMapping("/evaluate-now")
    public ResponseEntity<ApiResponse<String>> triggerImmediateEvaluation() {
        int processed = slaService.evaluateSlaForActiveCases();
        return ResponseEntity.ok(ApiResponse.success("SLA evaluation completed. Cases updated: " + processed, String.valueOf(processed)));
    }

    private User getCurrentUser(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            throw new com.hyrrapp.common.exception.UnauthorizedException("User must be authenticated");
        }
        return userRepository.findByEmail(authentication.getName().trim().toLowerCase())
                .orElseThrow(() -> new com.hyrrapp.common.exception.ResourceNotFoundException("Authenticated user not found: " + authentication.getName()));
    }
}
