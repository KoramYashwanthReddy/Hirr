package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.config.RateLimitService;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.dto.DataRetentionCleanupSummary;
import com.hyrrapp.modules.company.dto.DataRetentionPolicyDto;
import com.hyrrapp.modules.company.security.VerificationSecurityProperties;
import com.hyrrapp.modules.company.security.VerificationSecurityService;
import com.hyrrapp.modules.company.service.VerificationDataRetentionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Administrative security, rate limiting telemetry, and data retention controller (Module 28).
 */
@RestController
@RequestMapping("/api/v1/verification/security")
@RequiredArgsConstructor
public class VerificationSecurityController {

    private final VerificationDataRetentionService retentionService;
    private final VerificationSecurityService verificationSecurity;
    private final VerificationSecurityProperties securityProperties;
    private final RateLimitService rateLimitService;

    @GetMapping("/retention/policy")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<DataRetentionPolicyDto>> getRetentionPolicy() {
        DataRetentionPolicyDto policy = retentionService.getRetentionPolicy();
        return ResponseEntity.ok(ApiResponse.success("Verification retention policy retrieved", policy));
    }

    @PutMapping("/retention/policy")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN')")
    public ResponseEntity<ApiResponse<DataRetentionPolicyDto>> updateRetentionPolicy(
            @RequestBody DataRetentionPolicyDto updateDto) {
        User caller = verificationSecurity.resolveCurrentUser();
        DataRetentionPolicyDto updated = retentionService.updateRetentionPolicy(updateDto, caller.getEmail());
        return ResponseEntity.ok(ApiResponse.success("Verification retention policy updated", updated));
    }

    @PostMapping("/retention/cleanup")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<DataRetentionCleanupSummary>> triggerRetentionCleanup() {
        User caller = verificationSecurity.resolveCurrentUser();
        DataRetentionCleanupSummary summary = retentionService.executeRetentionCleanup(caller.getEmail());
        return ResponseEntity.ok(ApiResponse.success("Verification retention cleanup executed", summary));
    }

    @GetMapping("/health")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getSecurityHealth() {
        boolean degraded = rateLimitService.isDegraded();
        Map<String, Object> health = Map.of(
                "rateLimitingStatus", degraded ? "DEGRADED_FALLBACK" : "OPERATIONAL",
                "strictTenantEnforcement", securityProperties.isStrictTenantEnforcement(),
                "automatedRetentionEnabled", securityProperties.isAutomatedRetentionEnabled(),
                "exportMaxRows", securityProperties.getExportMaxRows(),
                "maxSearchQueryLength", securityProperties.getMaxSearchQueryLength(),
                "retentionPolicy", retentionService.getRetentionPolicy()
        );
        return ResponseEntity.ok(ApiResponse.success("Security operational health retrieved", health));
    }
}
