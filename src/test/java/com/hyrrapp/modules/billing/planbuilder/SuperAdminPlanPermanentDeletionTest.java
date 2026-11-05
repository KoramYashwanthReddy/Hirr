package com.hyrrapp.modules.billing.planbuilder;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.billing.cache.SubscriptionCacheService;
import com.hyrrapp.modules.billing.capability.PlanCapabilityRepository;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("SuperAdmin Subscription Plan Permanent Deletion Test")
class SuperAdminPlanPermanentDeletionTest {

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private PlanCapabilityRepository planCapabilityRepository;

    @Mock
    private PlanVersionRepository planVersionRepository;

    @Mock
    private PlanPriceHistoryRepository planPriceHistoryRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private BillingAuditLogRepository auditLogRepository;

    @Mock
    private SubscriptionCacheService subscriptionCacheService;

    @Mock
    private CacheManager cacheManager;

    @Mock
    private StringRedisTemplate stringRedisTemplate;

    @Mock
    private Cache mockCache;

    @InjectMocks
    private SuperAdminBillingService billingService;

    private SubscriptionPlanEntity testPlan;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(billingService, "planCapabilityRepository", planCapabilityRepository);
        ReflectionTestUtils.setField(billingService, "planVersionRepository", planVersionRepository);
        ReflectionTestUtils.setField(billingService, "planPriceHistoryRepository", planPriceHistoryRepository);
        ReflectionTestUtils.setField(billingService, "subscriptionCacheService", subscriptionCacheService);
        ReflectionTestUtils.setField(billingService, "cacheManager", cacheManager);
        ReflectionTestUtils.setField(billingService, "stringRedisTemplate", stringRedisTemplate);

        testPlan = SubscriptionPlanEntity.builder()
                .id(42L)
                .code("CUSTOM-PRO")
                .name("Custom Pro Plan")
                .price(BigDecimal.valueOf(999))
                .currency("INR")
                .status(PlanStatus.ACTIVE)
                .audience(PlanAudience.COMPANY)
                .billingInterval(BillingInterval.MONTHLY)
                .build();
    }

    @Test
    @DisplayName("Should permanently delete plan by numeric ID with cascading and cache eviction")
    void testDeletePlanPermanentlyById() {
        when(planRepository.findById(42L)).thenReturn(Optional.of(testPlan));
        when(planCapabilityRepository.findByPlanId(42L)).thenReturn(Collections.emptyList());
        when(planVersionRepository.findByPlanIdOrderByVersionNumberDesc(42L)).thenReturn(Collections.emptyList());
        when(planPriceHistoryRepository.findByPlanIdOrderByEffectiveStartDateDesc(42L)).thenReturn(Collections.emptyList());
        when(subscriptionRepository.findAll()).thenReturn(Collections.emptyList());
        when(cacheManager.getCache(anyString())).thenReturn(mockCache);

        billingService.deletePlanPermanently("42", "superadmin@hyrrapp.com");

        verify(planRepository, times(1)).delete(testPlan);
        verify(planRepository, times(1)).flush();
        verify(subscriptionCacheService, times(1)).invalidateCatalog(anyString(), eq("SUPERADMIN"));
        verify(auditLogRepository, times(1)).save(argThat(log ->
                "DELETE_PLAN_PERMANENT".equals(log.getAction()) &&
                "SubscriptionPlan".equals(log.getTargetEntity()) &&
                "42".equals(log.getTargetEntityId())
        ));
    }

    @Test
    @DisplayName("Should permanently delete plan by code (case-insensitive)")
    void testDeletePlanPermanentlyByCode() {
        when(planRepository.findByCodeIgnoreCase("custom-pro")).thenReturn(Optional.of(testPlan));
        when(planCapabilityRepository.findByPlanId(42L)).thenReturn(Collections.emptyList());
        when(planVersionRepository.findByPlanIdOrderByVersionNumberDesc(42L)).thenReturn(Collections.emptyList());
        when(planPriceHistoryRepository.findByPlanIdOrderByEffectiveStartDateDesc(42L)).thenReturn(Collections.emptyList());
        when(subscriptionRepository.findAll()).thenReturn(Collections.emptyList());
        when(cacheManager.getCache(anyString())).thenReturn(mockCache);

        billingService.deletePlanPermanently("custom-pro", "superadmin@hyrrapp.com");

        verify(planRepository, times(1)).delete(testPlan);
        verify(planRepository, times(1)).flush();
    }

    @Test
    @DisplayName("Should permanently delete plan by name (case-insensitive)")
    void testDeletePlanPermanentlyByName() {
        when(planRepository.findByNameIgnoreCase("Custom Pro Plan")).thenReturn(Optional.of(testPlan));
        when(planCapabilityRepository.findByPlanId(42L)).thenReturn(Collections.emptyList());
        when(planVersionRepository.findByPlanIdOrderByVersionNumberDesc(42L)).thenReturn(Collections.emptyList());
        when(planPriceHistoryRepository.findByPlanIdOrderByEffectiveStartDateDesc(42L)).thenReturn(Collections.emptyList());
        when(subscriptionRepository.findAll()).thenReturn(Collections.emptyList());
        when(cacheManager.getCache(anyString())).thenReturn(mockCache);

        billingService.deletePlanPermanently("Custom Pro Plan", "superadmin@hyrrapp.com");

        verify(planRepository, times(1)).delete(testPlan);
        verify(planRepository, times(1)).flush();
    }

    @Test
    @DisplayName("Should cascade deletion to lingering subscriptions referencing the plan")
    void testCascadeDeleteSubscriptions() {
        SubscriptionEntity lingeringSub = SubscriptionEntity.builder()
                .id(101L)
                .planId(42L)
                .subscriberType(PlanAudience.COMPANY)
                .billingInterval(BillingInterval.MONTHLY)
                .currentPrice(BigDecimal.valueOf(999))
                .status(SubscriptionStatus.ACTIVE)
                .build();

        when(planRepository.findById(42L)).thenReturn(Optional.of(testPlan));
        when(planCapabilityRepository.findByPlanId(42L)).thenReturn(Collections.emptyList());
        when(planVersionRepository.findByPlanIdOrderByVersionNumberDesc(42L)).thenReturn(Collections.emptyList());
        when(planPriceHistoryRepository.findByPlanIdOrderByEffectiveStartDateDesc(42L)).thenReturn(Collections.emptyList());
        when(subscriptionRepository.findAll()).thenReturn(List.of(lingeringSub));
        when(cacheManager.getCache(anyString())).thenReturn(mockCache);

        billingService.deletePlanPermanently("42", "superadmin@hyrrapp.com");

        verify(subscriptionRepository, times(1)).deleteAll(List.of(lingeringSub));
        verify(subscriptionRepository, times(1)).flush();
        verify(planRepository, times(1)).delete(testPlan);
        verify(planRepository, times(1)).flush();
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when plan cannot be resolved")
    void testDeleteNonExistentPlanThrows() {
        when(planRepository.findByCodeIgnoreCase("non-existent")).thenReturn(Optional.empty());
        when(planRepository.findByNameIgnoreCase("non-existent")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                billingService.deletePlanPermanently("non-existent", "superadmin@hyrrapp.com")
        );

        verify(planRepository, never()).delete(any());
    }
}
