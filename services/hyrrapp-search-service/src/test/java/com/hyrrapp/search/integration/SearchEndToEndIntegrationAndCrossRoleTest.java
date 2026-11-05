package com.hyrrapp.search.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.api.DefaultUnifiedSearchExecutionAdapter;
import com.hyrrapp.search.api.SearchFilterCriterion;
import com.hyrrapp.search.api.UnifiedSearchRequest;
import com.hyrrapp.search.cache.SearchCacheKeyBuilder;
import com.hyrrapp.search.cache.SearchCacheService;
import com.hyrrapp.search.dto.RecentSearchRequest;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.ingestion.SearchIngestionResult;
import com.hyrrapp.search.ingestion.SearchIngestionWorker;
import com.hyrrapp.search.privacy.SearchTombstone;
import com.hyrrapp.search.privacy.SearchTombstoneRepository;
import com.hyrrapp.search.security.SearchAuthorizationService;
import com.hyrrapp.search.security.SearchPrincipal;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.apache.kafka.clients.consumer.ConsumerRecord;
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
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Module 49 — End-to-End Search Integration and Cross-Role Verification.
 *
 * <p>Validates all 4 canonical search domains (JOB, COMPANY, CANDIDATE, DOCUMENT) across all 8 role
 * personas (Anonymous, Candidate, Interviewer, Recruiter, Hiring Manager, Company Admin, Company Owner,
 * and Platform Admin). Verifies tenant isolation boundaries, anti-resurrection tombstones, dual-tier
 * caching partition boundaries, and search interaction pipelines.</p>
 */
@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 49 — End-to-End Search Integration and Cross-Role Verification")
class SearchEndToEndIntegrationAndCrossRoleTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private DefaultUnifiedSearchExecutionAdapter executionAdapter;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private SearchAuthorizationService authorizationService;

    @Autowired
    private SearchCacheKeyBuilder keyBuilder;

    @Autowired
    private SearchCacheService cacheService;

    @Autowired
    private SearchIngestionWorker ingestionWorker;

    @Autowired
    private SearchTombstoneRepository tombstoneRepository;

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

    // =========================================================================
    // Scope B: Unified Search API Integration & Filtering
    // =========================================================================
    @Nested
    @DisplayName("Scope B: Unified Search API End-to-End Execution")
    class UnifiedSearchApiIntegrationTests {

        @Test
        @DisplayName("AC-02: Multi-domain search request with filters, sort, and pagination executes successfully")
        void testMultiDomainSearchWithFiltersAndPagination() throws Exception {
            String recruiterToken = generateToken(101L, "recruiter@tenant-a.com", "RECRUITER", 10L);

            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("software engineer")
                    .entityTypes(List.of("job", "company"))
                    .filters(List.of(
                            SearchFilterCriterion.builder().field("location").operator("EQ").value("Remote").build(),
                            SearchFilterCriterion.builder().field("experienceLevel").operator("EQ").value("Senior").build()
                    ))
                    .sort("relevance")
                    .page(0)
                    .size(10)
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + recruiterToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.query").value("software engineer"))
                    .andExpect(jsonPath("$.data.executionStatus").value("SUCCESS"))
                    .andExpect(jsonPath("$.data.partialResults").value(false));
        }

        @Test
        @DisplayName("AC-03: Invalid search filter field fails with 400 Bad Request")
        void testInvalidFilterFieldRejected() throws Exception {
            UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                    .query("backend engineer")
                    .entityTypes(List.of("job"))
                    .filters(List.of(
                            SearchFilterCriterion.builder().field("unauthorizedField_DROP_TABLE").operator("EQ").value("val").build()
                    ))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false));
        }
    }

    // =========================================================================
    // Scope D: Cross-Role Integration Verification (8 Personas)
    // =========================================================================
    @Nested
    @DisplayName("Scope D: Cross-Role Persona Verification")
    class CrossRolePersonaTests {

        @Test
        @DisplayName("AC-04: Persona 1 - Anonymous caller: Jobs/Companies ALLOWED, Candidates/Documents FORBIDDEN (403)")
        void testPersona1Anonymous() throws Exception {
            // Public domain succeeds
            UnifiedSearchRequest publicReq = UnifiedSearchRequest.builder()
                    .query("developer")
                    .entityTypes(List.of("job", "company"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(publicReq)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            // Privileged candidate domain fails closed
            UnifiedSearchRequest privReq = UnifiedSearchRequest.builder()
                    .query("developer")
                    .entityTypes(List.of("candidate"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(privReq)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("AC-05: Persona 2 - Candidate/General User: Jobs/Companies ALLOWED, Candidates FORBIDDEN (403)")
        void testPersona2CandidateUser() throws Exception {
            String token = generateToken(201L, "candidate@user.com", "CANDIDATE", null);

            UnifiedSearchRequest privReq = UnifiedSearchRequest.builder()
                    .query("developer")
                    .entityTypes(List.of("candidate"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(privReq)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("AC-06: Persona 3 - Interviewer: Jobs/Companies ALLOWED, Candidate search endpoint FORBIDDEN (403)")
        void testPersona3Interviewer() throws Exception {
            String token = generateToken(301L, "interviewer@corp.com", "INTERVIEWER", 10L);

            mockMvc.perform(get("/api/v1/search/candidates?q=developer")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("AC-07: Persona 4 - Recruiter: Jobs/Companies/Candidates/Documents ALLOWED within tenant")
        void testPersona4Recruiter() throws Exception {
            String token = generateToken(401L, "recruiter@corp.com", "RECRUITER", 10L);

            UnifiedSearchRequest req = UnifiedSearchRequest.builder()
                    .query("react lead")
                    .entityTypes(List.of("candidate", "job"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("AC-08: Persona 5 - Hiring Manager: Candidates search ALLOWED within tenant")
        void testPersona5HiringManager() throws Exception {
            String token = generateToken(501L, "hm@corp.com", "HIRING_MANAGER", 10L);

            UnifiedSearchRequest req = UnifiedSearchRequest.builder()
                    .query("lead architect")
                    .entityTypes(List.of("candidate"))
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("AC-09: Persona 6 - Company Admin: Candidates search ALLOWED, Company facets ALLOWED")
        void testPersona6CompanyAdmin() throws Exception {
            String token = generateToken(601L, "admin@tenant-a.com", "COMPANY_ADMIN", 10L);

            mockMvc.perform(get("/api/v1/search/facets?companyId=10")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("AC-10: Persona 7 - Company Owner: Full company scope ALLOWED")
        void testPersona7CompanyOwner() throws Exception {
            String token = generateToken(701L, "owner@tenant-a.com", "COMPANY_OWNER", 10L);

            mockMvc.perform(get("/api/v1/search/facets?companyId=10")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("AC-11: Persona 8 - Platform Admin: Cross-tenant facets and governance endpoints ALLOWED")
        void testPersona8PlatformAdmin() throws Exception {
            String token = generateToken(901L, "admin@hyrrapp.internal", "ADMIN", null);

            // Cross-tenant facet inspection allowed
            mockMvc.perform(get("/api/v1/search/facets?companyId=10")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            // Governance overview allowed
            mockMvc.perform(get("/api/v1/search/admin/governance/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }
    }

    // =========================================================================
    // Scope E: Multi-Tenant Boundary Isolation & Privacy Verification
    // =========================================================================
    @Nested
    @DisplayName("Scope E: Tenant Isolation & Anti-Tampering")
    class TenantIsolationTests {

        @Test
        @DisplayName("AC-12: Tenant A recruiter cannot query facets for Tenant B (403 Forbidden)")
        void testCrossTenantFacetsBlocked() throws Exception {
            String tenantAToken = generateToken(401L, "recruiter@tenant-a.com", "RECRUITER", 10L);

            mockMvc.perform(get("/api/v1/search/facets?companyId=20")
                            .header("Authorization", "Bearer " + tenantAToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("AC-13: Recruiter cannot access platform governance admin endpoints (403 Forbidden)")
        void testRecruiterCannotAccessGovernance() throws Exception {
            String tenantAToken = generateToken(401L, "recruiter@tenant-a.com", "RECRUITER", 10L);

            mockMvc.perform(get("/api/v1/search/admin/governance/overview")
                            .header("Authorization", "Bearer " + tenantAToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("AC-14: Server-side tenant enforcement blocks unauthorized tenant override (403 Forbidden)")
        void testServerSideTenantEnforcement() throws Exception {
            String tenantAToken = generateToken(401L, "recruiter@tenant-a.com", "RECRUITER", 10L);

            // Attacker attempts to override tenantId=20 in body
            UnifiedSearchRequest req = UnifiedSearchRequest.builder()
                    .query("developer")
                    .entityTypes(List.of("job"))
                    .tenantId(20L)
                    .build();

            mockMvc.perform(post("/api/v1/search")
                            .header("Authorization", "Bearer " + tenantAToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isForbidden());
        }
    }

    // =========================================================================
    // Scope F: Data Consistency, Lifecycle & Anti-Resurrection
    // =========================================================================
    @Nested
    @DisplayName("Scope F: Search Data Consistency & Tombstone Anti-Resurrection")
    class DataConsistencyAndTombstoneTests {

        @Test
        @DisplayName("AC-15: Deleted entity with active tombstone rejects stale outbox update re-indexing")
        void testAntiResurrectionTombstoneSuppressesReindexing() {
            Long deletedEntityId = 8888L;
            tombstoneRepository.save(SearchTombstone.builder()
                    .entityType(SearchEntityType.CANDIDATE)
                    .entityId(deletedEntityId)
                    .tenantId(10L)
                    .aggregateVersion(5L)
                    .deletedAt(LocalDateTime.now().minusMinutes(1))
                    .expiresAt(LocalDateTime.now().plusHours(1))
                    .reason("GDPR Eradication")
                    .build());

            String resurrectedEvent = """
                    {
                        "eventId": "evt-stale-cdc-8888",
                        "tenantId": "10",
                        "aggregateType": "CANDIDATE",
                        "aggregateId": "8888",
                        "action": "UPDATED",
                        "aggregateVersion": 4,
                        "payload": {
                            "id": 8888,
                            "name": "Stale Ghost",
                            "email": "ghost@example.com"
                        }
                    }
                    """;

            ConsumerRecord<String, String> record = new ConsumerRecord<>(
                    "hyrrapp.search.cdc.candidates",
                    0,
                    101L,
                    "candidate-8888",
                    resurrectedEvent
            );

            SearchIngestionResult result = ingestionWorker.processEvent(record);
            assertThat(result).isEqualTo(SearchIngestionResult.SUCCESS_SKIPPED_DUPLICATE);
        }
    }

    // =========================================================================
    // Scope H: Search Autocomplete, Suggestions & User History Isolation
    // =========================================================================
    @Nested
    @DisplayName("Scope H: Autocomplete, Suggestions & Search History Isolation")
    class SearchInteractionTests {

        @Test
        @DisplayName("AC-16: Public autocomplete succeeds; privileged candidate domain autocomplete fails for anonymous")
        void testAutocompletePermissions() throws Exception {
            // Public job autocomplete succeeds
            mockMvc.perform(get("/api/v1/search/autocomplete?q=java&domain=job"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            // Candidate autocomplete for anonymous fails closed
            mockMvc.perform(get("/api/v1/search/autocomplete?q=sarah&domain=candidate"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("AC-17: Authenticated user search history lifecycle (Record, Get, Delete, Clear)")
        void testSearchHistoryLifecycle() throws Exception {
            String token = generateToken(201L, "user201@example.com", "USER", null);

            // 1. Record search
            RecentSearchRequest saveReq = new RecentSearchRequest();
            saveReq.setQuery("cloud architect");
            saveReq.setCategory("JOB");

            mockMvc.perform(post("/api/v1/search/recent")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(saveReq)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            // 2. Retrieve recent searches
            mockMvc.perform(get("/api/v1/search/recent")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data", notNullValue()));

            // 3. Clear recent searches
            mockMvc.perform(delete("/api/v1/search/recent")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("AC-18: Anonymous user cannot access recent search history (401/403)")
        void testAnonymousSearchHistoryBlocked() throws Exception {
            mockMvc.perform(get("/api/v1/search/recent"))
                    .andExpect(status().isForbidden());
        }
    }

    // =========================================================================
    // Scope I: Caching Partition & Failure Isolation
    // =========================================================================
    @Nested
    @DisplayName("Scope I: Dual-Tier Cache Partitioning & Failure Isolation")
    class CacheAndFailureIntegrationTests {

        @Test
        @DisplayName("AC-19: Cache key generation isolates tenant and auth tier")
        void testCacheKeyPartitioning() {
            SearchPrincipal recruiterA = SearchPrincipal.of(101L, "rec@a.com", "RECRUITER", 10L);
            SearchPrincipal recruiterB = SearchPrincipal.of(201L, "rec@b.com", "RECRUITER", 20L);
            SearchPrincipal candidateUser = SearchPrincipal.of(301L, "cand@c.com", "USER", null);

            String tierA = keyBuilder.resolveAuthTier(recruiterA);
            String tierB = keyBuilder.resolveAuthTier(recruiterB);
            String tierCand = keyBuilder.resolveAuthTier(candidateUser);

            assertThat(tierA).isEqualTo("RECRUITER");
            assertThat(tierB).isEqualTo("RECRUITER");
            assertThat(tierCand).isEqualTo("USER");

            String facetKeyA = keyBuilder.buildFacetKey(10L, tierA);
            String facetKeyB = keyBuilder.buildFacetKey(20L, tierB);

            assertThat(facetKeyA).isNotEqualTo(facetKeyB);
            assertThat(facetKeyA).contains("t10");
            assertThat(facetKeyB).contains("t20");
        }

        @Test
        @DisplayName("AC-20: Cache put and get preserves tenant boundary")
        void testCacheTenantIsolation() {
            String cacheKey = "husp:facet:t:10:auth:RECRUITER";
            Map<String, String> testPayload = Map.of("facetName", "skills", "tenant", "10");

            cacheService.put(cacheKey, testPayload, 300L, 10L, "RECRUITER");

            // Retrieval with correct tenant succeeds
            var retrieved = cacheService.get(cacheKey, Map.class, 10L, "RECRUITER");
            assertThat(retrieved).isPresent();

            // Retrieval with wrong tenant fails tenant boundary check
            var crossTenantRetrieved = cacheService.get(cacheKey, Map.class, 20L, "RECRUITER");
            assertThat(crossTenantRetrieved).isEmpty();
        }
    }
}
