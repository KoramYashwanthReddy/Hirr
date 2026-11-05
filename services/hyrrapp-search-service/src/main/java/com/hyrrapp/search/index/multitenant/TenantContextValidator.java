package com.hyrrapp.search.index.multitenant;

import com.hyrrapp.search.document.SearchDocumentEnvelope;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Validates tenant identity, enforces tenant boundaries, and protects against
 * cross-tenant data leakage and tenant parameter injection attacks.
 */
@Slf4j
@Component
public class TenantContextValidator {

    private static final Pattern SAFE_TENANT_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{1,64}$");

    /**
     * Validates that a numeric company/tenant ID is a valid positive integer.
     */
    public void validateCompanyId(Long companyId) {
        if (companyId == null) {
            throw new IllegalArgumentException("Tenant companyId must not be null for tenant-scoped operations");
        }
        if (companyId <= 0) {
            throw new IllegalArgumentException("Tenant companyId must be a positive integer, got: " + companyId);
        }
    }

    /**
     * Validates that a tenant string (e.g. partition key or namespace) adheres to safe alphanumeric format,
     * preventing path traversal or OpenSearch wildcard/query DSL injection.
     */
    public void validateTenantString(String tenantStr) {
        if (tenantStr == null || tenantStr.isBlank()) {
            throw new IllegalArgumentException("Tenant string identifier must not be null or blank");
        }
        String trimmed = tenantStr.trim();
        if (!SAFE_TENANT_PATTERN.matcher(trimmed).matches()) {
            throw new IllegalArgumentException("Unsafe tenant string format: '" + tenantStr + "'. Only alphanumeric, hyphens, and underscores (1-64 chars) permitted.");
        }
    }

    /**
     * Enforces that an operation originating from an authenticated tenant context
     * cannot access or manipulate resources belonging to another tenant.
     */
    public void enforceTenantBoundary(Long authenticatedCompanyId, Long targetCompanyId) {
        validateCompanyId(authenticatedCompanyId);
        validateCompanyId(targetCompanyId);

        if (!Objects.equals(authenticatedCompanyId, targetCompanyId)) {
            String msg = String.format(
                    "Cross-tenant violation: Authenticated companyId [%d] cannot access resource owned by companyId [%d]",
                    authenticatedCompanyId, targetCompanyId
            );
            log.warn("SECURITY WARNING: {}", msg);
            throw new SecurityException(msg);
        }
    }

    /**
     * Validates that a document being indexed complies with the index family's tenancy requirements.
     */
    public void validateDocumentTenantScoping(IndexFamily family, SearchDocumentEnvelope envelope) {
        Objects.requireNonNull(family, "IndexFamily must not be null");
        Objects.requireNonNull(envelope, "SearchDocumentEnvelope must not be null");

        if (family.isTenantScoped()) {
            if (envelope.getCompanyId() == null) {
                throw new IllegalArgumentException(String.format(
                        "Index family [%s] is tenant-scoped, but document [%s] is missing mandatory companyId",
                        family.name(), envelope.getId()
                ));
            }
            validateCompanyId(envelope.getCompanyId());
        }
    }

    /**
     * Checks if cross-tenant access is permitted between the caller and requested company context.
     */
    public boolean isAccessPermitted(Long authenticatedCompanyId, Long requestedCompanyId, boolean isSuperAdmin) {
        if (isSuperAdmin) {
            return true;
        }
        if (authenticatedCompanyId == null || requestedCompanyId == null) {
            return false;
        }
        return Objects.equals(authenticatedCompanyId, requestedCompanyId);
    }
}

