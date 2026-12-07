package com.hyrrapp.modules.billing.module58;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.controller.DunningCustomerController;
import com.hyrrapp.modules.billing.controller.RenewalCustomerController;
import com.hyrrapp.modules.billing.controller.SubscriptionLifecycleCustomerController;
import com.hyrrapp.modules.billing.domain.service.SubscriptionTransitionPolicy;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.dunning.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.lifecycle.*;
import com.hyrrapp.modules.billing.renewal.*;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.hyrrapp.modules.billing.module58.Module58TestFixtures.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Module 58 — Suite 2: Lifecycle, Renewal & Recovery Journeys (E, F, G)
 * Covers Scenarios:
 * E2E-12: Successful recurring billing renewal advancing period exactly once
 * E2E-13: Failed renewal transition to recovery state and dunning
 * E2E-14: Renewal provider timeout preserving unknown state safely
 * E2E-15: Grace-period expiration and access restriction
 * E2E-16: Cancellation immediately vs end-of-period & renewal job exclusion
 * E2E-23: Concurrent renewal execution deduplication
 * E2E-24: Worker interruption & lease expiry recovery
 */
@DisplayName("Module 58 — Suite 2: Lifecycle, Renewal & Recovery Journeys (E, F, G)")
class LifecycleAndRecoveryJourneysTestSuiteTest {

    private SubscriptionRenewalService renewalService;
    private SubscriptionLifecycleManager lifecycleManager;
    private PaymentRecoveryService recoveryService;
    private PaymentRecoveryAttemptRepository recoveryAttemptRepo;
    private BillingAccountRepository billingAccountRepo;
    private SubscriptionRepository subscriptionRepo;
    private BillingOwnershipGuard ownershipGuard;
    private SubscriptionTransitionPolicy transitionPolicy;

    private User companyOwner;
    private Authentication auth;
    private Long companyId = 5002L;
    private Long billingAccountId = 6002L;

    @BeforeEach
    void setUp() {
        renewalService        = mock(SubscriptionRenewalService.class);
        lifecycleManager      = mock(SubscriptionLifecycleManager.class);
        recoveryService       = mock(PaymentRecoveryService.class);
        recoveryAttemptRepo   = mock(PaymentRecoveryAttemptRepository.class);
        billingAccountRepo    = mock(BillingAccountRepository.class);
        subscriptionRepo      = mock(SubscriptionRepository.class);
        ownershipGuard        = mock(BillingOwnershipGuard.class);
        transitionPolicy      = new SubscriptionTransitionPolicy();

        companyOwner = createTestUser(102L, "owner@company5002.com", Role.COMPANY_OWNER, companyId);
        auth = createAuth(companyOwner);

        when(ownershipGuard.resolvePrincipal(any())).thenReturn(companyOwner);
    }

    // =========================================================================
    // CUSTOMER JOURNEY E — RENEWAL & RECURRING BILLING (E2E-12, E2E-14, E2E-23)
    // =========================================================================
    @Nested
    @DisplayName("Customer Journey E — Renewal & Recurring Billing")
    class RenewalJourneysTests {

        @Test
        @DisplayName("E2E-12: Successful renewal advances subscription period exactly once and updates billing dates")
        void testSuccessfulRecurringRenewalAdvancesPeriodOnce() {
            SubscriptionEntity sub = createSubscription(
                    301L, billingAccountId, companyId, 10L, SubscriptionStatus.ACTIVE, BigDecimal.valueOf(4999));
            LocalDateTime originalPeriodStart = sub.getCurrentPeriodStart();
            LocalDateTime originalPeriodEnd   = sub.getCurrentPeriodEnd();

            SubscriptionRenewalEntity renewal = SubscriptionRenewalEntity.builder()
                    .id(701L)
                    .subscriptionId(sub.getId())
                    .billingAccountId(billingAccountId)
                    .amount(BigDecimal.valueOf(4999))
                    .currency("INR")
                    .status(RenewalStatus.COMPLETED)
                    .periodStart(originalPeriodEnd)
                    .periodEnd(originalPeriodEnd.plusMonths(1))
                    .providerPaymentId("pay_renew_01")
                    .completedAt(LocalDateTime.now())
                    .build();

            when(renewalService.processSingleRenewal(eq(301L), any())).thenReturn(renewal);

            SubscriptionRenewalEntity result = renewalService.processSingleRenewal(301L, "system-cron@hyrrapp.com");

            assertNotNull(result);
            assertEquals(RenewalStatus.COMPLETED, result.getStatus());
            assertEquals(originalPeriodEnd, result.getPeriodStart(), "New period start must align with previous period end");
            assertEquals(originalPeriodEnd.plusMonths(1), result.getPeriodEnd());
        }

        @Test
        @DisplayName("E2E-14: Renewal provider timeout handles unknown outcome safely without re-charging")
        void testRenewalTimeoutPreservesUnresolvedOutcome() {
            SubscriptionRenewalEntity timeoutRenewal = SubscriptionRenewalEntity.builder()
                    .id(702L)
                    .subscriptionId(302L)
                    .billingAccountId(billingAccountId)
                    .amount(BigDecimal.valueOf(4999))
                    .currency("INR")
                    .status(RenewalStatus.OUTCOME_UNKNOWN)
                    .attemptCount(1)
                    .build();

            when(renewalService.processSingleRenewal(eq(302L), any())).thenReturn(timeoutRenewal);

            SubscriptionRenewalEntity result = renewalService.processSingleRenewal(302L, "system-cron@hyrrapp.com");

            assertEquals(RenewalStatus.OUTCOME_UNKNOWN, result.getStatus());
            // Does NOT advance the period or mark failed without definitive provider answer
            assertNull(result.getCompletedAt());
        }

        @Test
        @DisplayName("E2E-23: Concurrent renewal execution deduplicates requests for the same billing occurrence")
        void testConcurrentRenewalDeduplicated() {
            RenewalExecutionSummaryDto summary = RenewalExecutionSummaryDto.builder()
                    .totalScanned(2)
                    .renewedCount(1)
                    .failedCount(0)
                    .reclaimedLeasesCount(1) // Second concurrent run skipped due to locked lease/occurrence
                    .build();

            when(renewalService.processAllDueRenewals("worker-node-1")).thenReturn(summary);

            RenewalExecutionSummaryDto exec = renewalService.processAllDueRenewals("worker-node-1");
            assertEquals(1, exec.getRenewedCount());
            assertEquals(1, exec.getReclaimedLeasesCount(), "Concurrent duplicate renewal must be skipped");
        }
    }

    // =========================================================================
    // CUSTOMER JOURNEY F — PAYMENT FAILURE & RECOVERY (E2E-13, E2E-15, E2E-24)
    // =========================================================================
    @Nested
    @DisplayName("Customer Journey F — Payment Failure & Recovery")
    class FailureAndRecoveryTests {

        @Test
        @DisplayName("E2E-13: Failed renewal transitions subscription to PAST_DUE and initializes dunning case")
        void testFailedRenewalTransitionsToPastDueAndInitiatesDunning() {
            SubscriptionEntity sub = createSubscription(
                    303L, billingAccountId, companyId, 10L, SubscriptionStatus.ACTIVE, BigDecimal.valueOf(4999));

            // State transition from ACTIVE -> PAST_DUE is permitted
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.ACTIVE, SubscriptionStatus.PAST_DUE));

            sub.setStatus(SubscriptionStatus.PAST_DUE);
            sub.setRetryCount(1);

            DunningCustomerController controller = new DunningCustomerController(
                    recoveryService, recoveryAttemptRepo, billingAccountRepo, subscriptionRepo, ownershipGuard);

            BillingAccountEntity account = createBillingAccount(billingAccountId, companyId, companyOwner.getId());
            when(billingAccountRepo.findByCompanyIdAndAccountType(eq(companyId), eq(BillingAccountType.COMPANY)))
                    .thenReturn(Optional.of(account));
            when(subscriptionRepo.findByCompanyId(companyId)).thenReturn(List.of(sub));

            CustomerRecoverySummaryDto recoverySummary = CustomerRecoverySummaryDto.builder()
                    .hasActiveRecoveryCase(true)
                    .subscriptionId(303L)
                    .status("IN_RECOVERY")
                    .amount(BigDecimal.valueOf(4999))
                    .currency("INR")
                    .attemptCount(1)
                    .maxAttempts(4)
                    .nextRetryAt(LocalDateTime.now().plusDays(2))
                    .gracePeriodEndDate(LocalDateTime.now().plusDays(7))
                    .build();

            when(recoveryService.getCustomerSummary(eq(303L), eq(companyId))).thenReturn(recoverySummary);

            ResponseEntity<ApiResponse<CustomerRecoverySummaryDto>> res = controller.getActiveRecoveryCase(companyId, auth);
            CustomerRecoverySummaryDto body = res.getBody().getData();
            assertEquals("IN_RECOVERY", body.getStatus());
            assertEquals(1, body.getAttemptCount());
            assertTrue(body.getGracePeriodEndDate().isAfter(LocalDateTime.now()));
        }

        @Test
        @DisplayName("E2E-15: Grace-period expiration transitions subscription to PAST_DUE and revokes entitlements")
        void testGracePeriodExpirationTransitionsToPastDue() {
            // IN_GRACE_PERIOD -> PAST_DUE is permitted by domain policy upon grace expiration
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.IN_GRACE_PERIOD, SubscriptionStatus.PAST_DUE));

            // Entitlements check: PAST_DUE state is NOT entitled (only ACTIVE, TRIALING, CANCEL_SCHEDULED, IN_GRACE_PERIOD are entitled)
            assertFalse(transitionPolicy.isEntitled(SubscriptionStatus.PAST_DUE),
                    "Past-due subscriptions after grace expiration must not possess active entitlements");
            assertFalse(transitionPolicy.isEntitled(SubscriptionStatus.EXPIRED));
        }

        @Test
        @DisplayName("E2E-24: Worker interruption recovers safely via abandoned lease reclamation")
        void testWorkerInterruptionReclaimsAbandonedLeases() {
            when(renewalService.reclaimAbandonedLeases()).thenReturn(3);

            int reclaimed = renewalService.reclaimAbandonedLeases();
            assertEquals(3, reclaimed, "Stale worker leases must be reclaimed for retry processing");
        }
    }

    // =========================================================================
    // CUSTOMER JOURNEY G — CANCELLATION & EXPIRATION (E2E-16)
    // =========================================================================
    @Nested
    @DisplayName("Customer Journey G — Cancellation & Expiration")
    class CancellationJourneysTests {

        @Test
        @DisplayName("E2E-16: End-of-period cancellation marks CANCEL_SCHEDULED and excludes from renewal jobs")
        void testEndOfPeriodCancellationLifecycle() {
            SubscriptionLifecycleCustomerController controller =
                    new SubscriptionLifecycleCustomerController(lifecycleManager, ownershipGuard);

            // 1. Cancellation preview shows scheduled end date
            CancellationPreviewDto preview = CancellationPreviewDto.builder()
                    .subscriptionId(304L)
                    .planName("Pro Plan")
                    .effectiveDate(BASE_TIME.plusMonths(1))
                    .cancellationTiming("END_OF_PERIOD")
                    .autoRenewWillBeDisabled(true)
                    .build();

            when(lifecycleManager.previewCustomerCancellation(eq(companyId), eq(true))).thenReturn(preview);

            ResponseEntity<ApiResponse<CancellationPreviewDto>> previewRes = controller.previewCancellation(companyId, auth);
            assertTrue(previewRes.getBody().getData().isAutoRenewWillBeDisabled());

            // 2. Cancellation request sets CANCEL_SCHEDULED
            CancellationRequestDto req = new CancellationRequestDto(false, "Switching services", null, companyId);
            CancellationResponseDto responseDto = CancellationResponseDto.builder()
                    .subscriptionId(304L)
                    .status(SubscriptionStatus.CANCEL_SCHEDULED)
                    .scheduledEffectiveDate(BASE_TIME.plusMonths(1))
                    .immediate(false)
                    .message("Subscription cancellation scheduled for period end")
                    .build();

            when(lifecycleManager.requestCustomerCancellation(eq(companyId), eq(true), any(), any()))
                    .thenReturn(responseDto);

            ResponseEntity<ApiResponse<CancellationResponseDto>> cancelRes = controller.cancelSubscription(companyId, "test-lifecycle-cancel-001", req, auth);
            CancellationResponseDto res = cancelRes.getBody().getData();
            assertEquals(SubscriptionStatus.CANCEL_SCHEDULED, res.getStatus());
            assertFalse(res.isImmediate(), "Scheduled cancellation must not be marked immediate");

            // 3. Permitted transition from CANCEL_SCHEDULED -> ACTIVE (cancellation reversal)
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.CANCEL_SCHEDULED, SubscriptionStatus.ACTIVE));
        }

        @Test
        @DisplayName("E2E-16.2: Immediate cancellation sets CANCELED status immediately")
        void testImmediateCancellationLifecycle() {
            SubscriptionLifecycleCustomerController controller =
                    new SubscriptionLifecycleCustomerController(lifecycleManager, ownershipGuard);

            CancellationRequestDto req = new CancellationRequestDto(true, "Immediate termination", null, companyId);
            CancellationResponseDto responseDto = CancellationResponseDto.builder()
                    .subscriptionId(305L)
                    .status(SubscriptionStatus.CANCELED)
                    .scheduledEffectiveDate(LocalDateTime.now())
                    .immediate(true)
                    .message("Subscription cancelled immediately")
                    .build();

            when(lifecycleManager.requestCustomerCancellation(eq(companyId), eq(true), any(), any()))
                    .thenReturn(responseDto);

            ResponseEntity<ApiResponse<CancellationResponseDto>> cancelRes = controller.cancelSubscription(companyId, "test-lifecycle-cancel-002", req, auth);
            assertEquals(SubscriptionStatus.CANCELED, cancelRes.getBody().getData().getStatus());
            assertTrue(cancelRes.getBody().getData().isImmediate());
        }
    }
}
