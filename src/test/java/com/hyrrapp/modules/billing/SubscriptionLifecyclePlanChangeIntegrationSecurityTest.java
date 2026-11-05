package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.domain.exception.InvalidSubscriptionTransitionException;
import com.hyrrapp.modules.billing.domain.exception.PlanChangePaymentRequiredException;
import com.hyrrapp.modules.billing.domain.exception.PlanChangeValidationException;
import com.hyrrapp.modules.billing.domain.model.PlanPriceSnapshot;
import com.hyrrapp.modules.billing.domain.service.ProrationCalculator;
import com.hyrrapp.modules.billing.domain.service.SubscriptionTransitionPolicy;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService;
import com.hyrrapp.modules.billing.lifecycle.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationCommand;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationOutcome;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationResult;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationService;
import com.hyrrapp.modules.billing.service.BillingNotificationService;
import com.hyrrapp.modules.billing.service.PricingEngineService;
import com.hyrrapp.modules.billing.service.SubscriptionLifecycleService;
import com.hyrrapp.modules.billing.service.impl.SubscriptionPlanChangeServiceImpl;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.junit.jupiter.api.AfterEach;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 07: Unified Subscription Lifecycle & Plan Change Security Tests")
public class SubscriptionLifecyclePlanChangeIntegrationSecurityTest {

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private PlanChangeOperationRepository planChangeOperationRepository;

    @Mock
    private PaymentTransactionRepository paymentTransactionRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private BillingAuditLogRepository auditLogRepository;

    @Mock
    private PricingEngineService pricingEngineService;

    @Spy
    private ProrationCalculator prorationCalculator = new ProrationCalculator();

    @Mock
    private BillingAccountRepository billingAccountRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private PaymentVerificationService paymentVerificationService;

    @Mock
    private EntitlementProvisioningService entitlementProvisioningService;

    @Mock
    private BillingNotificationService notificationService;

    @Mock
    private SubscriptionCancellationRepository cancellationRepository;

    @Mock
    private SubscriptionLifecycleEventRepository eventRepository;

    @Mock
    private SubscriptionLifecycleService lifecycleService;

    private SubscriptionTransitionPolicy transitionPolicy;
    private BillingOwnershipGuard ownershipGuard;
    private SubscriptionPlanChangeServiceImpl planChangeService;
    private SubscriptionLifecycleManagerImpl lifecycleManager;

    private User testUser;
    private Authentication userAuth;

    private SubscriptionEntity activeSub;
    private SubscriptionPlanEntity currentPlan;
    private SubscriptionPlanEntity targetPlan;

    private final LocalDateTime now = LocalDateTime.of(2026, 11, 4, 12, 0);

    @BeforeEach
    void setUp() {
        transitionPolicy = new SubscriptionTransitionPolicy();

        ownershipGuard = new BillingOwnershipGuard(
                userRepository,
                companyMemberRepository,
                billingAccountRepository,
                subscriptionRepository,
                invoiceRepository,
                auditLogRepository
        );

        planChangeService = new SubscriptionPlanChangeServiceImpl(
                subscriptionRepository,
                planRepository,
                planChangeOperationRepository,
                paymentTransactionRepository,
                invoiceRepository,
                auditLogRepository,
                pricingEngineService,
                prorationCalculator,
                ownershipGuard
        );
        planChangeService.setPaymentVerificationService(paymentVerificationService);
        planChangeService.setEntitlementProvisioningService(entitlementProvisioningService);
        planChangeService.setNotificationService(notificationService);

        lifecycleManager = new SubscriptionLifecycleManagerImpl(
                subscriptionRepository,
                planRepository,
                lifecycleService,
                transitionPolicy,
                cancellationRepository,
                eventRepository
        );
        org.springframework.test.util.ReflectionTestUtils.setField(lifecycleManager, "entitlementProvisioningService", entitlementProvisioningService);
        org.springframework.test.util.ReflectionTestUtils.setField(lifecycleManager, "notificationService", notificationService);

        testUser = new User();
        testUser.setId(100L);
        testUser.setEmail("user100@hyrrapp.com");

        userAuth = new UsernamePasswordAuthenticationToken(
                testUser.getEmail(),
                "password",
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );

        when(userRepository.findByEmail(testUser.getEmail())).thenReturn(Optional.of(testUser));
        when(userRepository.findById(testUser.getId())).thenReturn(Optional.of(testUser));

        currentPlan = SubscriptionPlanEntity.builder()
                .id(1L)
                .name("Free Tier")
                .code("FREE")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .price(new BigDecimal("1.00"))
                .currency("INR")
                .billingInterval(BillingInterval.MONTHLY)
                .activeVersionId(1L)
                .build();

        targetPlan = SubscriptionPlanEntity.builder()
                .id(2L)
                .name("Pro Tier")
                .code("PRO")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .price(new BigDecimal("15.00"))
                .currency("INR")
                .billingInterval(BillingInterval.MONTHLY)
                .activeVersionId(1L)
                .build();

        activeSub = SubscriptionEntity.builder()
                .id(10L)
                .userId(100L)
                .billingAccountId(50L)
                .subscriberType(PlanAudience.INDIVIDUAL_USER)
                .planId(1L)
                .planVersionId(1L)
                .status(SubscriptionStatus.ACTIVE)
                .currentPrice(new BigDecimal("1.00"))
                .currency("INR")
                .billingInterval(BillingInterval.MONTHLY)
                .currentPeriodStart(now.minusDays(15))
                .currentPeriodEnd(now.plusDays(15))
                .nextBillingDate(now.plusDays(15))
                .autoRenew(true)
                .build();

        when(subscriptionRepository.findById(10L)).thenReturn(Optional.of(activeSub));
        when(subscriptionRepository.findByUserId(100L)).thenReturn(List.of(activeSub));
        when(planRepository.findById(1L)).thenReturn(Optional.of(currentPlan));
        when(planRepository.findById(2L)).thenReturn(Optional.of(targetPlan));
        SecurityContextHolder.getContext().setAuthentication(userAuth);

        when(pricingEngineService.resolvePrice(eq(2L), any(), eq("INR"), any()))
                .thenReturn(PlanPriceSnapshot.builder()
                        .planId(2L)
                        .planCode("PRO")
                        .money(com.hyrrapp.modules.billing.domain.model.Money.of(new BigDecimal("15.00"), "INR"))
                        .billingInterval(BillingInterval.MONTHLY)
                        .build());

        when(paymentTransactionRepository.save(any(PaymentTransactionEntity.class))).thenAnswer(inv -> {
            PaymentTransactionEntity tx = inv.getArgument(0);
            if (tx.getId() == null) tx.setId(777L);
            return tx;
        });

        when(invoiceRepository.save(any(InvoiceEntity.class))).thenAnswer(inv -> {
            InvoiceEntity i = inv.getArgument(0);
            if (i.getId() == null) i.setId(888L);
            return i;
        });

        when(planChangeOperationRepository.save(any(PlanChangeOperationEntity.class))).thenAnswer(inv -> {
            PlanChangeOperationEntity op = inv.getArgument(0);
            if (op.getId() == null) op.setId(999L);
            return op;
        });

        when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Nested
    @DisplayName("1. Immediate Upgrade Cryptographic Payment Verification Enforcement")
    class ImmediateUpgradeVerificationTests {

        @Test
        @DisplayName("Immediate upgrade requiring payment fails closed when providerPaymentId is missing")
        void testImmediateUpgradeMissingPaymentFailsClosed() {
            ConfirmPlanChangeRequest request = ConfirmPlanChangeRequest.builder()
                    .targetPlanId(2L)
                    .timing(PlanChangeTiming.IMMEDIATE)
                    .build();

            assertThrows(PlanChangePaymentRequiredException.class, () ->
                    planChangeService.confirmPlanChange(10L, request, userAuth)
            );

            verify(paymentTransactionRepository, never()).save(any());
            verify(entitlementProvisioningService, never()).onSubscriptionUpgradedOrDowngraded(any(), any(), any(), any());
        }

        @Test
        @DisplayName("Immediate upgrade fails closed when cryptographic payment verification fails")
        void testImmediateUpgradeInvalidPaymentVerificationFails() {
            ConfirmPlanChangeRequest request = ConfirmPlanChangeRequest.builder()
                    .targetPlanId(2L)
                    .timing(PlanChangeTiming.IMMEDIATE)
                    .providerOrderId("order_test_123")
                    .providerPaymentId("pay_unverified_456")
                    .providerSignature("invalid_sig_abc")
                    .build();

            when(paymentVerificationService.verifyPayment(any(PaymentVerificationCommand.class), any()))
                    .thenReturn(PaymentVerificationResult.builder()
                            .verified(false)
                            .outcome(PaymentVerificationOutcome.INVALID_SIGNATURE)
                            .discrepancyReason("HMAC-SHA256 signature verification failed")
                            .build());

            PlanChangeValidationException ex = assertThrows(PlanChangeValidationException.class, () ->
                    planChangeService.confirmPlanChange(10L, request, userAuth)
            );

            assertTrue(ex.getMessage().contains("Plan upgrade payment verification failed"));
            assertEquals(1L, activeSub.getPlanId()); // Plan unchanged!
            verify(entitlementProvisioningService, never()).onSubscriptionUpgradedOrDowngraded(any(), any(), any(), any());
        }

        @Test
        @DisplayName("Immediate upgrade succeeds upon verified payment and synchronizes entitlements")
        void testImmediateUpgradeVerifiedPaymentSucceedsAndSyncsEntitlements() {
            ConfirmPlanChangeRequest request = ConfirmPlanChangeRequest.builder()
                    .targetPlanId(2L)
                    .timing(PlanChangeTiming.IMMEDIATE)
                    .providerOrderId("order_test_123")
                    .providerPaymentId("pay_verified_456")
                    .providerSignature("valid_cryptographic_signature_abc")
                    .build();

            when(paymentVerificationService.verifyPayment(any(PaymentVerificationCommand.class), any()))
                    .thenReturn(PaymentVerificationResult.builder()
                            .verified(true)
                            .outcome(PaymentVerificationOutcome.VERIFIED_SUCCESS)
                            .providerOrderId("order_test_123")
                            .providerPaymentId("pay_verified_456")
                            .build());

            PlanChangeResultDto result = planChangeService.confirmPlanChange(10L, request, userAuth);

            assertNotNull(result);
            assertEquals(PlanChangeStatus.COMPLETED, result.getStatus());
            assertEquals(PlanChangeType.UPGRADE, result.getChangeType());
            assertEquals(PlanChangeTiming.IMMEDIATE, result.getChangeTiming());
            assertEquals(2L, activeSub.getPlanId()); // Upgraded to PRO!
            assertEquals(SubscriptionStatus.ACTIVE, activeSub.getStatus());

            // Verify entitlement sync called
            verify(entitlementProvisioningService).onSubscriptionUpgradedOrDowngraded(
                    eq(activeSub),
                    eq(2L),
                    eq(activeSub.getPlanVersionId()),
                    anyString()
            );

            // Verify notification sent
            verify(notificationService).sendSubscriptionUpdatedNotification(
                    eq(activeSub),
                    eq("Free Tier"),
                    eq("Pro Tier")
            );
        }
    }

    @Nested
    @DisplayName("2. Scheduled Plan Changes & Renewal Boundary Entitlement Synchronisation")
    class ScheduledPlanChangeTests {

        @Test
        @DisplayName("Scheduled plan change does not modify active plan immediately, persists pending fields")
        void testScheduledPlanChangeDoesNotAlterActivePlanImmediately() {
            ConfirmPlanChangeRequest request = ConfirmPlanChangeRequest.builder()
                    .targetPlanId(2L)
                    .timing(PlanChangeTiming.SCHEDULED_AT_RENEWAL)
                    .build();

            PlanChangeResultDto result = planChangeService.confirmPlanChange(10L, request, userAuth);

            assertNotNull(result);
            assertEquals(PlanChangeStatus.SCHEDULED, result.getStatus());
            assertEquals(1L, activeSub.getPlanId()); // Active plan is still FREE!
            assertEquals(2L, activeSub.getPendingPlanId()); // Pending plan is PRO
            assertNotNull(activeSub.getPendingPlanEffectiveDate());

            // Entitlements should NOT be modified upon scheduling
            verify(entitlementProvisioningService, never()).onSubscriptionUpgradedOrDowngraded(any(), any(), any(), any());
        }

        @Test
        @DisplayName("Applying scheduled plan change at renewal boundary updates plan and provisions entitlements")
        void testApplyScheduledPlanChangeAtRenewalBoundarySyncsEntitlements() {
            activeSub.setPendingPlanId(2L);
            activeSub.setPendingPlanVersionId(1L);
            activeSub.setPendingPlanEffectiveDate(now);
            activeSub.setPendingPlanChangeOperationId(501L);

            PlanChangeOperationEntity op = PlanChangeOperationEntity.builder()
                    .id(501L)
                    .operationKey("PCO-SCHED-123")
                    .subscriptionId(10L)
                    .targetPlanId(2L)
                    .status(PlanChangeStatus.SCHEDULED)
                    .build();
            when(planChangeOperationRepository.findById(501L)).thenReturn(Optional.of(op));

            PlanChangeResultDto result = planChangeService.applyScheduledPlanChange(10L);

            assertNotNull(result);
            assertEquals(PlanChangeStatus.COMPLETED, result.getStatus());
            assertEquals(2L, activeSub.getPlanId()); // Plan updated to target!
            assertNull(activeSub.getPendingPlanId()); // Pending fields cleared
            assertNull(activeSub.getPendingPlanEffectiveDate());

            // Verify entitlements updated
            verify(entitlementProvisioningService).onSubscriptionUpgradedOrDowngraded(
                    eq(activeSub),
                    eq(2L),
                    eq(1L),
                    eq("PCO-SCHED-123")
            );

            // Verify notification sent
            verify(notificationService).sendSubscriptionUpdatedNotification(
                    eq(activeSub),
                    eq("Free Tier"),
                    eq("Pro Tier")
            );
        }
    }

    @Nested
    @DisplayName("3. Terminal States & Cancellation State Machine Enforcements")
    class LifecycleTransitionAndTerminalStateTests {

        @Test
        @DisplayName("Terminal state CANCELED cannot be canceled again or transitioned; admin cancel throws InvalidSubscriptionTransitionException and customer cancel fails")
        void testTerminalCanceledSubscriptionRejectsTransitions() {
            activeSub.setStatus(SubscriptionStatus.CANCELED);

            CancellationRequestDto req = new CancellationRequestDto(true, "Try again", null, null);

            // Admin transition assertion: state machine rejects transition from CANCELED
            assertThrows(InvalidSubscriptionTransitionException.class, () ->
                    lifecycleManager.adminCancel(10L, req, "admin@hyrrapp.com")
            );

            // Customer cancellation rejects with InvalidSubscriptionTransitionException
            assertThrows(InvalidSubscriptionTransitionException.class, () ->
                    lifecycleManager.requestCustomerCancellation(100L, false, req, testUser.getEmail())
            );
        }

        @Test
        @DisplayName("Terminal state EXPIRED or PAST_DUE cannot be resumed without clear payment")
        void testTerminalExpiredSubscriptionRejectsCancellationAndResumption() {
            // Expired subscription cannot be resumed
            activeSub.setStatus(SubscriptionStatus.EXPIRED);
            IllegalStateException expiredEx = assertThrows(IllegalStateException.class, () ->
                    lifecycleManager.resumeCustomerSubscription(100L, false, testUser.getEmail())
            );
            assertTrue(expiredEx.getMessage().contains("cannot be directly resumed"));

            // Past-due subscription requires payment recovery
            activeSub.setStatus(SubscriptionStatus.PAST_DUE);
            IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                    lifecycleManager.resumeCustomerSubscription(100L, false, testUser.getEmail())
            );
            assertTrue(ex.getMessage().contains("Subscription requires payment recovery"));
        }

        @Test
        @DisplayName("Reversing scheduled cancellation restores ACTIVE status and reactivates entitlements")
        void testReverseScheduledCancellationRestoresActiveAndEntitlements() {
            activeSub.setStatus(SubscriptionStatus.CANCEL_SCHEDULED);
            activeSub.setAutoRenew(false);
            activeSub.setScheduledCancellationAt(now.plusDays(10));

            SubscriptionCancellationEntity scheduledCancellation = SubscriptionCancellationEntity.builder()
                    .id(301L)
                    .subscriptionId(10L)
                    .status(CancellationStatus.SCHEDULED)
                    .build();
            when(cancellationRepository.findFirstBySubscriptionIdAndStatusOrderByCreatedAtDesc(10L, CancellationStatus.SCHEDULED))
                    .thenReturn(Optional.of(scheduledCancellation));

            CancellationReversalResponseDto response = lifecycleManager.reverseCustomerCancellation(100L, false, testUser.getEmail());

            assertNotNull(response);
            assertEquals(SubscriptionStatus.ACTIVE, activeSub.getStatus());
            assertTrue(activeSub.getAutoRenew());
            assertNull(activeSub.getScheduledCancellationAt());
            assertEquals(CancellationStatus.REVOKED, scheduledCancellation.getStatus());

            // Verify active entitlements re-activated
            verify(entitlementProvisioningService).onSubscriptionActivated(eq(activeSub), eq("CANCELLATION_REVOKED"));
        }

        @Test
        @DisplayName("Background sweep processes due scheduled cancellations and asserts state machine transition")
        void testScheduledCancellationSweepTransitionsToCanceledAndRevokesEntitlements() {
            activeSub.setStatus(SubscriptionStatus.CANCEL_SCHEDULED);
            activeSub.setScheduledCancellationAt(now.minusHours(1));

            when(subscriptionRepository.findDueScheduledCancellations(any())).thenReturn(List.of(activeSub));

            int processed = lifecycleManager.processDueScheduledCancellations(now);

            assertEquals(1, processed);
            assertEquals(SubscriptionStatus.CANCELED, activeSub.getStatus());
            assertFalse(activeSub.getAutoRenew());

            // Verify entitlements revoked immediately
            verify(entitlementProvisioningService).onSubscriptionCancelled(eq(activeSub), eq(true));
        }
    }
}

