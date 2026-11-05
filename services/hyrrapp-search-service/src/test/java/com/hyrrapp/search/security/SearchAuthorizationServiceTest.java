package com.hyrrapp.search.security;

import com.hyrrapp.search.document.SearchEntityType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Module 37 — Search Authorization Service Unit Tests")
class SearchAuthorizationServiceTest {

    private SearchAuthorizationService authService;

    @BeforeEach
    void setUp() {
        authService = new DefaultSearchAuthorizationService();
    }

    private SearchPrincipal createPrincipal(Long userId, String role, Long companyId) {
        return SearchPrincipal.of(userId, "user" + userId + "@example.com", role, companyId);
    }

    @Nested
    @DisplayName("Domain Access Controls")
    class DomainAccessTests {

        @Test
        @DisplayName("Public domains (JOB, COMPANY) allow anonymous access")
        void publicDomainsAllowAnonymous() {
            assertThat(authService.hasDomainAccess(SearchEntityType.JOB, null)).isTrue();
            assertThat(authService.hasDomainAccess(SearchEntityType.COMPANY, null)).isTrue();
        }

        @Test
        @DisplayName("Public domains (JOB, COMPANY) allow standard user access")
        void publicDomainsAllowUser() {
            SearchPrincipal user = createPrincipal(1L, "USER", 10L);
            assertThat(authService.hasDomainAccess(SearchEntityType.JOB, user)).isTrue();
            assertThat(authService.hasDomainAccess(SearchEntityType.COMPANY, user)).isTrue();
        }

        @Test
        @DisplayName("Candidate domain rejects anonymous and non-recruiter users")
        void candidateDomainRejectsUnprivilegedUsers() {
            assertThat(authService.hasDomainAccess(SearchEntityType.CANDIDATE, null)).isFalse();

            SearchPrincipal user = createPrincipal(1L, "USER", 10L);
            assertThat(authService.hasDomainAccess(SearchEntityType.CANDIDATE, user)).isFalse();

            SearchPrincipal candidate = createPrincipal(2L, "CANDIDATE", null);
            assertThat(authService.hasDomainAccess(SearchEntityType.CANDIDATE, candidate)).isFalse();

            assertThatThrownBy(() -> authService.assertDomainAccess(SearchEntityType.CANDIDATE, user))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Recruiter, company admin, or administrator authorization required");
        }

        @Test
        @DisplayName("Candidate domain permits all authorized recruiter and admin roles")
        void candidateDomainPermitsRecruiterAndAdminRoles() {
            List<String> authorizedRoles = List.of(
                    "RECRUITER", "HIRING_MANAGER", "COMPANY_ADMIN", "COMPANY_OWNER",
                    "ADMIN", "SUPER_ADMIN", "SUPERADMIN", "INTERNAL_SERVICE"
            );

            for (String role : authorizedRoles) {
                SearchPrincipal principal = createPrincipal(99L, role, 10L);
                assertThat(authService.hasDomainAccess(SearchEntityType.CANDIDATE, principal))
                        .as("Role %s should have candidate access", role)
                        .isTrue();
            }
        }

        @Test
        @DisplayName("Module 40: Interviewer role has access to JOB and COMPANY, but is rejected for CANDIDATE and DOCUMENT")
        void interviewerDomainAccessBoundary() {
            SearchPrincipal interviewer = createPrincipal(50L, "INTERVIEWER", 10L);
            assertThat(authService.hasDomainAccess(SearchEntityType.JOB, interviewer)).isTrue();
            assertThat(authService.hasDomainAccess(SearchEntityType.COMPANY, interviewer)).isTrue();
            assertThat(authService.hasDomainAccess(SearchEntityType.CANDIDATE, interviewer)).isFalse();
            assertThat(authService.hasDomainAccess(SearchEntityType.DOCUMENT, interviewer)).isFalse();

            assertThatThrownBy(() -> authService.assertDomainAccess(SearchEntityType.CANDIDATE, interviewer))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Recruiter, company admin, or administrator authorization required");

            assertThatThrownBy(() -> authService.assertDomainAccess(SearchEntityType.DOCUMENT, interviewer))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Authentication and trusted tenant context required");
        }

        @Test
        @DisplayName("Module 40: Company Admin and Company Owner have access to CANDIDATE and DOCUMENT within tenant")
        void companyAdminAndOwnerDomainAccess() {
            SearchPrincipal admin = createPrincipal(60L, "COMPANY_ADMIN", 10L);
            SearchPrincipal owner = createPrincipal(70L, "COMPANY_OWNER", 10L);

            assertThat(authService.hasDomainAccess(SearchEntityType.CANDIDATE, admin)).isTrue();
            assertThat(authService.hasDomainAccess(SearchEntityType.DOCUMENT, admin)).isTrue();

            assertThat(authService.hasDomainAccess(SearchEntityType.CANDIDATE, owner)).isTrue();
            assertThat(authService.hasDomainAccess(SearchEntityType.DOCUMENT, owner)).isTrue();
        }

        @Test
        @DisplayName("Document domain requires recruiter/admin role AND tenant context")
        void documentDomainRequiresRecruiterAndTenant() {
            // Recruiter without companyId cannot search documents
            SearchPrincipal recruiterNoTenant = createPrincipal(10L, "RECRUITER", null);
            assertThat(authService.hasDomainAccess(SearchEntityType.DOCUMENT, recruiterNoTenant)).isFalse();

            // Recruiter with companyId can search documents
            SearchPrincipal recruiterWithTenant = createPrincipal(10L, "RECRUITER", 100L);
            assertThat(authService.hasDomainAccess(SearchEntityType.DOCUMENT, recruiterWithTenant)).isTrue();

            // Platform admin can search documents even without companyId
            SearchPrincipal admin = createPrincipal(1L, "ADMIN", null);
            assertThat(authService.hasDomainAccess(SearchEntityType.DOCUMENT, admin)).isTrue();
        }

        @Test
        @DisplayName("filterPermittedDomains filters out unauthorized domains without failing")
        void filterPermittedDomainsFiltersUnauthorized() {
            SearchPrincipal normalUser = createPrincipal(5L, "USER", 10L);
            List<SearchEntityType> requested = List.of(
                    SearchEntityType.JOB, SearchEntityType.COMPANY,
                    SearchEntityType.CANDIDATE, SearchEntityType.DOCUMENT
            );

            List<SearchEntityType> permitted = authService.filterPermittedDomains(requested, normalUser);
            assertThat(permitted).containsExactly(SearchEntityType.JOB, SearchEntityType.COMPANY);
        }
    }

    @Nested
    @DisplayName("Tenant Isolation and Anti-Spoofing")
    class TenantIsolationTests {

        @Test
        @DisplayName("Unauthenticated request cannot specify clientRequestedTenantId")
        void unauthenticatedCannotSpecifyTenant() {
            assertThatThrownBy(() -> authService.resolveEffectiveTenantId(100L, null))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("unauthenticated requests cannot specify a tenant context");
        }

        @Test
        @DisplayName("Unauthenticated request with null tenant returns null")
        void unauthenticatedNullTenantReturnsNull() {
            assertThat(authService.resolveEffectiveTenantId(null, null)).isNull();
        }

        @Test
        @DisplayName("Authenticated user cannot spoof different tenantId")
        void userCannotSpoofTenantId() {
            SearchPrincipal recruiter = createPrincipal(10L, "RECRUITER", 100L);

            // Specifying own companyId is allowed
            assertThat(authService.resolveEffectiveTenantId(100L, recruiter)).isEqualTo(100L);

            // Omitting tenantId defaults to principal's companyId
            assertThat(authService.resolveEffectiveTenantId(null, recruiter)).isEqualTo(100L);

            // Specifying a different companyId is rejected
            assertThatThrownBy(() -> authService.resolveEffectiveTenantId(999L, recruiter))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("client-supplied tenantId cannot override authenticated server-side tenant context");
        }

        @Test
        @DisplayName("Platform admin can query any tenant or all tenants")
        void platformAdminCanSpecifyAnyTenant() {
            SearchPrincipal admin = createPrincipal(1L, "ADMIN", null);

            assertThat(authService.resolveEffectiveTenantId(200L, admin)).isEqualTo(200L);
            assertThat(authService.resolveEffectiveTenantId(null, admin)).isNull();
        }

        @Test
        @DisplayName("Document query filter boundaries reject mismatching companyId filter")
        void validateTenantFilterBoundariesRejectsTampering() {
            SearchPrincipal recruiter = createPrincipal(10L, "RECRUITER", 100L);

            Map<String, Object> maliciousFilter = Map.of("companyId", 999L);
            List<SearchEntityType> docDomain = List.of(SearchEntityType.DOCUMENT);

            assertThatThrownBy(() -> authService.validateTenantFilterBoundaries(maliciousFilter, docDomain, recruiter))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("filter companyId cannot override authenticated tenant boundary");
        }
    }

    @Nested
    @DisplayName("Facet and Metadata Shielding")
    class FacetAccessTests {

        @Test
        @DisplayName("Global facets (companyId == null) are accessible by all")
        void globalFacetsAccessibleByAll() {
            authService.assertFacetAccess(null, null);

            SearchPrincipal user = createPrincipal(1L, "USER", 10L);
            authService.assertFacetAccess(null, user);
        }

        @Test
        @DisplayName("Company-specific facets require authentication")
        void companyFacetsRequireAuth() {
            assertThatThrownBy(() -> authService.assertFacetAccess(100L, null))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("authentication required to access company-specific facets");
        }

        @Test
        @DisplayName("Cross-company facet inspection is blocked for non-admins")
        void crossCompanyFacetInspectionBlocked() {
            SearchPrincipal userFromCompany10 = createPrincipal(1L, "USER", 10L);

            // Permitted for own company
            authService.assertFacetAccess(10L, userFromCompany10);

            // Denied for competitor company 20
            assertThatThrownBy(() -> authService.assertFacetAccess(20L, userFromCompany10))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("insufficient permissions to access facets for company 20");
        }

        @Test
        @DisplayName("Platform admin can inspect any company's facets")
        void adminCanInspectAnyCompanyFacets() {
            SearchPrincipal admin = createPrincipal(1L, "SUPER_ADMIN", null);
            authService.assertFacetAccess(999L, admin);
        }
    }

    @Nested
    @DisplayName("Snippet Sanitization")
    class SnippetSanitizationTests {

        @Test
        @DisplayName("Sanitizes email and phone for unprivileged users")
        void redactsPiiForUnprivileged() {
            SearchPrincipal user = createPrincipal(5L, "USER", 10L);
            String snippet = "Contact john.doe@example.com or call +1-555-123-4567 for recruitment inquiries.";

            String sanitized = authService.sanitizeSnippet(snippet, SearchEntityType.CANDIDATE, user);
            assertThat(sanitized).doesNotContain("john.doe@example.com");
            assertThat(sanitized).doesNotContain("555-123-4567");
            assertThat(sanitized).contains("[REDACTED_EMAIL]");
            assertThat(sanitized).contains("[REDACTED_PHONE]");
        }

        @Test
        @DisplayName("Preserves snippet details for authorized recruiters")
        void preservesPiiForRecruiter() {
            SearchPrincipal recruiter = createPrincipal(10L, "RECRUITER", 10L);
            String snippet = "Contact john.doe@example.com or call +1-555-123-4567 for recruitment inquiries.";

            String raw = authService.sanitizeSnippet(snippet, SearchEntityType.CANDIDATE, recruiter);
            assertThat(raw).isEqualTo(snippet);
        }
    }

    @Nested
    @DisplayName("Authentication Assertions")
    class AuthenticationAssertionTests {

        @Test
        @DisplayName("Fails closed when principal is missing or anonymous")
        void failsClosedWhenUnauthenticated() {
            assertThatThrownBy(() -> authService.assertAuthenticated(null, "view history"))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Authentication required to view history");

            SearchPrincipal anonymousNoId = SearchPrincipal.builder().id(null).build();
            assertThatThrownBy(() -> authService.assertAuthenticated(anonymousNoId, "view history"))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Authentication required to view history");
        }

        @Test
        @DisplayName("Succeeds when valid principal is present")
        void succeedsWhenAuthenticated() {
            SearchPrincipal principal = createPrincipal(100L, "USER", 1L);
            authService.assertAuthenticated(principal, "view history");
        }
    }
}
