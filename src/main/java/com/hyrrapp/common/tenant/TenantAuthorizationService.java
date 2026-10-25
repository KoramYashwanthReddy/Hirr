package com.hyrrapp.common.tenant;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyRole;
import jakarta.servlet.http.HttpServletRequest;

public interface TenantAuthorizationService {

    TenantContextDescriptor resolveAndValidateTenant(UserPrincipal principal, HttpServletRequest request);

    TenantContextDescriptor resolveAndValidateTenant(UserPrincipal principal, Long requestedTenantId);

    void validateTenantAccess(Long tenantId, UserPrincipal principal);

    void requireTenantRole(Long tenantId, UserPrincipal principal, CompanyRole... allowedRoles);

    boolean isUserAuthorizedForTenant(Long userId, Long tenantId);
}
