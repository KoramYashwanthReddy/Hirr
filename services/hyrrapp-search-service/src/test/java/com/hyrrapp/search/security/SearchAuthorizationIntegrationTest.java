package com.hyrrapp.search.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.api.DefaultUnifiedSearchExecutionAdapter;
import com.hyrrapp.search.api.UnifiedSearchRequest;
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

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 37 — Search Authorization Integration Tests")
class SearchAuthorizationIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private DefaultUnifiedSearchExecutionAdapter executionAdapter;

    @Autowired
    private ObjectMapper objectMapper;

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
    @DisplayName("POST /api/v1/search Boundary Enforcement")
    class PostSearchBoundaryTests {

        @Test
        @DisplayName("Public search (JOB, COMPANY) succeeds without authentication")
        void testPublicSearchUnauthenticated() throws Exception {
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
        @DisplayName("Candidate search fails closed with 403 when unauthenticated")
        void testCandidateSearchUnauthenticated() throws Exception {
            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("java developer")
                    .entityTypes(List.of("candidate"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Candidate search fails closed with 403 for standard USER role")
        void testCandidateSearchStandardUser() throws Exception {
            String token = generateToken(101L, "user@example.com", "USER", 5L);

            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("java developer")
                    .entityTypes(List.of("candidate"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Candidate search succeeds for RECRUITER role")
        void testCandidateSearchRecruiter() throws Exception {
            String token = generateToken(102L, "recruiter@hyrr.com", "RECRUITER", 10L);

            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("java developer")
                    .entityTypes(List.of("candidate"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("Candidate search succeeds for HIRING_MANAGER role")
        void testCandidateSearchHiringManager() throws Exception {
            String token = generateToken(104L, "hm@hyrr.com", "HIRING_MANAGER", 10L);

            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("backend lead")
                    .entityTypes(List.of("candidate"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("Module 40: Candidate search succeeds for COMPANY_ADMIN role")
        void testCandidateSearchCompanyAdmin() throws Exception {
            String token = generateToken(105L, "ca@company10.com", "COMPANY_ADMIN", 10L);

            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("staff engineer")
                    .entityTypes(List.of("candidate"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("Module 40: Candidate search succeeds for COMPANY_OWNER role")
        void testCandidateSearchCompanyOwner() throws Exception {
            String token = generateToken(106L, "owner@company10.com", "COMPANY_OWNER", 10L);

            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("engineering manager")
                    .entityTypes(List.of("candidate"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("Module 40: Candidate search fails closed with 403 for INTERVIEWER role")
        void testCandidateSearchInterviewerForbidden() throws Exception {
            String token = generateToken(107L, "interviewer@company10.com", "INTERVIEWER", 10L);

            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("java architect")
                    .entityTypes(List.of("candidate"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Module 40: Public domain search (JOB, COMPANY) succeeds for INTERVIEWER role")
        void testInterviewerPublicDomainSearchAllowed() throws Exception {
            String token = generateToken(107L, "interviewer@company10.com", "INTERVIEWER", 10L);

            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("backend")
                    .entityTypes(List.of("job", "company"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("Client tenantId spoofing attempt fails closed with 403")
        void testTenantSpoofingRejected() throws Exception {
            String token = generateToken(103L, "recruiter@hyrr.com", "RECRUITER", 10L);

            // User belongs to company 10, attempts to pass tenantId 999
            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("engineer")
                    .tenantId(999L)
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("GET Domain Search Endpoints")
    class GetDomainSearchTests {

        @Test
        @DisplayName("GET /api/v1/search/candidates returns 403 for anonymous")
        void testGetCandidatesAnonymous() throws Exception {
            mockMvc.perform(get("/api/v1/search/candidates?q=engineer"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("GET /api/v1/search/candidates returns 403 for non-recruiter user")
        void testGetCandidatesNonRecruiter() throws Exception {
            String token = generateToken(101L, "user@example.com", "USER", 5L);

            mockMvc.perform(get("/api/v1/search/candidates?q=engineer")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Module 40: GET /api/v1/search/candidates returns 403 for INTERVIEWER role")
        void testGetCandidatesInterviewerForbidden() throws Exception {
            String token = generateToken(107L, "interviewer@company10.com", "INTERVIEWER", 10L);

            mockMvc.perform(get("/api/v1/search/candidates?q=engineer")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Module 40: GET /api/v1/search/candidates succeeds for COMPANY_ADMIN role")
        void testGetCandidatesCompanyAdminAllowed() throws Exception {
            String token = generateToken(105L, "ca@company10.com", "COMPANY_ADMIN", 10L);

            mockMvc.perform(get("/api/v1/search/candidates?q=engineer")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("Module 40: GET /api/v1/search/candidates succeeds for COMPANY_OWNER role")
        void testGetCandidatesCompanyOwnerAllowed() throws Exception {
            String token = generateToken(106L, "owner@company10.com", "COMPANY_OWNER", 10L);

            mockMvc.perform(get("/api/v1/search/candidates?q=engineer")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("GET /api/v1/search?category=CANDIDATES returns 403 for anonymous")
        void testGetSearchCategoryCandidatesAnonymous() throws Exception {
            mockMvc.perform(get("/api/v1/search?category=CANDIDATES&q=engineer"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("GET /api/v1/search with default category does not leak candidates to unauthenticated user")
        void testGetSearchDefaultCategoryHidesCandidates() throws Exception {
            mockMvc.perform(get("/api/v1/search?q=engineer"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.categories.candidates").doesNotExist());
        }
    }

    @Nested
    @DisplayName("Facet Intelligence Shielding")
    class FacetShieldingTests {

        @Test
        @DisplayName("GET /api/v1/search/facets without companyId is public")
        void testGlobalFacetsPublic() throws Exception {
            mockMvc.perform(get("/api/v1/search/facets"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("GET /api/v1/search/facets?companyId=999 returns 403 for anonymous")
        void testCompanyFacetsAnonymousRejected() throws Exception {
            mockMvc.perform(get("/api/v1/search/facets?companyId=999"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("GET /api/v1/search/facets?companyId=999 returns 403 for user from company 10")
        void testCompanyFacetsCrossTenantRejected() throws Exception {
            String token = generateToken(101L, "user@company10.com", "USER", 10L);

            mockMvc.perform(get("/api/v1/search/facets?companyId=999")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("GET /api/v1/search/facets?companyId=10 succeeds for user from company 10")
        void testCompanyFacetsOwnCompanyAllowed() throws Exception {
            String token = generateToken(101L, "user@company10.com", "USER", 10L);

            mockMvc.perform(get("/api/v1/search/facets?companyId=10")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("GET /api/v1/search/facets?companyId=999 succeeds for ADMIN")
        void testCompanyFacetsAdminAllowed() throws Exception {
            String token = generateToken(1L, "admin@hyrr.com", "ADMIN", null);

            mockMvc.perform(get("/api/v1/search/facets?companyId=999")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }
    }

    @Nested
    @DisplayName("Autocomplete Authorization")
    class AutocompleteAuthorizationTests {

        @Test
        @DisplayName("GET /api/v1/search/autocomplete?domain=candidate returns 403 for anonymous")
        void testAutocompleteCandidateDomainAnonymous() throws Exception {
            mockMvc.perform(get("/api/v1/search/autocomplete?q=john&domain=candidate"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("GET /api/v1/search/autocomplete?domain=job succeeds for anonymous")
        void testAutocompleteJobDomainAnonymous() throws Exception {
            mockMvc.perform(get("/api/v1/search/autocomplete?q=java&domain=job"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }
    }
}

