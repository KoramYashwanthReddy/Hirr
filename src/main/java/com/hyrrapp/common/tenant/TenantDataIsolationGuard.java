package com.hyrrapp.common.tenant;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Enterprise Guard for preventing cross-tenant data leakage and resource probing.
 * Enforces that a requested business resource belongs to the currently authorized tenant context.
 *
 * CRITICAL RULE: Throws ResourceNotFoundException rather than AccessDeniedException
 * to prevent attackers from enumerating the existence of other tenants' private resources.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TenantDataIsolationGuard {

    private final TenantSecurityAuditLogger auditLogger;

    public void assertBelongsToTenant(Long resourceCompanyId, String resourceType, Object resourceId) {
        if (resourceCompanyId == null) {
            return;
        }

        Long currentTenantId = TenantContextHolder.getTenantId();

        // Platform administrators have explicit cross-tenant visibility
        if (TenantContextHolder.isGlobalAdmin()) {
            return;
        }

        if (currentTenantId != null && !currentTenantId.equals(resourceCompanyId)) {
            TenantContextDescriptor descriptor = TenantContextHolder.getContext();
            String principal = descriptor != null ? descriptor.getUserEmail() : "unknown";

            auditLogger.logTenantEvent(
                    TenantSecurityAuditLogger.EventType.TENANT_DATA_ACCESS_DENIED,
                    currentTenantId,
                    principal,
                    TenantSecurityAuditLogger.Outcome.SECURITY_ALERT,
                    "Cross-tenant access blocked: Tried to access " + resourceType + " ID " + resourceId +
                            " belonging to tenant " + resourceCompanyId,
                    null
            );

            log.warn("Cross-tenant data access blocked: Tenant {} attempted to access {} ID {} owned by tenant {}",
                    currentTenantId, resourceType, resourceId, resourceCompanyId);

            // Generic Not Found prevents disclosure of resource existence in other tenants
            throw new ResourceNotFoundException(resourceType, "id", resourceId);
        }
    }

    /**
     * Strict fail-closed variant of assertBelongsToTenant that also rejects missing tenant context
     * when the caller is not an authorized global platform administrator.
     */
    public void assertStrictBelongsToTenant(Long resourceCompanyId, String resourceType, Object resourceId) {
        if (resourceCompanyId == null) {
            throw new UnauthorizedException("Resource tenant ownership cannot be null for " + resourceType);
        }
        if (TenantContextHolder.isGlobalAdmin()) {
            return;
        }
        Long currentTenantId = TenantContextHolder.getTenantId();
        if (currentTenantId == null) {
            auditLogger.logTenantEvent(
                    TenantSecurityAuditLogger.EventType.TENANT_ACCESS_DENIED,
                    resourceCompanyId,
                    "anonymous_or_unresolved",
                    TenantSecurityAuditLogger.Outcome.DENIED,
                    "Missing verified tenant context when accessing " + resourceType + " ID " + resourceId,
                    null
            );
            throw new UnauthorizedException("A verified tenant context is required to access " + resourceType);
        }
        assertBelongsToTenant(resourceCompanyId, resourceType, resourceId);
    }
}
