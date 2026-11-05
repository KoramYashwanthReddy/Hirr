package com.hyrrapp.search.observability;

import com.hyrrapp.search.cache.SearchCacheMetrics;
import com.hyrrapp.search.cache.SearchCacheProperties;
import com.hyrrapp.search.cache.SearchCacheService;
import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.ingestion.SearchIngestionConsumerProperties;
import com.hyrrapp.search.privacy.SearchTombstoneRepository;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import com.hyrrapp.search.repository.SearchInboxEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("HUSP Module 45: Search Health Indicators Unit Tests")
class SearchHealthIndicatorsTest {

    @Mock
    private ObjectProvider<StringRedisTemplate> redisTemplateProvider;

    @Mock
    private ObjectProvider<SearchCacheService> cacheServiceProvider;

    @Mock
    private SearchCacheService cacheService;

    @Mock
    private StringRedisTemplate stringRedisTemplate;

    @Mock
    private RedisConnectionFactory redisConnectionFactory;

    @Mock
    private RedisConnection redisConnection;

    @Mock
    private SearchInboxEventRepository inboxEventRepository;

    @Mock
    private SearchTombstoneRepository tombstoneRepository;

    @Mock
    private JobSearchProjectionRepository jobRepository;

    @Mock
    private ObjectProvider<OpenSearchClient> openSearchClientProvider;

    private SearchCacheProperties cacheProperties;
    private SearchIngestionConsumerProperties ingestionProperties;
    private OpenSearchProperties openSearchProperties;

    @BeforeEach
    void setUp() {
        cacheProperties = new SearchCacheProperties();
        ingestionProperties = new SearchIngestionConsumerProperties();
        openSearchProperties = new OpenSearchProperties();
    }

    @Test
    @DisplayName("SearchCacheHealthIndicator: reports DISABLED when cache is disabled")
    void cacheHealth_whenDisabled_reportsUpDisabled() {
        cacheProperties.setEnabled(false);
        SearchCacheHealthIndicator indicator = new SearchCacheHealthIndicator(
                cacheProperties, redisTemplateProvider, cacheServiceProvider);

        Health health = indicator.health();
        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails().get("status")).isEqualTo("DISABLED");
    }

    @Test
    @DisplayName("SearchCacheHealthIndicator: reports ACTIVE_L1_ONLY when Redis is disabled")
    void cacheHealth_whenRedisDisabled_reportsL1Only() {
        cacheProperties.setEnabled(true);
        cacheProperties.setRedisEnabled(false);
        SearchCacheHealthIndicator indicator = new SearchCacheHealthIndicator(
                cacheProperties, redisTemplateProvider, cacheServiceProvider);

        Health health = indicator.health();
        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails().get("status")).isEqualTo("ACTIVE_L1_ONLY");
        assertThat(health.getDetails().get("tier")).isEqualTo("L1_IN_MEMORY");
    }

    @Test
    @DisplayName("SearchCacheHealthIndicator: reports DUAL_TIER_L1_L2 when Redis ping returns PONG")
    void cacheHealth_whenRedisHealthy_reportsDualTier() {
        cacheProperties.setEnabled(true);
        cacheProperties.setRedisEnabled(true);

        when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);
        when(cacheService.getL1Size()).thenReturn(42L);
        when(cacheService.getMetrics()).thenReturn(new SearchCacheMetrics());

        when(redisTemplateProvider.getIfAvailable()).thenReturn(stringRedisTemplate);
        when(stringRedisTemplate.getConnectionFactory()).thenReturn(redisConnectionFactory);
        when(redisConnectionFactory.getConnection()).thenReturn(redisConnection);
        when(redisConnection.ping()).thenReturn("PONG");

        SearchCacheHealthIndicator indicator = new SearchCacheHealthIndicator(
                cacheProperties, redisTemplateProvider, cacheServiceProvider);

        Health health = indicator.health();
        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails().get("status")).isEqualTo("CONNECTED");
        assertThat(health.getDetails().get("tier")).isEqualTo("DUAL_TIER_L1_L2");
        assertThat(health.getDetails().get("redisState")).isEqualTo("HEALTHY");
    }

    @Test
    @DisplayName("SearchCacheHealthIndicator: reports L1_LOCAL_FALLBACK without crashing when Redis ping fails")
    void cacheHealth_whenRedisFails_reportsGracefulFallback() {
        cacheProperties.setEnabled(true);
        cacheProperties.setRedisEnabled(true);

        when(redisTemplateProvider.getIfAvailable()).thenReturn(stringRedisTemplate);
        when(stringRedisTemplate.getConnectionFactory()).thenReturn(redisConnectionFactory);
        when(redisConnectionFactory.getConnection()).thenThrow(new RuntimeException("Redis connection refused"));

        SearchCacheHealthIndicator indicator = new SearchCacheHealthIndicator(
                cacheProperties, redisTemplateProvider, cacheServiceProvider);

        Health health = indicator.health();
        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails().get("status")).isEqualTo("DEGRADED");
        assertThat(health.getDetails().get("tier")).isEqualTo("L1_LOCAL_FALLBACK");
        assertThat(health.getDetails().get("redisState")).isEqualTo("UNREACHABLE");
    }

    @Test
    @DisplayName("SearchIngestionHealthIndicator: reports ACTIVE status with inbox and tombstone telemetry")
    void ingestionHealth_reportsActiveTelemetry() {
        when(inboxEventRepository.count()).thenReturn(150L);
        when(tombstoneRepository.count()).thenReturn(12L);

        SearchIngestionHealthIndicator indicator = new SearchIngestionHealthIndicator(
                ingestionProperties, inboxEventRepository, tombstoneRepository);

        Health health = indicator.health();
        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails().get("status")).isEqualTo("ACTIVE");
        assertThat(health.getDetails().get("processedInboxEvents")).isEqualTo(150L);
        assertThat(health.getDetails().get("activeTombstones")).isEqualTo(12L);
        assertThat(health.getDetails().get("antiResurrectionProtection")).isEqualTo("ENGAGED");
    }

    @Test
    @DisplayName("SearchPlatformHealthIndicator: composite health aggregates child indicators")
    void platformHealth_aggregatesChildIndicators() {
        openSearchProperties.setEnabled(false);
        OpenSearchHealthIndicator osHealth = new OpenSearchHealthIndicator(openSearchProperties, openSearchClientProvider);

        cacheProperties.setEnabled(true);
        cacheProperties.setRedisEnabled(false);
        SearchCacheHealthIndicator cHealth = new SearchCacheHealthIndicator(cacheProperties, redisTemplateProvider, cacheServiceProvider);

        when(inboxEventRepository.count()).thenReturn(10L);
        when(tombstoneRepository.count()).thenReturn(2L);
        SearchIngestionHealthIndicator ingHealth = new SearchIngestionHealthIndicator(ingestionProperties, inboxEventRepository, tombstoneRepository);

        when(jobRepository.count()).thenReturn(95L);

        SearchPlatformHealthIndicator platformHealth = new SearchPlatformHealthIndicator(
                osHealth, cHealth, ingHealth, jobRepository);

        Health health = platformHealth.health();
        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails().get("searchCapability")).isEqualTo("ACTIVE");
        assertThat(health.getDetails().get("activeJobProjections")).isEqualTo(95L);
        assertThat(health.getDetails().get("opensearchIntegration")).isEqualTo("LOCAL_FALLBACK");
    }
}

