package com.hyrrapp.modules.recommendation.cache.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.LockService;
import com.hyrrapp.modules.recommendation.cache.config.RecommendationCacheProperties;
import com.hyrrapp.modules.recommendation.cache.dto.RecommendationCacheMetricsDto;
import com.hyrrapp.modules.recommendation.cache.dto.TargetedCacheEvictionRequest;
import com.hyrrapp.modules.recommendation.cache.dto.TargetedCacheEvictionResult;
import com.hyrrapp.modules.recommendation.cache.model.RecommendationCacheEnvelope;
import com.hyrrapp.modules.recommendation.cache.service.impl.RecommendationCacheServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecommendationCacheServiceTest {

    @Mock
    private ObjectProvider<CacheService> cacheServiceProvider;

    @Mock
    private ObjectProvider<LockService> lockServiceProvider;

    @Mock
    private CacheService cacheService;

    @Mock
    private LockService lockService;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    private RecommendationCacheProperties cacheProperties;
    private RecommendationCacheKeyBuilder keyBuilder;
    private ObjectMapper objectMapper;

    private RecommendationCacheServiceImpl recommendationCacheService;

    @BeforeEach
    void setUp() {
        cacheProperties = new RecommendationCacheProperties();
        keyBuilder = new RecommendationCacheKeyBuilder();
        objectMapper = new ObjectMapper();

        lenient().when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);
        lenient().when(lockServiceProvider.getIfAvailable()).thenReturn(lockService);
        lenient().when(cacheService.isAvailable()).thenReturn(true);

        recommendationCacheService = new RecommendationCacheServiceImpl(
                cacheServiceProvider,
                lockServiceProvider,
                cacheProperties,
                keyBuilder,
                cacheInvalidationService,
                objectMapper
        );
        recommendationCacheService.resetMetrics();
    }

    @Test
    @DisplayName("get returns deserialized data when valid cache envelope exists")
    void get_hit_returnsEnvelopeData() throws Exception {
        String key = "hirr:rec:jobs:u:1:cv:v1:v:control:p0:s10:default";
        List<String> mockData = List.of("Job-1", "Job-2");
        RecommendationCacheEnvelope<List<String>> envelope = RecommendationCacheEnvelope.of(
                "JOBS", key, mockData, 1800, "v1", "control"
        );
        String json = objectMapper.writeValueAsString(envelope);

        when(cacheService.getString(key)).thenReturn(Optional.of(json));

        Optional<List<String>> result = recommendationCacheService.get(
                key,
                new TypeReference<List<String>>() {},
                "JOBS"
        );

        assertTrue(result.isPresent());
        assertEquals(2, result.get().size());
        assertEquals("Job-1", result.get().get(0));

        RecommendationCacheMetricsDto metrics = recommendationCacheService.getMetrics();
        assertEquals(1, metrics.getTotalRequests());
        assertEquals(1, metrics.getTotalHits());
        assertEquals(0, metrics.getTotalMisses());
        assertEquals(100.0, metrics.getHitRatioPercent());
    }

    @Test
    @DisplayName("get returns empty optional when key does not exist in Redis")
    void get_miss_returnsEmpty() {
        String key = "hirr:rec:jobs:u:2:cv:v1:v:control:p0:s10:default";
        when(cacheService.getString(key)).thenReturn(Optional.empty());

        Optional<List<String>> result = recommendationCacheService.get(
                key,
                new TypeReference<List<String>>() {},
                "JOBS"
        );

        assertTrue(result.isEmpty());

        RecommendationCacheMetricsDto metrics = recommendationCacheService.getMetrics();
        assertEquals(1, metrics.getTotalRequests());
        assertEquals(0, metrics.getTotalHits());
        assertEquals(1, metrics.getTotalMisses());
        assertEquals(0.0, metrics.getHitRatioPercent());
    }

    @Test
    @DisplayName("get treats negative cache entry as cache hit returning empty result")
    void get_negativeCacheHit_returnsEmpty() throws Exception {
        String key = "hirr:rec:jobs:u:3:cv:v1:v:control:p0:s10:default";
        RecommendationCacheEnvelope<List<String>> emptyEnvelope = RecommendationCacheEnvelope.empty("JOBS", key, 120);
        String json = objectMapper.writeValueAsString(emptyEnvelope);

        when(cacheService.getString(key)).thenReturn(Optional.of(json));

        Optional<List<String>> result = recommendationCacheService.get(
                key,
                new TypeReference<List<String>>() {},
                "JOBS"
        );

        assertTrue(result.isEmpty());
        RecommendationCacheMetricsDto metrics = recommendationCacheService.getMetrics();
        assertEquals(1, metrics.getTotalHits());
    }

    @Test
    @DisplayName("put serializes envelope with category TTL and jitter applied")
    void put_serializesEnvelopeWithTtlAndJitter() {
        String key = "hirr:rec:similar:job:501:p0:s5:default";
        List<String> mockData = List.of("Sim-Job-1");

        when(cacheService.setString(eq(key), anyString(), anyLong())).thenReturn(true);

        boolean success = recommendationCacheService.put(key, mockData, "SIMILAR_JOBS");

        assertTrue(success);
        verify(cacheService).setString(eq(key), anyString(), longThat(ttl -> ttl >= 3200 && ttl <= 4000));

        RecommendationCacheMetricsDto metrics = recommendationCacheService.getMetrics();
        assertEquals(1, metrics.getTotalWrites());
    }

    @Test
    @DisplayName("getOrCompute fast path returns cached data without calling computer supplier")
    void getOrCompute_fastPathHit_doesNotInvokeComputer() throws Exception {
        String key = "hirr:rec:jobs:u:10:cv:v1:v:control:p0:s10:default";
        RecommendationCacheEnvelope<String> envelope = RecommendationCacheEnvelope.of(
                "JOBS", key, "CachedData", 1800, "v1", "control"
        );
        when(cacheService.getString(key)).thenReturn(Optional.of(objectMapper.writeValueAsString(envelope)));

        AtomicBoolean computerInvoked = new AtomicBoolean(false);

        String result = recommendationCacheService.getOrCompute(
                key,
                new TypeReference<String>() {},
                "JOBS",
                () -> {
                    computerInvoked.set(true);
                    return "ComputedData";
                }
        );

        assertEquals("CachedData", result);
        assertFalse(computerInvoked.get());
    }

    @Test
    @DisplayName("getOrCompute acquires stampede lock on miss, computes and saves to cache")
    void getOrCompute_missAcquiresLock_computesAndCaches() {
        String key = "hirr:rec:jobs:u:20:cv:v1:v:control:p0:s10:default";
        when(cacheService.getString(key)).thenReturn(Optional.empty());

        com.hyrrapp.config.redis.RedisLockService.LockHandle mockLock =
                new com.hyrrapp.config.redis.RedisLockService.LockHandle(lockService, "rec", "test", "val");
        when(lockService.acquireLock(eq("rec"), anyString(), eq(10L))).thenReturn(mockLock);
        when(cacheService.setString(eq(key), anyString(), anyLong())).thenReturn(true);

        AtomicBoolean computerInvoked = new AtomicBoolean(false);

        String result = recommendationCacheService.getOrCompute(
                key,
                new TypeReference<String>() {},
                "JOBS",
                () -> {
                    computerInvoked.set(true);
                    return "FreshComputedData";
                }
        );

        assertEquals("FreshComputedData", result);
        assertTrue(computerInvoked.get());
        verify(lockService).acquireLock(eq("rec"), anyString(), eq(10L));

        RecommendationCacheMetricsDto metrics = recommendationCacheService.getMetrics();
        assertEquals(1, metrics.getTotalStampedeLocksAcquired());
    }

    @Test
    @DisplayName("getOrCompute falls back safely to direct computation when Redis throws runtime exceptions")
    void getOrCompute_redisFailure_fallsBackToDirectComputationSafely() {
        String key = "hirr:rec:jobs:u:30:cv:v1:v:control:p0:s10:default";
        when(cacheService.getString(key)).thenThrow(new RuntimeException("Redis connection timed out"));

        AtomicBoolean computerInvoked = new AtomicBoolean(false);

        String result = recommendationCacheService.getOrCompute(
                key,
                new TypeReference<String>() {},
                "JOBS",
                () -> {
                    computerInvoked.set(true);
                    return "FallbackComputedData";
                }
        );

        assertEquals("FallbackComputedData", result);
        assertTrue(computerInvoked.get());

        RecommendationCacheMetricsDto metrics = recommendationCacheService.getMetrics();
        assertTrue(metrics.getTotalRedisErrors() >= 1);
    }

    @Test
    @DisplayName("evict deletes key from Redis and increments eviction counter")
    void evict_deletesKeyAndIncrementsCounter() {
        String key = "hirr:rec:jobs:u:40:cv:v1:v:control:p0:s10:default";
        when(cacheService.delete(key)).thenReturn(true);

        boolean evicted = recommendationCacheService.evict(key);

        assertTrue(evicted);
        verify(cacheService).delete(key);
        assertEquals(1, recommendationCacheService.getMetrics().getTotalEvictions());
    }

    @Test
    @DisplayName("evictTargeted with user scope delegates to targeted invalidation methods")
    void evictTargeted_userScope_invalidatesTargetedCategories() {
        TargetedCacheEvictionRequest request = TargetedCacheEvictionRequest.builder()
                .category("JOBS")
                .userId(99L)
                .build();

        TargetedCacheEvictionResult result = recommendationCacheService.evictTargeted(request);

        assertNotNull(result);
        assertEquals("PROCESSED", result.getStatus());
        verify(cacheInvalidationService).invalidateJobRecommendations(99L);
        verify(cacheInvalidationService).invalidateUserInterestProfile(99L);
    }

    @Test
    @DisplayName("TTL with jitter stays within configured bounds")
    void computeTtlWithJitter_staysWithinBoundedRange() {
        long jobsTtl = cacheProperties.computeTtlWithJitter("JOBS");
        // Base is 1800 with 10% jitter -> [1620, 1980]
        assertTrue(jobsTtl >= 1620 && jobsTtl <= 1980, "Jobs TTL with jitter must be within 10% bounds: " + jobsTtl);

        long companiesTtl = cacheProperties.computeTtlWithJitter("COMPANIES");
        // Base is 7200 with 10% jitter -> [6480, 7920]
        assertTrue(companiesTtl >= 6480 && companiesTtl <= 7920, "Companies TTL with jitter must be within 10% bounds: " + companiesTtl);
    }
}
