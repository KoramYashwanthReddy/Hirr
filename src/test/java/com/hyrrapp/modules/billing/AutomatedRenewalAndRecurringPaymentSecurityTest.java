package com.hyrrapp.modules.billing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.billing.domain.model.BillingIntervalUnit;
import com.hyrrapp.modules.billing.domain.service.BillingScheduleCalculator;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService;
import com.hyrrapp.modules.billing.payment.PaymentNormalizedStatus;
import com.hyrrapp.modules.billing.payment.PaymentProviderAdapter;
import com.hyrrapp.modules.billing.payment.PaymentProviderRegistry;
import com.hyrrapp.modules.billing.renewal.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.service.BillingNotificationService;
import com.hyrrapp.modules.billing.service.SubscriptionLifecycleService;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 17: Automated Renewal & Recurring Payment Engine Tests")
public class AutomatedRenewalAndRecurringPaymentSecurityTest {

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionRenewalRepository renewalRepository;

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private PlanVersionRepository planVersionRepository;

    @Mock
    private PaymentTransactionRepository transactionRepository;

    @Mock
    private BillingSettingRepository settingRepository;

    @Mock
    private PaymentProviderRegistry providerRegistry;

    @Mock
    private PaymentProviderAdapter razorpayAdapter;

    @Mock
    private BillingNotificationService notificationService;

    @Mock
    private SubscriptionLifecycleService lifecycleService;

    @Mock
    private EntitlementProvisioningService entitlementProvisioningService;

    @Mock
    private SuperAdminBillingService superAdminBillingService;

    private BillingScheduleCalculator scheduleCalculator;
    private ObjectMapper objectMapper;

    private RenewalEligibilityServiceImpl eligibilityService;
    private RenewalPricingServiceImpl pricingService;
    private RecurringPaymentExecutionService recurringPaymentService;
    private SubscriptionRenewalServiceImpl renewalService;

    private SubscriptionEntity testSub;
    private SubscriptionPlanEntity testPlanPro;
    private PlanVersionEntity testPlanVersion;

    @BeforeEach
    void setUp() {
        scheduleCalculator = new BillingScheduleCalculator();
        objectMapper = new ObjectMapper();

        eligibilityService = new RenewalEligibilityServiceImpl(renewalRepository);
        pricingService = new RenewalPricingServiceImpl(planRepository, planVersionRepository, objectMapper);
        recurringPaymentService = new RecurringPaymentExecutionService(providerRegistry);

        renewalService = new SubscriptionRenewalServiceImpl(
                subscriptionRepository,
                renewalRepository,
                eligibilityService,
                pricingService,
                recurringPaymentService,
                scheduleCalculator,
                transactionRepository,
                settingRepository
        );

        renewalService.setNotificationService(notificationService);
        renewalService.setLifecycleService(lifecycleService);
        renewalService.setEntitlementProvisioningService(entitlementProvisioningService);
        renewalService.setSuperAdminBillingService(superAdminBillingService);

        when(providerRegistry.getAdapter(PaymentProviderType.RAZORPAY)).thenReturn(razorpayAdapter);
        when(razorpayAdapter.isEnabled()).thenReturn(true);
        when(razorpayAdapter.chargeRecurring(any(RecurringPaymentRequest.class))).thenAnswer(inv -> {
            RecurringPaymentRequest req = inv.getArgument(0);
            String orderId = "order_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
            String paymentId = "pay_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
            return RecurringPaymentResult.builder()
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerOrderId(orderId)
                    .providerPaymentId(paymentId)
                    .amount(req.getAmount())
                    .currency(req.getCurrency())
                    .status(PaymentNormalizedStatus.SUCCEEDED)
                    .signatureVerified(true)
                    .rawResponse("{\"order_id\":\"" + orderId + "\",\"payment_id\":\"" + paymentId + "\",\"status\":\"authorized\",\"recurring\":true}")
                    .build();
        });

        LocalDateTime now = LocalDateTime.now();

        testPlanPro = SubscriptionPlanEntity.builder()
                .id(1L)
                .code("pro")
                .name("Career Pro")
                .audience(PlanAudience.COMPANY)
                .billingInterval(BillingInterval.MONTHLY)
                .price(new BigDecimal("4999.00"))
                .currency("INR")
                .build();

        testPlanVersion = PlanVersionEntity.builder()
                .id(10L)
                .planId(1L)
                .planCode("pro")
                .versionNumber(2)
                .name("Career Pro v2")
                .price(new BigDecimal("4999.00"))
                .build();

        testSub = SubscriptionEntity.builder()
                .id(801L)
                .billingAccountId(101L)
                .companyId(202L)
                .planId(1L)
                .planVersionId(10L)
                .subscriberType(PlanAudience.COMPANY)
                .status(SubscriptionStatus.ACTIVE)
                .billingInterval(BillingInterval.MONTHLY)
                .intervalUnit(BillingIntervalUnit.MONTH)
                .intervalCount(1)
                .billingAnchorDay(15)
                .currentPrice(new BigDecimal("4999.00"))
                .currency("INR")
                .startDate(now.minusMonths(1))
                .currentPeriodStart(now.minusMonths(1))
                .currentPeriodEnd(now.minusDays(1))
                .renewalDate(now.minusDays(1))
                .nextBillingDate(now.minusDays(1))
                .autoRenew(true)
                .recurringConsentStatus("AUTHORIZED")
                .recurringMandateId("mandate_rzp_801")
                .storedPaymentMethodId("token_card_801")
                .build();

        when(subscriptionRepository.findById(801L)).thenReturn(Optional.of(testSub));
        when(planRepository.findById(1L)).thenReturn(Optional.of(testPlanPro));
        when(planVersionRepository.findById(10L)).thenReturn(Optional.of(testPlanVersion));

        when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(renewalRepository.save(any(SubscriptionRenewalEntity.class))).thenAnswer(inv -> {
            SubscriptionRenewalEntity r = inv.getArgument(0);
            if (r.getId() == null) r.setId(new Random().nextLong(1000L, 9999L));
            return r;
        });

        when(transactionRepository.save(any(PaymentTransactionEntity.class))).thenAnswer(inv -> {
            PaymentTransactionEntity tx = inv.getArgument(0);
            if (tx.getId() == null) tx.setId(new Random().nextLong(5000L, 9999L));
            return tx;
        });
    }

    // =========================================================================
    // Nested 1: Renewal Eligibility Tests
    // =========================================================================
    @Nested
    @DisplayName("1. Renewal Eligibility Tests")
    class RenewalEligibilityTests {

        @Test
        @DisplayName("Active subscription past nextBillingDate is eligible for automatic renewal")
        void testActiveSubscriptionPastDueDateIsEligible() {
            RenewalEligibilityResult result = eligibilityService.evaluateEligibility(testSub, LocalDateTime.now());
            assertTrue(result.isEligible());
            assertEquals(RenewalEligibilityResult.EligibilityAction.RENEW, result.getAction());
            assertEquals(1L, result.getEffectivePlanId());
            assertFalse(result.isScheduledPlanChange());
        }

        @Test
        @DisplayName("Subscription not yet due is skipped")
        void testSubscriptionNotYetDueIsSkipped() {
            testSub.setNextBillingDate(LocalDateTime.now().plusDays(10));
            RenewalEligibilityResult result = eligibilityService.evaluateEligibility(testSub, LocalDateTime.now());
            assertFalse(result.isEligible());
            assertEquals(RenewalEligibilityResult.EligibilityAction.SKIP_NOT_DUE, result.getAction());
        }

        @Test
        @DisplayName("Subscription cancelled at period end is expired without charging")
        void testCancelledSubscriptionExpiresWithoutCharging() {
            testSub.setStatus(SubscriptionStatus.CANCEL_SCHEDULED);
            testSub.setAutoRenew(false);

            RenewalEligibilityResult result = eligibilityService.evaluateEligibility(testSub, LocalDateTime.now());
            assertFalse(result.isEligible());
            assertEquals(RenewalEligibilityResult.EligibilityAction.EXPIRE_CANCELLED, result.getAction());
        }

        @Test
        @DisplayName("Subscription with autoRenew disabled expires without charging")
        void testAutoRenewDisabledExpiresWithoutCharging() {
            testSub.setAutoRenew(false);

            RenewalEligibilityResult result = eligibilityService.evaluateEligibility(testSub, LocalDateTime.now());
            assertFalse(result.isEligible());
            assertEquals(RenewalEligibilityResult.EligibilityAction.EXPIRE_NON_RENEWING, result.getAction());
        }

        @Test
        @DisplayName("Subscription with ongoing unresolved processing renewal is skipped to prevent duplicate charge")
        void testUnresolvedProcessingRenewalIsSkipped() {
            SubscriptionRenewalEntity inFlight = SubscriptionRenewalEntity.builder()
                    .id(101L)
                    .subscriptionId(801L)
                    .renewalOccurrenceRef("REN-801-inflight")
                    .status(RenewalStatus.PROCESSING)
                    .lockedUntil(LocalDateTime.now().plusMinutes(5))
                    .build();

            when(renewalRepository.findBySubscriptionIdOrderByScheduledRenewalTimeDesc(801L))
                    .thenReturn(List.of(inFlight));

            RenewalEligibilityResult result = eligibilityService.evaluateEligibility(testSub, LocalDateTime.now());
            assertFalse(result.isEligible());
            assertEquals(RenewalEligibilityResult.EligibilityAction.SKIP_UNRESOLVED_RENEWAL, result.getAction());
        }

        @Test
        @DisplayName("Scheduled plan change correctly switches effective plan for upcoming renewal")
        void testScheduledPlanChangeDetectedInEligibility() {
            testSub.setPendingPlanId(3L);
            testSub.setPendingPlanVersionId(15L);
            testSub.setPendingPlanEffectiveDate(LocalDateTime.now().minusHours(1));

            RenewalEligibilityResult result = eligibilityService.evaluateEligibility(testSub, LocalDateTime.now());
            assertTrue(result.isEligible());
            assertTrue(result.isScheduledPlanChange());
            assertEquals(3L, result.getEffectivePlanId());
            assertEquals(15L, result.getEffectivePlanVersionId());
        }
    }

    // =========================================================================
    // Nested 2: Billing Calculation & Authoritative Pricing Tests
    // =========================================================================
    @Nested
    @DisplayName("2. Billing Calculation & Authoritative Pricing Tests")
    class BillingCalculationAndPricingTests {

        @Test
        @DisplayName("Preserves anchor day and month-end snapping across periodic renewal calculation")
        void testBillingScheduleCalculationPreservesAnchorDay() {
            LocalDateTime jan31 = LocalDateTime.of(2026, 1, 31, 0, 0);
            LocalDateTime febBoundary = scheduleCalculator.calculateNextPeriodEnd(jan31, 31, BillingIntervalUnit.MONTH, 1);
            assertEquals(28, febBoundary.getDayOfMonth()); // Snaps to Feb 28

            LocalDateTime marchBoundary = scheduleCalculator.calculateNextPeriodEnd(febBoundary, 31, BillingIntervalUnit.MONTH, 1);
            assertEquals(31, marchBoundary.getDayOfMonth()); // Restores 31st in March without cumulative drift
        }

        @Test
        @DisplayName("Renewal pricing resolves authoritative plan version price and generates snapshot")
        void testAuthoritativeRenewalPricingSnapshot() {
            RenewalPricingSnapshot snapshot = pricingService.calculateRenewalPrice(testSub, 1L, 10L);
            assertNotNull(snapshot);
            assertEquals(new BigDecimal("4999.00"), snapshot.getFinalAmount());
            assertEquals("INR", snapshot.getCurrency());
            assertEquals(BillingInterval.MONTHLY, snapshot.getBillingInterval());
            assertNotNull(snapshot.getSnapshotJson());
            assertTrue(snapshot.getSnapshotJson().contains("\"planId\":1"));
        }

        @Test
        @DisplayName("Scheduled upgrade to Enterprise plan resolves target plan price")
        void testScheduledUpgradeResolvesTargetPrice() {
            SubscriptionPlanEntity enterprisePlan = SubscriptionPlanEntity.builder()
                    .id(3L)
                    .code("enterprise")
                    .name("Enterprise")
                    .price(new BigDecimal("14999.00"))
                    .currency("INR")
                    .build();
            when(planRepository.findById(3L)).thenReturn(Optional.of(enterprisePlan));

            RenewalPricingSnapshot snapshot = pricingService.calculateRenewalPrice(testSub, 3L, null);
            assertEquals(new BigDecimal("14999.00"), snapshot.getFinalAmount());
            assertEquals("enterprise", snapshot.getPlanCode());
        }
    }

    // =========================================================================
    // Nested 3: Payment Execution, Verification & Period Advancement Tests
    // =========================================================================
    @Nested
    @DisplayName("3. Payment Execution, Verification & Period Advancement Tests")
    class PaymentExecutionAndPeriodAdvancementTests {

        @Test
        @DisplayName("Successful recurring payment advances billing period and completes renewal exactly once")
        void testSuccessfulRecurringRenewalAdvancesPeriod() {
            SubscriptionRenewalEntity result = renewalService.processSingleRenewal(testSub, "TEST_WORKER");

            assertNotNull(result);
            assertEquals(RenewalStatus.COMPLETED, result.getStatus());
            assertNotNull(result.getCompletedAt());
            assertNotNull(result.getPaymentTransactionId());
            assertNull(result.getLockedUntil());

            // Verify subscription period advanced exactly once
            assertEquals(SubscriptionStatus.ACTIVE, testSub.getStatus());
            assertEquals("PAID", testSub.getPaymentStatus());
            assertNull(testSub.getGracePeriodEndDate());
            assertEquals(0, testSub.getRetryCount());
            assertTrue(testSub.getNextBillingDate().isAfter(LocalDateTime.now()));

            // Verify Entitlements extended via Module 16
            verify(entitlementProvisioningService, times(1)).onSubscriptionRenewed(
                    eq(testSub), any(LocalDateTime.class), eq(result.getRenewalOccurrenceRef())
            );

            // Verify Invoice generated
            verify(superAdminBillingService, times(1)).generateInvoice(any(PaymentTransactionEntity.class));

            // Verify Notification dispatched
            verify(notificationService, times(1)).sendRenewalConfirmationNotification(
                    eq(testSub), any(PaymentTransactionEntity.class)
            );
        }

        @Test
        @DisplayName("Provider authorization stays pending until capture is confirmed")
        void testAuthorizedRecurringPaymentDoesNotAdvancePeriod() {
            LocalDateTime originalPeriodEnd = testSub.getCurrentPeriodEnd();
            when(razorpayAdapter.chargeRecurring(any(RecurringPaymentRequest.class))).thenReturn(
                    RecurringPaymentResult.builder()
                            .provider(PaymentProviderType.RAZORPAY)
                            .providerOrderId("order_authorized_801")
                            .providerPaymentId("pay_authorized_801")
                            .amount(new BigDecimal("4999.00"))
                            .currency("INR")
                            .status(PaymentNormalizedStatus.AUTHORIZED)
                            .signatureVerified(true)
                            .build());

            SubscriptionRenewalEntity result = renewalService.processSingleRenewal(testSub, "TEST_WORKER");

            assertEquals(RenewalStatus.PAYMENT_PENDING, result.getStatus());
            assertEquals(originalPeriodEnd, testSub.getCurrentPeriodEnd());
            assertEquals(SubscriptionStatus.IN_GRACE_PERIOD, testSub.getStatus());
            assertEquals("order_authorized_801", result.getProviderOrderId());
            assertNotNull(result.getPaymentTransactionId());
            verify(transactionRepository).save(argThat(tx -> tx.getStatus() == TransactionStatus.PENDING));
            verify(superAdminBillingService, never()).generateInvoice(any(PaymentTransactionEntity.class));
            verify(entitlementProvisioningService, never()).onSubscriptionRenewed(any(), any(), any());
        }

        @Test
        @DisplayName("Captured webhook completes a previously authorized renewal once")
        void testCapturedWebhookCompletesPendingRenewal() {
            when(razorpayAdapter.chargeRecurring(any(RecurringPaymentRequest.class))).thenReturn(
                    RecurringPaymentResult.builder()
                            .provider(PaymentProviderType.RAZORPAY)
                            .providerOrderId("order_capture_801")
                            .providerPaymentId("pay_capture_801")
                            .amount(new BigDecimal("4999.00"))
                            .currency("INR")
                            .status(PaymentNormalizedStatus.AUTHORIZED)
                            .signatureVerified(true)
                            .build());

            SubscriptionRenewalEntity pending = renewalService.processSingleRenewal(testSub, "TEST_WORKER");
            ArgumentCaptor<PaymentTransactionEntity> txCaptor = ArgumentCaptor.forClass(PaymentTransactionEntity.class);
            verify(transactionRepository).save(txCaptor.capture());
            PaymentTransactionEntity tx = txCaptor.getValue();
            tx.setStatus(TransactionStatus.SUCCEEDED); // webhook processor validates and persists this first
            tx.setVerificationOutcome("VERIFIED_SUCCESS");

            when(transactionRepository.findByIdForUpdate(tx.getId())).thenReturn(Optional.of(tx));
            when(renewalRepository.findByPaymentTransactionIdForUpdate(tx.getId())).thenReturn(Optional.of(pending));
            when(subscriptionRepository.findByIdForUpdate(testSub.getId())).thenReturn(Optional.of(testSub));

            assertTrue(renewalService.confirmCapturedRenewalPayment(tx.getId(), "wh_evt_capture_801"));
            assertEquals(RenewalStatus.COMPLETED, pending.getStatus());
            assertTrue(testSub.getCurrentPeriodEnd().isAfter(LocalDateTime.now()));
            verify(superAdminBillingService).generateInvoice(tx);
            assertTrue(renewalService.confirmCapturedRenewalPayment(tx.getId(), "wh_evt_capture_801-replay"));
            verify(superAdminBillingService, times(1)).generateInvoice(tx);
        }

        @Test
        @DisplayName("Revoked recurring consent fails renewal with PAYMENT_REQUIRED and enters grace period")
        void testRevokedConsentTriggersPaymentRequiredAndGracePeriod() {
            testSub.setRecurringConsentStatus("REVOKED");

            SubscriptionRenewalEntity result = renewalService.processSingleRenewal(testSub, "TEST_WORKER");

            assertNotNull(result);
            assertEquals(RenewalStatus.PAYMENT_REQUIRED, result.getStatus());
            assertEquals(RenewalFailureCategory.CONSENT_REVOKED, result.getFailureCategory());

            // Subscription enters grace period
            assertEquals(SubscriptionStatus.IN_GRACE_PERIOD, testSub.getStatus());
            assertEquals("FAILED_RETRYING", testSub.getPaymentStatus());
            assertNotNull(testSub.getGracePeriodEndDate());

            // Entitlements must NOT be extended
            verify(entitlementProvisioningService, never()).onSubscriptionRenewed(any(), any(), any());
        }

        @Test
        @DisplayName("Missing mandate and token fails closed without charging, requiring customer payment action")
        void testMissingMandateAndTokenTriggersPaymentRequiredAndGracePeriod() {
            testSub.setRecurringMandateId(null);
            testSub.setStoredPaymentMethodId(null);

            SubscriptionRenewalEntity result = renewalService.processSingleRenewal(testSub, "TEST_WORKER");

            assertNotNull(result);
            assertEquals(RenewalStatus.PAYMENT_REQUIRED, result.getStatus());
            assertEquals(RenewalFailureCategory.MANDATE_INVALID, result.getFailureCategory());

            // Subscription enters grace period
            assertEquals(SubscriptionStatus.IN_GRACE_PERIOD, testSub.getStatus());
            assertEquals("FAILED_RETRYING", testSub.getPaymentStatus());
            assertNotNull(testSub.getGracePeriodEndDate());

            // Entitlements must NOT be extended
            verify(entitlementProvisioningService, never()).onSubscriptionRenewed(any(), any(), any());
            // Provider adapter chargeRecurring must not be called
            verify(razorpayAdapter, never()).chargeRecurring(any());
        }

        @Test
        @DisplayName("Provider timeout during recurring debit sets OUTCOME_UNKNOWN and halts automated progression")
        void testProviderTimeoutSetsOutcomeUnknownWithoutAdvancingPeriod() {
            when(razorpayAdapter.chargeRecurring(any(RecurringPaymentRequest.class))).thenReturn(
                    RecurringPaymentResult.builder()
                            .provider(PaymentProviderType.RAZORPAY)
                            .providerOrderId("order_unknown_801")
                            .status(PaymentNormalizedStatus.ORDER_PENDING)
                            .timeoutOrUnknown(true)
                            .failureCategory(RenewalFailureCategory.PROVIDER_TIMEOUT)
                            .failureReason("Simulated Gateway Timeout")
                            .build()
            );

            SubscriptionRenewalEntity result = renewalService.processSingleRenewal(testSub, "TEST_WORKER");

            assertNotNull(result);
            assertEquals(RenewalStatus.OUTCOME_UNKNOWN, result.getStatus());
            assertEquals("RECONCILIATION_REQUIRED", result.getReconciliationStatus());
            assertEquals(RenewalFailureCategory.PROVIDER_TIMEOUT, result.getFailureCategory());
            assertNotNull(result.getPaymentTransactionId(), "Uncertain provider outcomes must retain a durable transaction for webhook reconciliation");
            assertEquals("order_unknown_801", result.getProviderOrderId());

            // Period must NOT advance
            verify(entitlementProvisioningService, never()).onSubscriptionRenewed(any(), any(), any());
            verify(transactionRepository).save(argThat(tx -> tx.getStatus() == TransactionStatus.PENDING));
        }

        @Test
        @DisplayName("Provider card decline sets FAILED_RETRYABLE with next retry date and does not advance period")
        void testProviderCardDeclineSetsFailedRetryable() {
            when(razorpayAdapter.chargeRecurring(any(RecurringPaymentRequest.class))).thenReturn(
                    RecurringPaymentResult.builder()
                            .provider(PaymentProviderType.RAZORPAY)
                            .status(PaymentNormalizedStatus.FAILED)
                            .failureCategory(RenewalFailureCategory.PROVIDER_DECLINED)
                            .failureReason("Card declined: Insufficient funds")
                            .build()
            );

            SubscriptionRenewalEntity result = renewalService.processSingleRenewal(testSub, "TEST_WORKER");

            assertNotNull(result);
            assertEquals(RenewalStatus.FAILED_RETRYABLE, result.getStatus());
            assertEquals(1, result.getAttemptCount());
            assertNotNull(result.getNextRetryAt());

            // Period must NOT advance
            verify(entitlementProvisioningService, never()).onSubscriptionRenewed(any(), any(), any());
            verify(transactionRepository, never()).save(any());
        }

        @Test
        @DisplayName("Scheduled plan change is applied during successful renewal and clears pending fields")
        void testScheduledPlanChangeAppliedOnSuccessfulRenewal() {
            testSub.setPendingPlanId(3L);
            testSub.setPendingPlanVersionId(15L);
            testSub.setPendingPlanChangeOperationId(999L);
            testSub.setPendingPlanEffectiveDate(LocalDateTime.now().minusHours(1));

            SubscriptionPlanEntity enterprisePlan = SubscriptionPlanEntity.builder()
                    .id(3L)
                    .code("enterprise")
                    .name("Enterprise")
                    .price(new BigDecimal("14999.00"))
                    .currency("INR")
                    .build();
            when(planRepository.findById(3L)).thenReturn(Optional.of(enterprisePlan));

            SubscriptionRenewalEntity result = renewalService.processSingleRenewal(testSub, "TEST_WORKER");

            assertNotNull(result);
            assertEquals(RenewalStatus.COMPLETED, result.getStatus());
            assertEquals(3L, testSub.getPlanId());
            assertEquals(15L, testSub.getPlanVersionId());
            assertNull(testSub.getPendingPlanId());
            assertNull(testSub.getPendingPlanChangeOperationId());

            verify(entitlementProvisioningService, times(1)).onSubscriptionUpgradedOrDowngraded(
                    eq(testSub), eq(3L), eq(15L), eq(result.getRenewalOccurrenceRef())
            );
        }
    }

    // =========================================================================
    // Nested 4: Idempotency, Concurrency & Lease Recovery Tests
    // =========================================================================
    @Nested
    @DisplayName("4. Idempotency, Concurrency & Lease Recovery Tests")
    class IdempotencyAndConcurrencyTests {

        @Test
        @DisplayName("Repeated renewal execution returns existing completed record without duplicate charge")
        void testRepeatedRenewalExecutionIsIdempotent() {
            SubscriptionRenewalEntity first = renewalService.processSingleRenewal(testSub, "TEST_WORKER_1");
            assertNotNull(first);
            assertEquals(RenewalStatus.COMPLETED, first.getStatus());

            when(renewalRepository.findByRenewalOccurrenceRef(first.getRenewalOccurrenceRef()))
                    .thenReturn(Optional.of(first));
            when(renewalRepository.findBySubscriptionIdOrderByScheduledRenewalTimeDesc(801L))
                    .thenReturn(List.of(first));

            // Repeated call for the exact same occurrence
            SubscriptionRenewalEntity second = renewalService.processSingleRenewal(testSub, "TEST_WORKER_2");
            assertNotNull(second);
            assertEquals(first.getId(), second.getId());
            assertEquals(RenewalStatus.COMPLETED, second.getStatus());

            // Transaction saved only once for first run
            verify(transactionRepository, times(1)).save(any(PaymentTransactionEntity.class));
        }

        @Test
        @DisplayName("Concurrent execution respects worker locks and prevents dual processing")
        void testConcurrentExecutionRespectsWorkerLock() {
            LocalDateTime periodStart = testSub.getCurrentPeriodEnd();
            LocalDateTime periodEnd = scheduleCalculator.calculateNextPeriodEnd(
                    periodStart, testSub.getBillingAnchorDay(), testSub.getIntervalUnit(), testSub.getIntervalCount());
            SubscriptionRenewalEntity lockedRenewal = SubscriptionRenewalEntity.builder()
                    .id(202L)
                    .subscriptionId(801L)
                    .billingAccountId(testSub.getBillingAccountId())
                    .periodStart(periodStart)
                    .periodEnd(periodEnd)
                    .renewalOccurrenceRef("REN-801-concurrent")
                    .status(RenewalStatus.PROCESSING)
                    .lockedBy("WORKER_A")
                    .lockedUntil(LocalDateTime.now().plusMinutes(5))
                    .build();

            when(renewalRepository.findByRenewalOccurrenceRef(anyString())).thenReturn(Optional.of(lockedRenewal));

            SubscriptionRenewalEntity secondAttempt = renewalService.processSingleRenewal(testSub, "WORKER_B");
            assertNotNull(secondAttempt);
            assertEquals(RenewalStatus.PROCESSING, secondAttempt.getStatus());
            assertEquals("WORKER_A", secondAttempt.getLockedBy());

            // Worker B does not execute payment or transaction
            verify(transactionRepository, never()).save(any());
        }

        @Test
        @DisplayName("Abandoned worker leases are quarantined for reconciliation instead of risking a duplicate debit")
        void testReclaimAbandonedLeases() {
            SubscriptionRenewalEntity stale = SubscriptionRenewalEntity.builder()
                    .id(303L)
                    .subscriptionId(801L)
                    .renewalOccurrenceRef("REN-801-stale")
                    .status(RenewalStatus.PROCESSING)
                    .lockedBy("CRASHED_WORKER")
                    .lockedUntil(LocalDateTime.now().minusMinutes(20))
                    .build();

            when(renewalRepository.findAbandonedProcessingLeaseBatch(any(LocalDateTime.class), eq(0L), any()))
                    .thenReturn(List.of(stale));
            when(renewalRepository.findAbandonedProcessingLeaseBatch(any(LocalDateTime.class), eq(303L), any()))
                    .thenReturn(Collections.emptyList());

            int reclaimed = renewalService.reclaimAbandonedLeases();
            assertEquals(1, reclaimed);
            assertEquals(RenewalStatus.OUTCOME_UNKNOWN, stale.getStatus());
            assertEquals("RECONCILIATION_REQUIRED", stale.getReconciliationStatus());
            assertNull(stale.getLockedBy());
            assertNull(stale.getLockedUntil());
        }
    }

    // =========================================================================
    // Nested 5: Failure Recovery & Manual Reconciliation Tests
    // =========================================================================
    @Nested
    @DisplayName("5. Failure Recovery & Manual Reconciliation Tests")
    class FailureRecoveryAndReconciliationTests {

        @Test
        @DisplayName("Manual retry rejects unknown provider outcomes without submitting another charge")
        void testRetryRejectsUnknownOutcome() {
            SubscriptionRenewalEntity unknown = SubscriptionRenewalEntity.builder()
                    .id(407L).subscriptionId(801L).billingAccountId(101L)
                    .renewalOccurrenceRef("REN-801-unknown-retry")
                    .status(RenewalStatus.OUTCOME_UNKNOWN)
                    .paymentTransactionId(7001L)
                    .build();
            when(renewalRepository.findById(407L)).thenReturn(Optional.of(unknown));
            when(transactionRepository.findByIdForUpdate(7001L)).thenReturn(Optional.of(PaymentTransactionEntity.builder()
                    .id(7001L).status(TransactionStatus.PENDING)
                    .transactionType(TransactionType.SUBSCRIPTION_RENEWAL).build()));
            when(renewalRepository.findByIdForUpdate(407L)).thenReturn(Optional.of(unknown));

            assertThrows(IllegalStateException.class,
                    () -> renewalService.retryFailedRenewal(407L, "admin@hyrrapp.com"));

            assertEquals(RenewalStatus.OUTCOME_UNKNOWN, unknown.getStatus());
            verify(renewalRepository, never()).save(any(SubscriptionRenewalEntity.class));
            verify(razorpayAdapter, never()).chargeRecurring(any(RecurringPaymentRequest.class));
        }

        @Test
        @DisplayName("Retry reuses the same failed renewal occurrence and charges once")
        void testConfirmedFailureRetryReusesOccurrence() {
            LocalDateTime periodStart = testSub.getCurrentPeriodEnd();
            LocalDateTime periodEnd = scheduleCalculator.calculateNextPeriodEnd(
                    periodStart, testSub.getEffectiveAnchorDay(), testSub.getEffectiveIntervalUnit(), testSub.getEffectiveIntervalCount());
            String occurrenceRef = "REN-801-" + periodStart.toLocalDate() + "-" + periodEnd.toLocalDate();
            SubscriptionRenewalEntity failed = SubscriptionRenewalEntity.builder()
                    .id(408L).subscriptionId(801L).billingAccountId(101L)
                    .renewalOccurrenceRef(occurrenceRef).periodStart(periodStart).periodEnd(periodEnd)
                    .scheduledRenewalTime(testSub.getNextBillingDate()).status(RenewalStatus.FAILED_RETRYABLE)
                    .paymentTransactionId(9001L)
                    .planId(1L).planVersionId(10L).planCode("pro").billingInterval(BillingInterval.MONTHLY)
                    .amount(new BigDecimal("4999.00")).currency("INR").provider(PaymentProviderType.RAZORPAY)
                    .attemptCount(1).nextRetryAt(LocalDateTime.now().minusMinutes(1)).build();
            when(renewalRepository.findById(408L)).thenReturn(Optional.of(failed));
            when(renewalRepository.findByIdForUpdate(408L)).thenReturn(Optional.of(failed));
            when(renewalRepository.findByRenewalOccurrenceRef(occurrenceRef)).thenReturn(Optional.of(failed));
            when(subscriptionRepository.findByIdForUpdate(801L)).thenReturn(Optional.of(testSub));
            when(transactionRepository.findByIdForUpdate(9001L)).thenReturn(Optional.of(PaymentTransactionEntity.builder()
                    .id(9001L).status(TransactionStatus.FAILED).transactionType(TransactionType.SUBSCRIPTION_RENEWAL)
                    .provider(PaymentProviderType.RAZORPAY).subscriptionId(801L).billingAccountId(101L)
                    .amount(new BigDecimal("4999.00")).currency("INR").build()));

            SubscriptionRenewalEntity retried = renewalService.retryFailedRenewal(408L, "admin@hyrrapp.com");

            assertSame(failed, retried);
            assertEquals(RenewalStatus.COMPLETED, retried.getStatus());
            assertEquals(2, retried.getAttemptCount());
            verify(razorpayAdapter, times(1)).chargeRecurring(any(RecurringPaymentRequest.class));
        }

        @Test
        @DisplayName("Super Admin manual reconcile with ALLOW_RETRY resets status to FAILED_RETRYABLE")
        void testSuperAdminManualReconcileAllowRetry() {
            SubscriptionRenewalEntity ambiguous = SubscriptionRenewalEntity.builder()
                    .id(404L)
                    .subscriptionId(801L)
                    .renewalOccurrenceRef("REN-801-ambig")
                    .status(RenewalStatus.FAILED_RETRYABLE)
                    .reconciliationStatus("RECONCILIATION_REQUIRED")
                    .build();

            when(renewalRepository.findById(404L)).thenReturn(Optional.of(ambiguous));

            RenewalManualReconcileRequest req = RenewalManualReconcileRequest.builder()
                    .action("ALLOW_RETRY")
                    .notes("Provider logs checked; charge was never initiated.")
                    .build();

            SubscriptionRenewalEntity reconciled = renewalService.manualReconcile(404L, req, "admin@hyrrapp.com");
            assertNotNull(reconciled);
            assertEquals(RenewalStatus.FAILED_RETRYABLE, reconciled.getStatus());
            assertEquals("RETRY_AUTHORIZED", reconciled.getReconciliationStatus());
        }

        @Test
        @DisplayName("Manual reconcile cannot declare renewal paid without an existing verified provider transaction")
        void testSuperAdminManualReconcileRejectsUnsubstantiatedSuccess() {
            SubscriptionRenewalEntity ambiguous = SubscriptionRenewalEntity.builder()
                    .id(405L)
                    .subscriptionId(801L)
                    .renewalOccurrenceRef("REN-801-ambig2")
                    .periodStart(LocalDateTime.now())
                    .periodEnd(LocalDateTime.now().plusMonths(1))
                    .status(RenewalStatus.OUTCOME_UNKNOWN)
                    .reconciliationStatus("RECONCILIATION_REQUIRED")
                    .build();

            when(renewalRepository.findById(405L)).thenReturn(Optional.of(ambiguous));

            RenewalManualReconcileRequest req = RenewalManualReconcileRequest.builder()
                    .action("RESOLVE_SUCCESS")
                    .providerPaymentId("pay_bank_verified_123")
                    .notes("Bank confirmed receipt of recurring mandate payment.")
                    .build();

            assertThrows(IllegalStateException.class,
                    () -> renewalService.manualReconcile(405L, req, "admin@hyrrapp.com"));
            assertEquals(RenewalStatus.OUTCOME_UNKNOWN, ambiguous.getStatus());
            verify(subscriptionRepository, never()).save(any(SubscriptionEntity.class));
            verify(entitlementProvisioningService, never()).onSubscriptionRenewed(any(), any(), any());
        }

        @Test
        @DisplayName("Manual reconcile cannot terminate an unknown provider outcome as a payment failure")
        void testSuperAdminManualReconcileRejectsUnresolvedFailure() {
            SubscriptionRenewalEntity ambiguous = SubscriptionRenewalEntity.builder()
                    .id(406L)
                    .subscriptionId(801L)
                    .renewalOccurrenceRef("REN-801-ambig3")
                    .status(RenewalStatus.OUTCOME_UNKNOWN)
                    .build();

            when(renewalRepository.findById(406L)).thenReturn(Optional.of(ambiguous));

            RenewalManualReconcileRequest req = RenewalManualReconcileRequest.builder()
                    .action("TERMINATE_FAILURE")
                    .notes("Customer bank account closed permanently.")
                    .build();

            assertThrows(IllegalStateException.class,
                    () -> renewalService.manualReconcile(406L, req, "admin@hyrrapp.com"));
            assertEquals(RenewalStatus.OUTCOME_UNKNOWN, ambiguous.getStatus());
            verify(subscriptionRepository, never()).save(any(SubscriptionEntity.class));
        }
    }
}
