package com.hyrrapp.modules.support.tenant.service;

import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.support.tenant.dto.CompanyTenantScopeDto;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Enforces persisted company membership before support tickets are assigned to a tenant. */
@Service
public class SupportCompanyMembershipService {
    private static final Pattern CANONICAL_COMPANY_ID = Pattern.compile("(?i)^(?:COMP-)?([1-9][0-9]*)$");

    private final TenantAuthorizationService tenantAuthorizationService;
    private final TenantSecurityBoundaryService tenantSecurityBoundaryService;

    public SupportCompanyMembershipService(TenantAuthorizationService tenantAuthorizationService,
                                           TenantSecurityBoundaryService tenantSecurityBoundaryService) {
        this.tenantAuthorizationService = tenantAuthorizationService;
        this.tenantSecurityBoundaryService = tenantSecurityBoundaryService;
    }

    public void requireMembership(Long userId, String companyId) {
        if (userId == null || !StringUtils.hasText(companyId)) {
            throw new AccessDeniedException("A persisted user and company tenant are required");
        }

        Long tenantId = resolveTenantId(companyId.trim());
        if (tenantId == null || !tenantAuthorizationService.isUserAuthorizedForTenant(userId, tenantId)) {
            throw new AccessDeniedException("User is not an active member of the requested company");
        }
    }

    private Long resolveTenantId(String companyId) {
        Matcher matcher = CANONICAL_COMPANY_ID.matcher(companyId);
        if (matcher.matches()) {
            try {
                return Long.valueOf(matcher.group(1));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        if (tenantSecurityBoundaryService == null) {
            return null;
        }
        return tenantSecurityBoundaryService.getKnownTenantScopes().stream()
                .filter(scope -> companyId.equalsIgnoreCase(scope.getCompanyId()))
                .map(CompanyTenantScopeDto::getNumericCompanyId)
                .filter(id -> id != null && id > 0)
                .findFirst()
                .orElse(null);
    }
}
