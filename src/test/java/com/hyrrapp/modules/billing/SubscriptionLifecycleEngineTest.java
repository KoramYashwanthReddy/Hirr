package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.billing.domain.event.SubscriptionActivatedEvent;
import com.hyrrapp.modules.billing.domain.event.SubscriptionCanceledEvent;
import com.hyrrapp.modules.billing.domain.event.SubscriptionRenewedEvent;
import com.hyrrapp.modules.billing.domain.exception.InvalidSubscriptionTransitionException;
import com.hyrrapp.modules.billing.domain.model.CustomerReference;
import com.hyrrapp.modules.billing.domain.model.Money;
import com.hyrrapp.modules.billing.domain.model.SubscriptionAggregate;
import com.hyrrapp.modules.billing.domain.service.SubscriptionDomainService;
import com.hyrrapp.modules.billing.domain.service.SubscriptionTransitionPolicy;
import com.hyrrapp.modules.billing.dto.SubscriptionLifecycleStatusDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.service.BillingNotificationService;
import com.hyrrapp.modules.billing.service.BillingSecurityAuditService;
import com.hyrrapp.modules.billing.service.SubscriptionLifecycleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 03: Subscription Lifecycle Engine Service Tests")
class SubscriptionLifecycleEngineTest {

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private BillingSecurityAuditService auditService;

    @Mock
    private BillingNotificationService notificationService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private SubscriptionTransitionPolicy transitionPolicy;
    private SubscriptionDomainService domainService;
    private SubscriptionLifecycleService lifecycleService;

    private SubscriptionEntity activeEntity;
    private SubscriptionPlanEntity samplePlan;

    private final LocalDateTime now = LocalDateTime.of(2026, 1, 1, 10, 0);

    @BeforeEach
    void setUp() {
        transitionPolicy = new SubscriptionTransitionPolicy();
        domainService = new SubscriptionDomainService(eventPublisher);

        lifecycleService = new SubscriptionLifecycleService(
                subscriptionRepository,
                planRepository,
                transitionPolicy,
                domainService,
                auditService,
                notificationService
        );

        samplePlan = SubscriptionPlanEntity.builder()
                .id(1L)
                .code("GROWTH_MONTHLY")
                .name("Growth Monthly")
                .audience(PlanAudience.COMPANY)
                .billingInterval(BillingInterval.MONTHLY)
                .price(BigDecimal.valueOf(4999))
                .currency("INR")
                .build();

        activeEntity = SubscriptionEntity.builder()
                .id(101L)
                .companyId(501L)
                .planId(1L)
                .subscriberType(PlanAudience.COMPANY)
                .status(SubscriptionStatus.ACTIVE)
                .billingInterval(BillingInterval.MONTHLY)
                .currentPrice(BigDecimal.valueOf(4999))
                .currency("INR")
                .startDate(now)
                .renewalDate(now)
                .nextBillingDate(now.plusMonths(1))
                .autoRenew(true)
                .paymentStatus("PAID")
                .retryCount(0)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    @Test
    @DisplayName("Lifecycle Query: getLifecycleStatus returns authoritative status DTO")
    void testGetLifecycleStatus() {
        when(subscriptionRepository.findById(101L)).thenReturn(Optional.of(activeEntity));

        SubscriptionLifecycleStatusDto dto = lifecycleService.getLifecycleStatus(101L);

        assertNotNull(dto);
        assertEquals(101L, dto.getSubscriptionId());
        assertEquals(SubscriptionStatus.ACTIVE, dto.getStatus());
        assertTrue(dto.isEntitled());
        assertTrue(dto.isBillable());
        assertFalse(dto.isTerminal());
        assertTrue(dto.getPermittedNextStates().contains(SubscriptionStatus.CANCEL_SCHEDULED));
        assertTrue(dto.getPermittedNextStates().contains(SubscriptionStatus.CANCELED));
    }

    @Test
    @DisplayName("Activation: Transitions INCOMPLETE subscription to ACTIVE and resets retry state")
    void testActivateSubscription() {
        activeEntity.setStatus(SubscriptionStatus.INCOMPLETE);
        activeEntity.setPaymentStatus("PENDING");
        activeEntity.setRetryCount(2);

        when(subscriptionRepository.findById(101L)).thenReturn(Optional.of(activeEntity));
        when(planRepository.findById(1L)).thenReturn(Optional.of(samplePlan));
        when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(i -> i.getArgument(0));

        SubscriptionEntity activated = lifecycleService.activate(101L, "admin@hyrrapp.com");

        assertEquals(SubscriptionStatus.ACTIVE, activated.getStatus());
        assertEquals("PAID", activated.getPaymentStatus());
        assertEquals(0, activated.getRetryCount());
        assertNull(activated.getGracePeriodEndDate());

        verify(eventPublisher, atLeastOnce()).publishEvent(any(SubscriptionActivatedEvent.class));
        verify(notificationService).sendSubscriptionActivatedNotification(activated);
        verify(auditService).recordAuditEvent(eq("admin@hyrrapp.com"), any(), eq("ACTIVATE_SUBSCRIPTION"),
                eq("Subscription"), eq("101"), eq("SUCCESS"), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Cancellation: Immediate cancellation transitions to CANCELED and sets timestamps")
    void testImmediateCancellation() {
        when(subscriptionRepository.findById(101L)).thenReturn(Optional.of(activeEntity));
        when(planRepository.findById(1L)).thenReturn(Optional.of(samplePlan));
        when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(i -> i.getArgument(0));

        SubscriptionEntity canceled = lifecycleService.cancel(101L, "Company closing down", true, "admin@hyrrapp.com");

        assertEquals(SubscriptionStatus.CANCELED, canceled.getStatus());
        assertNotNull(canceled.getCanceledAt());
        assertEquals("Company closing down", canceled.getCancellationReason());
        assertFalse(canceled.getAutoRenew());

        verify(eventPublisher, atLeastOnce()).publishEvent(any(SubscriptionCanceledEvent.class));
        verify(notificationService).sendCancellationCompletedNotification(canceled, "Company closing down");
    }

    @Test
    @DisplayName("Cancellation: Scheduled cancellation transitions to CANCEL_SCHEDULED keeping entitlement")
    void testScheduledCancellation() {
        when(subscriptionRepository.findById(101L)).thenReturn(Optional.of(activeEntity));
        when(planRepository.findById(1L)).thenReturn(Optional.of(samplePlan));
        when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(i -> i.getArgument(0));

        SubscriptionEntity scheduled = lifecycleService.cancel(101L, "Canceling at period end", false, "admin@hyrrapp.com");

        assertEquals(SubscriptionStatus.CANCEL_SCHEDULED, scheduled.getStatus());
        assertNotNull(scheduled.getCanceledAt());
        assertEquals("Canceling at period end", scheduled.getCancellationReason());
        assertFalse(scheduled.getAutoRenew());

        verify(eventPublisher, atLeastOnce()).publishEvent(any(SubscriptionCanceledEvent.class));
        verify(notificationService).sendCancellationScheduledNotification(scheduled, "Canceling at period end");
    }

    @Test
    @DisplayName("Revoke Cancellation: Restores CANCEL_SCHEDULED subscription back to ACTIVE")
    void testRevokeScheduledCancellation() {
        activeEntity.setStatus(SubscriptionStatus.CANCEL_SCHEDULED);
        activeEntity.setAutoRenew(false);
        activeEntity.setCanceledAt(now);
        activeEntity.setCancellationReason("Change of mind");

        when(subscriptionRepository.findById(101L)).thenReturn(Optional.of(activeEntity));
        when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(i -> i.getArgument(0));

        SubscriptionEntity restored = lifecycleService.revokeCancellation(101L, "user@company.com");

        assertEquals(SubscriptionStatus.ACTIVE, restored.getStatus());
        assertTrue(restored.getAutoRenew());
        assertNull(restored.getCanceledAt());
        assertNull(restored.getCancellationReason());

        verify(auditService).recordAuditEvent(eq("user@company.com"), any(), eq("REVOKE_SCHEDULED_CANCELLATION"),
                eq("Subscription"), eq("101"), eq("SUCCESS"), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Renewal: Advances billing dates, updates price, and emits event")
    void testRenewSubscription() {
        when(subscriptionRepository.findById(101L)).thenReturn(Optional.of(activeEntity));
        when(planRepository.findById(1L)).thenReturn(Optional.of(samplePlan));
        when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(i -> i.getArgument(0));

        LocalDateTime nextEnd = activeEntity.getNextBillingDate().plusMonths(1);
        SubscriptionEntity renewed = lifecycleService.renew(101L, nextEnd, BigDecimal.valueOf(5499), "system-renewal");

        assertEquals(SubscriptionStatus.ACTIVE, renewed.getStatus());
        assertEquals(BigDecimal.valueOf(5499).setScale(2), renewed.getCurrentPrice());
        assertEquals(nextEnd, renewed.getNextBillingDate());
        assertEquals(0, renewed.getRetryCount());

        verify(eventPublisher, atLeastOnce()).publishEvent(any(SubscriptionRenewedEvent.class));
    }

    @Test
    @DisplayName("Payment Failure: Transitions to IN_GRACE_PERIOD within retry limit")
    void testPaymentFailureWithinGrace() {
        when(subscriptionRepository.findById(101L)).thenReturn(Optional.of(activeEntity));
        when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(i -> i.getArgument(0));

        SubscriptionEntity graceSub = lifecycleService.handlePaymentFailure(101L, "Insufficient funds", 7, 3, "SYSTEM_SCHEDULER");

        assertEquals(SubscriptionStatus.IN_GRACE_PERIOD, graceSub.getStatus());
        assertEquals("FAILED_RETRYING", graceSub.getPaymentStatus());
        assertEquals(1, graceSub.getRetryCount());
        assertNotNull(graceSub.getGracePeriodEndDate());

        verify(notificationService).sendGracePeriodStartedNotification(eq(graceSub), anyString());
    }

    @Test
    @DisplayName("Payment Failure: Transitions to PAST_DUE when max retries exceeded")
    void testPaymentFailureMaxRetriesExceeded() {
        activeEntity.setRetryCount(2); // Next retry will be #3
        activeEntity.setGracePeriodEndDate(LocalDateTime.now().minusDays(1)); // Grace expired

        when(subscriptionRepository.findById(101L)).thenReturn(Optional.of(activeEntity));
        when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(i -> i.getArgument(0));

        SubscriptionEntity pastDueSub = lifecycleService.handlePaymentFailure(101L, "Card expired", 7, 3, "SYSTEM_SCHEDULER");

        assertEquals(SubscriptionStatus.PAST_DUE, pastDueSub.getStatus());
        assertEquals("UNPAID", pastDueSub.getPaymentStatus());
        assertEquals(3, pastDueSub.getRetryCount());

        verify(notificationService).sendSubscriptionExpiredNotification(pastDueSub);
    }

    @Test
    @DisplayName("Suspension: Can suspend and unsuspend active subscription")
    void testSuspendAndUnsuspend() {
        when(subscriptionRepository.findById(101L)).thenReturn(Optional.of(activeEntity));
        when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(i -> i.getArgument(0));

        SubscriptionEntity suspended = lifecycleService.suspend(101L, "Chargeback investigation", "compliance@hyrrapp.com");
        assertEquals(SubscriptionStatus.SUSPENDED, suspended.getStatus());

        SubscriptionEntity unsuspended = lifecycleService.unsuspend(101L, "compliance@hyrrapp.com");
        assertEquals(SubscriptionStatus.ACTIVE, unsuspended.getStatus());
    }

    @Test
    @DisplayName("Prohibited Transition: Attempting to reactivate a CANCELED subscription throws exception")
    void testReactivateCanceledSubscriptionThrows() {
        activeEntity.setStatus(SubscriptionStatus.CANCELED);
        when(subscriptionRepository.findById(101L)).thenReturn(Optional.of(activeEntity));

        assertThrows(InvalidSubscriptionTransitionException.class, () ->
                lifecycleService.activate(101L, "admin@hyrrapp.com"));
    }

    @Test
    @DisplayName("Prohibited Transition: Attempting to renew an EXPIRED subscription throws exception")
    void testRenewExpiredSubscriptionThrows() {
        activeEntity.setStatus(SubscriptionStatus.EXPIRED);
        when(subscriptionRepository.findById(101L)).thenReturn(Optional.of(activeEntity));

        assertThrows(InvalidSubscriptionTransitionException.class, () ->
                lifecycleService.renew(101L, now.plusMonths(1), null, "admin@hyrrapp.com"));
    }
}
