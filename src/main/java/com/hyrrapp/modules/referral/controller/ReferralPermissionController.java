package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.ReferralPermissionCategory;
import com.hyrrapp.modules.referral.model.ReferralPermissionScope;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller exposing the Referral Role-Based Access Control (RBAC) & Permission Matrix,
 * role-to-permission mappings, effective user permissions, and live access evaluation diagnostics (Module 05).
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/referrals/permissions", "/api/v1/admin/referral/permissions"})
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class ReferralPermissionController {

    private final ReferralAuthorizationService authorizationService;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<ReferralPermissionMatrixOverviewDto>> getMatrixOverview() {
        log.debug("Fetching Referral RBAC & Permission Matrix overview");
        ReferralPermissionMatrixOverviewDto overview = authorizationService.getMatrixOverview();
        return ResponseEntity.ok(ApiResponse.success("Referral permission matrix overview retrieved successfully", overview));
    }

    @GetMapping("/definitions")
    public ResponseEntity<ApiResponse<List<ReferralPermissionDefinitionDto>>> getPermissionDefinitions(
            @RequestParam(required = false) ReferralPermissionCategory category,
            @RequestParam(required = false) ReferralPermissionScope scope) {
        log.debug("Fetching Referral permission definitions with category={}, scope={}", category, scope);
        List<ReferralPermissionDefinitionDto> definitions = authorizationService.getPermissionDefinitions(category, scope);
        return ResponseEntity.ok(ApiResponse.success("Referral permission definitions retrieved successfully", definitions));
    }

    @GetMapping("/matrix")
    public ResponseEntity<ApiResponse<List<ReferralRolePermissionMappingDto>>> getRolePermissionMappings() {
        log.debug("Fetching Referral role-to-permission matrix mappings");
        List<ReferralRolePermissionMappingDto> mappings = authorizationService.getRolePermissionMappings();
        return ResponseEntity.ok(ApiResponse.success("Referral role-to-permission matrix retrieved successfully", mappings));
    }

    @GetMapping("/effective")
    public ResponseEntity<ApiResponse<ReferralEffectivePermissionsDto>> getEffectivePermissions(
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        log.debug("Resolving effective referral permissions for companyId={}", companyId);
        ReferralEffectivePermissionsDto effective = authorizationService.getEffectivePermissions(authentication, companyId);
        return ResponseEntity.ok(ApiResponse.success("Effective referral permissions resolved successfully", effective));
    }

    @PostMapping("/evaluate")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralAccessEvaluationResultDto>> evaluateAccess(
            @Valid @RequestBody ReferralAccessEvaluationRequest request,
            Authentication authentication) {
        log.info("Evaluating referral access decision for permission={}, companyId={}",
                request.getPermission(), request.getCompanyId());
        ReferralAccessEvaluationResultDto result = authorizationService.evaluateAccess(authentication, request);
        return ResponseEntity.ok(ApiResponse.success("Referral access evaluation completed successfully", result));
    }
}

