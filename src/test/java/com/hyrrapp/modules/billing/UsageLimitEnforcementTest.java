package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.exception.UsageLimitExceededException;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.service.EntitlementService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsageLimitEnforcementTest {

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
    @DisplayName("Should throw UsageLimitExceededException when company active jobs reach free tier limit")
    void testEnforceJobPostingQuotaFreeTierExceeded() {
        Long companyId = 10L;
        when(subscriptionRepository.findByCompanyIdAndStatus(companyId, SubscriptionStatus.ACTIVE)).thenReturn(Optional.empty());

        UsageLimitExceededException ex = assertThrows(UsageLimitExceededException.class, () -> {
            entitlementService.enforceJobPostingQuota(companyId, 5);
        });

        assertEquals("ACTIVE_JOB_POSTINGS", ex.getFeature());
        assertEquals(5, ex.getCurrentUsage());
        assertEquals(5, ex.getConfiguredLimit());
        assertEquals(0, ex.getRemainingUsage());
        assertNotNull(ex.getUpgradeUrl());
    }

    @Test
    @DisplayName("Should pass job posting quota check when active jobs are within limit")
    void testEnforceJobPostingQuotaWithinLimit() {
        Long companyId = 10L;
        when(subscriptionRepository.findByCompanyIdAndStatus(companyId, SubscriptionStatus.ACTIVE)).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> entitlementService.enforceJobPostingQuota(companyId, 3));
    }
}
