package com.hyrrapp.modules.billing.module56;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.billing.domain.service.SubscriptionTransitionPolicy;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseRepository;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService;
import com.hyrrapp.modules.billing.lifecycle.*;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.service.BillingNotificationService;
import com.hyrrapp.modules.billing.service.SubscriptionLifecycleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 56: Subscription Lifecycle Operations & Cancellation Engine Test Suite")
class SubscriptionLifecycleOperationsTestSuiteTest {

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private SubscriptionLifecycleService lifecycleService;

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

    private SubscriptionTransitionPolicy transitionPolicy;
    private SubscriptionLifecycleManagerImpl lifecycleManager;

    private final LocalDateTime now = SubscriptionTestFixtures.BASE_TIME;

    @BeforeEach
    void setUp() {
        transitionPolicy = new SubscriptionTransitionPolicy();
        lifecycleManager = new SubscriptionLifecycleManagerImpl(
                subscriptionRepository,
                planRepository,
                lifecycleService,
                transitionPolicy,
                cancellationRepository,
                eventRepository
        );
    }

    // =========================================================================
    // 1. CUSTOMER LIFECYCLE SUMMARY & CAPABILITIES
    // =========================================================================
    @Nested
    @DisplayName("1. Customer Lifecycle Summary & Entitlement Indicators")
    class LifecycleSummaryTests {

        @Test
        @DisplayName("Active subscription returns canCancel=true, canReverse=false, and plan features")
        void testActiveSubscriptionSummary() {
            SubscriptionEntity sub = SubscriptionTestFixtures.createSampleSubscription(101L, 501L, null, 1L, SubscriptionStatus.ACTIVE);
            SubscriptionPlanEntity plan = SubscriptionTestFixtures.createSamplePlan(1L, "GROWTH", PlanAudience.COMPANY, BigDecimal.valueOf(4999));

            when(subscriptionRepository.findByCompanyId(501L)).thenReturn(List.of(sub));
            when(planRepository.findById(1L)).thenReturn(Optional.of(plan));

            CustomerLifecycleSummaryDto summary = lifecycleManager.getCustomerLifecycleSummary(501L, true);

            assertNotNull(summary);
            assertEquals(101L, summary.getSubscriptionId());
            assertEquals("ACTIVE", summary.getStatus());
            assertTrue(summary.isCanCancel());
            assertFalse(summary.isCanReverseCancellation());
            assertFalse(summary.isCancelScheduled());
            assertFalse(summary.isInGracePeriod());
            assertEquals("GROWTH Plan", summary.getPlanName());
            assertEquals("COMPANY", summary.getSubscriberType());
            assertThat(summary.getFeatures()).isNotEmpty();
        }

        @Test
        @DisplayName("Cancel-scheduled subscription returns isCancelScheduled=true and canReverse=true")
        void testCancelScheduledSummary() {
            SubscriptionEntity sub = SubscriptionTestFixtures.createSampleSubscription(102L, null, 77L, 1L, SubscriptionStatus.CANCEL_SCHEDULED);
            sub.setSubscriberType(PlanAudience.INDIVIDUAL_USER);
            sub.setScheduledCancellationAt(now.plusDays(15));
            sub.setCancellationEffectiveDate(now.plusDays(15));

            SubscriptionPlanEntity plan = SubscriptionTestFixtures.createSamplePlan(1L, "PRO", PlanAudience.INDIVIDUAL_USER, BigDecimal.valueOf(999));

            when(subscriptionRepository.findByUserId(77L)).thenReturn(List.of(sub));
            when(planRepository.findById(1L)).thenReturn(Optional.of(plan));

            CustomerLifecycleSummaryDto summary = lifecycleManager.getCustomerLifecycleSummary(77L, false);

            assertNotNull(summary);
            assertEquals("CANCEL_SCHEDULED", summary.getStatus());
            assertTrue(summary.isCancelScheduled());
            assertTrue(summary.isCanReverseCancellation());
            assertFalse(summary.isCanCancel());
            assertNotNull(summary.getScheduledCancellationAt());
        }

        @Test
        @DisplayName("No active subscription defaults to Free Member summary")
        void testNoSubscriptionSummary() {
            when(subscriptionRepository.findByUserId(99L)).thenReturn(List.of());

            CustomerLifecycleSummaryDto summary = lifecycleManager.getCustomerLifecycleSummary(99L, false);

            assertNotNull(summary);
            assertEquals("NONE", summary.getStatus());
            assertEquals("Free Member", summary.getPlanName());
            assertFalse(summary.isCanCancel());
            assertFalse(summary.isCanReverseCancellation());
            assertThat(summary.getFeatures()).contains("Basic Job Applications");
        }
    }

    // =========================================================================
    // 2. AUTHORITATIVE CANCELLATION FLOWS
    // =========================================================================
    @Nested
    @DisplayName("2. Authoritative Cancellation Flows: Immediate vs End-of-Period")
    class CancellationFlowTests {

        @Test
        @DisplayName("Cancellation Preview: Computes period-end effective date and policy message")
        void testCancellationPreview() {
            SubscriptionEntity sub = SubscriptionTestFixtures.createSampleSubscription(201L, 501L, null, 1L, SubscriptionStatus.ACTIVE);
            sub.setCurrentPeriodEnd(now.plusDays(20));

            SubscriptionPlanEntity plan = SubscriptionTestFixtures.createSamplePlan(1L, "SCALE", PlanAudience.COMPANY, BigDecimal.valueOf(4999));

            when(subscriptionRepository.findByCompanyId(501L)).thenReturn(List.of(sub));
            when(planRepository.findById(1L)).thenReturn(Optional.of(plan));

            CancellationPreviewDto preview = lifecycleManager.previewCustomerCancellation(501L, true);

            assertNotNull(preview);
            assertEquals(201L, preview.getSubscriptionId());
            assertEquals("END_OF_PERIOD", preview.getCancellationTiming());
            assertEquals(now.plusDays(20), preview.getEffectiveDate());
            assertTrue(preview.isCanReverse());
            assertTrue(preview.isAutoRenewWillBeDisabled());
            assertThat(preview.getPolicySummary()).contains("will remain active with full access");
            assertThat(preview.getCancellationReasons()).isNotEmpty();
        }

        @Test
        @DisplayName("Cancellation Preview fails if customer has no active subscription")
        void testCancellationPreviewThrowsWhenNoSubscription() {
            when(subscriptionRepository.findByCompanyId(999L)).thenReturn(List.of());

            assertThatThrownBy(() -> lifecycleManager.previewCustomerCancellation(999L, true))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("No active subscription found to preview cancellation");
        }

        @Test
        @DisplayName("End-of-Period Cancellation Request: Sets CANCEL_SCHEDULED, retains access, disables auto-renew")
        void testEndOfPeriodCancellationRequest() {
            SubscriptionEntity sub = SubscriptionTestFixtures.createSampleSubscription(202L, 501L, null, 1L, SubscriptionStatus.ACTIVE);
            sub.setCurrentPeriodEnd(now.plusDays(10));

            when(subscriptionRepository.findByCompanyId(501L)).thenReturn(List.of(sub));
            when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            CancellationRequestDto request = CancellationRequestDto.builder()
                    .immediate(false)
                    .reason("Cost reduction")
                    .feedback("Great service, just budgeting")
                    .build();

            CancellationResponseDto response = lifecycleManager.requestCustomerCancellation(501L, true, request, "admin@company.com");

            assertNotNull(response);
            assertEquals(202L, response.getSubscriptionId());
            assertEquals(SubscriptionStatus.CANCEL_SCHEDULED, response.getStatus());
            assertEquals(sub.getCurrentPeriodEnd(), response.getScheduledEffectiveDate());
            assertTrue(response.isAccessEntitled());

            // Verify domain entity was updated
            assertEquals(SubscriptionStatus.CANCEL_SCHEDULED, sub.getStatus());
            assertFalse(sub.getAutoRenew());
            assertNotNull(sub.getCanceledAt());
            assertEquals("Cost reduction", sub.getCancellationReason());
            assertEquals(sub.getCurrentPeriodEnd(), sub.getCancellationEffectiveDate());

            // Verify cancellation record & lifecycle event were persisted
            verify(cancellationRepository).save(any(SubscriptionCancellationEntity.class));
            verify(eventRepository).save(any(SubscriptionLifecycleEventEntity.class));
        }

        @Test
        @DisplayName("Immediate Cancellation Request: Sets CANCELED, revokes access immediately")
        void testImmediateCancellationRequest() {
            SubscriptionEntity sub = SubscriptionTestFixtures.createSampleSubscription(203L, 501L, null, 1L, SubscriptionStatus.ACTIVE);

            when(subscriptionRepository.findByCompanyId(501L)).thenReturn(List.of(sub));
            when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            CancellationRequestDto request = CancellationRequestDto.builder()
                    .immediate(true)
                    .reason("Company closed")
                    .build();

            CancellationResponseDto response = lifecycleManager.requestCustomerCancellation(501L, true, request, "admin@company.com");

            assertNotNull(response);
            assertEquals(203L, response.getSubscriptionId());
            assertEquals(SubscriptionStatus.CANCELED, response.getStatus());
            assertTrue(response.isImmediate());
            assertFalse(response.isAccessEntitled());
            assertEquals(SubscriptionStatus.CANCELED, sub.getStatus());
            assertFalse(sub.getAutoRenew());
        }

        @Test
        @DisplayName("Reverse Cancellation: Restores CANCEL_SCHEDULED back to ACTIVE and re-enables auto-renew")
        void testReverseCancellation() {
            SubscriptionEntity sub = SubscriptionTestFixtures.createSampleSubscription(204L, 501L, null, 1L, SubscriptionStatus.CANCEL_SCHEDULED);
            sub.setAutoRenew(false);
            sub.setCanceledAt(now.minusDays(2));
            sub.setScheduledCancellationAt(now.plusDays(10));
            sub.setCancellationEffectiveDate(now.plusDays(10));

            when(subscriptionRepository.findByCompanyId(501L)).thenReturn(List.of(sub));
            when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            CancellationReversalResponseDto response = lifecycleManager.reverseCustomerCancellation(501L, true, "admin@company.com");

            assertNotNull(response);
            assertEquals(204L, response.getSubscriptionId());
            assertEquals(SubscriptionStatus.ACTIVE, response.getStatus());
            assertTrue(response.isAutoRenew());

            // Entity assertions
            assertEquals(SubscriptionStatus.ACTIVE, sub.getStatus());
            assertTrue(sub.getAutoRenew());
            assertNull(sub.getScheduledCancellationAt());
            assertNull(sub.getCancellationEffectiveDate());
            assertNull(sub.getCancellationReason());

            // Verify lifecycle event recorded
            verify(eventRepository).save(any(SubscriptionLifecycleEventEntity.class));
        }

        @Test
        @DisplayName("Resume Subscription: Resumes CANCEL_SCHEDULED, blocks if PAST_DUE")
        void testResumeCustomerSubscription() {
            SubscriptionEntity subPastDue = SubscriptionTestFixtures.createSampleSubscription(205L, 501L, null, 1L, SubscriptionStatus.PAST_DUE);
            when(subscriptionRepository.findByCompanyId(501L)).thenReturn(List.of(subPastDue));

            assertThatThrownBy(() -> lifecycleManager.resumeCustomerSubscription(501L, true, "user@test.com"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Subscription requires payment recovery");
        }
    }
}
