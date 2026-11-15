package com.hyrrapp.common.tenant.isolation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.tenant.isolation.dto.*;
import com.hyrrapp.common.tenant.isolation.service.EnterpriseTenantIsolationService;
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

@Slf4j
@RestController
@RequestMapping("/api/v1/support/tenant-security")
@RequiredArgsConstructor
public class EnterpriseTenantSecurityController {

    private final EnterpriseTenantIsolationService tenantIsolationService;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewTenantSecurityDashboard()")
    public ResponseEntity<ApiResponse<TenantSecurityCatalogDto>> getCatalog() {
        log.info("Fetching Module 121 Enterprise Tenant Isolation & Cross-Company Security catalog");
        TenantSecurityCatalogDto catalog = tenantIsolationService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Tenant security catalog retrieved successfully", catalog));
    }

    @GetMapping("/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewTenantSecurityDashboard()")
    public ResponseEntity<ApiResponse<TenantSecuritySummaryDto>> getSummary() {
        log.info("Fetching tenant security isolation summary");
        TenantSecuritySummaryDto summary = tenantIsolationService.getSummary();
        return ResponseEntity.ok(ApiResponse.success("Tenant security summary retrieved successfully", summary));
    }

    @GetMapping("/policies")
    @PreAuthorize("@supportSecurityEvaluator.canViewTenantSecurityDashboard()")
    public ResponseEntity<ApiResponse<List<TenantSecurityPolicyDto>>> getPolicies() {
        log.info("Fetching active tenant security policies");
        List<TenantSecurityPolicyDto> policies = tenantIsolationService.getPolicies();
        return ResponseEntity.ok(ApiResponse.success("Tenant security policies retrieved successfully", policies));
    }

    @PostMapping("/validate")
    @PreAuthorize("@supportSecurityEvaluator.canViewTenantSecurityDashboard()")
    public ResponseEntity<ApiResponse<TenantAccessValidationResultDto>> validateTenantAccess(
            @Valid @RequestBody ValidateTenantAccessRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("Validating tenant access request for resourceType={} resourceId={}", request.getResourceType(), request.getResourceId());
        TenantAccessValidationResultDto result = tenantIsolationService.validateTenantAccess(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Tenant access validation evaluated", result));
    }

    @PostMapping("/cross-company-grants")
    @PreAuthorize("@supportSecurityEvaluator.canAuthorizeCrossCompanyAccess()")
    public ResponseEntity<ApiResponse<TenantCrossCompanyAuthDto>> grantCrossCompanyAccess(
            @Valid @RequestBody CreateCrossCompanyAuthRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String approver = principal != null ? principal.getUsername() : "system";
        log.info("Granting cross-company access authorization by [{}] from company {} to company {}",
                approver, request.getSourceCompanyId(), request.getTargetCompanyId());
        TenantCrossCompanyAuthDto grant = tenantIsolationService.grantCrossCompanyAccess(request, approver);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Cross-company authorization granted successfully", grant));
    }

    @DeleteMapping("/cross-company-grants/{authId}")
    @PreAuthorize("@supportSecurityEvaluator.canAuthorizeCrossCompanyAccess()")
    public ResponseEntity<ApiResponse<TenantCrossCompanyAuthDto>> revokeCrossCompanyAccess(
            @PathVariable String authId,
            @AuthenticationPrincipal UserPrincipal principal) {
        String revoker = principal != null ? principal.getUsername() : "system";
        log.info("Revoking cross-company access authorization [{}] by [{}]", authId, revoker);
        TenantCrossCompanyAuthDto revoked = tenantIsolationService.revokeCrossCompanyAccess(authId, revoker);
        return ResponseEntity.ok(ApiResponse.success("Cross-company authorization revoked successfully", revoked));
    }

    @GetMapping("/cross-company-grants/active")
    @PreAuthorize("@supportSecurityEvaluator.canViewTenantSecurityDashboard()")
    public ResponseEntity<ApiResponse<List<TenantCrossCompanyAuthDto>>> getActiveCrossCompanyGrants(
            @RequestParam(required = false) Long targetCompanyId) {
        log.info("Fetching active cross-company grants for targetCompanyId={}", targetCompanyId);
        List<TenantCrossCompanyAuthDto> grants = tenantIsolationService.getActiveCrossCompanyGrants(targetCompanyId);
        return ResponseEntity.ok(ApiResponse.success("Active cross-company grants retrieved successfully", grants));
    }

    @GetMapping("/audit-ledger")
    @PreAuthorize("@supportSecurityEvaluator.canViewTenantSecurityDashboard()")
    public ResponseEntity<ApiResponse<List<TenantSecurityAuditLedgerDto>>> getAuditLedger() {
        log.info("Fetching immutable cryptographic tenant security audit ledger");
        List<TenantSecurityAuditLedgerDto> ledger = tenantIsolationService.getAuditLedger();
        return ResponseEntity.ok(ApiResponse.success("Tenant security audit ledger retrieved successfully", ledger));
    }
}

