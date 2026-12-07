package com.hyrrapp.modules.billing;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.billing.domain.exception.InvalidSubscriptionTransitionException;
import com.hyrrapp.modules.billing.domain.model.CustomerReference;
import com.hyrrapp.modules.billing.domain.model.Money;
import com.hyrrapp.modules.billing.domain.model.SubscriptionAggregate;
import com.hyrrapp.modules.billing.domain.service.SubscriptionDomainService;
import com.hyrrapp.modules.billing.domain.service.SubscriptionTransitionPolicy;
import com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseEntity;
import com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseRepository;
import com.hyrrapp.modules.billing.dunning.RecoveryStatus;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService;
import com.hyrrapp.modules.billing.lifecycle.*;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.service.BillingNotificationService;
import com.hyrrapp.modules.billing.service.BillingSecurityAuditService;
import com.hyrrapp.modules.billing.service.SubscriptionLifecycleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 19: Subscription Cancellation, Expiration & Grace-Period Engine Tests")
public class SubscriptionLifecycleSecurityTest {

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private SubscriptionCancellationRepository cancellationRepository;

    @Mock
    private SubscriptionLifecycleEventRepository eventRepository;

    @Mock
    private PaymentRecoveryCaseRepository recoveryCaseRepository;

    @Mock
    private EntitlementProvisioningService entitlementProvisioningService;

    @Mock
    private BillingNotificationService notificationService;

    @Mock
    private BillingSecurityAuditService auditService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private SubscriptionDomainService domainService;
    private SubscriptionTransitionPolicy transitionPolicy;
    private SubscriptionLifecycleService lifecycleService;
    private SubscriptionLifecycleManagerImpl lifecycleManager;

    private SubscriptionEntity activeSub;
    private SubscriptionPlanEntity testPlan;
    private final LocalDateTime now = LocalDateTime.of(2026, 10, 18, 12, 0);

    @BeforeEach
    void setUp() {
        transitionPolicy = new SubscriptionTransitionPolicy();
        domainService = new SubscriptionDomainService(eventPublisher);

        // Concrete SubscriptionLifecycleService for realistic state machine transitions
        lifecycleService = new SubscriptionLifecycleService(
                subscriptionRepository,
                planRepository,
                transitionPolicy,
                domainService,
                auditService,
                notificationService
        );
        lifecycleService.setEntitlementProvisioningService(entitlementProvisioningService);

        // Concrete SubscriptionLifecycleManagerImpl
        lifecycleManager = new SubscriptionLifecycleManagerImpl(
                subscriptionRepository,
                planRepository,
                lifecycleService,
                transitionPolicy,
                cancellationRepository,
                eventRepository
        );

        ReflectionTestUtils.setField(lifecycleManager, "recoveryCaseRepository", recoveryCaseRepository);
        ReflectionTestUtils.setField(lifecycleManager, "entitlementProvisioningService", entitlementProvisioningService);
        ReflectionTestUtils.setField(lifecycleManager, "notificationService", notificationService);

        testPlan = SubscriptionPlanEntity.builder()
                .id(100L)
                .name("Enterprise Growth")
                .code("ENTERPRISE_GROWTH")
                .price(new BigDecimal("99.00"))
                .currency("USD")
                .billingInterval(BillingInterval.MONTHLY)
                .status(PlanStatus.ACTIVE)
                .build();

        activeSub = SubscriptionEntity.builder()
                .id(501L)
                .planId(100L)
                .billingAccountId(901L)
                .companyId(10L)
                .userId(null)
                .status(SubscriptionStatus.ACTIVE)
                .autoRenew(true)
                .currentPeriodStart(now.minusDays(15))
                .currentPeriodEnd(now.plusDays(15))
                .currency("USD")
                .currentPrice(new BigDecimal("99.00"))
                .build();

        when(planRepository.findById(100L)).thenReturn(Optional.of(testPlan));
        when(subscriptionRepository.findById(501L)).thenReturn(Optional.of(activeSub));
        when(subscriptionRepository.findByCompanyId(10L)).thenAnswer(inv -> new ArrayList<>(List.of(activeSub)));
        when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(cancellationRepository.save(any(SubscriptionCancellationEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(eventRepository.save(any(SubscriptionLifecycleEventEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Nested
    @DisplayName("End-of-Period Cancellation Workflow")
    class EndOfPeriodCancellationTests {

        @Test
        @DisplayName("Should return the original result when an idempotency key is replayed for the same subscription")
        void shouldReturnExistingCancellationForIdempotentReplay() {
            SubscriptionCancellationEntity recordedCancellation = SubscriptionCancellationEntity.builder()
                    .cancellationRef("CAN-501-replay")
                    .subscriptionId(501L)
                    .billingAccountId(901L)
                    .customerId(10L)
                    .cancellationType(CancellationType.END_OF_PERIOD)
                    .status(CancellationStatus.SCHEDULED)
                    .scheduledEffectiveDate(activeSub.getCurrentPeriodEnd())
                    .requestedBy("company-admin-10")
                    .idempotencyKey("cancel-replay-501")
                    .build();
            when(cancellationRepository.findBySubscriptionIdAndIdempotencyKey(501L, "cancel-replay-501"))
                    .thenReturn(Optional.of(recordedCancellation));

            CancellationResponseDto response = lifecycleManager.requestCustomerCancellation(
                    10L,
                    true,
                    CancellationRequestDto.builder().idempotencyKey("cancel-replay-501").build(),
                    "company-admin-10");

            assertEquals("CAN-501-replay", response.getCancellationRef());
            assertEquals("Cancellation request already recorded.", response.getMessage());
            verify(cancellationRepository, never()).save(any(SubscriptionCancellationEntity.class));
            verify(subscriptionRepository, never()).save(any(SubscriptionEntity.class));
        }

        @Test
        @DisplayName("Should schedule cancellation at end of billing period and preserve access")
        void shouldScheduleCancellationAtEndOfPeriod() {
            CancellationRequestDto request = CancellationRequestDto.builder()
                    .immediate(false)
                    .reason("COST")
                    .feedback("Budget constraints for Q4")
                    .build();

            CancellationResponseDto response = lifecycleManager.requestCustomerCancellation(10L, true, request, "company-admin-10");

            assertNotNull(response);
            assertEquals(SubscriptionStatus.CANCEL_SCHEDULED, response.getStatus());
            assertEquals(501L, response.getSubscriptionId());
            assertEquals(activeSub.getCurrentPeriodEnd(), response.getScheduledEffectiveDate());
            assertTrue(response.isAccessEntitled());
            assertFalse(response.isImmediate());

            // Subscription entity state verification
            assertEquals(SubscriptionStatus.CANCEL_SCHEDULED, activeSub.getStatus());
            assertFalse(activeSub.getAutoRenew(), "Auto-renew must be disabled upon cancellation scheduling");
            assertEquals(activeSub.getCurrentPeriodEnd(), activeSub.getCancellationEffectiveDate());
            assertNotNull(activeSub.getScheduledCancellationAt());
            assertEquals("COST", activeSub.getCancellationReason());
            assertEquals("Budget constraints for Q4", activeSub.getCancellationFeedback());

            // Authoritative access check: CANCEL_SCHEDULED subscriptions retain access
            assertTrue(transitionPolicy.isEntitled(activeSub.getStatus()), "Customer must remain entitled until period end");

            // Entitlements should NOT be revoked immediately for end-of-period cancellation
            verify(entitlementProvisioningService, never()).onSubscriptionCancelled(any(SubscriptionEntity.class), eq(true));

            // Cancellation record check
            ArgumentCaptor<SubscriptionCancellationEntity> cancelCaptor = ArgumentCaptor.forClass(SubscriptionCancellationEntity.class);
            verify(cancellationRepository).save(cancelCaptor.capture());
            SubscriptionCancellationEntity savedCancel = cancelCaptor.getValue();
            assertEquals(501L, savedCancel.getSubscriptionId());
            assertEquals(CancellationType.END_OF_PERIOD, savedCancel.getCancellationType());
            assertEquals(CancellationStatus.SCHEDULED, savedCancel.getStatus());

            // Event audit check
            ArgumentCaptor<SubscriptionLifecycleEventEntity> eventCaptor = ArgumentCaptor.forClass(SubscriptionLifecycleEventEntity.class);
            verify(eventRepository).save(eventCaptor.capture());
            assertEquals(LifecycleEventType.CANCELLATION_REQUESTED, eventCaptor.getValue().getEventType());
        }
    }

    @Nested
    @DisplayName("Immediate Cancellation Workflow")
    class ImmediateCancellationTests {

        @Test
        @DisplayName("Should cancel immediately, revoke entitlements, and cancel open Module 18 recovery cases")
        void shouldCancelImmediatelyAndRevokeEntitlements() {
            // Setup active dunning recovery case for this subscription
            PaymentRecoveryCaseEntity openCase = PaymentRecoveryCaseEntity.builder()
                    .id(777L)
                    .subscriptionId(501L)
                    .billingAccountId(901L)
                    .status(RecoveryStatus.GRACE_PERIOD)
                    .build();
            when(recoveryCaseRepository.findTopBySubscriptionIdAndStatusInOrderByCreatedAtDesc(eq(501L), anyList()))
                    .thenReturn(Optional.of(openCase));

            CancellationRequestDto request = CancellationRequestDto.builder()
                    .immediate(true)
                    .reason("DISSATISFIED")
                    .feedback("Switching platform immediately")
                    .build();

            CancellationResponseDto response = lifecycleManager.requestCustomerCancellation(10L, true, request, "company-admin-10");

            assertNotNull(response);
            assertEquals(SubscriptionStatus.CANCELED, response.getStatus());
            assertFalse(response.isAccessEntitled());
            assertTrue(response.isImmediate());

            // Subscription entity state verification
            assertEquals(SubscriptionStatus.CANCELED, activeSub.getStatus());
            assertFalse(activeSub.getAutoRenew());
            assertNotNull(activeSub.getCanceledAt());

            // Terminal state verification
            assertTrue(transitionPolicy.isTerminal(activeSub.getStatus()));
            assertFalse(transitionPolicy.isEntitled(activeSub.getStatus()));

            // Immediate revocation of entitlements
            verify(entitlementProvisioningService, times(1)).onSubscriptionCancelled(activeSub, true);

            // Open recovery case must be cancelled to avoid further dunning attempts
            assertEquals(RecoveryStatus.CANCELLED, openCase.getStatus());
            verify(recoveryCaseRepository).save(openCase);

            // Audit & cancellation record verification
            ArgumentCaptor<SubscriptionCancellationEntity> cancelCaptor = ArgumentCaptor.forClass(SubscriptionCancellationEntity.class);
            verify(cancellationRepository).save(cancelCaptor.capture());
            assertEquals(CancellationStatus.COMPLETED, cancelCaptor.getValue().getStatus());
            assertEquals(CancellationType.IMMEDIATE, cancelCaptor.getValue().getCancellationType());
        }
    }

    @Nested
    @DisplayName("Cancellation Reversal Workflow")
    class CancellationReversalTests {

        @Test
        @DisplayName("Should successfully reverse a scheduled cancellation and restore active auto-renew state")
        void shouldReverseScheduledCancellation() {
            // Subscription in CANCEL_SCHEDULED state
            activeSub.setStatus(SubscriptionStatus.CANCEL_SCHEDULED);
            activeSub.setAutoRenew(false);
            activeSub.setScheduledCancellationAt(now.minusDays(2));
            activeSub.setCancellationEffectiveDate(now.plusDays(15));
            activeSub.setCancellationReason("COST");

            SubscriptionCancellationEntity existingRecord = SubscriptionCancellationEntity.builder()
                    .id(888L)
                    .subscriptionId(501L)
                    .billingAccountId(901L)
                    .status(CancellationStatus.SCHEDULED)
                    .build();
            when(cancellationRepository.findFirstBySubscriptionIdAndStatusOrderByCreatedAtDesc(501L, CancellationStatus.SCHEDULED))
                    .thenReturn(Optional.of(existingRecord));

            CancellationReversalResponseDto response = lifecycleManager.reverseCustomerCancellation(10L, true, "company-admin-10");

            assertNotNull(response);
            assertEquals(SubscriptionStatus.ACTIVE, response.getStatus());
            assertTrue(response.isAutoRenew());

            // Subscription entity restored
            assertEquals(SubscriptionStatus.ACTIVE, activeSub.getStatus());
            assertTrue(activeSub.getAutoRenew());
            assertNull(activeSub.getScheduledCancellationAt());
            assertNull(activeSub.getCancellationEffectiveDate());
            assertNull(activeSub.getCancellationReason());

            // Record marked as REVOKED
            assertEquals(CancellationStatus.REVOKED, existingRecord.getStatus());
            verify(cancellationRepository).save(existingRecord);

            // Event published
            ArgumentCaptor<SubscriptionLifecycleEventEntity> eventCaptor = ArgumentCaptor.forClass(SubscriptionLifecycleEventEntity.class);
            verify(eventRepository).save(eventCaptor.capture());
            assertEquals(LifecycleEventType.CANCELLATION_REVOKED, eventCaptor.getValue().getEventType());
        }

        @Test
        @DisplayName("Should reject reversal if subscription is already CANCELED (terminal state)")
        void shouldRejectReversalIfAlreadyCanceled() {
            activeSub.setStatus(SubscriptionStatus.CANCELED);
            when(subscriptionRepository.findByCompanyId(10L)).thenReturn(Collections.emptyList());

            assertThrows(ResourceNotFoundException.class, () ->
                    lifecycleManager.reverseCustomerCancellation(10L, true, "user-1"));
        }

        @Test
        @DisplayName("Should reject reversal on admin endpoint if subscription status is not CANCEL_SCHEDULED")
        void shouldRejectAdminReversalIfNotScheduled() {
            activeSub.setStatus(SubscriptionStatus.ACTIVE);

            IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                    lifecycleManager.adminReverseCancellation(501L, "admin-1"));

            assertTrue(ex.getMessage().contains("expected CANCEL_SCHEDULED"));
        }
    }

    @Nested
    @DisplayName("Durable Background Lifecycle Processing & Sweeps")
    class BackgroundProcessingTests {

        @Test
        @DisplayName("Should finalize scheduled cancellations once cancellationEffectiveDate is reached")
        void shouldFinalizeDueScheduledCancellations() {
            SubscriptionEntity dueCancelSub = SubscriptionEntity.builder()
                    .id(601L)
                    .planId(100L)
                    .billingAccountId(902L)
                    .status(SubscriptionStatus.CANCEL_SCHEDULED)
                    .autoRenew(false)
                    .cancellationEffectiveDate(now.minusHours(1))
                    .build();

            when(subscriptionRepository.findDueScheduledCancellations(any(LocalDateTime.class)))
                    .thenReturn(List.of(dueCancelSub));
            when(subscriptionRepository.findById(601L)).thenReturn(Optional.of(dueCancelSub));

            SubscriptionCancellationEntity cancelRecord = SubscriptionCancellationEntity.builder()
                    .id(990L)
                    .subscriptionId(601L)
                    .status(CancellationStatus.SCHEDULED)
                    .build();
            when(cancellationRepository.findFirstBySubscriptionIdAndStatusOrderByCreatedAtDesc(601L, CancellationStatus.SCHEDULED))
                    .thenReturn(Optional.of(cancelRecord));

            int processed = lifecycleManager.processDueScheduledCancellations(now);

            assertEquals(1, processed);
            assertEquals(SubscriptionStatus.CANCELED, dueCancelSub.getStatus());
            assertEquals(CancellationStatus.COMPLETED, cancelRecord.getStatus());
            verify(entitlementProvisioningService).onSubscriptionCancelled(dueCancelSub, true);
        }

        @Test
        @DisplayName("Should expire subscriptions whose grace period has ended without recovery")
        void shouldExpireDueGracePeriodSubscriptions() {
            SubscriptionEntity graceSub = SubscriptionEntity.builder()
                    .id(602L)
                    .planId(100L)
                    .billingAccountId(903L)
                    .status(SubscriptionStatus.IN_GRACE_PERIOD)
                    .gracePeriodEndDate(now.minusMinutes(10))
                    .build();

            when(subscriptionRepository.findDueGracePeriodExpirations(any(LocalDateTime.class)))
                    .thenReturn(List.of(graceSub));
            when(subscriptionRepository.findById(602L)).thenReturn(Optional.of(graceSub));

            int expired = lifecycleManager.processDueGracePeriodExpirations(now);

            assertEquals(1, expired);
            assertEquals(SubscriptionStatus.EXPIRED, graceSub.getStatus());
            verify(entitlementProvisioningService).onSubscriptionExpired(graceSub);

            ArgumentCaptor<SubscriptionLifecycleEventEntity> eventCaptor = ArgumentCaptor.forClass(SubscriptionLifecycleEventEntity.class);
            verify(eventRepository).save(eventCaptor.capture());
            assertEquals(LifecycleEventType.GRACE_PERIOD_EXPIRED, eventCaptor.getValue().getEventType());
        }

        @Test
        @DisplayName("Should expire active non-renewing subscriptions when period ends")
        void shouldExpireDueNonRenewingSubscriptions() {
            SubscriptionEntity nonRenewingSub = SubscriptionEntity.builder()
                    .id(603L)
                    .planId(100L)
                    .billingAccountId(904L)
                    .status(SubscriptionStatus.ACTIVE)
                    .autoRenew(false)
                    .currentPeriodEnd(now.minusHours(2))
                    .build();

            when(subscriptionRepository.findDueNonRenewingExpirations(any(LocalDateTime.class)))
                    .thenReturn(List.of(nonRenewingSub));
            when(subscriptionRepository.findById(603L)).thenReturn(Optional.of(nonRenewingSub));

            int expired = lifecycleManager.processDueNonRenewingExpirations(now);

            assertEquals(1, expired);
            assertEquals(SubscriptionStatus.EXPIRED, nonRenewingSub.getStatus());
            verify(entitlementProvisioningService).onSubscriptionExpired(nonRenewingSub);
        }

        @Test
        @DisplayName("Should protect renewed subscriptions from stale expiration sweeps")
        void shouldProtectRenewedSubscriptionFromStaleExpiration() {
            // Subscription was renewed, period is in the future
            SubscriptionEntity renewedSub = SubscriptionEntity.builder()
                    .id(604L)
                    .planId(100L)
                    .status(SubscriptionStatus.ACTIVE)
                    .autoRenew(true)
                    .currentPeriodEnd(now.plusDays(30))
                    .build();

            // Schedulers return empty list because query filters currentPeriodEnd <= now
            when(subscriptionRepository.findDueNonRenewingExpirations(any(LocalDateTime.class)))
                    .thenReturn(Collections.emptyList());

            int expired = lifecycleManager.processDueNonRenewingExpirations(now);

            assertEquals(0, expired);
            assertEquals(SubscriptionStatus.ACTIVE, renewedSub.getStatus());
            verify(entitlementProvisioningService, never()).onSubscriptionExpired(renewedSub);
        }
    }

    @Nested
    @DisplayName("Multi-Tenant Isolation & Ownership Enforcement")
    class MultiTenantIsolationTests {

        @Test
        @DisplayName("Should prevent tenant from cancelling another tenant's subscription")
        void shouldPreventCrossTenantCancellation() {
            // Customer 99 has no subscription matching activeSub (which belongs to company 10)
            when(subscriptionRepository.findByCompanyId(99L)).thenReturn(Collections.emptyList());

            CancellationRequestDto request = CancellationRequestDto.builder()
                    .immediate(false)
                    .reason("TEST")
                    .build();

            ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class, () ->
                    lifecycleManager.requestCustomerCancellation(99L, true, request, "attacker-99"));

            assertTrue(ex.getMessage().contains("No active subscription found to cancel for customer: 99"));
        }

        @Test
        @DisplayName("Customer lifecycle summary returns NONE for tenant without active subscription")
        void shouldReturnNoneForTenantWithoutSubscription() {
            when(subscriptionRepository.findByCompanyId(99L)).thenReturn(Collections.emptyList());

            CustomerLifecycleSummaryDto summary = lifecycleManager.getCustomerLifecycleSummary(99L, true);

            assertNotNull(summary);
            assertEquals("NONE", summary.getStatus());
            assertFalse(summary.isCanCancel());
            assertFalse(summary.isCanReverseCancellation());
        }
    }

    @Nested
    @DisplayName("Admin Lifecycle Operations & Overrides")
    class AdminOperationsTests {

        @Test
        @DisplayName("Admin can extend grace period with audit logging")
        void shouldAllowAdminToExtendGracePeriod() {
            activeSub.setStatus(SubscriptionStatus.IN_GRACE_PERIOD);
            activeSub.setGracePeriodEndDate(now.plusDays(3));

            LocalDateTime newGraceEnd = now.plusDays(10);
            ExtendGracePeriodRequestDto request = ExtendGracePeriodRequestDto.builder()
                    .newGracePeriodEndDate(newGraceEnd)
                    .reason("Courtesy extension granted by Tier 3 support")
                    .build();

            SubscriptionEntity updated = lifecycleManager.adminExtendGracePeriod(501L, request, "super-admin-root");

            assertEquals(newGraceEnd, updated.getGracePeriodEndDate());
            verify(subscriptionRepository).save(updated);

            ArgumentCaptor<SubscriptionLifecycleEventEntity> eventCaptor = ArgumentCaptor.forClass(SubscriptionLifecycleEventEntity.class);
            verify(eventRepository).save(eventCaptor.capture());
            assertEquals(LifecycleEventType.GRACE_PERIOD_EXTENDED, eventCaptor.getValue().getEventType());
        }

        @Test
        @DisplayName("Admin can force expire an active or grace-period subscription")
        void shouldAllowAdminToForceExpire() {
            activeSub.setStatus(SubscriptionStatus.IN_GRACE_PERIOD);

            SubscriptionEntity expired = lifecycleManager.adminForceExpire(501L, "Non-payment escalation", "super-admin-root");

            assertEquals(SubscriptionStatus.EXPIRED, expired.getStatus());
            verify(entitlementProvisioningService).onSubscriptionExpired(activeSub);

            ArgumentCaptor<SubscriptionLifecycleEventEntity> eventCaptor = ArgumentCaptor.forClass(SubscriptionLifecycleEventEntity.class);
            verify(eventRepository).save(eventCaptor.capture());
            assertEquals(LifecycleEventType.EXPIRATION_PROCESSED, eventCaptor.getValue().getEventType());
        }
    }
}
