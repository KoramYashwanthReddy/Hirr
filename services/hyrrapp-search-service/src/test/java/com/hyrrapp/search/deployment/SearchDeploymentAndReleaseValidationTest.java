package com.hyrrapp.search.deployment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.cache.SearchCacheService;
import com.hyrrapp.search.index.multitenant.CanonicalIndexRegistry;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import com.hyrrapp.search.observability.SearchPlatformHealthIndicator;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Module 50 — Search Deployment, Release Management, and Rollback Verification Test Suite.
 *
 * <p>Validates build artifact identity, pre-release gates, actuator health probes,
 * non-destructive post-deployment smoke tests, secret hygiene, and rollback cache eviction.</p>
 */
@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 50 — Search Deployment, Release Management, and Rollback")
class SearchDeploymentAndReleaseValidationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private SearchReleaseGateEvaluator releaseGateEvaluator;

    @Autowired
    private SearchPlatformHealthIndicator platformHealthIndicator;

    @Autowired
    private CanonicalIndexRegistry indexRegistry;

    @Autowired
    private SearchCacheService cacheService;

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
    // Scope B & Scope K: Build and Artifact Traceability
    // =========================================================================
    @Nested
    @DisplayName("Scope B: Artifact Traceability & Metadata")
    class ArtifactTraceabilityTests {

        @Test
        @DisplayName("TC-50-01: Application context loads and service identity metadata is verified")
        void testArtifactIdentityAndContextIntegrity() {
            assertThat(webApplicationContext).isNotNull();
            assertThat(indexRegistry).isNotNull();
            assertThat(indexRegistry.getAll()).hasSizeGreaterThanOrEqualTo(4);
            assertThat(indexRegistry.get(IndexFamily.JOB)).isNotNull();
            assertThat(indexRegistry.get(IndexFamily.COMPANY)).isNotNull();
            assertThat(indexRegistry.get(IndexFamily.CANDIDATE)).isNotNull();
            assertThat(indexRegistry.get(IndexFamily.DOCUMENT)).isNotNull();
        }
    }

    // =========================================================================
    // Scope D & Scope K: Pre-Release Gate Evaluation
    // =========================================================================
    @Nested
    @DisplayName("Scope D: Pre-Release Gate Evaluation")
    class PreReleaseGateTests {

        @Test
        @DisplayName("TC-50-02: Pre-release gate evaluates all required subsystems and reports readyForRelease")
        void testReleaseGateEvaluationPassed() {
            SearchReleaseGateReport report = releaseGateEvaluator.evaluateGate();

            assertThat(report).isNotNull();
            assertThat(report.getServiceName()).isEqualTo("hyrrapp-search-service");
            assertThat(report.isReadyForRelease()).isTrue();
            assertThat(report.getOverallStatus()).isIn(SearchReleaseStatus.PASSED, SearchReleaseStatus.PASSED_WITH_WARNINGS);
            assertThat(report.getTotalChecks()).isGreaterThanOrEqualTo(7);
            assertThat(report.getFailedChecks()).isEqualTo(0);

            // Mandatory checks must all pass
            report.getChecks().stream()
                    .filter(SearchReleaseCheck::isMandatory)
                    .forEach(check -> assertThat(check.isPassed())
                            .withFailMessage("Mandatory check '%s' failed", check.getName())
                            .isTrue());
        }

        @Test
        @DisplayName("TC-50-03: Privileged release-gate endpoint is RBAC secured and returns 200 for Platform Admin")
        void testReleaseGateAdminEndpointSecured() throws Exception {
            String adminToken = generateToken(901L, "admin@hyrrapp.internal", "ADMIN", null);

            // Unauthenticated request fails closed with 403 Forbidden
            mockMvc.perform(get("/api/v1/search/admin/governance/release-gate"))
                    .andExpect(status().isForbidden());

            // Platform admin request succeeds with 200 OK
            mockMvc.perform(get("/api/v1/search/admin/governance/release-gate")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.serviceName").value("hyrrapp-search-service"))
                    .andExpect(jsonPath("$.data.readyForRelease").value(true));
        }
    }

    // =========================================================================
    // Scope E & Scope F: Probes & Post-Deployment Smoke Tests
    // =========================================================================
    @Nested
    @DisplayName("Scope E & F: Health Probes and Post-Deployment Smoke Tests")
    class HealthAndSmokeTests {

        @Test
        @DisplayName("TC-50-04: Actuator health, liveness, and readiness endpoints respond with 200 OK")
        void testActuatorHealthProbes() throws Exception {
            mockMvc.perform(get("/actuator/health"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("UP"));

            mockMvc.perform(get("/actuator/health/liveness"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("UP"));

            mockMvc.perform(get("/actuator/health/readiness"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("UP"));
        }

        @Test
        @DisplayName("TC-50-05: Platform health indicator reports composite UP status")
        void testPlatformHealthCompositeDetails() {
            Health health = platformHealthIndicator.health();
            assertThat(health.getStatus()).isEqualTo(Status.UP);
            assertThat(health.getDetails()).containsKey("searchCapability");
            assertThat(health.getDetails().get("searchCapability")).isEqualTo("ACTIVE");
        }

        @Test
        @DisplayName("TC-50-06: Non-destructive read-only smoke tests across core public search surfaces")
        void testPostDeploymentSearchSmokeTests() throws Exception {
            // Smoke test 1: Public job search
            mockMvc.perform(get("/api/v1/search/jobs?q=engineer&size=5"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            // Smoke test 2: Public company search
            mockMvc.perform(get("/api/v1/search/companies?q=tech&size=5"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            // Smoke test 3: Public facets
            mockMvc.perform(get("/api/v1/search/facets"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            // Smoke test 4: Public autocomplete
            mockMvc.perform(get("/api/v1/search/autocomplete?q=dev&domain=job"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }
    }

    // =========================================================================
    // Scope C & Scope L: Secret Hygiene & Safe Rollback Handling
    // =========================================================================
    @Nested
    @DisplayName("Scope C & L: Secret Hygiene and Rollback Recovery")
    class SecretHygieneAndRollbackTests {

        @Test
        @DisplayName("TC-50-07: Health responses and metadata do not leak raw credentials or secrets")
        void testSecretHygieneInActuatorEndpoints() throws Exception {
            mockMvc.perform(get("/actuator/health"))
                    .andExpect(status().isOk())
                    .andExpect(content().string(not(containsString(TEST_SECRET))))
                    .andExpect(content().string(not(containsString("password"))))
                    .andExpect(content().string(not(containsString("hyrrapp_internal_shared_secret"))));
        }

        @Test
        @DisplayName("TC-50-08: Rollback cache eviction safely clears dual-tier search cache")
        void testRollbackCacheEviction() {
            cacheService.put("husp:smoke:test:key", "sample-payload", 60L, null, "PUBLIC");
            assertThat(cacheService.get("husp:smoke:test:key", String.class, null, "PUBLIC")).isPresent();

            // Execute rollback eviction
            cacheService.clearAll();

            assertThat(cacheService.get("husp:smoke:test:key", String.class, null, "PUBLIC")).isEmpty();
        }
    }
}

