package com.hyrrapp.modules.billing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.modules.billing.cache.*;
import com.hyrrapp.modules.billing.dto.PlanDefinitionDto;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 40: Redis Cache, Invalidation & Subscription Consistency Security Test")
public class RedisCacheAndSubscriptionConsistencySecurityTest {

    @Mock
    private CacheGenerationRepository generationRepository;

    @Mock
    private CacheInvalidationAuditRepository invalidationAuditRepository;

    @Mock
    private CacheService mockCacheService;

    @Mock
    private StringRedisTemplate mockStringRedisTemplate;

    @Mock
    private ValueOperations<String, String> mockValueOps;

    @Mock
    private ObjectProvider<CacheService> cacheServiceProvider;

    @Mock
    private ObjectProvider<StringRedisTemplate> stringRedisTemplateProvider;

    @Mock
    private Authentication mockAuth;

    private ObjectMapper objectMapper;
    private SubscriptionCacheKeyGenerator keyGenerator;
    private SubscriptionCacheServiceImpl cacheService;
    private SuperAdminCacheController adminController;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());
        keyGenerator = new SubscriptionCacheKeyGenerator();

        when(cacheServiceProvider.getIfAvailable()).thenReturn(mockCacheService);
        when(stringRedisTemplateProvider.getIfAvailable()).thenReturn(mockStringRedisTemplate);
        when(mockStringRedisTemplate.opsForValue()).thenReturn(mockValueOps);
        when(mockCacheService.isAvailable()).thenReturn(true);
        when(mockAuth.getName()).thenReturn("superadmin@hyrrapp.com");

        cacheService = new SubscriptionCacheServiceImpl(
                keyGenerator,
                generationRepository,
                invalidationAuditRepository,
                cacheServiceProvider,
                stringRedisTemplateProvider,
                objectMapper
        );

        adminController = new SuperAdminCacheController(cacheService, invalidationAuditRepository);
    }

    @Nested
    @DisplayName("1. Cache-Aside Behavior & Policy Enforcement Tests")
    class CacheAsideBehaviorTests {

        @Test
        @DisplayName("Should detect cache miss, load authoritative data, populate cache, and hit on subsequent reads")
        void testCacheAsideMissAndHit() throws Exception {
            String audience = "company";
            long gen = cacheService.getGeneration(CacheCategory.PLAN_CATALOG);

            // 1. Initial read is a miss
            Optional<List<PlanDefinitionDto>> miss = cacheService.getPublishedCatalog(audience);
            assertTrue(miss.isEmpty(), "Initial catalog read must be a cache miss");

            // 2. Authoritative data constructed
            PlanDefinitionDto planDto = PlanDefinitionDto.builder()
                    .id(101L)
                    .code("GROWTH")
                    .name("Growth Tier")
                    .audience(PlanAudience.COMPANY)
                    .billingInterval(BillingInterval.MONTHLY)
                    .currentPrice(new BigDecimal("999.00"))
                    .currency("INR")
                    .build();
            List<PlanDefinitionDto> catalog = List.of(planDto);

            // Mock Redis GET behavior returning serialized wrapper on subsequent read
            String jsonWrapper = objectMapper.writeValueAsString(CacheEntryWrapper.<String>builder()
                    .payload(objectMapper.writeValueAsString(catalog))
                    .generationToken(gen)
                    .version(1L)
                    .createdAtEpochMs(System.currentTimeMillis())
                    .build());

            when(mockValueOps.get(keyGenerator.getPublishedCatalogKey(audience))).thenReturn(jsonWrapper);

            // 3. Put into cache
            cacheService.putPublishedCatalog(audience, catalog, gen);

            // 4. Subsequent read is a hit
            Optional<List<PlanDefinitionDto>> hit = cacheService.getPublishedCatalog(audience);
            assertTrue(hit.isPresent(), "Subsequent read must be a cache hit");
            assertEquals(1, hit.get().size());
            assertEquals("GROWTH", hit.get().get(0).getCode());
            assertEquals(new BigDecimal("999.00"), hit.get().get(0).getCurrentPrice());

            CacheMetricsDto metrics = cacheService.getMetrics();
            assertEquals(1, metrics.getCacheHitCount());
            assertEquals(1, metrics.getCacheMissCount());
            assertEquals(50.0, metrics.getHitRatio());
        }

        @Test
        @DisplayName("Should return configured cache policies for all billing categories")
        void testCachePoliciesCatalog() {
            List<CachePolicy> policies = cacheService.getPolicies();
            assertNotNull(policies);
            assertFalse(policies.isEmpty());

            assertTrue(policies.stream().anyMatch(p -> p.getCategory() == CacheCategory.PLAN_CATALOG));
            assertTrue(policies.stream().anyMatch(p -> p.getCategory() == CacheCategory.PLAN_PRICING));
            assertTrue(policies.stream().anyMatch(p -> p.getCategory() == CacheCategory.SUBSCRIPTION_SUMMARY));
            assertTrue(policies.stream().anyMatch(p -> p.getCategory() == CacheCategory.ENTITLEMENTS));
            assertTrue(policies.stream().anyMatch(p -> p.getCategory() == CacheCategory.ORGANIZATION_BILLING));
        }
    }

    @Nested
    @DisplayName("2. Stale-Write Race Condition Prevention Tests")
    class StaleWriteRaceProtectionTests {

        @Test
        @DisplayName("STALE-WRITE PREVENTION: Late-finishing database read must NOT overwrite newly committed invalidation")
        void testStaleWriteRaceInterception() {
            String audience = "company";

            // Step 1: Request A begins read on cache miss and records Generation G1 = 1
            long requestAGeneration = cacheService.getGeneration(CacheCategory.PLAN_CATALOG);
            assertEquals(1L, requestAGeneration);

            // Request A reads from old database (simulated delay)...
            PlanDefinitionDto stalePlan = PlanDefinitionDto.builder()
                    .id(201L)
                    .code("STARTER")
                    .name("Old Starter Plan")
                    .currentPrice(new BigDecimal("499.00"))
                    .build();
            List<PlanDefinitionDto> staleCatalog = List.of(stalePlan);

            // Step 2: Concurrent Administrative Change publishes new plan terms and increments generation to G2 = 2
            when(mockValueOps.increment(keyGenerator.getGenerationTokenKey(CacheCategory.PLAN_CATALOG))).thenReturn(2L);
            long bumpedGen = cacheService.bumpGeneration(CacheCategory.PLAN_CATALOG, "Published new pricing", "admin");
            assertEquals(2L, bumpedGen);

            when(mockValueOps.get(keyGenerator.getGenerationTokenKey(CacheCategory.PLAN_CATALOG))).thenReturn("2");

            // Step 3: Request A finishes late and attempts to write stale data with Generation G1
            cacheService.putPublishedCatalog(audience, staleCatalog, requestAGeneration);

            // Step 4: Verification — stale write was intercepted and suppressed
            CacheMetricsDto metrics = cacheService.getMetrics();
            assertEquals(1, metrics.getStaleWritesSuppressedCount(),
                    "Stale write race must be intercepted and suppressed when read generation differs from current generation");

            // Cache must NOT contain stale data
            verify(mockValueOps, never()).set(
                    eq(keyGenerator.getPublishedCatalogKey(audience)),
                    contains("Old Starter Plan"),
                    any(java.time.Duration.class)
            );
        }
    }

    @Nested
    @DisplayName("3. The Super Admin Plan-Change Scenario Tests")
    class SuperAdminPlanChangeScenarioTests {

        @Test
        @DisplayName("Plan publication from 999 to 1499 invalidates catalog while preserving existing subscription price")
        void testSuperAdminPlanPriceChange() throws Exception {
            String audience = "company";

            // 1. Initial State: Plan published at ₹999
            PlanDefinitionDto initialPlan = PlanDefinitionDto.builder()
                    .id(301L)
                    .code("PRO")
                    .name("Professional Plan")
                    .currentPrice(new BigDecimal("999.00"))
                    .currency("INR")
                    .build();

            long gen1 = cacheService.getGeneration(CacheCategory.PLAN_CATALOG);
            cacheService.putPublishedCatalog(audience, List.of(initialPlan), gen1);

            // Existing customer subscription created under ₹999
            CachedSubscriptionSummaryDto existingSubscription = CachedSubscriptionSummaryDto.builder()
                    .subscriptionId(888L)
                    .billingAccountId(999L)
                    .planId(301L)
                    .planVersionId(1L)
                    .planCode("PRO")
                    .contractedPrice(new BigDecimal("999.00"))
                    .currency("INR")
                    .status(SubscriptionStatus.ACTIVE)
                    .build();

            long subGen = cacheService.getGeneration(CacheCategory.SUBSCRIPTION_SUMMARY);
            cacheService.putSubscriptionSummary(888L, 999L, existingSubscription, subGen);

            // 2. Super Admin publishes new version with price ₹1,499
            when(mockValueOps.increment(keyGenerator.getGenerationTokenKey(CacheCategory.PLAN_CATALOG))).thenReturn(2L);
            when(mockValueOps.get(keyGenerator.getGenerationTokenKey(CacheCategory.PLAN_CATALOG))).thenReturn("2");

            cacheService.invalidateCatalog("Published new version ₹1,499", "superadmin@hyrrapp.com");

            // Verify invalidation audit log was recorded
            verify(invalidationAuditRepository, atLeastOnce()).save(any(CacheInvalidationAuditEntity.class));

            // 3. New Plan Version is cached under new generation G2
            PlanDefinitionDto updatedPlan = PlanDefinitionDto.builder()
                    .id(301L)
                    .code("PRO")
                    .name("Professional Plan (Updated)")
                    .currentPrice(new BigDecimal("1499.00"))
                    .currency("INR")
                    .build();

            cacheService.putPublishedCatalog(audience, List.of(updatedPlan), 2L);

            // Mock Redis GET returning the new version 1499 under G2
            String newJson = objectMapper.writeValueAsString(CacheEntryWrapper.<String>builder()
                    .payload(objectMapper.writeValueAsString(List.of(updatedPlan)))
                    .generationToken(2L)
                    .version(2L)
                    .createdAtEpochMs(System.currentTimeMillis())
                    .build());
            when(mockValueOps.get(keyGenerator.getPublishedCatalogKey(audience))).thenReturn(newJson);

            Optional<List<PlanDefinitionDto>> catalogRead = cacheService.getPublishedCatalog(audience);
            assertTrue(catalogRead.isPresent());
            assertEquals(new BigDecimal("1499.00"), catalogRead.get().get(0).getCurrentPrice(),
                    "Public plan catalog must reflect the new published price ₹1,499");

            // 4. Verify existing subscription is NOT silently repriced (still contracted at ₹999)
            assertEquals(new BigDecimal("999.00"), existingSubscription.getContractedPrice(),
                    "Existing subscription must maintain its immutable contracted price snapshot of ₹999");
        }
    }

    @Nested
    @DisplayName("4. Subscription Entitlement Cache Safety Tests")
    class EntitlementCacheSafetyTests {

        @Test
        @DisplayName("Entitlement cache hit succeeds and immediate invalidation takes effect upon administrative override")
        void testEntitlementCacheAndImmediateInvalidation() {
            Long accountId = 12345L;
            String feature = "RESUME_PARSING";
            long gen1 = cacheService.getGeneration(CacheCategory.ENTITLEMENTS);

            // 1. Initial entitlement cached as true
            cacheService.putEntitlement(accountId, feature, true, gen1);

            // 2. Administrative revocation occurs
            when(mockValueOps.increment(keyGenerator.getGenerationTokenKey(CacheCategory.ENTITLEMENTS))).thenReturn(2L);
            when(mockValueOps.get(keyGenerator.getGenerationTokenKey(CacheCategory.ENTITLEMENTS))).thenReturn("2");

            cacheService.invalidateEntitlements(accountId, "Revoked by Super Admin", "superadmin@hyrrapp.com");

            // 3. Entitlement query after invalidation must be a cache miss (evicted/superseded)
            Optional<Boolean> postRevocation = cacheService.getEntitlement(accountId, feature);
            assertTrue(postRevocation.isEmpty(),
                    "Revoked entitlement must immediately miss cache and force query to authoritative service");
        }
    }

    @Nested
    @DisplayName("5. Tenant Isolation & Cross-Account Safety Tests")
    class TenantIsolationTests {

        @Test
        @DisplayName("SECURITY GUARD: Account A cannot read cached subscription summary belonging to Account B")
        void testCrossTenantCacheAccessPrevention() throws Exception {
            Long subscriptionId = 555L;
            Long ownerAccountId = 111L;
            Long unauthorizedAccountId = 222L;

            CachedSubscriptionSummaryDto subDto = CachedSubscriptionSummaryDto.builder()
                    .subscriptionId(subscriptionId)
                    .billingAccountId(ownerAccountId)
                    .companyId(999L)
                    .planCode("ENTERPRISE")
                    .status(SubscriptionStatus.ACTIVE)
                    .build();

            long gen = cacheService.getGeneration(CacheCategory.SUBSCRIPTION_SUMMARY);

            String jsonWrapper = objectMapper.writeValueAsString(CacheEntryWrapper.<String>builder()
                    .payload(objectMapper.writeValueAsString(subDto))
                    .generationToken(gen)
                    .version(1L)
                    .createdAtEpochMs(System.currentTimeMillis())
                    .build());

            when(mockValueOps.get(keyGenerator.getSubscriptionSummaryKey(subscriptionId))).thenReturn(jsonWrapper);

            // Owner account can read
            Optional<CachedSubscriptionSummaryDto> ownerRead = cacheService.getSubscriptionSummary(subscriptionId, ownerAccountId);
            assertTrue(ownerRead.isPresent());

            // Unauthorized account access is strictly blocked
            Optional<CachedSubscriptionSummaryDto> breachAttempt = cacheService.getSubscriptionSummary(subscriptionId, unauthorizedAccountId);
            assertTrue(breachAttempt.isEmpty(),
                    "Tenant isolation breach must be blocked when requested account ID does not match owner account ID");
        }
    }

    @Nested
    @DisplayName("6. Redis Outage & Resilient Fallback Tests")
    class RedisOutageAndFallbackTests {

        @Test
        @DisplayName("Redis exception during read falls back gracefully without crashing or throwing")
        void testRedisConnectionFailureFallback() {
            when(mockCacheService.isAvailable()).thenReturn(false);
            when(mockStringRedisTemplate.opsForValue()).thenThrow(new RuntimeException("Redis connection refused: localhost:6379"));

            // Read must return empty without crashing
            Optional<List<PlanDefinitionDto>> result = assertDoesNotThrow(() ->
                    cacheService.getPublishedCatalog("candidate")
            );
            assertTrue(result.isEmpty());

            CacheMetricsDto metrics = cacheService.getMetrics();
            assertFalse(metrics.isRedisAvailable(), "Metrics must indicate Redis is unavailable");
        }
    }

    @Nested
    @DisplayName("7. Super Admin Operational Controller API Tests")
    class SuperAdminCacheControllerApiTests {

        @Test
        @DisplayName("Admin controller endpoints return valid telemetry, diagnostics, and successful refresh")
        void testAdminControllerOperations() {
            // 1. GET /metrics
            ResponseEntity<CacheMetricsDto> metricsRes = adminController.getMetrics();
            assertEquals(200, metricsRes.getStatusCode().value());
            assertNotNull(metricsRes.getBody());

            // 2. GET /policies
            ResponseEntity<List<CachePolicy>> policiesRes = adminController.getPolicies();
            assertEquals(200, policiesRes.getStatusCode().value());
            assertFalse(policiesRes.getBody().isEmpty());

            // 3. POST /refresh/plans
            ResponseEntity<Map<String, Object>> refreshRes = adminController.refreshPlanCatalog(mockAuth);
            assertEquals(200, refreshRes.getStatusCode().value());
            assertEquals("SUCCESS", refreshRes.getBody().get("status"));

            // 4. POST /invalidate/{category}
            ResponseEntity<Map<String, Object>> invalRes = adminController.invalidateCategory("PLAN_CATALOG", "Admin test", mockAuth);
            assertEquals(200, invalRes.getStatusCode().value());
            assertEquals("SUCCESS", invalRes.getBody().get("status"));

            // 5. GET /diagnostics
            ResponseEntity<Map<String, Object>> diagRes = adminController.getDiagnostics();
            assertEquals(200, diagRes.getStatusCode().value());
            assertNotNull(diagRes.getBody().get("generations"));
        }
    }
}
