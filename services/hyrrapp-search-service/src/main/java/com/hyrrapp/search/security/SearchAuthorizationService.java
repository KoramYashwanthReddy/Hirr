package com.hyrrapp.search.security;

import com.hyrrapp.search.document.SearchEntityType;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Centralized Search Authorization and Tenant Isolation Boundary (Module 37).
 *
 * <p>Enforces authoritative server-side security boundaries for the Hirr Unified Search Platform (HUSP).
 * Prevents direct and indirect authorization bypass, privilege escalation, cross-tenant data leakage,
 * and metadata leakage across search results, facets, aggregations, autocomplete, and query suggestions.</p>
 */
public interface SearchAuthorizationService {

    /**
     * Evaluates whether the given principal has permission to search across the specified entity domain.
     *
     * @param domain the entity type being queried (e.g. JOB, COMPANY, CANDIDATE, DOCUMENT)
     * @param principal the authenticated caller principal (may be null for anonymous public searches)
     * @return true if access is permitted; false otherwise
     */
    boolean hasDomainAccess(SearchEntityType domain, SearchPrincipal principal);

    /**
     * Asserts that the caller has permission to search across the specified entity domain.
     * Fails closed by throwing {@link org.springframework.security.access.AccessDeniedException}
     * if the caller lacks authorization.
     *
     * @param domain the entity type being queried
     * @param principal the authenticated caller principal
     * @throws org.springframework.security.access.AccessDeniedException if authorization fails
     */
    void assertDomainAccess(SearchEntityType domain, SearchPrincipal principal);

    /**
     * Asserts that the caller has permission to search across all requested entity domains.
     * Fails closed if any single domain is unauthorized.
     *
     * @param domains collection of entity types requested
     * @param principal the authenticated caller principal
     * @throws org.springframework.security.access.AccessDeniedException if any domain is unauthorized
     */
    void assertDomainAccess(Collection<SearchEntityType> domains, SearchPrincipal principal);

    /**
     * Filters a requested collection of entity domains down to only those the caller is authorized to view.
     * Non-privileged callers querying multi-domain endpoints (e.g. category=ALL) receive results only
     * from authorized domains without leaking metadata or causing query failures.
     *
     * @param domains collection of requested entity types
     * @param principal the authenticated caller principal
     * @return unmodifiable list of permitted entity types
     */
    List<SearchEntityType> filterPermittedDomains(Collection<SearchEntityType> domains, SearchPrincipal principal);

    /**
     * Resolves the authoritative effective tenant ID for query execution and aggregation.
     *
     * <p>Enforces strict server-side anti-spoofing rules:
     * <ul>
     *   <li>Unauthenticated callers cannot supply a client tenantId.</li>
     *   <li>Non-platform admin callers cannot override their own authenticated companyId with a different tenantId.</li>
     *   <li>Platform admins (ADMIN, SUPER_ADMIN, INTERNAL_SERVICE) may specify an explicit tenantId or query globally (null).</li>
     * </ul>
     * </p>
     *
     * @param clientRequestedTenantId client-supplied tenant ID (from header, param, or body)
     * @param principal the authenticated caller principal
     * @return the authoritative effective tenant ID (or null for platform admin global cross-tenant queries)
     * @throws org.springframework.security.access.AccessDeniedException if tenant boundary is violated
     */
    Long resolveEffectiveTenantId(Long clientRequestedTenantId, SearchPrincipal principal);

    /**
     * Validates that filter parameters (e.g. {@code companyId} in filter criteria) do not violate
     * tenant boundaries for tenant-isolated domains (such as {@link SearchEntityType#DOCUMENT}).
     *
     * @param normalizedFilterMap normalized filter key-value pairs
     * @param entities entity types requested
     * @param principal the authenticated caller principal
     * @throws org.springframework.security.access.AccessDeniedException if filter violates tenant isolation
     */
    void validateTenantFilterBoundaries(
            Map<String, Object> normalizedFilterMap,
            Collection<SearchEntityType> entities,
            SearchPrincipal principal
    );

    /**
     * Asserts that the caller has permission to inspect company-scoped facets or aggregations.
     * Prevents unauthorized cross-tenant intelligence gathering (e.g. competitor salary ranges or department structures).
     *
     * @param requestedCompanyId the company ID requested for facet scoping
     * @param principal the authenticated caller principal
     * @throws org.springframework.security.access.AccessDeniedException if unauthorized
     */
    void assertFacetAccess(Long requestedCompanyId, SearchPrincipal principal);

    /**
     * Verifies that the caller is authenticated. Fails closed with
     * {@link org.springframework.security.access.AccessDeniedException} if the principal is missing or anonymous.
     *
     * @param principal the authenticated caller principal
     * @param operation description of the protected operation for diagnostic logging
     * @throws org.springframework.security.access.AccessDeniedException if unauthenticated
     */
    void assertAuthenticated(SearchPrincipal principal, String operation);

    /**
     * Determines whether the principal possesses recruiter or administrative privileges.
     *
     * @param principal the authenticated caller principal
     * @return true if principal has recruiter or admin role
     */
    boolean isRecruiterOrAdmin(SearchPrincipal principal);

    /**
     * Determines whether the principal is a platform administrator with cross-tenant authority.
     *
     * @param principal the authenticated caller principal
     * @return true if principal has platform admin or internal service role
     */
    boolean isPlatformAdmin(SearchPrincipal principal);

    /**
     * Redacts sensitive information from document or candidate snippets if the caller does not hold
     * elevated permissions.
     *
     * @param snippet raw snippet text
     * @param domain entity domain of the snippet
     * @param principal the authenticated caller principal
     * @return sanitized snippet text
     */
    String sanitizeSnippet(String snippet, SearchEntityType domain, SearchPrincipal principal);
}

