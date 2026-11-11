package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.ReferralPermission;
import com.hyrrapp.modules.referral.model.ReferralPermissionCategory;
import com.hyrrapp.modules.referral.model.ReferralPermissionScope;
import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.Set;

/**
 * Enterprise Authorization Service for HirrApp Module 05:
 * Referral Role-Based Access Control & Permission Matrix.
 * Enforces platform-vs-company privilege boundaries, active company membership,
 * resource ownership, and least-privilege access control.
 */
public interface ReferralAuthorizationService {

    /**
     * Retrieves the high-level overview of the Referral RBAC & Permission Matrix.
     */
    ReferralPermissionMatrixOverviewDto getMatrixOverview();

    /**
     * Retrieves all canonical referral permission definitions with optional category and scope filtering.
     */
    List<ReferralPermissionDefinitionDto> getPermissionDefinitions(
            ReferralPermissionCategory category,
            ReferralPermissionScope scope
    );

    /**
     * Retrieves the complete role-to-permission matrix for platform and company roles.
     */
    List<ReferralRolePermissionMappingDto> getRolePermissionMappings();

    /**
     * Resolves the effective referral permissions for the authenticated user within an optional company context.
     */
    ReferralEffectivePermissionsDto getEffectivePermissions(Authentication authentication, Long companyId);

    /**
     * Evaluates whether the authenticated user (or simulated role context for diagnostics) is permitted
     * to perform the specified referral permission.
     */
    ReferralAccessEvaluationResultDto evaluateAccess(
            Authentication authentication,
            ReferralAccessEvaluationRequest request
    );

    /**
     * Checks whether the authenticated user holds a platform or authenticated-scope permission.
     */
    boolean hasPermission(Authentication authentication, ReferralPermission permission);

    /**
     * Checks whether the authenticated user holds a company-scoped permission in the specified company.
     */
    boolean hasCompanyPermission(Authentication authentication, ReferralPermission permission, Long companyId);

    /**
     * Checks whether the authenticated user holds a personal resource-ownership permission for the target owner ID.
     */
    boolean hasPersonalPermission(
            Authentication authentication,
            ReferralPermission permission,
            Long resourceOwnerUserId,
            Long companyId
    );

    /**
     * Enforces that the authenticated user holds the specified permission, throwing UnauthorizedException (401)
     * or ReferralAccessDeniedException (403) if denied.
     */
    void requirePermission(Authentication authentication, ReferralPermission permission);

    /**
     * Enforces that the authenticated user holds the specified company-scoped permission for the target company.
     */
    void requireCompanyPermission(Authentication authentication, ReferralPermission permission, Long companyId);

    /**
     * Enforces that the authenticated user owns the target resource or holds authorized oversight in the company.
     */
    void requirePersonalPermission(
            Authentication authentication,
            ReferralPermission permission,
            Long resourceOwnerUserId,
            Long companyId
    );

    /**
     * Returns the immutable set of permissions granted to a platform Role.
     */
    Set<ReferralPermission> getPermissionsForPlatformRole(String roleName);

    /**
     * Returns the immutable set of permissions granted to a company-scoped CompanyRole.
     */
    Set<ReferralPermission> getPermissionsForCompanyRole(String companyRoleName);
}

