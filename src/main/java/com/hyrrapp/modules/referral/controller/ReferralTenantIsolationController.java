package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller exposing Multi-Tenant Referral Isolation & Database Security Enforcement
 * metadata, table ownership classification, PostgreSQL RLS/composite-FK status,
 * tenant context verification, and cross-tenant boundary simulation (Module 06).
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/referrals/tenant-isolation", "/api/v1/admin/referral/tenant-isolation"})
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class ReferralTenantIsolationController {

    private final ReferralTenantIsolationService tenantIsolationService;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<ReferralTenantIsolationOverviewDto>> getIsolationOverview() {
        log.debug("Fetching Multi-Tenant Referral Isolation & Database Security overview");
        ReferralTenantIsolationOverviewDto overview = tenantIsolationService.getIsolationOverview();
        return ResponseEntity.ok(ApiResponse.success("Referral multi-tenant isolation overview retrieved successfully", overview));
    }

    @GetMapping("/ownership-matrix")
    public ResponseEntity<ApiResponse<List<ReferralTableOwnershipDto>>> getTableOwnershipMatrix() {
        log.debug("Fetching Referral table ownership and RLS classification matrix");
        List<ReferralTableOwnershipDto> matrix = tenantIsolationService.getTableOwnershipMatrix();
        return ResponseEntity.ok(ApiResponse.success("Referral table ownership matrix retrieved successfully", matrix));
    }

    @GetMapping("/database-security")
    public ResponseEntity<ApiResponse<ReferralDatabaseSecurityStatusDto>> getDatabaseSecurityStatus() {
        log.debug("Inspecting Referral PostgreSQL database security, composite FKs, and RLS status");
        ReferralDatabaseSecurityStatusDto status = tenantIsolationService.getDatabaseSecurityStatus();
        return ResponseEntity.ok(ApiResponse.success("Referral database security status retrieved successfully", status));
    }

    @PostMapping("/verify-context")
    public ResponseEntity<ApiResponse<ReferralTenantContextVerificationResultDto>> verifyTenantContext(
            @Valid @RequestBody ReferralTenantContextVerificationRequest request,
            Authentication authentication) {
        log.info("Verifying referral tenant context for requestedCompanyId={}", request.getRequestedCompanyId());
        ReferralTenantContextVerificationResultDto result = tenantIsolationService.verifyTenantContext(authentication, request);
        return ResponseEntity.ok(ApiResponse.success("Referral tenant context verification completed", result));
    }

    @PostMapping("/simulate-boundary")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralTenantIsolationSimulationResultDto>> simulateIsolationBoundary(
            @Valid @RequestBody ReferralTenantIsolationSimulationRequest request,
            Authentication authentication) {
        log.info("Simulating referral multi-tenant boundary scenario={} between actorCompanyId={} and targetCompanyId={}",
                request.getScenarioType(), request.getActorCompanyId(), request.getTargetCompanyId());
        ReferralTenantIsolationSimulationResultDto result = tenantIsolationService.simulateIsolationBoundary(authentication, request);
        return ResponseEntity.ok(ApiResponse.success("Referral tenant isolation boundary simulation completed", result));
    }
}
