package com.hyrrapp.search.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.security.SearchAuthorizationService;
import com.hyrrapp.search.security.SearchPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DualTierSearchCacheManagerTest {

    @Mock
    private SearchAuthorizationService authorizationService;

    @Mock
    private ObjectProvider<StringRedisTemplate> redisProvider;

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private SearchCacheProperties properties;
    private ObjectMapper objectMapper;
    private DualTierSearchCacheManager cacheManager;

    @BeforeEach
    void setUp() {
        properties = new SearchCacheProperties();
        properties.setEnabled(true);
        properties.setRedisEnabled(false); // Default local-only mode
        properties.setMaxL1Entries(10);
        properties.setDefaultTtlSeconds(300);

        objectMapper = new ObjectMapper();
        cacheManager = new DualTierSearchCacheManager(properties, authorizationService, objectMapper, redisProvider);
    }

    @Test
    @DisplayName("Should put and get value from L1 in-memory cache successfully")
    void testL1PutAndGet() {
        String key = "hyrrapp:search:test:1";
        Map<String, String> data = Map.of("title", "Senior Engineer");

        cacheManager.put(key, data, 300L, 10L, "USER");

        Optional<Map> result = cacheManager.get(key, Map.class, 10L, "USER");

        assertThat(result).isPresent();
        assertThat(result.get()).containsEntry("title", "Senior Engineer");
        assertThat(cacheManager.getMetrics().getHits().get()).isEqualTo(1);
        assertThat(cacheManager.getMetrics().getL1Hits().get()).isEqualTo(1);
    }

    @Test
    @DisplayName("Should reject cached entry if expected tenant does not match (tenant isolation)")
    void testTenantBoundaryEnforcement() {
        String key = "hyrrapp:search:test:tenant-guard";
        Map<String, String> data = Map.of("confidential", "Tenant 10 Data");

        // Put under Tenant 10
        cacheManager.put(key, data, 300L, 10L, "RECRUITER");

        // Request under Tenant 20 (different tenant)
        SearchPrincipal tenant20Caller = SearchPrincipal.of(5L, "other@corp.com", "RECRUITER", 20L);
        lenient().when(authorizationService.isPlatformAdmin(tenant20Caller)).thenReturn(false);

        Optional<Map> result = cacheManager.get(key, Map.class, tenant20Caller, 20L, "RECRUITER");

        // Must be rejected and return empty
        assertThat(result).isEmpty();
        assertThat(cacheManager.getMetrics().getMisses().get()).isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("Should reject RECRUITER or ADMIN cached entry if caller is regular USER")
    void testAuthTierElevationGuard() {
        String key = "hyrrapp:search:test:role-guard";
        Map<String, String> candidateData = Map.of("candidate", "Jane Doe", "salary", "150000");

        // Put under RECRUITER tier
        cacheManager.put(key, candidateData, 300L, 10L, "RECRUITER");

        // Regular USER caller
        SearchPrincipal regularUser = SearchPrincipal.of(3L, "user@test.com", "USER", 10L);
        lenient().when(authorizationService.isPlatformAdmin(regularUser)).thenReturn(false);

        Optional<Map> result = cacheManager.get(key, Map.class, regularUser, 10L, "USER");

        // Must be rejected
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("Should evict by domain and tenant across L1")
    void testEvictByDomainAndTenant() {
        cacheManager.put("hyrrapp:search:unified:t10:USER:job:query1", Map.of("id", "1"), 300L, 10L, "USER");
        cacheManager.put("hyrrapp:search:unified:t10:USER:job:query2", Map.of("id", "2"), 300L, 10L, "USER");
        cacheManager.put("hyrrapp:search:unified:t10:RECRUITER:candidate:query1", Map.of("id", "3"), 300L, 10L, "RECRUITER");
        cacheManager.put("hyrrapp:search:unified:t20:USER:job:query1", Map.of("id", "4"), 300L, 20L, "USER");

        assertThat(cacheManager.getL1Size()).isEqualTo(4);

        // Evict JOB domain for Tenant 10
        cacheManager.evictByDomain(SearchEntityType.JOB, 10L);

        // Queries for job on tenant 10 should be gone
        assertThat(cacheManager.get("hyrrapp:search:unified:t10:USER:job:query1", Map.class, 10L, "USER")).isEmpty();
        assertThat(cacheManager.get("hyrrapp:search:unified:t10:USER:job:query2", Map.class, 10L, "USER")).isEmpty();

        // Candidate on tenant 10 should remain
        assertThat(cacheManager.get("hyrrapp:search:unified:t10:RECRUITER:candidate:query1", Map.class, 10L, "RECRUITER")).isPresent();
        // Job on tenant 20 should remain
        assertThat(cacheManager.get("hyrrapp:search:unified:t20:USER:job:query1", Map.class, 20L, "USER")).isPresent();
    }

    @Test
    @DisplayName("Should evict all entries for tenant when evictByTenant is called")
    void testEvictByTenant() {
        cacheManager.put("hyrrapp:search:unified:t10:USER:job:q1", Map.of("id", "1"), 300L, 10L, "USER");
        cacheManager.put("hyrrapp:search:facets:t10:USER", Map.of("id", "2"), 300L, 10L, "USER");
        cacheManager.put("hyrrapp:search:unified:t30:USER:job:q1", Map.of("id", "3"), 300L, 30L, "USER");

        cacheManager.evictByTenant(10L);

        assertThat(cacheManager.get("hyrrapp:search:unified:t10:USER:job:q1", Map.class, 10L, "USER")).isEmpty();
        assertThat(cacheManager.get("hyrrapp:search:facets:t10:USER", Map.class, 10L, "USER")).isEmpty();
        assertThat(cacheManager.get("hyrrapp:search:unified:t30:USER:job:q1", Map.class, 30L, "USER")).isPresent();
    }

    @Test
    @DisplayName("Should clear all entries across tiers when clearAll is called")
    void testClearAll() {
        cacheManager.put("k1", "v1", 300L, null, "PUBLIC");
        cacheManager.put("k2", "v2", 300L, 10L, "USER");

        assertThat(cacheManager.getL1Size()).isEqualTo(2);

        cacheManager.clearAll();

        assertThat(cacheManager.getL1Size()).isZero();
        assertThat(cacheManager.get("k1", String.class, null, "PUBLIC")).isEmpty();
    }

    @Test
    @DisplayName("Should gracefully degrade on Redis failure without throwing exceptions")
    void testRedisFailureGracefulDegradation() {
        properties.setRedisEnabled(true);
        lenient().when(redisProvider.getIfAvailable()).thenReturn(redisTemplate);
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        lenient().when(valueOperations.get(anyString())).thenThrow(new RedisConnectionFailureException("Redis connection refused"));

        // Should not throw exception, should record fallback metric, and return empty
        Optional<String> result = cacheManager.get("hyrrapp:search:redis:key", String.class, null, "PUBLIC");

        assertThat(result).isEmpty();
        assertThat(cacheManager.getMetrics().getFallbacks()).isGreaterThanOrEqualTo(1);
    }
}
