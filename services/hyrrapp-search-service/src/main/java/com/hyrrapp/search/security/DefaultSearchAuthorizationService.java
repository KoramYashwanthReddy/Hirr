package com.hyrrapp.search.security;

import com.hyrrapp.search.document.SearchEntityType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Default production implementation of {@link SearchAuthorizationService} (Module 37).
 *
 * <p>Centralizes domain-level permissions, server-side tenant boundary enforcement,
 * facet intelligence shielding, fail-closed assertions, and metadata/snippet sanitization.</p>
 */
@Slf4j
@Service
public class DefaultSearchAuthorizationService implements SearchAuthorizationService {

    private static final Set<String> RECRUITER_ROLES = Set.of(
            "ROLE_RECRUITER",
            "ROLE_HIRING_MANAGER",
            "ROLE_COMPANY_ADMIN",
            "ROLE_COMPANY_OWNER",
            "ROLE_ADMIN",
            "ROLE_SUPER_ADMIN",
            "ROLE_SUPERADMIN",
            "ROLE_INTERNAL_SERVICE"
    );

    private static final Set<String> PLATFORM_ADMIN_ROLES = Set.of(
            "ROLE_ADMIN",
            "ROLE_SUPER_ADMIN",
            "ROLE_SUPERADMIN",
            "ROLE_INTERNAL_SERVICE"
    );

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "[a-zA-Z0-9_.+-]+@[a-zA-Z0-9-]+\\.[a-zA-Z0-9-.]+"
    );

    private static final Pattern PHONE_PATTERN = Pattern.compile(
            "(\\+?\\d{1,3}[-.\\s]?)?\\(?\\d{3}\\)?[-.\\s]?\\d{3}[-.\\s]?\\d{4}"
    );

    @Override
    public boolean hasDomainAccess(SearchEntityType domain, SearchPrincipal principal) {
        if (domain == null) {
            return false;
        }

        return switch (domain) {
            case JOB, COMPANY -> true;
            case CANDIDATE -> isRecruiterOrAdmin(principal);
            case DOCUMENT -> isRecruiterOrAdmin(principal)
                    && (isPlatformAdmin(principal) || (principal != null && principal.getCompanyId() != null));
            default -> false;
        };
    }

    @Override
    public void assertDomainAccess(SearchEntityType domain, SearchPrincipal principal) {
        if (!hasDomainAccess(domain, principal)) {
            String domainCode = domain != null ? domain.getCode() : "UNKNOWN";
            log.warn("Access denied to search domain '{}' for principal '{}'",
                    domainCode, principal != null ? principal.getUsername() : "anonymous");
            if (domain == SearchEntityType.CANDIDATE) {
                throw new AccessDeniedException("Access denied: Recruiter, company admin, or administrator authorization required to search talent database");
            }
            if (domain == SearchEntityType.DOCUMENT) {
                throw new AccessDeniedException("Access denied: Authentication and trusted tenant context required to search recruitment documents");
            }
            throw new AccessDeniedException("Access denied: insufficient permissions to access search domain " + domainCode);
        }
    }

    @Override
    public void assertDomainAccess(Collection<SearchEntityType> domains, SearchPrincipal principal) {
        if (domains == null || domains.isEmpty()) {
            return;
        }
        for (SearchEntityType domain : domains) {
            assertDomainAccess(domain, principal);
        }
    }

    @Override
    public List<SearchEntityType> filterPermittedDomains(Collection<SearchEntityType> domains, SearchPrincipal principal) {
        if (domains == null || domains.isEmpty()) {
            return List.of();
        }
        return domains.stream()
                .filter(domain -> hasDomainAccess(domain, principal))
                .toList();
    }

    @Override
    public Long resolveEffectiveTenantId(Long clientRequestedTenantId, SearchPrincipal principal) {
        Long principalCompanyId = principal != null ? principal.getCompanyId() : null;
        boolean platformAdmin = isPlatformAdmin(principal);

        if (clientRequestedTenantId != null) {
            if (principal == null) {
                log.warn("Security violation: unauthenticated request attempted to specify clientRequestedTenantId={}",
                        clientRequestedTenantId);
                throw new AccessDeniedException("Access denied: unauthenticated requests cannot specify a tenant context");
            }
            if (!platformAdmin) {
                if (principalCompanyId == null || !principalCompanyId.equals(clientRequestedTenantId)) {
                    log.warn("Security violation: principal '{}' with companyId={} attempted to override tenant to {}",
                            principal.getUsername(), principalCompanyId, clientRequestedTenantId);
                    throw new AccessDeniedException("Access denied: client-supplied tenantId cannot override authenticated server-side tenant context");
                }
            }
        }

        if (principalCompanyId != null) {
            return principalCompanyId;
        }

        if (platformAdmin) {
            return clientRequestedTenantId;
        }

        return null;
    }

    @Override
    public void validateTenantFilterBoundaries(
            Map<String, Object> normalizedFilterMap,
            Collection<SearchEntityType> entities,
            SearchPrincipal principal
    ) {
        if (entities == null || !entities.contains(SearchEntityType.DOCUMENT)) {
            return;
        }

        boolean platformAdmin = isPlatformAdmin(principal);
        Long principalCompanyId = principal != null ? principal.getCompanyId() : null;

        if (normalizedFilterMap != null && normalizedFilterMap.containsKey("companyId")) {
            Object filterVal = normalizedFilterMap.get("companyId");
            if (!platformAdmin) {
                if (principalCompanyId == null) {
                    throw new AccessDeniedException("Access denied: trusted tenant context required to search documents");
                }
                if (filterVal instanceof Long filterCompanyId && !principalCompanyId.equals(filterCompanyId)) {
                    log.warn("Security violation: principal '{}' attempted to query document filter companyId={}",
                            principal.getUsername(), filterCompanyId);
                    throw new AccessDeniedException("Access denied: filter companyId cannot override authenticated tenant boundary");
                } else if (filterVal instanceof Collection<?> col) {
                    boolean mismatch = col.stream().anyMatch(item -> !principalCompanyId.equals(item));
                    if (mismatch) {
                        log.warn("Security violation: principal '{}' attempted to query multi-value document filter companyId={}",
                                principal.getUsername(), col);
                        throw new AccessDeniedException("Access denied: filter companyId cannot override authenticated tenant boundary");
                    }
                }
            }
        }
    }

    @Override
    public void assertFacetAccess(Long requestedCompanyId, SearchPrincipal principal) {
        if (requestedCompanyId == null) {
            return; // Global public facet aggregation allowed
        }

        if (principal == null) {
            log.warn("Unauthenticated client attempted to access facets for companyId={}", requestedCompanyId);
            throw new AccessDeniedException("Access denied: authentication required to access company-specific facets");
        }

        if (isPlatformAdmin(principal)) {
            return; // Platform admins can inspect any tenant's facets
        }

        Long userCompanyId = principal.getCompanyId();
        if (userCompanyId != null && userCompanyId.equals(requestedCompanyId)) {
            return; // User belongs to the requested company
        }

        log.warn("Cross-company facet inspection denied: principal '{}' (company={}) requested companyId={}",
                principal.getUsername(), userCompanyId, requestedCompanyId);
        throw new AccessDeniedException("Access denied: insufficient permissions to access facets for company " + requestedCompanyId);
    }

    @Override
    public void assertAuthenticated(SearchPrincipal principal, String operation) {
        if (principal == null || principal.getId() == null) {
            log.warn("Unauthenticated access denied for operation: '{}'", operation);
            throw new AccessDeniedException("Authentication required to " + (operation != null ? operation : "perform this operation"));
        }
    }

    @Override
    public boolean isRecruiterOrAdmin(SearchPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) {
            return false;
        }
        return principal.getAuthorities().stream().anyMatch(a -> {
            String auth = a.getAuthority();
            return auth != null && RECRUITER_ROLES.contains(auth);
        });
    }

    @Override
    public boolean isPlatformAdmin(SearchPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) {
            return false;
        }
        return principal.getAuthorities().stream().anyMatch(a -> {
            String auth = a.getAuthority();
            return auth != null && PLATFORM_ADMIN_ROLES.contains(auth);
        });
    }

    @Override
    public String sanitizeSnippet(String snippet, SearchEntityType domain, SearchPrincipal principal) {
        if (snippet == null || snippet.isBlank()) {
            return snippet;
        }

        // If caller is platform admin or verified recruiter searching candidates/documents, keep raw snippet
        if (isPlatformAdmin(principal) || isRecruiterOrAdmin(principal)) {
            return snippet;
        }

        // For public or unprivileged contexts, redact PII patterns
        String sanitized = EMAIL_PATTERN.matcher(snippet).replaceAll("[REDACTED_EMAIL]");
        sanitized = PHONE_PATTERN.matcher(sanitized).replaceAll("[REDACTED_PHONE]");
        return sanitized;
    }
}
