package com.hyrrapp.search.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.search.kafka.HuspKafkaTopicCatalog;
import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.api.UnifiedSearchRequest;
import com.hyrrapp.search.ingestion.SearchIngestionWorker;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 43 — Search Caching and Invalidation Integration Tests")
class SearchCacheIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private SearchCacheService cacheService;

    @Autowired
    private SearchIngestionWorker ingestionWorker;

    @Autowired
    private JobSearchProjectionRepository jobRepository;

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

        cacheService.clearAll();
        cacheService.getMetrics().reset();
        jobRepository.deleteAll();

        // Seed a sample job
        jobRepository.save(JobSearchProjection.builder()
                .id(101L)
                .title("Senior Platform Cache Engineer")
                .companyName("CloudTech Innovations")
                .companyId(10L)
                .location("Bengaluru, India")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("SENIOR")
                .department("Engineering")
                .skills("Java, Redis, Spring Boot, OpenSearch")
                .salaryMin(140000)
                .salaryMax(180000)
                .currency("INR")
                .description("Build enterprise multi-tier search caching.")
                .status("ACTIVE")
                .postedAt(LocalDateTime.now())
                .easyApply(true)
                .build());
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

    @Test
    @DisplayName("AC-01 & AC-02: Unified Search Miss Followed by Hit on Identical Query")
    void testUnifiedSearchCacheMissThenHit() throws Exception {
        String token = generateToken(1L, "user@test.com", "USER", null);

        UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                .query("Senior Platform")
                .entityTypes(List.of("job"))
                .page(0)
                .size(10)
                .sort("relevance")
                .build();

        String body = objectMapper.writeValueAsString(request);

        // First call: Expect cache miss, primary execution, and cache put
        mockMvc.perform(post("/api/v1/search")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.query").value("Senior Platform"))
                .andExpect(jsonPath("$.data.totalCount").value(1));

        SearchCacheMetrics metrics = cacheService.getMetrics();
        assertThat(metrics.getMisses().get()).isGreaterThanOrEqualTo(1);
        assertThat(metrics.getPuts().get()).isGreaterThanOrEqualTo(1);
        long hitsBefore = metrics.getHits().get();

        // Second call: Identical query must be served from cache
        mockMvc.perform(post("/api/v1/search")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.query").value("Senior Platform"))
                .andExpect(jsonPath("$.data.totalCount").value(1));

        assertThat(metrics.getHits().get()).isEqualTo(hitsBefore + 1);
        assertThat(metrics.getL1Hits().get()).isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("AC-03: Facet retrieval is cached and served with (cached) message")
    void testFacetCaching() throws Exception {
        // First call: Miss and populate cache
        mockMvc.perform(get("/api/v1/search/facets"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Search facets retrieved successfully"));

        // Second call: Cache hit
        mockMvc.perform(get("/api/v1/search/facets"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Search facets retrieved successfully (cached)"));
    }

    @Test
    @DisplayName("AC-04: Tenant Isolation - Cached search results for Tenant 10 cannot be returned to Tenant 20")
    void testTenantCacheIsolation() throws Exception {
        String tokenTenant10 = generateToken(100L, "recruiter10@corp10.com", "RECRUITER", 10L);
        String tokenTenant20 = generateToken(200L, "recruiter20@corp20.com", "RECRUITER", 20L);

        UnifiedSearchRequest request = UnifiedSearchRequest.builder()
                .query("Senior Platform")
                .entityTypes(List.of("job"))
                .page(0)
                .size(10)
                .build();
        String body = objectMapper.writeValueAsString(request);

        // 1. Execute as Tenant 10 -> Caches under t10
        mockMvc.perform(post("/api/v1/search")
                        .header("Authorization", "Bearer " + tokenTenant10)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCount").value(1));

        long hitsAfterTenant10 = cacheService.getMetrics().getHits().get();

        // 2. Execute identical query as Tenant 20 -> Tenant 20 must NOT hit Tenant 10 cache
        mockMvc.perform(post("/api/v1/search")
                        .header("Authorization", "Bearer " + tokenTenant20)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());

        // Hits must NOT have increased on Tenant 20 first request (miss on t20 key)
        assertThat(cacheService.getMetrics().getHits().get()).isEqualTo(hitsAfterTenant10);

        // 3. Re-execute as Tenant 10 -> Hits Tenant 10 cache
        mockMvc.perform(post("/api/v1/search")
                        .header("Authorization", "Bearer " + tokenTenant10)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
        assertThat(cacheService.getMetrics().getHits().get()).isEqualTo(hitsAfterTenant10 + 1);

        // 4. Re-execute as Tenant 20 -> Hits Tenant 20 cache
        mockMvc.perform(post("/api/v1/search")
                        .header("Authorization", "Bearer " + tokenTenant20)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
        assertThat(cacheService.getMetrics().getHits().get()).isEqualTo(hitsAfterTenant10 + 2);
    }

    @Test
    @DisplayName("AC-05: Ingestion Worker automatically purges cache on document deletion")
    void testIngestionPurgesCache() {
        String cacheKey = "hyrrapp:search:unified:t10:USER:job:testquery:abc";
        cacheService.put(cacheKey, "cached_result", 300L, 10L, "USER");
        assertThat(cacheService.get(cacheKey, String.class, 10L, "USER")).isPresent();

        // Send Kafka deletion event for job 101 on tenant 10
        String deletePayload = String.format(
                "{\"eventId\":\"evt-del-1\",\"aggregateId\":\"101\",\"aggregateType\":\"JOB_POSTING\"," +
                "\"aggregateVersion\":2,\"action\":\"DELETED\",\"tenantId\":\"10\"," +
                "\"occurredAt\":\"2026-11-02T05:00:00Z\",\"payload\":{\"status\":\"DELETED\"}}"
        );
        ConsumerRecord<String, String> record = new ConsumerRecord<>(
                HuspKafkaTopicCatalog.TOPIC_JOBS, 0, 0L, "101", deletePayload
        );
        record.headers().add(new RecordHeader("X-Event-Id", "evt-del-1".getBytes(StandardCharsets.UTF_8)));
        record.headers().add(new RecordHeader("X-Tenant-Id", "10".getBytes(StandardCharsets.UTF_8)));
        record.headers().add(new RecordHeader("X-Aggregate-Type", "JOB_POSTING".getBytes(StandardCharsets.UTF_8)));

        ingestionWorker.processEvent(record);

        // Cache entry for job on tenant 10 must now be evicted
        assertThat(cacheService.get(cacheKey, String.class, 10L, "USER")).isEmpty();
    }

    @Test
    @DisplayName("AC-06: Admin Cache Endpoints RBAC and Metrics Inspection")
    void testAdminCacheEndpoints() throws Exception {
        String userToken = generateToken(1L, "user@test.com", "USER", null);
        String adminToken = generateToken(999L, "admin@hyrr.com", "ADMIN", null);

        // Non-admin rejected from metrics endpoint (403 Forbidden)
        mockMvc.perform(get("/api/v1/search/admin/cache/metrics")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        // Non-admin rejected from clear endpoint (403 Forbidden)
        mockMvc.perform(post("/api/v1/search/admin/cache/clear")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        // Platform Admin allowed on metrics endpoint (200 OK)
        mockMvc.perform(get("/api/v1/search/admin/cache/metrics")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.enabled").value(true))
                .andExpect(jsonPath("$.data.operational").value(true))
                .andExpect(jsonPath("$.data.metrics.hits").exists())
                .andExpect(jsonPath("$.data.metrics.misses").exists());

        // Platform Admin can evict by domain
        mockMvc.perform(post("/api/v1/search/admin/cache/evict")
                        .param("domain", "job")
                        .param("tenantId", "10")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("EVICTED"));

        // Platform Admin can clear entire cache
        mockMvc.perform(post("/api/v1/search/admin/cache/clear")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLEARED"));
    }
}
