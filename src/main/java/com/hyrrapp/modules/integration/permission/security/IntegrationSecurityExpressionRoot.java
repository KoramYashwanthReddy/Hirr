package com.hyrrapp.modules.integration.permission.security;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.model.IntegrationCapability;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.permission.model.IntegrationPermission;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/**
 * Spring Security SpEL evaluator bean for integration permissions.
 * Usage in @PreAuthorize:
 *   @PreAuthorize("@integrationSecurity.hasPermission(authentication, 'INTEGRATION_INSTANCE_READ')")
 *   @PreAuthorize("@integrationSecurity.hasPermission(authentication, 'INTEGRATION_INSTANCE_CREATE', #scope, #companyId)")
 */
@Slf4j
@Component("integrationSecurity")
@RequiredArgsConstructor
public class IntegrationSecurityExpressionRoot {

    private final IntegrationAuthorizationService authorizationService;

    public boolean hasPermission(Authentication authentication, String permissionName) {
        return hasPermission(authentication, permissionName, null, null);
    }

    public boolean hasPermission(Authentication authentication, String permissionName, IntegrationScope scope, Long targetCompanyId) {
        if (authentication == null || !authentication.isAuthenticated() || authentication.getPrincipal() == null) {
            return false;
        }

        if (!(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            return false;
        }

        try {
            IntegrationPermission perm = IntegrationPermission.fromString(permissionName);
            if (perm == null) {
                return false;
            }
            IntegrationScope targetScope = scope != null ? scope : (targetCompanyId != null ? IntegrationScope.COMPANY : IntegrationScope.PLATFORM);
            return authorizationService.hasPermission(principal, perm, targetScope, targetCompanyId);
        } catch (Exception e) {
            log.warn("Integration permission evaluation failed for user {}: {}", authentication.getName(), e.getMessage());
            return false;
        }
    }

    public boolean hasCapability(Authentication authentication, String capabilityName, IntegrationScope scope, Long targetCompanyId) {
        if (authentication == null || !authentication.isAuthenticated() || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            return false;
        }

        try {
            IntegrationCapability cap = IntegrationCapability.valueOf(capabilityName.trim().toUpperCase());
            IntegrationScope targetScope = scope != null ? scope : (targetCompanyId != null ? IntegrationScope.COMPANY : IntegrationScope.PLATFORM);
            return authorizationService.hasCapability(principal, cap, targetScope, targetCompanyId);
        } catch (Exception e) {
            return false;
        }
    }

    public boolean canAccessCompany(Authentication authentication, Long companyId) {
        if (authentication == null || !authentication.isAuthenticated() || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            return false;
        }
        return authorizationService.canAccessScope(principal, IntegrationScope.COMPANY, companyId);
    }
}
