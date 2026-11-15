package com.hyrrapp.modules.support.ai.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.ai.dto.*;
import com.hyrrapp.modules.support.ai.service.AiConfigurationAdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/ai/admin")
@RequiredArgsConstructor
public class AiConfigurationAdminController {

    private final AiConfigurationAdminService adminService;

    // --- Provider Configs ---
    @GetMapping("/providers")
    @PreAuthorize("@supportSecurityEvaluator.canViewAiStatus(principal)")
    public ResponseEntity<List<AiProviderConfigDto>> listProviderConfigs() {
        return ResponseEntity.ok(adminService.listProviderConfigs());
    }

    @GetMapping("/providers/{providerId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewAiStatus(principal)")
    public ResponseEntity<AiProviderConfigDto> getProviderConfig(@PathVariable String providerId) {
        return ResponseEntity.ok(adminService.getProviderConfig(providerId));
    }

    @PutMapping("/providers/{providerId}")
    @PreAuthorize("@supportSecurityEvaluator.canManageAiConfig(principal)")
    public ResponseEntity<AiProviderConfigDto> updateProviderConfig(
            @PathVariable String providerId,
            @Valid @RequestBody UpdateAiProviderConfigRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        return ResponseEntity.ok(adminService.updateProviderConfig(providerId, request, actorId));
    }

    @PostMapping("/providers/{providerId}/diagnostic")
    @PreAuthorize("@supportSecurityEvaluator.canRunAiDiagnostics(principal)")
    public ResponseEntity<AiDiagnosticResultDto> triggerDiagnostic(
            @PathVariable String providerId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        return ResponseEntity.ok(adminService.triggerDiagnostic(providerId, actorId));
    }

    // --- Privacy Policies ---
    @GetMapping("/privacy-policies")
    @PreAuthorize("@supportSecurityEvaluator.canViewAiStatus(principal)")
    public ResponseEntity<List<AiPrivacyPolicyDto>> listPrivacyPolicies() {
        return ResponseEntity.ok(adminService.listPrivacyPolicies());
    }

    @GetMapping("/privacy-policies/{policyCode}")
    @PreAuthorize("@supportSecurityEvaluator.canViewAiStatus(principal)")
    public ResponseEntity<AiPrivacyPolicyDto> getPrivacyPolicy(@PathVariable String policyCode) {
        return ResponseEntity.ok(adminService.getPrivacyPolicy(policyCode));
    }

    @PutMapping("/privacy-policies/{policyCode}")
    @PreAuthorize("@supportSecurityEvaluator.canManageAiPrivacyPolicy(principal)")
    public ResponseEntity<AiPrivacyPolicyDto> updatePrivacyPolicy(
            @PathVariable String policyCode,
            @Valid @RequestBody UpdateAiPrivacyPolicyRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        return ResponseEntity.ok(adminService.updatePrivacyPolicy(policyCode, request, actorId));
    }

    // --- Usage Records & Metrics ---
    @GetMapping("/usage")
    @PreAuthorize("@supportSecurityEvaluator.canViewAiStatus(principal)")
    public ResponseEntity<Page<AiUsageRecordDto>> listUsageRecords(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String operationType,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(adminService.listUsageRecords(status, operationType, pageable));
    }

    @GetMapping("/metrics")
    @PreAuthorize("@supportSecurityEvaluator.canViewAiStatus(principal)")
    public ResponseEntity<AiWorkspaceMetricsDto> getWorkspaceMetrics() {
        return ResponseEntity.ok(adminService.getWorkspaceMetrics());
    }
}

