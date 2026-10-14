package com.hyrrapp.modules.integration.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.dto.RoleCapabilityMatrixItemDto;
import com.hyrrapp.modules.integration.model.IntegrationCapability;
import com.hyrrapp.modules.integration.model.IntegrationScope;

import java.util.List;

public interface IntegrationAuthorizationService {

    /**
     * Check if the authenticated user has permission to perform the given capability on the scope.
     */
    boolean hasCapability(UserPrincipal principal, IntegrationCapability capability, IntegrationScope scope, Long targetCompanyId);

    /**
     * Check if the authenticated user has permission to perform a global/scope-neutral capability (e.g. MANAGE_CATALOG).
     */
    default boolean hasCapability(UserPrincipal principal, IntegrationCapability capability) {
        return hasCapability(principal, capability, IntegrationScope.PLATFORM, null);
    }

    /**
     * Check if the user is authorized to view diagnostics and findings for the given scope.
     */
    boolean canAccessScope(UserPrincipal principal, IntegrationScope scope, Long targetCompanyId);

    /**
     * Check if the user is authorized to trigger an integration audit.
     */
    boolean canTriggerAudit(UserPrincipal principal);

    /**
     * Retrieve the verified role-to-capability matrix for all platform and company roles.
     */
    List<RoleCapabilityMatrixItemDto> getFullCapabilityMatrix();

    /**
     * Retrieve the permitted capabilities for the current authenticated user.
     */
    List<RoleCapabilityMatrixItemDto> getCapabilitiesForUser(UserPrincipal principal);

    /**
     * Determine the user's primary company ID (if associated with an active company).
     */
    Long resolvePrimaryCompanyId(UserPrincipal principal);

    /**
     * Check if the authenticated user has the specified IntegrationPermission on the given scope.
     */
    boolean hasPermission(UserPrincipal principal, com.hyrrapp.modules.integration.permission.model.IntegrationPermission permission, IntegrationScope scope, Long targetCompanyId);

    /**
     * Check if the authenticated user has the specified global IntegrationPermission.
     */
    default boolean hasPermission(UserPrincipal principal, com.hyrrapp.modules.integration.permission.model.IntegrationPermission permission) {
        return hasPermission(principal, permission, IntegrationScope.PLATFORM, null);
    }

    /**
     * Retrieve all role integration permission configurations for a company (or defaults).
     */
    List<com.hyrrapp.modules.integration.permission.dto.RoleIntegrationPermissionsDto> getCompanyRolePermissions(UserPrincipal principal, Long companyId);

    /**
     * Update configured integration permissions for a specific company role.
     */
    com.hyrrapp.modules.integration.permission.dto.RoleIntegrationPermissionsDto updateCompanyRolePermissions(
            UserPrincipal principal,
            Long companyId,
            com.hyrrapp.modules.integration.permission.dto.UpdateRoleIntegrationPermissionsRequest request);
}
