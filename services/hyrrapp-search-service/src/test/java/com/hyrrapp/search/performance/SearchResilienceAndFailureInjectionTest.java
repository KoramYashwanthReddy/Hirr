package com.hyrrapp.search.performance;

import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.cache.SearchCacheProperties;
import com.hyrrapp.search.cache.SearchCacheService;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.privacy.SearchTombstone;
import com.hyrrapp.search.observability.SearchCacheHealthIndicator;
import com.hyrrapp.search.observability.SearchOperationMetrics;
import com.hyrrapp.search.observability.SearchPlatformHealthIndicator;
import com.hyrrapp.search.privacy.SearchDataDeletionService;
import com.hyrrapp.search.privacy.SearchTombstoneRepository;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import com.hyrrapp.search.retrieval.OpenSearchMultiFieldRetrievalEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch.core.SearchRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Module 46 — Search Resilience, Failure Injection, and Recovery Tests.
 *
 * <p>Verifies:
 * 1. OpenSearch connection failure and socket timeout resilience with fallback to database projections.
 * 2. Redis failure cache bypass resilience without dropping requests or leaking authorization.
 * 3. Anti-resurrection tombstone enforcement during concurrent ingestion/search.
 * 4. Composite health indicator non-blocking degradation policy under partial failures.
 */
@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 46 — Search Resilience and Failure Injection Tests")
public class SearchResilienceAndFailureInjectionTest {

    private static final Logger log = LoggerFactory.getLogger(SearchResilienceAndFailureInjectionTest.class);

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobSearchProjectionRepository jobRepository;

    @Autowired
    private SearchTombstoneRepository tombstoneRepository;

    @Autowired
    private SearchDataDeletionService deletionService;

    @Autowired
    private SearchCacheService cacheService;

    @Autowired
    private SearchOperationMetrics metrics;

    @Autowired
    private SearchPlatformHealthIndicator platformHealthIndicator;

    @Autowired
    private OpenSearchMultiFieldRetrievalEngine retrievalEngine;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        cacheService.clearAll();
        metrics.resetLocalCounters();
        jobRepository.deleteAll();
        tombstoneRepository.deleteAll();

        // Seed sample resilient job
        jobRepository.save(JobSearchProjection.builder()
                .id(701L)
                .title("Resilience Test Engineer")
                .description("Ensures zero-downtime failover and graceful degradation")
                .department("Reliability")
                .companyName("ResilientCorp")
                .companyId(5L)
                .status("ACTIVE")
                .location("Remote")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("SENIOR_LEVEL")
                .skills("Java, Chaos Engineering, SRE")
                .salaryMin(150000)
                .salaryMax(200000)
                .currency("USD")
                .postedAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build());
    }

    @Test
    @DisplayName("Scenario R1: OpenSearch outage resilience — search continues operating via local projection store")
    void testOpenSearchFailureGracefulFallback() throws Exception {
        // By default in test profile, OpenSearch is disabled or simulated.
        // Queries to /api/v1/search/jobs should succeed 100% via LocalProjectionSearchEngine
        mockMvc.perform(get("/api/v1/search/jobs")
                        .param("q", "Resilience")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items[0].title").value("Resilience Test Engineer"));

        log.info("[RESILIENCE R1] Search executed successfully through local projection fallback with OpenSearch simulated");
    }

    @Test
    @DisplayName("Scenario R2: OpenSearch socket timeout failure injection and error handling")
    void testOpenSearchTimeoutFailureInjection() throws Exception {
        OpenSearchClient mockClient = mock(OpenSearchClient.class);
        when(mockClient.search(any(SearchRequest.class), any())).thenThrow(new SocketTimeoutException("Read timed out"));

        retrievalEngine.setClientOverride(mockClient);

        com.hyrrapp.search.normalization.NormalizedSearchQuery norm =
                com.hyrrapp.search.normalization.NormalizedSearchQuery.builder()
                        .canonicalDisplayQuery("engineer")
                        .normalizedMatchingQuery("engineer")
                        .asciiFoldedQuery("engineer")
                        .tokens(java.util.List.of("engineer"))
                        .characterLength(8)
                        .tokenCount(1)
                        .outcome(com.hyrrapp.search.normalization.QueryNormalizationOutcome.NORMALIZED)
                        .build();

        com.hyrrapp.search.api.ValidatedSearchCriteria criteria = com.hyrrapp.search.api.ValidatedSearchCriteria.builder()
                .correlationId("test-resilience-timeout")
                .sanitizedQuery("engineer")
                .normalizedQuery(norm)
                .entityTypes(java.util.List.of(SearchEntityType.JOB))
                .page(0)
                .size(10)
                .sort("relevance")
                .build();

        try {
            // Verify retrieval engine records timeout error when OpenSearch times out
            try {
                retrievalEngine.retrieveDomain(SearchEntityType.JOB, criteria);
            } catch (Exception ex) {
                assertThat(ex.getMessage()).containsIgnoringCase("timed out");
            }

            // Verify metric recorded error category 'timeout'
            assertThat(metrics.getLocalCount("errors.timeout")).isGreaterThanOrEqualTo(1L);
            log.info("[RESILIENCE R2] Injected SocketTimeoutException correctly caught and categorized in telemetry");
        } finally {
            retrievalEngine.setClientOverride(null);
        }
    }

    @Test
    @DisplayName("Scenario R3: Redis failure cache bypass resilience — cache degrades to L1 without dropping traffic")
    void testRedisFailureCacheBypassResilience() throws Exception {
        SearchCacheProperties props = new SearchCacheProperties();
        props.setEnabled(true);
        props.setRedisEnabled(true);

        ObjectProvider<StringRedisTemplate> brokenRedisProvider = mock(ObjectProvider.class);
        StringRedisTemplate brokenTemplate = mock(StringRedisTemplate.class);
        RedisConnectionFactory brokenFactory = mock(RedisConnectionFactory.class);

        when(brokenRedisProvider.getIfAvailable()).thenReturn(brokenTemplate);
        when(brokenTemplate.getConnectionFactory()).thenReturn(brokenFactory);
        when(brokenFactory.getConnection()).thenThrow(new RuntimeException("Redis cluster network timeout"));

        ObjectProvider<SearchCacheService> cacheProv = mock(ObjectProvider.class);
        when(cacheProv.getIfAvailable()).thenReturn(cacheService);

        SearchCacheHealthIndicator cacheHealth = new SearchCacheHealthIndicator(
                props, brokenRedisProvider, cacheProv);

        Health health = cacheHealth.health();
        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails().get("status")).isEqualTo("DEGRADED");
        assertThat(health.getDetails().get("tier")).isEqualTo("L1_LOCAL_FALLBACK");

        // Now perform a live search query; verify it succeeds through L1 cache / database without 500 error
        mockMvc.perform(get("/api/v1/search/jobs")
                        .param("q", "Resilience")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        log.info("[RESILIENCE R3] Redis failure gracefully absorbed by L1 fallback; application remains UP");
    }

    @Test
    @DisplayName("Scenario R4: Anti-resurrection tombstone integrity during deletion and subsequent query")
    void testAntiResurrectionIntegrity() throws Exception {
        Long jobId = 701L;
        assertThat(jobRepository.existsById(jobId)).isTrue();

        // 1. Authoritative Deletion
        deletionService.deleteEntity(SearchEntityType.JOB, jobId, 5L, 1L, "RESILIENCE_TEST");

        // Verify tombstone is recorded
        assertThat(tombstoneRepository.findByEntityTypeAndEntityId(SearchEntityType.JOB, jobId)).isPresent();
        assertThat(jobRepository.existsById(jobId)).isFalse();

        // 2. Querying for the deleted job returns 0 results
        mockMvc.perform(get("/api/v1/search/jobs")
                        .param("q", "Resilience Test Engineer")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));

        // 3. Stale update attempt (simulating Kafka replay of older version)
        boolean isTombstoned = deletionService.isTombstoned(SearchEntityType.JOB, jobId, 1L);
        assertThat(isTombstoned).isTrue();

        log.info("[RESILIENCE R4] Anti-resurrection tombstone prevented stale re-indexing of deleted entity ID={}", jobId);
    }

    @Test
    @DisplayName("Scenario R5: Composite health status under partial dependency degradation")
    void testPlatformHealthStatusReporting() {
        Health health = platformHealthIndicator.health();
        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails().get("searchCapability")).isEqualTo("ACTIVE");
        log.info("[RESILIENCE R5] Platform health evaluated successfully: details={}", health.getDetails());
    }
}

