package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.company.service.CompanyTenantService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Enterprise REST controller exposing tenant identity, operational lifecycle management,
 * profile updates, and final-owner protection endpoints.
 */
@Slf4j
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CompanyTenantController {

    private final CompanyTenantService companyTenantService;
    private final CompanyAccessPolicyService accessPolicyService;

    /**
     * Retrieves authoritative tenant identity and lifecycle descriptor for a company.
     */
    @GetMapping("/company/{companyId}/tenant")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
    public ResponseEntity<ApiResponse<CompanyTenantDetailsResponse>> getTenantDetails(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal principal) {

        accessPolicyService.enforceCompanyMembership(companyId,
                CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN,
                CompanyRole.RECRUITER, CompanyRole.HIRING_MANAGER, CompanyRole.INTERVIEWER);

        CompanyTenantDetailsResponse response = companyTenantService.getTenantDetails(companyId);
        return ResponseEntity.ok(ApiResponse.success("Tenant descriptor retrieved successfully", response));
    }

    /**
     * Updates permitted company profile attributes.
     */
    @PutMapping("/company/{companyId}/tenant/profile")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CompanyTenantDetailsResponse>> updateCompanyProfile(
            @PathVariable Long companyId,
            @Valid @RequestBody UpdateCompanyProfileRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {

        accessPolicyService.enforceCompanyMembership(companyId,
                CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);

        String actorEmail = principal != null ? principal.getUsername() : "system@hyrrapp.com";
        CompanyTenantDetailsResponse response = companyTenantService.updateCompanyProfile(companyId, request, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Company profile updated successfully", response));
    }

    /**
     * Administrative endpoint to transition company operational lifecycle (ACTIVE, SUSPENDED, DEACTIVATED).
     */
    @PutMapping("/admin/companies/{companyId}/lifecycle")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CompanyTenantDetailsResponse>> updateLifecycleStatus(
            @PathVariable Long companyId,
            @Valid @RequestBody CompanyLifecycleTransitionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {

        String actorEmail = principal != null ? principal.getUsername() : "admin@hyrrapp.com";
        CompanyTenantDetailsResponse response = companyTenantService.updateLifecycleStatus(companyId, request, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Company lifecycle status updated successfully", response));
    }

    /**
     * Compatibility endpoint that initiates the canonical, recipient-accepted ownership transfer workflow.
     */
    @PostMapping("/company/{companyId}/ownership-transfer/direct")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<OwnershipTransferResponse>> directOwnershipTransfer(
            @PathVariable Long companyId,
            @Valid @RequestBody DirectOwnershipTransferRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {

        accessPolicyService.enforceCompanyMembership(companyId, CompanyRole.COMPANY_OWNER);

        String actorEmail = principal != null ? principal.getUsername() : "owner@company.com";
        OwnershipTransferResponse response = companyTenantService.directOwnershipTransfer(
                companyId, request.getNewOwnerUserId(), actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Ownership transfer initiated; recipient acceptance is required", response));
    }

    /**
     * Evaluates whether a member can be safely removed or demoted without violating the final-owner invariant.
     */
    @GetMapping("/company/{companyId}/ownership/can-remove/{memberId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> canRemoveMember(
            @PathVariable Long companyId,
            @PathVariable Long memberId) {

        accessPolicyService.enforceCompanyMembership(companyId,
                CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);

        boolean canRemove = companyTenantService.canRemoveMember(companyId, memberId);
        return ResponseEntity.ok(ApiResponse.success(
                canRemove ? "Member is eligible for removal" : "Cannot remove or demote the final active company owner",
                Map.of("canRemove", canRemove, "companyId", companyId, "memberId", memberId)));
    }
}
