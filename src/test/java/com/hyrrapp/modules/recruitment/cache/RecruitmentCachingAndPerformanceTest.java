package com.hyrrapp.modules.recruitment.cache;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisCacheObservabilityMetrics;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.recruitment.cache.impl.RecruitmentCacheServiceImpl;
import com.hyrrapp.modules.recruitment.consumer.RecruitmentCacheInvalidationConsumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 36: Recruitment Caching, Performance & Resource Optimization Tests")
class RecruitmentCachingAndPerformanceTest {

    @Mock
    private CacheService cacheService;

    @Mock
    private RedisCacheObservabilityMetrics observabilityMetrics;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    private RecruitmentCacheKeyService keyService;
    private RecruitmentCacheTtlPolicy ttlPolicy;
    private RecruitmentCacheService recruitmentCacheService;
    private RecruitmentCacheInvalidationConsumer invalidationConsumer;

    private final Long tenantId = 100L;
    private final Long otherTenantId = 200L;

    @BeforeEach
    void setUp() {
        keyService = new RecruitmentCacheKeyService();
        ttlPolicy = new RecruitmentCacheTtlPolicy();

        ObjectProvider<CacheService> cacheServiceProvider = mock(ObjectProvider.class);
        lenient().when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);

        ObjectProvider<RedisCacheObservabilityMetrics> metricsProvider = mock(ObjectProvider.class);
        lenient().when(metricsProvider.getIfAvailable()).thenReturn(observabilityMetrics);

        recruitmentCacheService = new RecruitmentCacheServiceImpl(
                cacheServiceProvider,
                metricsProvider,
                keyService,
                ttlPolicy
        );

        invalidationConsumer = new RecruitmentCacheInvalidationConsumer(
                recruitmentCacheService,
                jobApplicationRepository
        );
    }

    // ==========================================
    // 1. Cache-Aside Correctness Tests
    // ==========================================

    @Test
    @DisplayName("Should load from database on cache miss and populate cache")
    void testCacheMissLoadsFromDatabaseAndPopulatesCache() {
        String key = keyService.getSummaryKey(tenantId, "30d");
        when(cacheService.isAvailable()).thenReturn(true);
        when(cacheService.get(key, String.class)).thenReturn(Optional.empty());

        AtomicInteger dbHits = new AtomicInteger(0);
        String result = recruitmentCacheService.getOrCompute(key, String.class, 120L, () -> {
            dbHits.incrementAndGet();
            return "{\"applications\":10}";
        });

        assertThat(result).isEqualTo("{\"applications\":10}");
        assertThat(dbHits.get()).isEqualTo(1);
        verify(cacheService, times(1)).set(eq(key), eq("{\"applications\":10}"), anyLong());
        verify(observabilityMetrics, times(1)).recordRequest("recruitment", "miss");
    }

    @Test
    @DisplayName("Should return cached value immediately on cache hit without database load")
    void testCacheHitReturnsImmediately() {
        String key = keyService.getSummaryKey(tenantId, "30d");
        when(cacheService.isAvailable()).thenReturn(true);
        when(cacheService.get(key, String.class)).thenReturn(Optional.of("{\"applications\":42}"));

        AtomicInteger dbHits = new AtomicInteger(0);
        String result = recruitmentCacheService.getOrCompute(key, String.class, 120L, () -> {
            dbHits.incrementAndGet();
            return "{\"applications\":999}";
        });

        assertThat(result).isEqualTo("{\"applications\":42}");
        assertThat(dbHits.get()).isEqualTo(0);
        verify(cacheService, never()).set(anyString(), any(), anyLong());
        verify(observabilityMetrics, times(1)).recordRequest("recruitment", "hit");
    }

    @Test
    @DisplayName("Should evict key and patterns safely using non-blocking SCAN")
    void testEvictionOperations() {
        when(cacheService.isAvailable()).thenReturn(true);

        recruitmentCacheService.evict("hirr:recruitment:v1:tenant:100:test");
        verify(cacheService, times(1)).delete("hirr:recruitment:v1:tenant:100:test");

        recruitmentCacheService.evictTenantRecruitmentCaches(tenantId);
        verify(cacheService, times(1)).deletePattern("hirr:recruitment:v1:tenant:100:*");

        recruitmentCacheService.evictJobCaches(tenantId, 55L);
        verify(cacheService, times(1)).deletePattern("hirr:recruitment:v1:tenant:100:*job:55*");
    }

    // ==========================================
    // 2. Resilience and Fault Tolerance Tests
    // ==========================================

    @Test
    @DisplayName("Should fallback gracefully to database when Redis is disabled/unavailable")
    void testFallbackWhenRedisUnavailable() {
        String key = keyService.getSummaryKey(tenantId, "30d");
        when(cacheService.isAvailable()).thenReturn(false);

        AtomicInteger dbHits = new AtomicInteger(0);
        String result = recruitmentCacheService.getOrCompute(key, String.class, 120L, () -> {
            dbHits.incrementAndGet();
            return "db-fallback-value";
        });

        assertThat(result).isEqualTo("db-fallback-value");
        assertThat(dbHits.get()).isEqualTo(1);
        verify(cacheService, never()).get(anyString(), any());
        verify(cacheService, never()).set(anyString(), any(), anyLong());
        verify(observabilityMetrics, times(1)).recordRequest("recruitment", "bypass");
    }

    @Test
    @DisplayName("Should handle Redis runtime exceptions without failing client requests")
    void testRedisExceptionHandlingFallback() {
        String key = keyService.getSummaryKey(tenantId, "30d");
        when(cacheService.isAvailable()).thenReturn(true);
        when(cacheService.get(key, String.class)).thenThrow(new RuntimeException("Redis connection timed out"));

        AtomicInteger dbHits = new AtomicInteger(0);
        String result = recruitmentCacheService.getOrCompute(key, String.class, 120L, () -> {
            dbHits.incrementAndGet();
            return "db-value-after-error";
        });

        assertThat(result).isEqualTo("db-value-after-error");
        assertThat(dbHits.get()).isEqualTo(1);
        verify(observabilityMetrics, times(1)).recordRequest("recruitment", "error");
    }

    @Test
    @DisplayName("Should reject null databaseLoader with IllegalArgumentException")
    void testNullDatabaseLoaderRejection() {
        assertThatThrownBy(() -> recruitmentCacheService.getOrCompute("key", String.class, 60L, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("databaseLoader must not be null");
    }

    // ==========================================
    // 3. TTL Policy & Stampede Prevention Tests
    // ==========================================

    @Test
    @DisplayName("Should apply bounded jitter within +/- 10% to prevent synchronized expiration")
    void testTtlJitterBounds() {
        long baseTtl = 120L;
        for (int i = 0; i < 50; i++) {
            long jittered = ttlPolicy.computeJitteredTtl(baseTtl);
            // 120 * 0.90 = 108, 120 * 1.10 = 132
            assertThat(jittered).isBetween(108L, 132L);
        }

        // Small base TTL bounds
        assertThat(ttlPolicy.computeJitteredTtl(5L)).isEqualTo(5L);
        assertThat(ttlPolicy.computeJitteredTtl(12L)).isGreaterThanOrEqualTo(10L);
    }

    // ==========================================
    // 4. Multi-Tenant Key Isolation Tests
    // ==========================================

    @Test
    @DisplayName("Cache keys must strictly isolate tenant namespaces and prevent cross-tenant collisions")
    void testTenantKeyIsolation() {
        String keyTenantA = keyService.getSummaryKey(tenantId, "30d");
        String keyTenantB = keyService.getSummaryKey(otherTenantId, "30d");

        assertThat(keyTenantA).isNotEqualTo(keyTenantB);
        assertThat(keyTenantA).contains("tenant:100");
        assertThat(keyTenantB).contains("tenant:200");

        String funnelKey = keyService.getFunnelKey(tenantId, 55L, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31));
        assertThat(funnelKey).isEqualTo("hirr:recruitment:v1:tenant:100:funnel:job:55:2026-01-01:2026-01-31");

        String opsKey = keyService.getOperationsKey(tenantId);
        assertThat(opsKey).isEqualTo("hirr:recruitment:v1:tenant:100:operations");
    }

    @Test
    @DisplayName("Cache key generation must reject null or invalid tenant IDs")
    void testInvalidTenantIdRejection() {
        assertThatThrownBy(() -> keyService.getSummaryKey(null, "30d"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Tenant ID must not be null or non-positive");

        assertThatThrownBy(() -> keyService.getSummaryKey(-5L, "30d"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ==========================================
    // 5. Event-Driven Cache Invalidation Tests
    // ==========================================

    @Test
    @DisplayName("Should invalidate tenant recruitment cache upon domain mutation events")
    void testEventDrivenInvalidation() {
        when(cacheService.isAvailable()).thenReturn(true);

        EventEnvelope<Map<String, Object>> statusChangedEnv = EventEnvelope.<Map<String, Object>>builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(EventType.APPLICATION_STATUS_CHANGED.name())
                .occurredAt(Instant.now())
                .payload(Map.of("companyId", tenantId, "jobId", 88L))
                .build();

        invalidationConsumer.processEvent(statusChangedEnv);

        verify(cacheService, times(1)).deletePattern("hirr:recruitment:v1:tenant:100:*");
        verify(cacheService, times(1)).deletePattern("hirr:recruitment:v1:tenant:100:*job:88*");
    }

    @Test
    @DisplayName("Cache invalidation consumer must declare correct name and supported event types")
    void testConsumerContract() {
        assertThat(invalidationConsumer.getConsumerName())
                .isEqualTo("hyrrapp-recruitment.cache-invalidation");

        assertThat(invalidationConsumer.supports(EventType.APPLICATION_CREATED)).isTrue();
        assertThat(invalidationConsumer.supports(EventType.APPLICATION_STATUS_CHANGED)).isTrue();
        assertThat(invalidationConsumer.supports(EventType.INTERVIEW_COMPLETED)).isTrue();
        assertThat(invalidationConsumer.supports(EventType.JOB_OFFER_ACCEPTED)).isTrue();
        assertThat(invalidationConsumer.supports(EventType.FINAL_HIRING_CONFIRMED)).isTrue();
        assertThat(invalidationConsumer.supports(EventType.USER_REGISTERED)).isFalse();
    }

    // ==========================================
    // 6. Service Integration and Edge Cases
    // ==========================================

    @Test
    @DisplayName("Should put and get directly from recruitment cache")
    void testPutAndGetDirectly() {
        when(cacheService.isAvailable()).thenReturn(true);
        when(cacheService.get("key1", String.class)).thenReturn(Optional.of("val1"));

        recruitmentCacheService.put("key1", "val1", 60L);
        verify(cacheService, times(1)).set(eq("key1"), eq("val1"), anyLong());

        Optional<String> res = recruitmentCacheService.get("key1", String.class);
        assertThat(res).contains("val1");
    }

    @Test
    @DisplayName("Should safely ignore null values on put and non-positive tenant on eviction")
    void testNullOrEmptyPutDoesNotCrash() {
        recruitmentCacheService.put("null-key", null, 60L);
        verify(cacheService, never()).set(anyString(), any(), anyLong());

        recruitmentCacheService.evictTenantRecruitmentCaches(null);
        recruitmentCacheService.evictTenantRecruitmentCaches(-1L);
        verify(cacheService, never()).deletePattern(anyString());
    }

    @Test
    @DisplayName("RecruitmentAdvancedAnalyticsService should query cache for recruiter summary")
    void testServiceIntegrationWithCaching() {
        com.hyrrapp.modules.recruitment.analytics.repository.RecruitmentAnalyticsDailyMetricRepository dailyRepo = mock(com.hyrrapp.modules.recruitment.analytics.repository.RecruitmentAnalyticsDailyMetricRepository.class);
        com.hyrrapp.modules.interview.repository.InterviewRepository intRepo = mock(com.hyrrapp.modules.interview.repository.InterviewRepository.class);
        com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository evalRepo = mock(com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository.class);
        com.hyrrapp.modules.recruitment.repository.JobOfferRepository offerRepo = mock(com.hyrrapp.modules.recruitment.repository.JobOfferRepository.class);
        com.hyrrapp.modules.recruitment.governance.service.RecruitmentAuditLogService auditService = mock(com.hyrrapp.modules.recruitment.governance.service.RecruitmentAuditLogService.class);

        ObjectProvider<RecruitmentCacheService> cacheProv = mock(ObjectProvider.class);
        when(cacheProv.getIfAvailable()).thenReturn(recruitmentCacheService);

        ObjectProvider<RecruitmentCacheKeyService> keyProv = mock(ObjectProvider.class);
        when(keyProv.getIfAvailable()).thenReturn(keyService);

        com.hyrrapp.modules.recruitment.analytics.service.impl.RecruitmentAdvancedAnalyticsServiceImpl analyticsService =
                new com.hyrrapp.modules.recruitment.analytics.service.impl.RecruitmentAdvancedAnalyticsServiceImpl(
                        dailyRepo, jobApplicationRepository, intRepo, evalRepo, offerRepo, auditService, cacheProv, keyProv
                );

        when(cacheService.isAvailable()).thenReturn(true);
        String expectedKey = keyService.getSummaryKey(tenantId, "30d");

        com.hyrrapp.modules.recruitment.analytics.dto.RecruitmentAnalyticsSummaryDto cachedDto =
                com.hyrrapp.modules.recruitment.analytics.dto.RecruitmentAnalyticsSummaryDto.builder()
                        .companyId(tenantId)
                        .period("30d")
                        .metrics(Map.of("applications", 99))
                        .build();

        when(cacheService.get(eq(expectedKey), eq(com.hyrrapp.modules.recruitment.analytics.dto.RecruitmentAnalyticsSummaryDto.class)))
                .thenReturn(Optional.of(cachedDto));

        com.hyrrapp.modules.recruitment.analytics.dto.RecruitmentAnalyticsSummaryDto summary =
                analyticsService.getRecruiterSummary(tenantId, "30d");

        assertThat(summary).isNotNull();
        assertThat(summary.getMetrics().get("applications")).isEqualTo(99);
        verify(jobApplicationRepository, never()).findByCompanyIdAndCreatedAtBetween(any(), any(), any());
    }
}

