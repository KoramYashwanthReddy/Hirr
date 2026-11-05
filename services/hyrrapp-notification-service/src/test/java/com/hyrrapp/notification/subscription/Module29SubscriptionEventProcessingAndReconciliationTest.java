package com.hyrrapp.notification.subscription;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.common.contract.event.payload.SubscriptionLifecycleEventPayload;
import com.hyrrapp.notification.enforcement.CompanyEntitlementDto;
import com.hyrrapp.notification.enforcement.DefaultSubscriptionEntitlementClient;
import com.hyrrapp.notification.enforcement.SubscriptionEntitlementClient;
import com.hyrrapp.notification.service.NotificationConsumerInboxCoordinator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 29: Comprehensive Verification Suite for Subscription Event Processing,
 * Eligibility Reconciliation & State Synchronization.
 */
@ExtendWith(MockitoExtension.class)
class Module29SubscriptionEventProcessingAndReconciliationTest {

    @Mock
    private CompanySubscriptionProjectionRepository projectionRepository;

    @Mock
    private SubscriptionEntitlementClient entitlementClient;

    @Mock
    private NotificationConsumerInboxCoordinator inboxCoordinator;

    @Mock
    private AuthoritativeBillingServiceClient billingClient;

    private SubscriptionLifecycleEventProcessor eventProcessor;
    private SubscriptionStateReconciliationService reconciliationService;
    private SubscriptionProjectionController controller;

    @BeforeEach
    void setUp() {
        // Setup direct executor for inboxCoordinator mock by default
        lenient().when(inboxCoordinator.executeIdempotently(
                anyString(), anyString(), anyString(), anyInt(), any(), any(), any(), any()
        )).thenAnswer(invocation -> {
            java.util.function.Supplier<?> action = invocation.getArgument(7);
            Object res = action.get();
            return Optional.ofNullable(res);
        });

        eventProcessor = new SubscriptionLifecycleEventProcessor(
                projectionRepository,
                entitlementClient,
                inboxCoordinator
        );

        reconciliationService = new SubscriptionStateReconciliationService(
                projectionRepository,
                billingClient,
                entitlementClient,
                eventProcessor
        );

        controller = new SubscriptionProjectionController(
                projectionRepository,
                reconciliationService
        );

        InternalTenantContext.clear();
    }

    @AfterEach
    void tearDown() {
        InternalTenantContext.clear();
    }

    @Nested
    @DisplayName("1. Subscription Lifecycle Event Processing & Projection Management")
    class LifecycleEventProcessingTests {

        @Test
        @DisplayName("Should create new active projection on subscription.activated event")
        void testActivatedEvent_createsNewProjection() {
            Long companyId = 1001L;
            when(projectionRepository.findByCompanyId(companyId)).thenReturn(Optional.empty());

            SubscriptionLifecycleEventPayload payload = SubscriptionLifecycleEventPayload.builder()
                    .subscriptionId(5001L)
                    .companyId(companyId)
                    .planCode("ENTERPRISE")
                    .planVersion(1)
                    .newStatus("ACTIVE")
                    .currentPeriodStart(LocalDateTime.now())
                    .currentPeriodEnd(LocalDateTime.now().plusMonths(1))
                    .occurredAt(Instant.now())
                    .build();

            AtomicReference<CompanySubscriptionProjection> saved = new AtomicReference<>();
            when(projectionRepository.save(any(CompanySubscriptionProjection.class))).thenAnswer(inv -> {
                CompanySubscriptionProjection p = inv.getArgument(0);
                saved.set(p);
                return p;
            });

            boolean processed = eventProcessor.processLifecycleEvent(
                    "evt-act-1", "subscription.activated", 1, payload, 1L);

            assertThat(processed).isTrue();
            assertThat(saved.get()).isNotNull();
            assertThat(saved.get().getCompanyId()).isEqualTo(companyId);
            assertThat(saved.get().getPlanCode()).isEqualTo("ENTERPRISE");
            assertThat(saved.get().getStatus()).isEqualTo("ACTIVE");
            assertThat(saved.get().isSubscriptionActive()).isTrue();
            assertThat(saved.get().getEntitledFeatures()).contains("ENT_NOTIFICATION_OUTBOUND_WEBHOOK");
            assertThat(saved.get().getLastAppliedVersion()).isEqualTo(1L);

            verify(entitlementClient, times(1)).invalidateCache(companyId);
        }

        @Test
        @DisplayName("Should update existing projection on subscription.plan-changed event")
        void testPlanChangedEvent_updatesProjection() {
            Long companyId = 1002L;
            CompanySubscriptionProjection existing = CompanySubscriptionProjection.builder()
                    .id(1L)
                    .companyId(companyId)
                    .subscriptionId(5002L)
                    .planCode("STANDARD")
                    .planVersion(1)
                    .status("ACTIVE")
                    .subscriptionActive(true)
                    .lastAppliedVersion(1L)
                    .lastAppliedEventTimestamp(LocalDateTime.now().minusDays(1))
                    .build();

            when(projectionRepository.findByCompanyId(companyId)).thenReturn(Optional.of(existing));

            SubscriptionLifecycleEventPayload payload = SubscriptionLifecycleEventPayload.builder()
                    .subscriptionId(5002L)
                    .companyId(companyId)
                    .planCode("PROFESSIONAL")
                    .planVersion(2)
                    .newStatus("ACTIVE")
                    .occurredAt(Instant.now())
                    .build();

            boolean processed = eventProcessor.processLifecycleEvent(
                    "evt-upg-2", "subscription.plan-changed", 1, payload, 2L);

            assertThat(processed).isTrue();
            assertThat(existing.getPlanCode()).isEqualTo("PROFESSIONAL");
            assertThat(existing.getLastAppliedVersion()).isEqualTo(2L);
            assertThat(existing.getEntitledFeatures()).contains("ENT_NOTIFICATION_BILLING_ALERTS");
            assertThat(existing.getEntitledFeatures()).contains("ENT_NOTIFICATION_CUSTOM_DIGEST");

            verify(projectionRepository, times(1)).save(existing);
            verify(entitlementClient, times(1)).invalidateCache(companyId);
        }

        @Test
        @DisplayName("Should update status and subscriptionActive flag on subscription.cancelled event")
        void testCancelledEvent_marksInactive() {
            Long companyId = 1003L;
            CompanySubscriptionProjection existing = CompanySubscriptionProjection.builder()
                    .id(2L)
                    .companyId(companyId)
                    .subscriptionId(5003L)
                    .planCode("ENTERPRISE")
                    .status("ACTIVE")
                    .subscriptionActive(true)
                    .lastAppliedVersion(3L)
                    .build();

            when(projectionRepository.findByCompanyId(companyId)).thenReturn(Optional.of(existing));

            SubscriptionLifecycleEventPayload payload = SubscriptionLifecycleEventPayload.builder()
                    .subscriptionId(5003L)
                    .companyId(companyId)
                    .newStatus("CANCELLED")
                    .cancelEffectiveAt(LocalDateTime.now().plusDays(7))
                    .occurredAt(Instant.now())
                    .build();

            boolean processed = eventProcessor.processLifecycleEvent(
                    "evt-cnc-3", "subscription.cancelled", 1, payload, 4L);

            assertThat(processed).isTrue();
            assertThat(existing.getStatus()).isEqualTo("CANCELLED");
            assertThat(existing.isSubscriptionActive()).isFalse();
            assertThat(existing.getCancelEffectiveAt()).isNotNull();
            assertThat(existing.getLastAppliedVersion()).isEqualTo(4L);

            verify(projectionRepository, times(1)).save(existing);
            verify(entitlementClient, times(1)).invalidateCache(companyId);
        }
    }

    @Nested
    @DisplayName("2. Aggregate Version Fencing & Out-of-Order Event Protection")
    class VersionFencingAndOrderingTests {

        @Test
        @DisplayName("Should suppress stale event when incoming version is <= last applied version")
        void testStaleEvent_suppressedByVersionFencing() {
            Long companyId = 2001L;
            CompanySubscriptionProjection existing = CompanySubscriptionProjection.builder()
                    .companyId(companyId)
                    .planCode("ENTERPRISE")
                    .status("ACTIVE")
                    .lastAppliedVersion(5L)
                    .lastAppliedEventTimestamp(LocalDateTime.now())
                    .build();

            when(projectionRepository.findByCompanyId(companyId)).thenReturn(Optional.of(existing));

            SubscriptionLifecycleEventPayload stalePayload = SubscriptionLifecycleEventPayload.builder()
                    .companyId(companyId)
                    .planCode("STANDARD")
                    .planVersion(3)
                    .newStatus("EXPIRED")
                    .occurredAt(Instant.now())
                    .build();

            // Event with version 4 <= 5 should be suppressed
            boolean processed = eventProcessor.processLifecycleEvent(
                    "evt-stale-1", "subscription.expired", 1, stalePayload, 4L);

            assertThat(processed).isFalse();
            assertThat(existing.getPlanCode()).isEqualTo("ENTERPRISE");
            assertThat(existing.getStatus()).isEqualTo("ACTIVE");

            verify(projectionRepository, never()).save(any());
            verify(entitlementClient, never()).invalidateCache(anyLong());
        }

        @Test
        @DisplayName("Should suppress event when timestamp is significantly before last applied timestamp")
        void testOutOfOrderEvent_suppressedByTimestamp() {
            Long companyId = 2002L;
            LocalDateTime lastTime = LocalDateTime.now();
            CompanySubscriptionProjection existing = CompanySubscriptionProjection.builder()
                    .companyId(companyId)
                    .planCode("ENTERPRISE")
                    .status("ACTIVE")
                    .lastAppliedVersion(2L)
                    .lastAppliedEventTimestamp(lastTime)
                    .build();

            when(projectionRepository.findByCompanyId(companyId)).thenReturn(Optional.of(existing));

            SubscriptionLifecycleEventPayload outOfOrderPayload = SubscriptionLifecycleEventPayload.builder()
                    .companyId(companyId)
                    .planCode("STANDARD")
                    .newStatus("EXPIRED")
                    .occurredAt(Instant.now().minusSeconds(3600)) // 1 hour ago
                    .build();

            boolean processed = eventProcessor.processLifecycleEvent(
                    "evt-ooo-1", "subscription.expired", 1, outOfOrderPayload, 3L);

            assertThat(processed).isFalse();
            verify(projectionRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("3. Idempotency & Inbox Deduplication")
    class IdempotencyTests {

        @Test
        @DisplayName("Should rely on inbox coordinator to suppress duplicate event execution")
        void testDuplicateEvent_deduplicatedByInbox() {
            Long companyId = 3001L;
            SubscriptionLifecycleEventPayload payload = SubscriptionLifecycleEventPayload.builder()
                    .companyId(companyId)
                    .planCode("ENTERPRISE")
                    .newStatus("ACTIVE")
                    .build();

            when(inboxCoordinator.executeIdempotently(
                    eq("evt-dup-1"), anyString(), anyString(), anyInt(), any(), any(), any(), any()
            )).thenReturn(Optional.of(true)) // first execution returns true
              .thenReturn(Optional.empty());  // duplicate execution suppressed

            boolean first = eventProcessor.processLifecycleEvent(
                    "evt-dup-1", "subscription.activated", 1, payload, 1L);
            boolean duplicate = eventProcessor.processLifecycleEvent(
                    "evt-dup-1", "subscription.activated", 1, payload, 1L);

            assertThat(first).isTrue();
            assertThat(duplicate).isFalse();
        }
    }

    @Nested
    @DisplayName("4. Authoritative Billing Reconciliation")
    class ReconciliationTests {

        @Test
        @DisplayName("Should repair missing local projection when billing returns valid status")
        void testReconcileMissingCompany_repairsProjection() {
            Long companyId = 4001L;
            when(projectionRepository.findByCompanyId(companyId)).thenReturn(Optional.empty());

            AuthoritativeSubscriptionDto billingDto = AuthoritativeSubscriptionDto.builder()
                    .subscriptionId(9001L)
                    .companyId(companyId)
                    .planCode("ENTERPRISE")
                    .status("ACTIVE")
                    .version(3L)
                    .currentPeriodStart(LocalDateTime.now())
                    .currentPeriodEnd(LocalDateTime.now().plusMonths(1))
                    .build();

            when(billingClient.fetchSubscriptionStatus(companyId)).thenReturn(Optional.of(billingDto));

            AtomicReference<CompanySubscriptionProjection> saved = new AtomicReference<>();
            when(projectionRepository.save(any(CompanySubscriptionProjection.class))).thenAnswer(inv -> {
                CompanySubscriptionProjection p = inv.getArgument(0);
                saved.set(p);
                return p;
            });

            ReconciliationResult result = reconciliationService.reconcileCompany(companyId, "MANUAL_REPAIR");

            assertThat(result.getStatus()).isEqualTo(ReconciliationResult.Status.RECONCILED);
            assertThat(saved.get()).isNotNull();
            assertThat(saved.get().getCompanyId()).isEqualTo(companyId);
            assertThat(saved.get().getPlanCode()).isEqualTo("ENTERPRISE");
            assertThat(saved.get().getLastAppliedVersion()).isEqualTo(3L);
            assertThat(saved.get().getReconciliationStatus()).isEqualTo("RECONCILED");

            verify(entitlementClient, times(1)).invalidateCache(companyId);
        }

        @Test
        @DisplayName("Should mark projection IN_SYNC when versions and statuses match exactly")
        void testReconcileInSyncCompany_retainsState() {
            Long companyId = 4002L;
            CompanySubscriptionProjection existing = CompanySubscriptionProjection.builder()
                    .companyId(companyId)
                    .planCode("PROFESSIONAL")
                    .status("ACTIVE")
                    .lastAppliedVersion(4L)
                    .subscriptionActive(true)
                    .build();

            when(projectionRepository.findByCompanyId(companyId)).thenReturn(Optional.of(existing));

            AuthoritativeSubscriptionDto billingDto = AuthoritativeSubscriptionDto.builder()
                    .companyId(companyId)
                    .planCode("PROFESSIONAL")
                    .status("ACTIVE")
                    .version(4L)
                    .build();

            when(billingClient.fetchSubscriptionStatus(companyId)).thenReturn(Optional.of(billingDto));

            ReconciliationResult result = reconciliationService.reconcileCompany(companyId);

            assertThat(result.getStatus()).isEqualTo(ReconciliationResult.Status.IN_SYNC);
            assertThat(existing.getReconciliationStatus()).isEqualTo("IN_SYNC");
            assertThat(existing.getLastReconciledAt()).isNotNull();

            verify(projectionRepository, times(1)).save(existing);
        }

        @Test
        @DisplayName("Should skip reconciliation and preserve local projection when local version is newer than billing")
        void testReconcileStaleBilling_skippedWhenLocalNewer() {
            Long companyId = 4003L;
            CompanySubscriptionProjection localNewer = CompanySubscriptionProjection.builder()
                    .companyId(companyId)
                    .planCode("ENTERPRISE")
                    .status("ACTIVE")
                    .lastAppliedVersion(8L) // Local has processed event version 8
                    .subscriptionActive(true)
                    .build();

            when(projectionRepository.findByCompanyId(companyId)).thenReturn(Optional.of(localNewer));

            AuthoritativeSubscriptionDto staleBilling = AuthoritativeSubscriptionDto.builder()
                    .companyId(companyId)
                    .planCode("STANDARD") // Stale read replica shows old plan
                    .status("ACTIVE")
                    .version(6L) // Stale version 6 < local 8
                    .build();

            when(billingClient.fetchSubscriptionStatus(companyId)).thenReturn(Optional.of(staleBilling));

            ReconciliationResult result = reconciliationService.reconcileCompany(companyId);

            assertThat(result.getStatus()).isEqualTo(ReconciliationResult.Status.SKIPPED_LOCAL_NEWER);
            assertThat(localNewer.getPlanCode()).isEqualTo("ENTERPRISE"); // Not overwritten
            assertThat(localNewer.getLastAppliedVersion()).isEqualTo(8L);

            verify(projectionRepository, times(1)).save(localNewer);
            verify(entitlementClient, never()).invalidateCache(anyLong());
        }

        @Test
        @DisplayName("Should preserve local projection on billing service outage and record BILLING_UNREACHABLE")
        void testReconcileBillingOutage_preservesLocalState() {
            Long companyId = 4004L;
            CompanySubscriptionProjection existing = CompanySubscriptionProjection.builder()
                    .companyId(companyId)
                    .planCode("ENTERPRISE")
                    .status("ACTIVE")
                    .lastAppliedVersion(2L)
                    .subscriptionActive(true)
                    .build();

            when(projectionRepository.findByCompanyId(companyId)).thenReturn(Optional.of(existing));
            when(billingClient.fetchSubscriptionStatus(companyId)).thenReturn(Optional.empty()); // Outage

            ReconciliationResult result = reconciliationService.reconcileCompany(companyId);

            assertThat(result.getStatus()).isEqualTo(ReconciliationResult.Status.FAILED_AUTHORITATIVE_UNAVAILABLE);
            assertThat(existing.getReconciliationStatus()).isEqualTo("BILLING_UNREACHABLE");
            assertThat(existing.isSubscriptionActive()).isTrue(); // Not corrupted

            verify(projectionRepository, times(1)).save(existing);
        }

        @Test
        @DisplayName("Should perform batch reconciliation of stale projections")
        void testBatchReconcileStaleProjections() {
            CompanySubscriptionProjection p1 = CompanySubscriptionProjection.builder()
                    .companyId(5001L)
                    .planCode("STANDARD")
                    .status("ACTIVE")
                    .lastAppliedVersion(1L)
                    .build();

            when(projectionRepository.findByLastReconciledAtBeforeOrLastReconciledAtIsNull(
                    any(LocalDateTime.class), any(Pageable.class)
            )).thenReturn(List.of(p1));

            AuthoritativeSubscriptionDto billingDto = AuthoritativeSubscriptionDto.builder()
                    .companyId(5001L)
                    .planCode("PROFESSIONAL")
                    .status("ACTIVE")
                    .version(2L)
                    .build();

            when(projectionRepository.findByCompanyId(5001L)).thenReturn(Optional.of(p1));
            when(billingClient.fetchSubscriptionStatus(5001L)).thenReturn(Optional.of(billingDto));

            ReconciliationBatchSummary summary = reconciliationService.reconcileStaleProjections(10, 24);

            assertThat(summary.getTotalInspected()).isEqualTo(1);
            assertThat(summary.getReconciledCount()).isEqualTo(1);
            assertThat(summary.getFailedCount()).isEqualTo(0);
        }
    }

    @Nested
    @DisplayName("5. Entitlement Client Integration with Local Projection")
    class EntitlementIntegrationTests {

        @Test
        @DisplayName("DefaultSubscriptionEntitlementClient should read from CompanySubscriptionProjectionRepository")
        void testEntitlementClient_readsFromProjection() {
            Long companyId = 6001L;
            CompanySubscriptionProjection projection = CompanySubscriptionProjection.builder()
                    .companyId(companyId)
                    .planCode("PROFESSIONAL")
                    .subscriptionActive(true)
                    .entitledFeatures("ENT_NOTIFICATION_BILLING_ALERTS,ENT_NOTIFICATION_CUSTOM_DIGEST")
                    .build();

            when(projectionRepository.findByCompanyId(companyId)).thenReturn(Optional.of(projection));

            @SuppressWarnings("unchecked")
            ObjectProvider<CompanySubscriptionProjectionRepository> provider = mock(ObjectProvider.class);
            when(provider.getIfAvailable()).thenReturn(projectionRepository);

            DefaultSubscriptionEntitlementClient client = new DefaultSubscriptionEntitlementClient(5, true, provider);

            Optional<CompanyEntitlementDto> dtoOpt = client.resolveCompanyEntitlements(companyId);

            assertThat(dtoOpt).isPresent();
            assertThat(dtoOpt.get().getActivePlan()).isEqualTo("PROFESSIONAL");
            assertThat(dtoOpt.get().isSubscriptionActive()).isTrue();
            assertThat(dtoOpt.get().getEntitledFeatures()).containsExactlyInAnyOrder(
                    "ENT_NOTIFICATION_BILLING_ALERTS", "ENT_NOTIFICATION_CUSTOM_DIGEST");
        }
    }

    @Nested
    @DisplayName("6. Subscription Projection REST Controller & Tenant Isolation")
    class ControllerAndTenantIsolationTests {

        @Test
        @DisplayName("GET /api/v1/subscription-projections/{companyId} returns projection details")
        void testGetProjection_success() {
            Long companyId = 7001L;
            CompanySubscriptionProjection projection = CompanySubscriptionProjection.builder()
                    .id(10L)
                    .companyId(companyId)
                    .planCode("ENTERPRISE")
                    .status("ACTIVE")
                    .subscriptionActive(true)
                    .lastAppliedVersion(5L)
                    .reconciliationStatus("IN_SYNC")
                    .build();

            when(projectionRepository.findByCompanyId(companyId)).thenReturn(Optional.of(projection));

            ResponseEntity<ApiResponse<SubscriptionProjectionController.SubscriptionProjectionResponseDto>> response =
                    controller.getProjection(companyId);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().isSuccess()).isTrue();
            assertThat(response.getBody().getData().getPlanCode()).isEqualTo("ENTERPRISE");
            assertThat(response.getBody().getData().getLastAppliedVersion()).isEqualTo(5L);
        }

        @Test
        @DisplayName("GET /api/v1/subscription-projections/{companyId} returns 403 on tenant mismatch")
        void testGetProjection_crossTenantForbidden() {
            Long callerTenant = 8001L;
            Long requestedTenant = 8002L;
            InternalTenantContext.setTenantId(callerTenant);

            ResponseEntity<ApiResponse<SubscriptionProjectionController.SubscriptionProjectionResponseDto>> response =
                    controller.getProjection(requestedTenant);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().isSuccess()).isFalse();
            assertThat(response.getBody().getMessage()).contains("Tenant isolation violation");
        }

        @Test
        @DisplayName("POST /api/v1/subscription-projections/{companyId}/reconcile triggers on-demand reconciliation")
        void testReconcileCompany_success() {
            Long companyId = 7002L;
            when(projectionRepository.findByCompanyId(companyId)).thenReturn(Optional.empty());

            AuthoritativeSubscriptionDto billingDto = AuthoritativeSubscriptionDto.builder()
                    .companyId(companyId)
                    .planCode("STANDARD")
                    .status("ACTIVE")
                    .version(1L)
                    .build();

            when(billingClient.fetchSubscriptionStatus(companyId)).thenReturn(Optional.of(billingDto));

            ResponseEntity<ApiResponse<ReconciliationResult>> response =
                    controller.reconcileCompany(companyId, "USER_REQUEST");

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().isSuccess()).isTrue();
            assertThat(response.getBody().getData().getStatus()).isEqualTo(ReconciliationResult.Status.RECONCILED);
        }

        @Test
        @DisplayName("POST /api/v1/subscription-projections/reconcile-stale forbidden when tenant context is bound")
        void testReconcileStale_forbiddenForTenantCaller() {
            InternalTenantContext.setTenantId(9999L);

            ResponseEntity<ApiResponse<ReconciliationBatchSummary>> response =
                    controller.reconcileStale(50, 24);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().isSuccess()).isFalse();
        }
    }
}
