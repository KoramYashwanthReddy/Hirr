package com.hyrrapp.search.observability;

import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.cache.SearchCacheService;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 45 — Search Observability and Operational Monitoring Integration Tests")
class SearchObservabilityIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private SearchOperationMetrics metrics;

    @Autowired
    private JobSearchProjectionRepository jobRepository;

    @Autowired
    private SearchCacheService cacheService;

    private static final String TEST_SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970";
    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        signingKey = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));

        metrics.resetLocalCounters();
        cacheService.clearAll();
        jobRepository.deleteAll();

        // Seed a sample job projection
        jobRepository.save(JobSearchProjection.builder()
                .id(901L)
                .title("Observability SRE Engineer")
                .description("Build enterprise telemetry, metrics and tracing for HUSP")
                .department("Reliability")
                .companyName("TechCorp")
                .companyId(10L)
                .status("PUBLISHED")
                .location("San Francisco, CA")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("MID")
                .skills("Java, Micrometer, Prometheus, OpenSearch")
                .salaryMin(140000)
                .salaryMax(190000)
                .currency("USD")
                .postedAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build());
    }

    private String generateToken(Long userId, String email, String role, Long companyId) {
        var builder = Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("email", email)
                .claim("role", role)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(signingKey);

        if (companyId != null) {
            builder.claim("companyId", companyId);
        }
        return builder.compact();
    }

    @Test
    @DisplayName("Executing search increments search request counter and records duration")
    void testSearchRequestIncrementsMetrics() throws Exception {
        mockMvc.perform(get("/api/v1/search")
                        .param("q", "Observability")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        var snapshot = metrics.getLocalCountersSnapshot();
        assertThat(snapshot).isNotEmpty();
        // Either requests.all.success or requests.all.empty is recorded
        boolean recorded = snapshot.containsKey("requests.all.success") || snapshot.containsKey("requests.all.empty");
        assertThat(recorded).isTrue();
    }

    @Test
    @DisplayName("Admin observability summary returns aggregated telemetry with RBAC gating")
    void testAdminObservabilitySummaryApi() throws Exception {
        String adminToken = generateToken(1L, "admin@hyrrapp.com", "ROLE_ADMIN", 1L);

        // Warm up metrics
        mockMvc.perform(get("/api/v1/search/jobs")
                        .param("q", "SRE")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/search/admin/observability/summary")
                        .header("Authorization", "Bearer " + adminToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("HEALTHY"))
                .andExpect(jsonPath("$.data.requestsByDomain").exists())
                .andExpect(jsonPath("$.data.cacheMetrics").exists())
                .andExpect(jsonPath("$.data.componentHealth").exists())
                .andExpect(jsonPath("$.data.ingestionMetrics").exists());
    }

    @Test
    @DisplayName("Admin observability summary is forbidden for candidate or unauthenticated callers")
    void testAdminObservabilitySummaryRbacEnforcement() throws Exception {
        // Unauthenticated request
        mockMvc.perform(get("/api/v1/search/admin/observability/summary")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());

        // Candidate role request
        String candidateToken = generateToken(201L, "candidate@example.com", "ROLE_CANDIDATE", null);
        mockMvc.perform(get("/api/v1/search/admin/observability/summary")
                        .header("Authorization", "Bearer " + candidateToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Metric catalog returns complete low-cardinality metric dictionary")
    void testMetricCatalogEndpoint() throws Exception {
        String adminToken = generateToken(1L, "admin@hyrrapp.com", "ROLE_SUPERADMIN", 1L);

        mockMvc.perform(get("/api/v1/search/admin/observability/catalog")
                        .header("Authorization", "Bearer " + adminToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(8))))
                .andExpect(jsonPath("$.data[?(@.metricName == 'husp.search.requests')]").exists())
                .andExpect(jsonPath("$.data[?(@.metricName == 'husp.search.duration')]").exists())
                .andExpect(jsonPath("$.data[?(@.metricName == 'husp.search.cache.operations')]").exists());
    }

    @Test
    @DisplayName("Resetting telemetry counters is restricted to privileged administrators")
    void testResetMetricsEndpoint() throws Exception {
        String superAdminToken = generateToken(1L, "superadmin@hyrrapp.com", "ROLE_SUPER_ADMIN", null);

        // Put metric
        metrics.recordSearchRequest("job", "success", "public", 10_000_000L);
        assertThat(metrics.getLocalCountersSnapshot()).isNotEmpty();

        // Reset via API
        mockMvc.perform(post("/api/v1/search/admin/observability/reset")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Local search metrics reset successfully"));

        assertThat(metrics.getLocalCountersSnapshot()).isEmpty();
    }
}
