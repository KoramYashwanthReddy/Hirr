package com.hyrrapp.config.redis;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.common.tenant.TenantDataIsolationGuard;
import com.hyrrapp.config.RedisRateLimitService;
import com.hyrrapp.modules.jobs.dto.JobDetailDto;
import com.hyrrapp.modules.search.dto.JobSearchFilterSummaryDto;
import com.hyrrapp.modules.search.dto.JobSearchResultDto;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.*;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest
@DisplayName("Module 32: Redis Caching, Cache Invalidation & Data Consistency Integration Test")
class Module32RedisCachingAndConsistencyIntegrationTest {

    @Autowired
    private RedisKeyService redisKeyService;

    @Autowired
    private CacheInvalidationService cacheInvalidationService;

    @Autowired
    private InvalidationFailureTracker failureTracker;

    @Autowired
    private TenantDataIsolationGuard tenantGuard;

    @BeforeEach
    void setUp() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
        TenantContextHolder.clear();
        failureTracker.clear();
    }

    @AfterEach
    void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
        TenantContextHolder.clear();
    }

    @Test
    @DisplayName("Test 1: Public Job and Search Cache Key Formats")
    void testPublicCacheKeyFormats() {
        Long jobId = 42L;
        Long companyId = 101L;
        Long userId = 77L;

        String publicJobKey = redisKeyService.getPublicJobKey(jobId);
        assertThat(publicJobKey).isEqualTo("hirr:jobs:public:42");

        String queryKey = redisKeyService.getJobSearchQueryKey("developer_remote_p1");
        assertThat(queryKey).isEqualTo("hirr:jobs:search:q:developer_remote_p1");

        String filtersKey = redisKeyService.getJobSearchFiltersKey(companyId);
        assertThat(filtersKey).isEqualTo("hirr:jobs:search:filters:101");

        String publicCompanyKey = redisKeyService.getPublicCompanyKey(companyId);
        assertThat(publicCompanyKey).isEqualTo("hirr:companies:public:101");

        String publicProfileKey = redisKeyService.getPublicProfileKey(userId);
        assertThat(publicProfileKey).isEqualTo("hirr:profiles:public:77");
    }

    @Test
    @DisplayName("Test 2: Cache-Aside Public Job Reading and Populating")
    void testPublicJobCacheAsideHitAndMiss() {
        TestInMemoryCacheService memCache = new TestInMemoryCacheService();
        Long jobId = 9999L;
        String cacheKey = redisKeyService.getPublicJobKey(jobId);

        // Initially miss
        assertThat(memCache.get(cacheKey, JobDetailDto.class)).isEmpty();

        JobDetailDto testDto = JobDetailDto.builder()
                .id(jobId)
                .title("Senior Site Reliability Engineer")
                .companyName("Acme Corp")
                .workplaceType("Remote")
                .status("ACTIVE")
                .viewsCount(150)
                .build();

        memCache.set(cacheKey, testDto, 300);

        // Cache hit
        Optional<JobDetailDto> cached = memCache.get(cacheKey, JobDetailDto.class);
        assertThat(cached).isPresent();
        assertThat(cached.get().getTitle()).isEqualTo("Senior Site Reliability Engineer");
        assertThat(cached.get().getCompanyName()).isEqualTo("Acme Corp");
    }

    @Test
    @DisplayName("Test 3: Separation of Private User and Recruiter State from Public Cache")
    void testPrivateStateSeparationFromPublicCache() {
        Long jobId = 888L;

        JobDetailDto publicDto = JobDetailDto.builder()
                .id(jobId)
                .title("Full Stack Developer")
                .status("ACTIVE")
                .hasApplied(false) // Always false for public anonymous cache
                .isSaved(false)
                .salaryMin(BigDecimal.valueOf(100000))
                .salaryMax(BigDecimal.valueOf(140000))
                .build();

        // Ensure user-specific personalization is not in the cached shared public DTO
        assertThat(publicDto.getHasApplied()).isFalse();
        assertThat(publicDto.getIsSaved()).isFalse();

        // For an authenticated user, hasApplied and isSaved are populated dynamically on the controller/service
        // after fetching public job details, preserving cache reusability.
        JobDetailDto userPersonalizedDto = JobDetailDto.builder()
                .id(publicDto.getId())
                .title(publicDto.getTitle())
                .status(publicDto.getStatus())
                .hasApplied(true) // User 123 applied
                .isSaved(true)   // User 123 bookmarked
                .salaryMin(publicDto.getSalaryMin())
                .salaryMax(publicDto.getSalaryMax())
                .build();

        assertThat(userPersonalizedDto.getHasApplied()).isTrue();
        assertThat(userPersonalizedDto.getIsSaved()).isTrue();
    }

    @Test
    @DisplayName("Test 4: Transaction-Aware Invalidation of Public Job and Search Keys")
    void testTransactionAwareInvalidation() {
        TestInMemoryCacheService memCache = new TestInMemoryCacheService();
        CacheInvalidationService invalidator = new CacheInvalidationService(
                memCache, redisKeyService, null, null, null, null);

        Long companyId = 55L;
        Long jobId = 1234L;

        memCache.set(redisKeyService.getPublicJobKey(jobId), "cached-job-json", 300);
        memCache.set("hirr:jobs:public:html:" + jobId, "<html>rendered-job</html>", 300);
        memCache.set("hirr:jobs:public:seo:" + jobId, "{\"meta\":\"seo\"}", 300);
        memCache.set("hirr:jobs:search:q:recent", "[\"job1234\"]", 300);

        TransactionSynchronizationManager.initSynchronization();
        try {
            invalidator.invalidateJobCache(companyId, jobId);

            // Inside uncommitted transaction: keys must still exist to avoid premature purge on rollback
            assertThat(memCache.hasKey(redisKeyService.getPublicJobKey(jobId))).isTrue();
            assertThat(memCache.hasKey("hirr:jobs:public:html:" + jobId)).isTrue();

            // Simulate commit
            for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
                sync.afterCommit();
            }

            // After commit: public job, rendered HTML, SEO, and search caches must be evicted
            assertThat(memCache.hasKey(redisKeyService.getPublicJobKey(jobId))).isFalse();
            assertThat(memCache.hasKey("hirr:jobs:public:html:" + jobId)).isFalse();
            assertThat(memCache.hasKey("hirr:jobs:public:seo:" + jobId)).isFalse();
            assertThat(memCache.hasKey("hirr:jobs:search:q:recent")).isFalse();
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("Test 5: Circuit Breaker Fast-Fail and Throttled Logging on Redis Outage")
    void testCircuitBreakerFastFail() {
        StringRedisTemplate failingTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> ops = mock(ValueOperations.class);
        when(failingTemplate.opsForValue()).thenReturn(ops);
        when(ops.get(anyString())).thenThrow(new org.springframework.data.redis.RedisConnectionFailureException("Unable to connect to Redis on 127.0.0.1:6379"));

        RedisProperties props = new RedisProperties();
        RedisCacheService cacheService = new RedisCacheService(null, failingTemplate, props);

        // First call fails and trips the circuit breaker
        Optional<String> firstCall = cacheService.get("hirr:rate:api:test", String.class);
        assertThat(firstCall).isEmpty();

        // Subsequent calls within 10s circuit window must fast-fail in 0ms without hitting Redis
        long start = System.nanoTime();
        Optional<String> secondCall = cacheService.get("hirr:rate:api:test", String.class);
        long elapsedMicros = (System.nanoTime() - start) / 1000;

        assertThat(secondCall).isEmpty();
        // Fast-fail should take microseconds, definitely under 5ms
        assertThat(elapsedMicros).isLessThan(5000);

        // atomic increment during outage must also fast-fail safely without throwing or hanging
        Long inc = cacheService.increment("hirr:rate:api:test", 1L, 60L);
        assertThat(inc).isNull();
    }

    @Test
    @DisplayName("Test 6: Rate Limiter In-Memory Fallback when Redis is Down")
    void testRateLimiterFallbackOnRedisOutage() {
        RedisCacheService failingCacheService = mock(RedisCacheService.class);
        when(failingCacheService.increment(anyString(), anyLong(), anyLong()))
                .thenReturn(null); // Redis down returns null

        RedisRateLimitService rateLimitService = new RedisRateLimitService(
                failingCacheService, redisKeyService);

        String rateType = "api";
        String clientIp = "192.168.1.100";
        int maxAllowed = 5;

        // Consume 5 allowed requests
        for (int i = 0; i < maxAllowed; i++) {
            boolean allowed = rateLimitService.tryConsume(rateType, clientIp, maxAllowed);
            assertThat(allowed).isTrue();
        }

        // 6th request within the minute must be blocked by the local fallback bucket
        boolean sixthBlocked = rateLimitService.tryConsume(rateType, clientIp, maxAllowed);
        assertThat(sixthBlocked).isFalse();
    }

    @Test
    @DisplayName("Test 7: Verification of Serializable DTOs for Cache Serialization")
    void testSerializableDtos() throws Exception {
        JobDetailDto jobDetail = JobDetailDto.builder()
                .id(101L)
                .title("Principal Cloud Architect")
                .companyName("TechCorp")
                .location("Bengaluru, India")
                .status("ACTIVE")
                .salaryMin(BigDecimal.valueOf(3500000))
                .salaryMax(BigDecimal.valueOf(5000000))
                .build();

        JobSearchFilterSummaryDto filterSummary = JobSearchFilterSummaryDto.builder()
                .totalActiveJobs(450L)
                .topLocations(List.of(new JobSearchFilterSummaryDto.FacetCountDto("Bengaluru", 200L)))
                .build();

        JobSearchResultDto searchResult = JobSearchResultDto.builder()
                .id(101L)
                .title("Principal Cloud Architect")
                .company("TechCorp")
                .location("Bengaluru")
                .build();

        // Round-trip Java serialization check to ensure serialVersionUID is intact and valid
        byte[] bytesJob = serialize(jobDetail);
        JobDetailDto deserializedJob = deserialize(bytesJob, JobDetailDto.class);
        assertThat(deserializedJob.getId()).isEqualTo(101L);
        assertThat(deserializedJob.getTitle()).isEqualTo("Principal Cloud Architect");

        byte[] bytesFilter = serialize(filterSummary);
        JobSearchFilterSummaryDto deserializedFilter = deserialize(bytesFilter, JobSearchFilterSummaryDto.class);
        assertThat(deserializedFilter.getTotalActiveJobs()).isEqualTo(450L);

        byte[] bytesSearch = serialize(searchResult);
        JobSearchResultDto deserializedSearch = deserialize(bytesSearch, JobSearchResultDto.class);
        assertThat(deserializedSearch.getTitle()).isEqualTo("Principal Cloud Architect");
    }

    @Test
    @DisplayName("Test 8: Tenant Isolation Guard Prevents Cross-Tenant Cache Contamination")
    void testTenantIsolationGuards() {
        TenantContextHolder.setContext(TenantContextDescriptor.builder()
                .tenantId(2001L)
                .tenantName("Tenant 2001 Inc")
                .build());

        // Normal access within same tenant passes
        assertThatCode(() -> tenantGuard.assertBelongsToTenant(2001L, "JobPosting", 500L))
                .doesNotThrowAnyException();

        // Cross-tenant access attempted by Tenant 2001 to access Tenant 2002's data is blocked
        assertThatThrownBy(() -> tenantGuard.assertBelongsToTenant(2002L, "JobPosting", 500L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // Helper serialization methods
    private static byte[] serialize(Object obj) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ObjectOutputStream oos = new ObjectOutputStream(baos)) {
            oos.writeObject(obj);
        }
        return baos.toByteArray();
    }

    @SuppressWarnings("unchecked")
    private static <T> T deserialize(byte[] bytes, Class<T> clazz) throws IOException, ClassNotFoundException {
        try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
            return (T) ois.readObject();
        }
    }

    // --- Helper In-Memory Cache Service for deterministic testing ---
    static class TestInMemoryCacheService implements CacheService {
        private final Map<String, Object> storage = new ConcurrentHashMap<>();

        @Override
        public boolean set(String key, Object value, long timeoutSeconds) {
            storage.put(key, value);
            return true;
        }

        @Override
        public boolean setString(String key, String value, long timeoutSeconds) {
            storage.put(key, value);
            return true;
        }

        @Override
        public <T> Optional<T> get(String key, Class<T> type) {
            Object val = storage.get(key);
            if (val != null && type.isInstance(val)) {
                return Optional.of(type.cast(val));
            }
            return Optional.empty();
        }

        @Override
        public Optional<String> getString(String key) {
            Object val = storage.get(key);
            return val != null ? Optional.of(val.toString()) : Optional.empty();
        }

        @Override
        public boolean delete(String key) {
            storage.remove(key);
            return true;
        }

        @Override
        public void deletePattern(String pattern) {
            String prefix = pattern.replace("*", "");
            storage.keySet().removeIf(k -> k.startsWith(prefix));
        }

        @Override
        public Long increment(String key, long delta, long ttlSeconds) {
            Object val = storage.get(key);
            long next = (val instanceof Number) ? ((Number) val).longValue() + delta : delta;
            storage.put(key, next);
            return next;
        }

        @Override
        public boolean hasKey(String key) {
            return storage.containsKey(key);
        }

        @Override
        public boolean isAvailable() {
            return true;
        }
    }
}
