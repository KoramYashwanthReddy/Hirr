package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseEntity;
import com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseRepository;
import com.hyrrapp.modules.billing.dunning.RecoveryStatus;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService;
import com.hyrrapp.modules.billing.entitlement.SubscriptionActivationService;
import com.hyrrapp.modules.billing.entitlement.SubscriptionEntitlementEntity;
import com.hyrrapp.modules.billing.entitlement.SubscriptionEntitlementRepository;
import com.hyrrapp.modules.billing.payment.PaymentNormalizedStatus;
import com.hyrrapp.modules.billing.payment.PaymentProviderAdapter;
import com.hyrrapp.modules.billing.payment.PaymentProviderRegistry;
import com.hyrrapp.modules.billing.payment.PaymentStatusResult;
import com.hyrrapp.modules.billing.reconciliation.*;
import com.hyrrapp.modules.billing.renewal.RenewalStatus;
import com.hyrrapp.modules.billing.renewal.SubscriptionRenewalEntity;
import com.hyrrapp.modules.billing.renewal.SubscriptionRenewalRepository;
import com.hyrrapp.modules.billing.repository.InvoiceRepository;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.service.BillingSecurityAuditService;
import com.hyrrapp.modules.billing.service.SubscriptionLifecycleService;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventEntity;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventRepository;
import com.hyrrapp.modules.billing.webhook.WebhookProcessingStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 20: Subscription Reconciliation & Lifecycle Recovery Engine Tests")
public class SubscriptionReconciliationAndRecoverySecurityTest {

    @Mock
    private ReconciliationRunRepository runRepository;
    @Mock
    private ReconciliationDiscrepancyRepository discrepancyRepository;
    @Mock
    private PaymentTransactionRepository paymentRepository;
    @Mock
    private SubscriptionRepository subscriptionRepository;
    @Mock
    private InvoiceRepository invoiceRepository;
    @Mock
    private SubscriptionRenewalRepository renewalRepository;
    @Mock
    private SubscriptionEntitlementRepository entitlementRepository;
    @Mock
    private PaymentRecoveryCaseRepository recoveryRepository;
    @Mock
    private BillingWebhookEventRepository webhookRepository;
    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private SubscriptionActivationService activationService;
    @Mock
    private SubscriptionLifecycleService lifecycleService;
    @Mock
    private EntitlementProvisioningService entitlementProvisioningService;
    @Mock
    private PaymentProviderRegistry paymentProviderRegistry;
    @Mock
    private PaymentProviderAdapter paymentProviderAdapter;
    @Mock
    private BillingSecurityAuditService auditService;

    private DiscrepancyDetectionServiceImpl detectionService;
    private ReconciliationRepairServiceImpl repairService;
    private ReconciliationOrchestrationServiceImpl orchestrationService;

    @BeforeEach
    void setUp() {
        detectionService = new DiscrepancyDetectionServiceImpl(
                paymentRepository,
                subscriptionRepository,
                invoiceRepository,
                renewalRepository,
                entitlementRepository
        );
        ReflectionTestUtils.setField(detectionService, "recoveryCaseRepository", recoveryRepository);
        ReflectionTestUtils.setField(detectionService, "webhookEventRepository", webhookRepository);

        repairService = new ReconciliationRepairServiceImpl(
                discrepancyRepository,
                paymentRepository,
                subscriptionRepository,
                invoiceRepository,
                renewalRepository
        );
        ReflectionTestUtils.setField(repairService, "recoveryCaseRepository", recoveryRepository);
        ReflectionTestUtils.setField(repairService, "entitlementProvisioningService", entitlementProvisioningService);
        ReflectionTestUtils.setField(repairService, "lifecycleService", lifecycleService);
        ReflectionTestUtils.setField(repairService, "providerRegistry", paymentProviderRegistry);
        ReflectionTestUtils.setField(repairService, "auditService", auditService);

        orchestrationService = new ReconciliationOrchestrationServiceImpl(
                runRepository,
                discrepancyRepository,
                detectionService,
                repairService
        );

        when(runRepository.save(any(ReconciliationRunEntity.class))).thenAnswer(invocation -> {
            ReconciliationRunEntity run = invocation.getArgument(0);
            if (run.getId() == null) {
                ReflectionTestUtils.setField(run, "id", 101L);
            }
            return run;
        });

        when(discrepancyRepository.save(any(ReconciliationDiscrepancyEntity.class))).thenAnswer(invocation -> {
            ReconciliationDiscrepancyEntity d = invocation.getArgument(0);
            if (d.getId() == null) {
                ReflectionTestUtils.setField(d, "id", 201L);
            }
            return d;
        });

        when(paymentProviderRegistry.getAdapter(any())).thenReturn(paymentProviderAdapter);
    }

    // =========================================================================
    // PART 1: DISCREPANCY DETECTION TESTS
    // =========================================================================
    @Nested
    @DisplayName("Discrepancy Detection Engine")
    class DiscrepancyDetectionTests {

        @Test
        @DisplayName("Should detect stale subscription when verified payment succeeded but subscription remains incomplete")
        void shouldDetectStaleSubscriptionWithSucceededPayment() {
            PaymentTransactionEntity payment = new PaymentTransactionEntity();
            ReflectionTestUtils.setField(payment, "id", 1001L);
            payment.setSubscriptionId(501L);
            payment.setStatus(TransactionStatus.SUCCEEDED);
            payment.setVerificationOutcome("VERIFIED");
            payment.setAmount(BigDecimal.valueOf(1999));
            payment.setCurrency("INR");
            payment.setCreatedAt(LocalDateTime.now().minusHours(1));

            SubscriptionEntity subscription = new SubscriptionEntity();
            ReflectionTestUtils.setField(subscription, "id", 501L);
            subscription.setStatus(SubscriptionStatus.INCOMPLETE);

            when(paymentRepository.findAll()).thenReturn(List.of(payment));
            when(subscriptionRepository.findById(501L)).thenReturn(Optional.of(subscription));
            when(subscriptionRepository.findAll()).thenReturn(List.of(subscription));

            List<ReconciliationDiscrepancyEntity> candidates = detectionService.detectDiscrepancies(
                    ReconciliationScope.GLOBAL, null);

            assertNotNull(candidates);
            assertTrue(candidates.stream().anyMatch(c ->
                    c.getCategory() == DiscrepancyCategory.PAYMENT_PROVIDER &&
                    c.getDetectionRule().equals("RULE_PAYMENT_VERIFIED_SUBSCRIPTION_STALE") &&
                    c.isAutoRepairEligible()
            ));
        }

        @Test
        @DisplayName("Should detect payment stuck in processing beyond threshold")
        void shouldDetectPaymentStuckInProcessing() {
            PaymentTransactionEntity payment = new PaymentTransactionEntity();
            ReflectionTestUtils.setField(payment, "id", 1002L);
            payment.setStatus(TransactionStatus.PROCESSING);
            payment.setAmount(BigDecimal.valueOf(500));
            payment.setCurrency("INR");
            payment.setCreatedAt(LocalDateTime.now().minusHours(2));

            when(paymentRepository.findAll()).thenReturn(List.of(payment));
            when(paymentRepository.findById(1002L)).thenReturn(Optional.of(payment));

            List<ReconciliationDiscrepancyEntity> candidates = detectionService.detectDiscrepancies(
                    ReconciliationScope.PAYMENT, 1002L);

            assertTrue(candidates.stream().anyMatch(c ->
                    c.getDetectionRule().equals("RULE_STUCK_PROCESSING_PAYMENT") &&
                    c.getSeverity() == DiscrepancySeverity.HIGH
            ));
        }

        @Test
        @DisplayName("Financial Safety: Payment marked SUCCEEDED without verification evidence requires manual review and is NOT auto-repairable")
        void shouldFlagUnverifiedSucceededPaymentForManualReview() {
            PaymentTransactionEntity payment = new PaymentTransactionEntity();
            ReflectionTestUtils.setField(payment, "id", 1003L);
            payment.setStatus(TransactionStatus.SUCCEEDED);
            payment.setVerificationOutcome(null); // Missing verification outcome!
            payment.setAmount(BigDecimal.valueOf(25000));
            payment.setCurrency("INR");
            payment.setCreatedAt(LocalDateTime.now().minusDays(1));

            when(paymentRepository.findAll()).thenReturn(List.of(payment));

            List<ReconciliationDiscrepancyEntity> candidates = detectionService.detectDiscrepancies(
                    ReconciliationScope.PAYMENT, null);

            Optional<ReconciliationDiscrepancyEntity> match = candidates.stream()
                    .filter(c -> c.getDetectionRule().equals("RULE_UNVERIFIED_SUCCESS_PAYMENT"))
                    .findFirst();

            assertTrue(match.isPresent());
            assertEquals(DiscrepancySeverity.CRITICAL, match.get().getSeverity());
            assertFalse(match.get().isAutoRepairEligible(), "Unverified payment must NOT be automatically repaired!");
        }

        @Test
        @DisplayName("Should detect verified payment missing expected invoice")
        void shouldDetectVerifiedPaymentMissingInvoice() {
            PaymentTransactionEntity payment = new PaymentTransactionEntity();
            ReflectionTestUtils.setField(payment, "id", 1004L);
            payment.setStatus(TransactionStatus.SUCCEEDED);
            payment.setVerificationOutcome("VERIFIED");
            payment.setProviderPaymentId("pay_trusted_123");
            payment.setCreatedAt(LocalDateTime.now().minusHours(3));

            when(paymentRepository.findAll()).thenReturn(List.of(payment));
            when(invoiceRepository.findByTransactionId(1004L)).thenReturn(Optional.empty());

            List<ReconciliationDiscrepancyEntity> candidates = detectionService.detectDiscrepancies(
                    ReconciliationScope.GLOBAL, null);

            assertTrue(candidates.stream().anyMatch(c ->
                    c.getCategory() == DiscrepancyCategory.INVOICE_BILLING &&
                    c.getDetectionRule().equals("RULE_MISSING_INVOICE_FOR_VERIFIED_PAYMENT")
            ));
        }

        @Test
        @DisplayName("Should detect overdue scheduled cancellation")
        void shouldDetectOverdueScheduledCancellation() {
            SubscriptionEntity subscription = new SubscriptionEntity();
            ReflectionTestUtils.setField(subscription, "id", 502L);
            subscription.setStatus(SubscriptionStatus.CANCEL_SCHEDULED);
            subscription.setCancellationEffectiveDate(LocalDateTime.now().minusHours(4)); // Due 4 hours ago!

            when(subscriptionRepository.findAll()).thenReturn(List.of(subscription));

            List<ReconciliationDiscrepancyEntity> candidates = detectionService.detectDiscrepancies(
                    ReconciliationScope.LIFECYCLE, null);

            assertTrue(candidates.stream().anyMatch(c ->
                    c.getCategory() == DiscrepancyCategory.SUBSCRIPTION_LIFECYCLE &&
                    c.getDetectionRule().equals("RULE_CANCEL_SCHEDULED_OVERDUE")
            ));
        }

        @Test
        @DisplayName("Should detect active subscription with missing entitlements")
        void shouldDetectActiveSubscriptionMissingEntitlements() {
            SubscriptionEntity subscription = new SubscriptionEntity();
            ReflectionTestUtils.setField(subscription, "id", 503L);
            subscription.setStatus(SubscriptionStatus.ACTIVE);

            when(subscriptionRepository.findAll()).thenReturn(List.of(subscription));
            when(entitlementRepository.findBySubscriptionId(503L)).thenReturn(Collections.emptyList());

            List<ReconciliationDiscrepancyEntity> candidates = detectionService.detectDiscrepancies(
                    ReconciliationScope.GLOBAL, null);

            assertTrue(candidates.stream().anyMatch(c ->
                    c.getCategory() == DiscrepancyCategory.ENTITLEMENT_CACHE &&
                    c.getDetectionRule().equals("RULE_MISSING_ENTITLEMENT_RECORDS")
            ));
        }

        @Test
        @DisplayName("Should detect stuck renewal processing lease lock")
        void shouldDetectStuckRenewalProcessingLease() {
            SubscriptionRenewalEntity renewal = new SubscriptionRenewalEntity();
            ReflectionTestUtils.setField(renewal, "id", 701L);
            renewal.setSubscriptionId(504L);
            renewal.setStatus(RenewalStatus.PROCESSING);
            renewal.setLockedUntil(LocalDateTime.now().minusMinutes(20)); // Expired!

            when(renewalRepository.findAbandonedProcessingLeases(any())).thenReturn(List.of(renewal));

            List<ReconciliationDiscrepancyEntity> candidates = detectionService.detectDiscrepancies(
                    ReconciliationScope.RENEWAL, null);

            assertTrue(candidates.stream().anyMatch(c ->
                    c.getCategory() == DiscrepancyCategory.RENEWAL_OCCURRENCE &&
                    c.getDetectionRule().equals("RULE_RENEWAL_STUCK_PROCESSING")
            ));
        }
    }

    // =========================================================================
    // PART 2: DRY-RUN SAFETY GUARANTEE
    // =========================================================================
    @Nested
    @DisplayName("Dry-Run Safety Guarantees")
    class DryRunSafetyTests {

        @Test
        @DisplayName("Dry-run MUST detect and record discrepancies but NEVER invoke mutation or repair services")
        void dryRunMustNotMutateBusinessState() {
            PaymentTransactionEntity payment = new PaymentTransactionEntity();
            ReflectionTestUtils.setField(payment, "id", 1005L);
            payment.setSubscriptionId(505L);
            payment.setStatus(TransactionStatus.SUCCEEDED);
            payment.setVerificationOutcome("VERIFIED");
            payment.setCreatedAt(LocalDateTime.now().minusHours(1));

            SubscriptionEntity subscription = new SubscriptionEntity();
            ReflectionTestUtils.setField(subscription, "id", 505L);
            subscription.setStatus(SubscriptionStatus.INCOMPLETE);

            when(paymentRepository.findAll()).thenReturn(List.of(payment));
            when(subscriptionRepository.findById(505L)).thenReturn(Optional.of(subscription));
            when(subscriptionRepository.findAll()).thenReturn(List.of(subscription));

            ReconciliationRunRequestDto request = ReconciliationRunRequestDto.builder()
                    .scope(ReconciliationScope.GLOBAL)
                    .runType(ReconciliationRunType.ON_DEMAND)
                    .dryRun(true) // DRY RUN ACTIVATED
                    .build();

            ReconciliationRunResponseDto response = orchestrationService.startReconciliationRun(request, "admin@hyrr.com");

            assertNotNull(response);
            assertTrue(response.isDryRun());
            assertEquals(ReconciliationRunStatus.COMPLETED, response.getStatus());
            assertTrue(response.getDiscrepanciesDetected() > 0);
            assertEquals(0, response.getDiscrepanciesRepaired(), "Dry-run must repair 0 items!");

            // Assert no mutation occurred on business entities
            verify(subscriptionRepository, never()).save(subscription);
            verify(entitlementProvisioningService, never()).provisionForSubscription(any(), any());
        }
    }

    // =========================================================================
    // PART 3: SAFE AUTOMATED REPAIRS
    // =========================================================================
    @Nested
    @DisplayName("Safe Automated Repairs")
    class AutomatedRepairTests {

        @Test
        @DisplayName("Repairing stale subscription with verified payment updates status and provisions entitlements")
        void shouldRepairStaleSubscriptionWithVerifiedPayment() {
            ReconciliationDiscrepancyEntity discrepancy = new ReconciliationDiscrepancyEntity();
            ReflectionTestUtils.setField(discrepancy, "id", 201L);
            discrepancy.setDiscrepancyRef("DISC-20261018-001");
            discrepancy.setCategory(DiscrepancyCategory.PAYMENT_PROVIDER);
            discrepancy.setDetectionRule("RULE_PAYMENT_VERIFIED_SUBSCRIPTION_STALE");
            discrepancy.setEntityType("SUBSCRIPTION");
            discrepancy.setEntityId(501L);
            discrepancy.setStatus(DiscrepancyStatus.AUTO_REPAIR_ELIGIBLE);
            discrepancy.setAutoRepairEligible(true);

            SubscriptionEntity subscription = new SubscriptionEntity();
            ReflectionTestUtils.setField(subscription, "id", 501L);
            subscription.setStatus(SubscriptionStatus.INCOMPLETE);
            subscription.setPlanId(88L);

            when(discrepancyRepository.findById(201L)).thenReturn(Optional.of(discrepancy));
            when(subscriptionRepository.findById(501L)).thenReturn(Optional.of(subscription));

            ReconciliationRepairResultDto result = repairService.repairDiscrepancy(discrepancy, "SYSTEM_REPAIR");

            assertTrue(result.isRepaired());
            assertEquals(DiscrepancyStatus.RESOLVED, discrepancy.getStatus());
            assertEquals(SubscriptionStatus.ACTIVE, subscription.getStatus());
            verify(subscriptionRepository, times(1)).save(subscription);
        }

        @Test
        @DisplayName("Repairing verified payment missing invoice generates invoice and resolves discrepancy")
        void shouldRepairMissingInvoiceForVerifiedPayment() {
            ReconciliationDiscrepancyEntity discrepancy = new ReconciliationDiscrepancyEntity();
            ReflectionTestUtils.setField(discrepancy, "id", 202L);
            discrepancy.setDiscrepancyRef("DISC-20261018-002");
            discrepancy.setCategory(DiscrepancyCategory.INVOICE_BILLING);
            discrepancy.setDetectionRule("RULE_MISSING_INVOICE_FOR_VERIFIED_PAYMENT");
            discrepancy.setEntityType("PAYMENT_TRANSACTION");
            discrepancy.setEntityId(1002L);
            discrepancy.setStatus(DiscrepancyStatus.AUTO_REPAIR_ELIGIBLE);
            discrepancy.setAutoRepairEligible(true);

            PaymentTransactionEntity payment = new PaymentTransactionEntity();
            ReflectionTestUtils.setField(payment, "id", 1002L);
            payment.setSubscriptionId(502L);
            payment.setStatus(TransactionStatus.SUCCEEDED);
            payment.setAmount(BigDecimal.valueOf(4999));
            payment.setCurrency("INR");
            payment.setBillingAccountId(999L);

            when(discrepancyRepository.findById(202L)).thenReturn(Optional.of(discrepancy));
            when(paymentRepository.findById(1002L)).thenReturn(Optional.of(payment));
            when(invoiceRepository.findByTransactionId(1002L)).thenReturn(Optional.empty());

            ReconciliationRepairResultDto result = repairService.repairDiscrepancy(discrepancy, "SYSTEM_REPAIR");

            assertTrue(result.isRepaired());
            assertEquals(DiscrepancyStatus.RESOLVED, discrepancy.getStatus());
            verify(invoiceRepository, times(1)).save(any(InvoiceEntity.class));
        }

        @Test
        @DisplayName("Repairing overdue scheduled cancellation invokes lifecycle processor")
        void shouldRepairOverdueScheduledCancellation() {
            ReconciliationDiscrepancyEntity discrepancy = new ReconciliationDiscrepancyEntity();
            ReflectionTestUtils.setField(discrepancy, "id", 203L);
            discrepancy.setCategory(DiscrepancyCategory.SUBSCRIPTION_LIFECYCLE);
            discrepancy.setDetectionRule("RULE_CANCEL_SCHEDULED_OVERDUE");
            discrepancy.setEntityType("SUBSCRIPTION");
            discrepancy.setEntityId(503L);
            discrepancy.setStatus(DiscrepancyStatus.AUTO_REPAIR_ELIGIBLE);
            discrepancy.setAutoRepairEligible(true);

            SubscriptionEntity subscription = new SubscriptionEntity();
            ReflectionTestUtils.setField(subscription, "id", 503L);
            subscription.setStatus(SubscriptionStatus.CANCEL_SCHEDULED);
            subscription.setCancellationEffectiveDate(LocalDateTime.now().minusHours(1));

            when(discrepancyRepository.findById(203L)).thenReturn(Optional.of(discrepancy));
            when(subscriptionRepository.findById(503L)).thenReturn(Optional.of(subscription));

            ReconciliationRepairResultDto result = repairService.repairDiscrepancy(discrepancy, "SYSTEM_REPAIR");

            assertTrue(result.isRepaired());
            assertEquals(SubscriptionStatus.CANCELED, subscription.getStatus());
            verify(subscriptionRepository, times(1)).save(subscription);
        }

        @Test
        @DisplayName("Repairing stuck renewal release lock clears lease and resets status to SCHEDULED")
        void shouldReleaseStuckRenewalProcessingLease() {
            ReconciliationDiscrepancyEntity discrepancy = new ReconciliationDiscrepancyEntity();
            ReflectionTestUtils.setField(discrepancy, "id", 204L);
            discrepancy.setCategory(DiscrepancyCategory.RENEWAL_OCCURRENCE);
            discrepancy.setDetectionRule("RULE_RENEWAL_STUCK_PROCESSING");
            discrepancy.setEntityType("RENEWAL");
            discrepancy.setEntityId(701L);
            discrepancy.setStatus(DiscrepancyStatus.AUTO_REPAIR_ELIGIBLE);
            discrepancy.setAutoRepairEligible(true);

            SubscriptionRenewalEntity renewal = new SubscriptionRenewalEntity();
            ReflectionTestUtils.setField(renewal, "id", 701L);
            renewal.setStatus(RenewalStatus.PROCESSING);
            renewal.setLockedUntil(LocalDateTime.now().minusMinutes(15));

            when(discrepancyRepository.findById(204L)).thenReturn(Optional.of(discrepancy));
            when(renewalRepository.findById(701L)).thenReturn(Optional.of(renewal));

            ReconciliationRepairResultDto result = repairService.repairDiscrepancy(discrepancy, "SYSTEM_REPAIR");

            assertTrue(result.isRepaired());
            assertEquals(RenewalStatus.SCHEDULED, renewal.getStatus());
            assertNull(renewal.getLockedUntil());
            verify(renewalRepository, times(1)).save(renewal);
        }

        @Test
        @DisplayName("Repairing active subscription missing entitlements provisions entitlements via plan definition")
        void shouldRepairActiveSubscriptionMissingEntitlements() {
            ReconciliationDiscrepancyEntity discrepancy = new ReconciliationDiscrepancyEntity();
            ReflectionTestUtils.setField(discrepancy, "id", 205L);
            discrepancy.setCategory(DiscrepancyCategory.ENTITLEMENT_CACHE);
            discrepancy.setDetectionRule("RULE_MISSING_ENTITLEMENT_RECORDS");
            discrepancy.setEntityType("ENTITLEMENT");
            discrepancy.setEntityId(505L);
            discrepancy.setStatus(DiscrepancyStatus.AUTO_REPAIR_ELIGIBLE);
            discrepancy.setAutoRepairEligible(true);

            SubscriptionEntity subscription = new SubscriptionEntity();
            ReflectionTestUtils.setField(subscription, "id", 505L);
            subscription.setStatus(SubscriptionStatus.ACTIVE);
            subscription.setPlanId(88L);

            when(discrepancyRepository.findById(205L)).thenReturn(Optional.of(discrepancy));
            when(subscriptionRepository.findById(505L)).thenReturn(Optional.of(subscription));

            ReconciliationRepairResultDto result = repairService.repairDiscrepancy(discrepancy, "SYSTEM_REPAIR");

            assertTrue(result.isRepaired());
            verify(entitlementProvisioningService, times(1)).provisionForSubscription(eq(subscription), anyString());
        }
    }

    // =========================================================================
    // PART 4: FINANCIAL SAFETY & REPAIR DEFENSES
    // =========================================================================
    @Nested
    @DisplayName("Financial Safety Protections")
    class FinancialSafetyTests {

        @Test
        @DisplayName("Attempting auto-repair on unverified payment MUST fail closed and refuse mutation")
        void autoRepairOnUnverifiedPaymentMustFailClosed() {
            ReconciliationDiscrepancyEntity discrepancy = new ReconciliationDiscrepancyEntity();
            ReflectionTestUtils.setField(discrepancy, "id", 206L);
            discrepancy.setCategory(DiscrepancyCategory.PAYMENT_PROVIDER);
            discrepancy.setDetectionRule("RULE_UNVERIFIED_SUCCESS_PAYMENT");
            discrepancy.setEntityType("PAYMENT_TRANSACTION");
            discrepancy.setEntityId(1006L);
            discrepancy.setStatus(DiscrepancyStatus.MANUAL_REVIEW_REQUIRED);
            discrepancy.setAutoRepairEligible(false); // Explicitly not eligible!

            when(discrepancyRepository.findById(206L)).thenReturn(Optional.of(discrepancy));

            ReconciliationRepairResultDto result = repairService.repairDiscrepancy(discrepancy, "SYSTEM_REPAIR");

            assertFalse(result.isRepaired());
            assertTrue(result.getErrorMessage().contains("not eligible"));
            assertEquals(DiscrepancyStatus.MANUAL_REVIEW_REQUIRED, result.getStatus());
        }

        @Test
        @DisplayName("Reconciliation must NEVER initiate a new charge to resolve an unknown outcome")
        void reconciliationNeverInitiatesCharges() {
            PaymentTransactionEntity payment = new PaymentTransactionEntity();
            ReflectionTestUtils.setField(payment, "id", 1007L);
            payment.setStatus(TransactionStatus.PROCESSING);
            payment.setAmount(BigDecimal.valueOf(5000));
            payment.setCreatedAt(LocalDateTime.now().minusHours(2));

            when(paymentRepository.findAll()).thenReturn(List.of(payment));

            ReconciliationRunRequestDto request = ReconciliationRunRequestDto.builder()
                    .scope(ReconciliationScope.GLOBAL)
                    .dryRun(false)
                    .build();

            orchestrationService.startReconciliationRun(request, "admin@hyrr.com");

            // Zero new charge calls to payment provider
            verify(paymentProviderAdapter, never()).createPaymentOrder(any());
        }
    }

    // =========================================================================
    // PART 5: PROVIDER GATEWAY INQUIRY
    // =========================================================================
    @Nested
    @DisplayName("Payment Provider Gateway Inquiry")
    class GatewayInquiryTests {

        @Test
        @DisplayName("Gateway inquiry updates transaction to SUCCEEDED when provider confirms SUCCEEDED")
        void gatewayInquiryConfirmsCapturedPayment() {
            ReconciliationDiscrepancyEntity discrepancy = new ReconciliationDiscrepancyEntity();
            ReflectionTestUtils.setField(discrepancy, "id", 207L);
            discrepancy.setCategory(DiscrepancyCategory.PAYMENT_PROVIDER);
            discrepancy.setEntityType("PAYMENT_TRANSACTION");
            discrepancy.setEntityId(1008L);
            discrepancy.setStatus(DiscrepancyStatus.INVESTIGATING);

            PaymentTransactionEntity payment = new PaymentTransactionEntity();
            ReflectionTestUtils.setField(payment, "id", 1008L);
            payment.setProvider(PaymentProviderType.RAZORPAY);
            payment.setProviderOrderId("order_test_999");
            payment.setStatus(TransactionStatus.PROCESSING);

            when(discrepancyRepository.findById(207L)).thenReturn(Optional.of(discrepancy));
            when(paymentRepository.findById(1008L)).thenReturn(Optional.of(payment));

            PaymentStatusResult statusResult = PaymentStatusResult.builder()
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerOrderId("order_test_999")
                    .providerPaymentId("pay_razorpay_verified")
                    .status(PaymentNormalizedStatus.SUCCEEDED)
                    .signatureVerified(true)
                    .build();

            when(paymentProviderAdapter.getPaymentStatus("order_test_999", null)).thenReturn(statusResult);

            ReconciliationRepairResultDto result = repairService.inquireProvider(discrepancy, "finance_admin@hyrr.com");

            assertTrue(result.isRepaired());
            assertEquals(TransactionStatus.SUCCEEDED, payment.getStatus());
            assertEquals(DiscrepancyStatus.RESOLVED, discrepancy.getStatus());
            verify(paymentRepository, times(1)).save(payment);
        }

        @Test
        @DisplayName("Gateway inquiry updates transaction to FAILED when provider confirms payment failed")
        void gatewayInquiryHandlesFailedPayment() {
            ReconciliationDiscrepancyEntity discrepancy = new ReconciliationDiscrepancyEntity();
            ReflectionTestUtils.setField(discrepancy, "id", 208L);
            discrepancy.setCategory(DiscrepancyCategory.PAYMENT_PROVIDER);
            discrepancy.setEntityType("PAYMENT_TRANSACTION");
            discrepancy.setEntityId(1009L);
            discrepancy.setStatus(DiscrepancyStatus.INVESTIGATING);

            PaymentTransactionEntity payment = new PaymentTransactionEntity();
            ReflectionTestUtils.setField(payment, "id", 1009L);
            payment.setProvider(PaymentProviderType.RAZORPAY);
            payment.setProviderOrderId("order_test_888");
            payment.setStatus(TransactionStatus.PROCESSING);

            when(discrepancyRepository.findById(208L)).thenReturn(Optional.of(discrepancy));
            when(paymentRepository.findById(1009L)).thenReturn(Optional.of(payment));

            PaymentStatusResult statusResult = PaymentStatusResult.builder()
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerOrderId("order_test_888")
                    .status(PaymentNormalizedStatus.FAILED)
                    .failureReason("Payment was failed by bank")
                    .build();

            when(paymentProviderAdapter.getPaymentStatus("order_test_888", null)).thenReturn(statusResult);

            ReconciliationRepairResultDto result = repairService.inquireProvider(discrepancy, "finance_admin@hyrr.com");

            assertTrue(result.isRepaired());
            assertEquals(TransactionStatus.FAILED, payment.getStatus());
            assertEquals(DiscrepancyStatus.RESOLVED, discrepancy.getStatus());
            verify(paymentRepository, times(1)).save(payment);
        }
    }

    // =========================================================================
    // PART 6: MANUAL RESOLUTION & ESCALATION WORKFLOW
    // =========================================================================
    @Nested
    @DisplayName("Manual Review & Escalation Workflow")
    class ManualReviewTests {

        @Test
        @DisplayName("Super admin manual resolution transitions status to RESOLVED")
        void manualResolveDiscrepancy() {
            ReconciliationDiscrepancyEntity discrepancy = new ReconciliationDiscrepancyEntity();
            ReflectionTestUtils.setField(discrepancy, "id", 209L);
            discrepancy.setStatus(DiscrepancyStatus.MANUAL_REVIEW_REQUIRED);

            when(discrepancyRepository.findById(209L)).thenReturn(Optional.of(discrepancy));

            ManualResolutionRequestDto validRequest = ManualResolutionRequestDto.builder()
                    .action("RESOLVE")
                    .resolutionNotes("Bank statement verified manually via ledger adjustment")
                    .build();

            ReconciliationDiscrepancyDto resolved = orchestrationService.manuallyResolveDiscrepancy(209L, validRequest, "admin@hyrr.com");

            assertNotNull(resolved);
            assertEquals(DiscrepancyStatus.RESOLVED, resolved.getStatus());
            assertEquals("admin@hyrr.com", discrepancy.getResolvedBy());
        }

        @Test
        @DisplayName("Super admin can escalate discrepancy to MANUAL_REVIEW_REQUIRED")
        void manualEscalateDiscrepancy() {
            ReconciliationDiscrepancyEntity discrepancy = new ReconciliationDiscrepancyEntity();
            ReflectionTestUtils.setField(discrepancy, "id", 210L);
            discrepancy.setStatus(DiscrepancyStatus.DETECTED);

            when(discrepancyRepository.findById(210L)).thenReturn(Optional.of(discrepancy));

            ManualResolutionRequestDto request = ManualResolutionRequestDto.builder()
                    .action("ESCALATE")
                    .assignedTo("cfo@hyrr.com")
                    .resolutionNotes("Requires CFO sign-off on tax variance")
                    .build();

            ReconciliationDiscrepancyDto result = orchestrationService.manuallyResolveDiscrepancy(210L, request, "auditor@hyrr.com");

            assertEquals(DiscrepancyStatus.MANUAL_REVIEW_REQUIRED, result.getStatus());
            assertEquals("cfo@hyrr.com", discrepancy.getAssignedTo());
        }

        @Test
        @DisplayName("Super admin can ignore discrepancy with approval reason")
        void manualIgnoreDiscrepancy() {
            ReconciliationDiscrepancyEntity discrepancy = new ReconciliationDiscrepancyEntity();
            ReflectionTestUtils.setField(discrepancy, "id", 211L);
            discrepancy.setStatus(DiscrepancyStatus.DETECTED);

            when(discrepancyRepository.findById(211L)).thenReturn(Optional.of(discrepancy));

            ManualResolutionRequestDto request = ManualResolutionRequestDto.builder()
                    .action("IGNORE")
                    .resolutionNotes("Approved waiver: test environment artifact")
                    .build();

            ReconciliationDiscrepancyDto result = orchestrationService.manuallyResolveDiscrepancy(211L, request, "admin@hyrr.com");

            assertEquals(DiscrepancyStatus.IGNORED_WITH_APPROVAL, result.getStatus());
        }

        @Test
        @DisplayName("Ignoring discrepancy without justification notes must be rejected")
        void ignoreWithoutNotesThrowsException() {
            ReconciliationDiscrepancyEntity discrepancy = new ReconciliationDiscrepancyEntity();
            ReflectionTestUtils.setField(discrepancy, "id", 212L);
            discrepancy.setStatus(DiscrepancyStatus.DETECTED);

            when(discrepancyRepository.findById(212L)).thenReturn(Optional.of(discrepancy));

            ManualResolutionRequestDto request = ManualResolutionRequestDto.builder()
                    .action("IGNORE")
                    .resolutionNotes("") // Blank notes!
                    .build();

            assertThrows(IllegalArgumentException.class, () ->
                    orchestrationService.manuallyResolveDiscrepancy(212L, request, "admin@hyrr.com")
            );
        }
    }

    // =========================================================================
    // PART 7: DEDUPLICATION & REPEATED SWEEPS
    // =========================================================================
    @Nested
    @DisplayName("Deduplication & Sweep Consistency")
    class DeduplicationTests {

        @Test
        @DisplayName("Subsequent sweeps update existing open discrepancy without creating duplicate records")
        void subsequentSweepsUpdateExistingDiscrepancy() {
            PaymentTransactionEntity payment = new PaymentTransactionEntity();
            ReflectionTestUtils.setField(payment, "id", 1010L);
            payment.setStatus(TransactionStatus.PROCESSING);
            payment.setCreatedAt(LocalDateTime.now().minusHours(2));

            when(paymentRepository.findAll()).thenReturn(List.of(payment));

            // Existing open discrepancy
            ReconciliationDiscrepancyEntity existing = new ReconciliationDiscrepancyEntity();
            ReflectionTestUtils.setField(existing, "id", 212L);
            existing.setEntityType("PAYMENT_TRANSACTION");
            existing.setEntityId(1010L);
            existing.setDetectionRule("RULE_STUCK_PROCESSING_PAYMENT");
            existing.setStatus(DiscrepancyStatus.DETECTED);

            when(discrepancyRepository.findOpenDiscrepancy("PAYMENT_TRANSACTION", 1010L, "RULE_STUCK_PROCESSING_PAYMENT"))
                    .thenReturn(Optional.of(existing));

            ReconciliationRunRequestDto request = ReconciliationRunRequestDto.builder()
                    .scope(ReconciliationScope.GLOBAL)
                    .dryRun(true)
                    .build();

            orchestrationService.startReconciliationRun(request, "scheduler");

            // Discrepancy was updated and saved
            verify(discrepancyRepository, atLeastOnce()).save(existing);
        }
    }
}
