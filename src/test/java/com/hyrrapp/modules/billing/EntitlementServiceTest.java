package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.service.EntitlementService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EntitlementServiceTest {

    @Mock
    private SubscriptionRepository subscriptionRepository;
    @Mock
    private SubscriptionPlanRepository planRepository;
    @Mock
    private AddonPurchaseRepository addonPurchaseRepository;
    @Mock
    private CreditLedgerRepository creditLedgerRepository;

    private EntitlementService entitlementService;

    @BeforeEach
    void setUp() {
        entitlementService = new EntitlementService(
                subscriptionRepository,
                planRepository,
                addonPurchaseRepository,
                creditLedgerRepository
        );
    }

    @Test
    @DisplayName("Should evaluate job posting quota correctly for Starter plan")
    void testCanPostJobStarterPlan() {
        Long companyId = 1L;
        SubscriptionEntity sub = SubscriptionEntity.builder()
                .companyId(companyId)
                .planId(2L)
                .status(SubscriptionStatus.ACTIVE)
                .build();

        SubscriptionPlanEntity plan = SubscriptionPlanEntity.builder()
                .id(2L)
                .name("Starter Plan")
                .code("starter")
                .build();

        when(subscriptionRepository.findByCompanyIdAndStatus(companyId, SubscriptionStatus.ACTIVE)).thenReturn(Optional.of(sub));
        when(planRepository.findById(2L)).thenReturn(Optional.of(plan));

        assertTrue(entitlementService.canPostJob(companyId, 10));
        assertFalse(entitlementService.canPostJob(companyId, 15));
    }

    @Test
    @DisplayName("Should allow unlimited job postings for Business & Enterprise plans")
    void testCanPostJobEnterprisePlan() {
        Long companyId = 2L;
        SubscriptionEntity sub = SubscriptionEntity.builder()
                .companyId(companyId)
                .planId(4L)
                .status(SubscriptionStatus.ACTIVE)
                .build();

        SubscriptionPlanEntity plan = SubscriptionPlanEntity.builder()
                .id(4L)
                .name("Enterprise Plan")
                .code("enterprise")
                .build();

        when(subscriptionRepository.findByCompanyIdAndStatus(companyId, SubscriptionStatus.ACTIVE)).thenReturn(Optional.of(sub));
        when(planRepository.findById(4L)).thenReturn(Optional.of(plan));

        assertTrue(entitlementService.canPostJob(companyId, 100));
    }

    @Test
    @DisplayName("Should atomically consume add-on credits and record ledger entry")
    void testConsumeCreditsSuccess() {
        Long accountId = 5L;
        AddonPurchaseEntity purchase = AddonPurchaseEntity.builder()
                .id(1L)
                .accountId(accountId)
                .audience(PlanAudience.COMPANY)
                .totalCredits(10)
                .remainingCredits(10)
                .build();

        when(addonPurchaseRepository.findByAccountIdAndAudienceAndRemainingCreditsGreaterThan(accountId, PlanAudience.COMPANY, 0))
                .thenReturn(List.of(purchase));

        boolean consumed = entitlementService.consumeCredits(accountId, PlanAudience.COMPANY, 3, "Used for featured job boost");

        assertTrue(consumed);
        assertEquals(7, purchase.getRemainingCredits());
        verify(addonPurchaseRepository, times(1)).save(purchase);
        verify(creditLedgerRepository, times(1)).save(any(CreditLedgerEntity.class));
    }
}
