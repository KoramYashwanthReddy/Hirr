package com.hyrrapp.search.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.api.DefaultUnifiedSearchExecutionAdapter;
import com.hyrrapp.search.api.SearchFilterCriterion;
import com.hyrrapp.search.api.UnifiedSearchRequest;
import com.hyrrapp.search.document.SearchEntityType;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Module 42 — Cross-Role Search Permissions and Tenant Isolation Comprehensive Integration Test Suite.
 *
 * <p>Verifies all 8 role personas, all 4 canonical search domains (JOB, COMPANY, CANDIDATE, DOCUMENT),
 * all search access surfaces, multi-tenant attack scenarios, and snippet PII sanitization.</p>
 */
@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 42 — Cross-Role Search Permissions and Tenant Isolation Verification")
class CrossRoleSearchAuthorizationIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private DefaultUnifiedSearchExecutionAdapter executionAdapter;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private SearchAuthorizationService authorizationService;

    private static final String TEST_SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970";
    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        signingKey = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        executionAdapter.setExecutionAvailable(true);
    }

    private String generateToken(Long userId, String email, String role, Long companyId) {
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("userId", userId)
                .claim("email", email)
                .claim("role", role)
                .claim("companyId", companyId)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(signingKey)
                .compact();
    }

    @Nested
    @DisplayName("Persona 1: Anonymous / Unauthenticated Caller")
    class AnonymousPersonaTests {

        @Test
        @DisplayName("Public domains (JOB, COMPANY) succeed for unauthenticated caller")
        void testPublicDomainsAllowed() throws Exception {
            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("software engineer")
                    .entityTypes(List.of("job", "company"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("CANDIDATE domain fails closed with 403 for unauthenticated caller")
        void testCandidateDomainForbidden() throws Exception {
            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("backend developer")
                    .entityTypes(List.of("candidate"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("DOCUMENT domain fails closed with 403 for unauthenticated caller")
        void testDocumentDomainForbidden() throws Exception {
            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("nda agreement")
                    .entityTypes(List.of("document"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("GET /api/v1/search/candidates fails closed with 403 for unauthenticated caller")
        void testGetCandidatesEndpointForbidden() throws Exception {
            mockMvc.perform(get("/api/v1/search/candidates?q=engineer"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Autocomplete with candidate domain fails closed with 403 for unauthenticated caller")
        void testAutocompleteCandidateForbidden() throws Exception {
            mockMvc.perform(get("/api/v1/search/autocomplete?q=john&domain=candidate"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Autocomplete with job domain succeeds for unauthenticated caller")
        void testAutocompleteJobAllowed() throws Exception {
            mockMvc.perform(get("/api/v1/search/autocomplete?q=developer&domain=job"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("Company-specific facets fail closed with 403 for unauthenticated caller")
        void testCompanyFacetsForbidden() throws Exception {
            mockMvc.perform(get("/api/v1/search/facets?companyId=10"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Governance administration endpoint fails closed with 403 for unauthenticated caller")
        void testGovernanceAdminForbidden() throws Exception {
            mockMvc.perform(get("/api/v1/search/admin/governance/overview"))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Persona 2: Candidate / General User (ROLE_USER / ROLE_CANDIDATE)")
    class CandidateGeneralUserPersonaTests {

        private String userToken;

        @BeforeEach
        void createToken() {
            userToken = generateToken(201L, "candidate@example.com", "USER", null);
        }

        @Test
        @DisplayName("Public search (JOB, COMPANY) succeeds for authenticated general user")
        void testPublicSearchAllowed() throws Exception {
            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("frontend react")
                    .entityTypes(List.of("job", "company"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + userToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("CANDIDATE domain search fails closed with 403 for general user")
        void testCandidateSearchForbidden() throws Exception {
            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("senior engineer")
                    .entityTypes(List.of("candidate"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + userToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("DOCUMENT domain search fails closed with 403 for general user")
        void testDocumentSearchForbidden() throws Exception {
            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("offer letter")
                    .entityTypes(List.of("document"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + userToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("GET /api/v1/search/candidates fails closed with 403 for general user")
        void testGetCandidatesForbidden() throws Exception {
            mockMvc.perform(get("/api/v1/search/candidates?q=engineer")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Autocomplete with candidate domain fails closed with 403 for general user")
        void testAutocompleteCandidateForbidden() throws Exception {
            mockMvc.perform(get("/api/v1/search/autocomplete?q=sarah&domain=candidate")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Company-specific facets fail closed with 403 for general user without company")
        void testCompanyFacetsForbidden() throws Exception {
            mockMvc.perform(get("/api/v1/search/facets?companyId=10")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Governance administration fails closed with 403 for general user")
        void testGovernanceAdminForbidden() throws Exception {
            mockMvc.perform(get("/api/v1/search/admin/governance/overview")
                            .header("Authorization", "Bearer " + userToken))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Persona 3: Interviewer (ROLE_INTERVIEWER)")
    class InterviewerPersonaTests {

        private String interviewerToken;

        @BeforeEach
        void createToken() {
            interviewerToken = generateToken(301L, "interviewer@company10.com", "INTERVIEWER", 10L);
        }

        @Test
        @DisplayName("Public search (JOB, COMPANY) succeeds for interviewer")
        void testPublicSearchAllowed() throws Exception {
            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("platform engineer")
                    .entityTypes(List.of("job", "company"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + interviewerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("CANDIDATE domain search fails closed with 403 for interviewer")
        void testCandidateSearchForbidden() throws Exception {
            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("full stack developer")
                    .entityTypes(List.of("candidate"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + interviewerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("DOCUMENT domain search fails closed with 403 for interviewer")
        void testDocumentSearchForbidden() throws Exception {
            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("interview rubric")
                    .entityTypes(List.of("document"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + interviewerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("GET /api/v1/search/candidates fails closed with 403 for interviewer")
        void testGetCandidatesForbidden() throws Exception {
            mockMvc.perform(get("/api/v1/search/candidates?q=engineer")
                            .header("Authorization", "Bearer " + interviewerToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Autocomplete with candidate domain fails closed with 403 for interviewer")
        void testAutocompleteCandidateForbidden() throws Exception {
            mockMvc.perform(get("/api/v1/search/autocomplete?q=alex&domain=candidate")
                            .header("Authorization", "Bearer " + interviewerToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Governance administration fails closed with 403 for interviewer")
        void testGovernanceAdminForbidden() throws Exception {
            mockMvc.perform(get("/api/v1/search/admin/governance/overview")
                            .header("Authorization", "Bearer " + interviewerToken))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Persona 4 & 5: Recruiter & Hiring Manager (ROLE_RECRUITER, ROLE_HIRING_MANAGER)")
    class RecruiterAndHiringManagerPersonaTests {

        private String recruiterToken;
        private String hiringManagerToken;

        @BeforeEach
        void createTokens() {
            recruiterToken = generateToken(401L, "recruiter@company10.com", "RECRUITER", 10L);
            hiringManagerToken = generateToken(501L, "hm@company10.com", "HIRING_MANAGER", 10L);
        }

        @Test
        @DisplayName("Recruiter: CANDIDATE search succeeds")
        void testRecruiterCandidateSearchAllowed() throws Exception {
            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("java architect")
                    .entityTypes(List.of("candidate"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + recruiterToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("Recruiter: DOCUMENT search authorization succeeds (multi-domain with job)")
        void testRecruiterDocumentSearchAllowed() throws Exception {
            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("resume")
                    .entityTypes(List.of("job", "document"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + recruiterToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("Recruiter: GET /api/v1/search/candidates succeeds")
        void testRecruiterGetCandidatesAllowed() throws Exception {
            mockMvc.perform(get("/api/v1/search/candidates?q=engineer")
                            .header("Authorization", "Bearer " + recruiterToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("Hiring Manager: CANDIDATE search succeeds")
        void testHiringManagerCandidateSearchAllowed() throws Exception {
            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("lead architect")
                    .entityTypes(List.of("candidate"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + hiringManagerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("Recruiter: Autocomplete candidate domain succeeds")
        void testRecruiterAutocompleteCandidateAllowed() throws Exception {
            mockMvc.perform(get("/api/v1/search/autocomplete?q=john&domain=candidate")
                            .header("Authorization", "Bearer " + recruiterToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("Recruiter: Facets for own company succeed")
        void testRecruiterOwnCompanyFacetsAllowed() throws Exception {
            mockMvc.perform(get("/api/v1/search/facets?companyId=10")
                            .header("Authorization", "Bearer " + recruiterToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("Recruiter: Governance administration fails closed with 403")
        void testRecruiterGovernanceAdminForbidden() throws Exception {
            mockMvc.perform(get("/api/v1/search/admin/governance/overview")
                            .header("Authorization", "Bearer " + recruiterToken))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Persona 6 & 7: Company Administrator & Company Owner (ROLE_COMPANY_ADMIN, ROLE_COMPANY_OWNER)")
    class CompanyAdminAndOwnerPersonaTests {

        private String companyAdminToken;
        private String companyOwnerToken;

        @BeforeEach
        void createTokens() {
            companyAdminToken = generateToken(601L, "ca@company10.com", "COMPANY_ADMIN", 10L);
            companyOwnerToken = generateToken(701L, "owner@company10.com", "COMPANY_OWNER", 10L);
        }

        @Test
        @DisplayName("Company Admin: CANDIDATE search succeeds")
        void testCompanyAdminCandidateSearchAllowed() throws Exception {
            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("devops specialist")
                    .entityTypes(List.of("candidate"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + companyAdminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("Company Admin: DOCUMENT search authorization succeeds (multi-domain with job)")
        void testCompanyAdminDocumentSearchAllowed() throws Exception {
            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("compliance agreement")
                    .entityTypes(List.of("job", "document"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + companyAdminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("Company Owner: CANDIDATE search succeeds")
        void testCompanyOwnerCandidateSearchAllowed() throws Exception {
            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("principal engineer")
                    .entityTypes(List.of("candidate"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + companyOwnerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("Company Admin: Governance administration fails closed with 403 (platform admin only)")
        void testCompanyAdminGovernanceAdminForbidden() throws Exception {
            mockMvc.perform(get("/api/v1/search/admin/governance/overview")
                            .header("Authorization", "Bearer " + companyAdminToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Company Owner: Governance administration fails closed with 403 (platform admin only)")
        void testCompanyOwnerGovernanceAdminForbidden() throws Exception {
            mockMvc.perform(get("/api/v1/search/admin/governance/overview")
                            .header("Authorization", "Bearer " + companyOwnerToken))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Persona 8: Platform Administrator (ROLE_ADMIN, ROLE_SUPERADMIN, ROLE_SUPER_ADMIN)")
    class PlatformAdminPersonaTests {

        private String platformAdminToken;

        @BeforeEach
        void createToken() {
            platformAdminToken = generateToken(801L, "admin@hyrr.com", "ADMIN", null);
        }

        @Test
        @DisplayName("Platform Admin: Multi-domain search across all 4 domains succeeds with tenant context")
        void testPlatformAdminAllDomainsAllowed() throws Exception {
            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("executive")
                    .tenantId(10L)
                    .entityTypes(List.of("job", "company", "candidate", "document"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + platformAdminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("Platform Admin: Cross-tenant facet inspection succeeds for any company")
        void testPlatformAdminCrossTenantFacetsAllowed() throws Exception {
            mockMvc.perform(get("/api/v1/search/facets?companyId=999")
                            .header("Authorization", "Bearer " + platformAdminToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("Platform Admin: Governance administration overview succeeds")
        void testPlatformAdminGovernanceOverviewAllowed() throws Exception {
            mockMvc.perform(get("/api/v1/search/admin/governance/overview")
                            .header("Authorization", "Bearer " + platformAdminToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }
    }

    @Nested
    @DisplayName("Multi-Tenant Isolation & Attack Scenarios")
    class MultiTenantIsolationAttackTests {

        @Test
        @DisplayName("Attack Scenario 1: Tenant ID spoofing in body payload fails closed with 403")
        void testTenantSpoofingRejected() throws Exception {
            String recruiterToken = generateToken(401L, "recruiter@company10.com", "RECRUITER", 10L);

            // User belongs to company 10, attempts to inject tenantId 999
            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("staff engineer")
                    .tenantId(999L)
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + recruiterToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Attack Scenario 2: Unauthenticated caller specifying tenantId in body fails closed with 403")
        void testUnauthenticatedTenantSpecificationRejected() throws Exception {
            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("staff engineer")
                    .tenantId(10L)
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Attack Scenario 3: Cross-company facet inspection fails closed with 403")
        void testCrossCompanyFacetInspectionRejected() throws Exception {
            String recruiterToken = generateToken(401L, "recruiter@company10.com", "RECRUITER", 10L);

            // Recruiter belongs to company 10, attempts to snoop facets for company 999
            mockMvc.perform(get("/api/v1/search/facets?companyId=999")
                            .header("Authorization", "Bearer " + recruiterToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Attack Scenario 4: Cross-tenant document filter injection fails closed with 403")
        void testCrossTenantDocumentFilterRejected() throws Exception {
            String recruiterToken = generateToken(401L, "recruiter@company10.com", "RECRUITER", 10L);

            // Recruiter belongs to company 10, attempts to filter documents belonging to company 999
            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("payroll contract")
                    .entityTypes(List.of("document"))
                    .filters(List.of(
                            SearchFilterCriterion.builder()
                                    .field("companyId")
                                    .operator("EQ")
                                    .value(999L)
                                    .build()
                    ))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + recruiterToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Snippet PII Sanitization Verification")
    class SnippetSanitizationTests {

        @Test
        @DisplayName("Anonymous caller: Email and phone number are redacted")
        void testSanitizeSnippetForAnonymous() {
            String rawSnippet = "Contact candidate at jane.doe@example.com or call +1-555-123-4567 for interview.";
            String sanitized = authorizationService.sanitizeSnippet(rawSnippet, SearchEntityType.CANDIDATE, null);

            assertThat(sanitized).contains("[REDACTED_EMAIL]");
            assertThat(sanitized).contains("[REDACTED_PHONE]");
            assertThat(sanitized).doesNotContain("jane.doe@example.com");
            assertThat(sanitized).doesNotContain("+1-555-123-4567");
        }

        @Test
        @DisplayName("General user caller: Email and phone number are redacted")
        void testSanitizeSnippetForGeneralUser() {
            SearchPrincipal userPrincipal = SearchPrincipal.of(101L, "user@example.com", "USER", 5L);
            String rawSnippet = "Candidate email is developer@domain.com and phone is 555-987-6543.";
            String sanitized = authorizationService.sanitizeSnippet(rawSnippet, SearchEntityType.CANDIDATE, userPrincipal);

            assertThat(sanitized).contains("[REDACTED_EMAIL]");
            assertThat(sanitized).contains("[REDACTED_PHONE]");
            assertThat(sanitized).doesNotContain("developer@domain.com");
            assertThat(sanitized).doesNotContain("555-987-6543");
        }

        @Test
        @DisplayName("Recruiter caller: PII is preserved in raw snippet for recruitment workflows")
        void testSanitizeSnippetForRecruiter() {
            SearchPrincipal recruiterPrincipal = SearchPrincipal.of(102L, "recruiter@hyrr.com", "RECRUITER", 10L);
            String rawSnippet = "Contact candidate at jane.doe@example.com or call +1-555-123-4567 for interview.";
            String sanitized = authorizationService.sanitizeSnippet(rawSnippet, SearchEntityType.CANDIDATE, recruiterPrincipal);

            assertThat(sanitized).isEqualTo(rawSnippet);
            assertThat(sanitized).contains("jane.doe@example.com");
            assertThat(sanitized).contains("+1-555-123-4567");
        }

        @Test
        @DisplayName("Platform Admin caller: PII is preserved in raw snippet for administrative workflows")
        void testSanitizeSnippetForPlatformAdmin() {
            SearchPrincipal adminPrincipal = SearchPrincipal.of(1L, "admin@hyrr.com", "ADMIN", null);
            String rawSnippet = "Contact candidate at jane.doe@example.com or call +1-555-123-4567 for interview.";
            String sanitized = authorizationService.sanitizeSnippet(rawSnippet, SearchEntityType.CANDIDATE, adminPrincipal);

            assertThat(sanitized).isEqualTo(rawSnippet);
        }
    }
}
