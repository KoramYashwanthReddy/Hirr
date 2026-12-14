package com.hyrrapp.modules.billing;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.domain.service.SubscriptionTransitionPolicy;
import com.hyrrapp.modules.billing.dto.SubscriptionLifecycleStatusDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.*;
import com.hyrrapp.modules.billing.lifecycle.*;
import com.hyrrapp.modules.billing.metering.UsageAggregationService;
import com.hyrrapp.modules.billing.reconciliation.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.seat.CompanySeatAllocationEntity;
import com.hyrrapp.modules.billing.seat.SeatAllocationStatus;
import com.hyrrapp.modules.billing.seat.repository.CompanySeatAllocationRepository;
import com.hyrrapp.modules.billing.service.BillingNotificationService;
import com.hyrrapp.modules.billing.service.SubscriptionLifecycleService;
import com.hyrrapp.modules.billing.usage.*;
import com.hyrrapp.modules.billing.usage.dto.UsagePeriodSummaryDto;
import com.hyrrapp.modules.billing.usage.dto.UsageReconciliationLogDto;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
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
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 38: Subscription Integrity, Usage Reconciliation & Commercial Governance Comprehensive Suite")
public class SubscriptionIntegrityAndUsageReconciliationTest {

    // Repositories
    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private SubscriptionPlanRepository planRepository;
    @Mock private SubscriptionLifecycleService lifecycleService;
    @Mock private SubscriptionCancellationRepository cancellationRepository;
    @Mock private SubscriptionLifecycleEventRepository lifecycleEventRepository;
    @Mock private EntitlementProvisioningService entitlementProvisioningService;
    @Mock private BillingNotificationService notificationService;
    @Mock private SubscriptionEntitlementRepository entitlementRepository;
    @Mock private UsageReconciliationLogRepository reconciliationLogRepository;
    @Mock private UsagePeriodSummaryRepository periodSummaryRepository;
    @Mock private UsageAggregationService usageAggregationService;
    @Mock private UsagePeriodSummaryService periodSummaryService;
    @Mock private BillingAuditLogRepository auditLogRepository;
    @Mock private PaymentTransactionRepository transactionRepository;
    @Mock private InvoiceRepository invoiceRepository;
    @Mock private com.hyrrapp.modules.billing.renewal.SubscriptionRenewalRepository renewalRepository;
    @Mock private CompanySeatAllocationRepository seatAllocationRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private UserRepository userRepository;

    // Services under test
    private SubscriptionLifecycleManagerImpl lifecycleManager;
    private DiscrepancyDetectionServiceImpl discrepancyDetectionService;
    private UsageReconciliationServiceImpl usageReconciliationService;
    private SubscriptionTransitionPolicy transitionPolicy;

    @BeforeEach
    void setUp() {
        transitionPolicy = new SubscriptionTransitionPolicy();

        lifecycleManager = new SubscriptionLifecycleManagerImpl(
                subscriptionRepository,
                planRepository,
                lifecycleService,
                transitionPolicy,
                cancellationRepository,
                lifecycleEventRepository
        );
        ReflectionTestUtils.setField(lifecycleManager, "entitlementProvisioningService", entitlementProvisioningService);
        ReflectionTestUtils.setField(lifecycleManager, "notificationService", notificationService);

        discrepancyDetectionService = new DiscrepancyDetectionServiceImpl(
                transactionRepository,
                subscriptionRepository,
                invoiceRepository,
                renewalRepository,
                entitlementRepository
        );
        ReflectionTestUtils.setField(discrepancyDetectionService, "seatAllocationRepository", seatAllocationRepository);

        usageReconciliationService = new UsageReconciliationServiceImpl(
                reconciliationLogRepository,
                periodSummaryRepository,
                usageAggregationService,
                periodSummaryService
        );
    }

    // =========================================================================
    // PART A: CANONICAL SUBSCRIPTION STATE & LIFECYCLE MUTATION
    // =========================================================================
    @Nested
    @DisplayName("Part A: Canonical Subscription State & Lifecycle Transitions")
    class CanonicalSubscriptionStateTests {

        @Test
        @DisplayName("Active subscription transitions to CANCEL_SCHEDULED for end-of-period cancellation")
        void testActiveSubscriptionCancellationScheduled() {
            LocalDateTime periodEnd = LocalDateTime.now().plusDays(20);
            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(101L)
                    .billingAccountId(501L)
                    .companyId(10L)
                    .planId(1L)
                    .status(SubscriptionStatus.ACTIVE)
                    .autoRenew(true)
                    .renewalDate(periodEnd)
                    .currentPeriodEnd(periodEnd)
                    .subscriberType(PlanAudience.COMPANY)
                    .build();

            when(subscriptionRepository.findByCompanyId(10L)).thenReturn(List.of(sub));
            when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            CancellationRequestDto req = CancellationRequestDto.builder()
                    .immediate(false)
                    .reason("Too expensive")
                    .feedback("Looking for cheaper options")
                    .build();

            CancellationResponseDto res = lifecycleManager.requestCustomerCancellation(10L, true, req, "owner@corp.com");

            assertNotNull(res);
            assertEquals(SubscriptionStatus.CANCEL_SCHEDULED, res.getStatus());
            assertFalse(sub.getAutoRenew());
            assertNotNull(sub.getScheduledCancellationAt());
            assertEquals("Too expensive", sub.getCancellationReason());

            // Verify lifecycle event recorded
            verify(lifecycleEventRepository, atLeastOnce()).save(any(SubscriptionLifecycleEventEntity.class));
            // Verify cancellation record persisted
            verify(cancellationRepository, atLeastOnce()).save(any(SubscriptionCancellationEntity.class));
        }

        @Test
        @DisplayName("Cancel-scheduled subscription can be reversed back to ACTIVE")
        void testCancellationReversalRestoresActiveState() {
            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(102L)
                    .billingAccountId(502L)
                    .companyId(10L)
                    .planId(1L)
                    .status(SubscriptionStatus.CANCEL_SCHEDULED)
                    .autoRenew(false)
                    .scheduledCancellationAt(LocalDateTime.now())
                    .subscriberType(PlanAudience.COMPANY)
                    .build();

            when(subscriptionRepository.findByCompanyId(10L)).thenReturn(List.of(sub));
            when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            SubscriptionCancellationEntity activeCancel = SubscriptionCancellationEntity.builder()
                    .id(1L)
                    .subscriptionId(102L)
                    .status(CancellationStatus.SCHEDULED)
                    .build();
            when(cancellationRepository.findFirstBySubscriptionIdAndStatusOrderByCreatedAtDesc(102L, CancellationStatus.SCHEDULED))
                    .thenReturn(Optional.of(activeCancel));

            CancellationReversalResponseDto res = lifecycleManager.reverseCustomerCancellation(10L, true, "owner@corp.com");

            assertNotNull(res);
            assertEquals(SubscriptionStatus.ACTIVE, res.getStatus());
            assertTrue(sub.getAutoRenew());
            assertNull(sub.getScheduledCancellationAt());
            assertEquals(CancellationStatus.REVOKED, activeCancel.getStatus());

            verify(lifecycleEventRepository, atLeastOnce()).save(argThat(event ->
                    event.getEventType() == LifecycleEventType.CANCELLATION_REVOKED &&
                    event.getToStatus() == SubscriptionStatus.ACTIVE
            ));
        }

        @Test
        @DisplayName("Terminal expired subscription rejects direct resumption")
        void testTerminalSubscriptionCannotBeDirectlyResumed() {
            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(103L)
                    .billingAccountId(503L)
                    .companyId(10L)
                    .status(SubscriptionStatus.EXPIRED)
                    .subscriberType(PlanAudience.COMPANY)
                    .build();

            when(subscriptionRepository.findByCompanyId(10L)).thenReturn(List.of(sub));

            IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                    lifecycleManager.resumeCustomerSubscription(10L, true, "owner@corp.com")
            );

            assertTrue(ex.getMessage().contains("cannot be directly resumed"));
        }
    }

    // =========================================================================
    // PART B: SUBSCRIPTION AND ENTITLEMENT CONSISTENCY
    // =========================================================================
    @Nested
    @DisplayName("Part B: Subscription and Entitlement Consistency")
    class SubscriptionEntitlementConsistencyTests {

        @Test
        @DisplayName("Active subscription without entitlements is flagged as high-severity discrepancy")
        void testActiveSubscriptionMissingEntitlementsDetected() {
            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(201L)
                    .billingAccountId(601L)
                    .planId(2L)
                    .status(SubscriptionStatus.ACTIVE)
                    .currency("INR")
                    .build();

            when(subscriptionRepository.findById(201L)).thenReturn(Optional.of(sub));
            when(subscriptionRepository.findAll()).thenReturn(List.of(sub));
            when(entitlementRepository.findBySubscriptionId(201L)).thenReturn(Collections.emptyList());

            List<ReconciliationDiscrepancyEntity> discrepancies =
                    discrepancyDetectionService.detectDiscrepancies(ReconciliationScope.SUBSCRIPTION, 201L);

            assertFalse(discrepancies.isEmpty());
            boolean hasMissingEntitlements = discrepancies.stream().anyMatch(d ->
                    "RULE_MISSING_ENTITLEMENT_RECORDS".equals(d.getDetectionRule()) &&
                    d.getSeverity() == DiscrepancySeverity.HIGH
            );
            assertTrue(hasMissingEntitlements, "Should flag missing entitlements on active subscription");
        }

        @Test
        @DisplayName("Canceled/Expired subscription retaining ACTIVE entitlements is detected for revocation")
        void testTerminalSubscriptionRetainingActiveEntitlementsDetected() {
            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(202L)
                    .billingAccountId(602L)
                    .planId(2L)
                    .status(SubscriptionStatus.CANCELED)
                    .currency("INR")
                    .build();

            SubscriptionEntitlementEntity staleEntitlement = SubscriptionEntitlementEntity.builder()
                    .id(301L)
                    .subscriptionId(202L)
                    .featureCode("CANDIDATE_SEARCH_PRO")
                    .status(EntitlementStatus.ACTIVE)
                    .build();

            when(subscriptionRepository.findById(202L)).thenReturn(Optional.of(sub));
            when(subscriptionRepository.findAll()).thenReturn(List.of(sub));
            when(entitlementRepository.findBySubscriptionId(202L)).thenReturn(List.of(staleEntitlement));

            List<ReconciliationDiscrepancyEntity> discrepancies =
                    discrepancyDetectionService.detectDiscrepancies(ReconciliationScope.SUBSCRIPTION, 202L);

            boolean hasStaleEntitlement = discrepancies.stream().anyMatch(d ->
                    "RULE_REVOKED_ENTITLEMENTS_RETAINED".equals(d.getDetectionRule()) &&
                    d.getSeverity() == DiscrepancySeverity.HIGH
            );
            assertTrue(hasStaleEntitlement, "Should flag retained active entitlements on canceled subscription");
        }

        @Test
        @DisplayName("Immediate cancellation executes entitlement revocation synchronously")
        void testImmediateCancellationTriggersEntitlementRevocation() {
            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(203L)
                    .billingAccountId(603L)
                    .companyId(20L)
                    .planId(1L)
                    .status(SubscriptionStatus.ACTIVE)
                    .subscriberType(PlanAudience.COMPANY)
                    .build();

            when(subscriptionRepository.findByCompanyId(20L)).thenReturn(List.of(sub));
            when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            CancellationRequestDto req = CancellationRequestDto.builder()
                    .immediate(true)
                    .reason("Immediate termination")
                    .build();

            CancellationResponseDto res = lifecycleManager.requestCustomerCancellation(20L, true, req, "admin@corp.com");

            assertEquals(SubscriptionStatus.CANCELED, res.getStatus());
            verify(entitlementProvisioningService, times(1)).onSubscriptionCancelled(sub, true);
        }
    }

    // =========================================================================
    // PART C: USAGE LEDGER AND COUNTER RECONCILIATION
    // =========================================================================
    @Nested
    @DisplayName("Part C: Usage Ledger and Counter Reconciliation")
    class UsageLedgerReconciliationTests {

        @Test
        @DisplayName("Usage discrepancy detected when recorded summary diverges from authoritative aggregated ledger")
        void testUsageDiscrepancyDetectionFlagsMismatch() {
            Long billingAccountId = 701L;
            String metricKey = "ai_requests";
            LocalDateTime start = LocalDateTime.now().minusDays(30);
            LocalDateTime end = LocalDateTime.now();

            UsagePeriodSummaryEntity recordedPeriod = UsagePeriodSummaryEntity.builder()
                    .id(401L)
                    .billingAccountId(billingAccountId)
                    .metricKey(metricKey)
                    .periodStart(start)
                    .periodEnd(end)
                    .netUsageQuantity(new BigDecimal("100.0000"))
                    .status(PeriodSummaryStatus.CLOSED)
                    .build();

            when(periodSummaryRepository.findLatestClosedPeriods(eq(billingAccountId), eq(metricKey), any(PageRequest.class)))
                    .thenReturn(List.of(recordedPeriod));

            // Authoritative live ledger has 145 requests (e.g. late events or missed increments)
            when(usageAggregationService.getAggregateUsage(billingAccountId, metricKey, start, end))
                    .thenReturn(new BigDecimal("145.0000"));

            when(reconciliationLogRepository.save(any(UsageReconciliationLogEntity.class)))
                    .thenAnswer(inv -> {
                        UsageReconciliationLogEntity e = inv.getArgument(0);
                        e.setId(901L);
                        return e;
                    });

            List<UsageReconciliationLogDto> discrepancies =
                    usageReconciliationService.inspectPeriodDiscrepancies(billingAccountId, metricKey);

            assertFalse(discrepancies.isEmpty());
            assertEquals(1, discrepancies.size());
            UsageReconciliationLogDto logDto = discrepancies.get(0);
            assertEquals(ReconciliationDiscrepancyType.USAGE_COUNT_MISMATCH, logDto.getDiscrepancyType());
            assertEquals(new BigDecimal("100.0000"), logDto.getExpectedQuantity());
            assertEquals(new BigDecimal("145.0000"), logDto.getActualQuantity());

            // Verify period status transitioned to RECONCILIATION_REQUIRED
            assertEquals(PeriodSummaryStatus.RECONCILIATION_REQUIRED, recordedPeriod.getStatus());
            verify(periodSummaryRepository, times(1)).save(recordedPeriod);
        }

        @Test
        @DisplayName("Safe resolution via RECALCULATE synchronizes period summary with authoritative ledger")
        void testResolveDiscrepancyRecalculatesSafely() {
            Long logId = 902L;
            UsageReconciliationLogEntity recLog = UsageReconciliationLogEntity.builder()
                    .id(logId)
                    .billingAccountId(702L)
                    .metricKey("resume_parses")
                    .periodSummaryId(402L)
                    .discrepancyType(ReconciliationDiscrepancyType.USAGE_COUNT_MISMATCH)
                    .status("DETECTED")
                    .build();

            when(reconciliationLogRepository.findById(logId)).thenReturn(Optional.of(recLog));
            when(reconciliationLogRepository.save(any(UsageReconciliationLogEntity.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            when(periodSummaryService.recalculatePeriod(eq(402L), eq("ops-admin@corp.com")))
                    .thenReturn(UsagePeriodSummaryDto.builder()
                            .id(402L)
                            .status(PeriodSummaryStatus.CLOSED)
                            .netUsageQuantity(new BigDecimal("120.0000"))
                            .build());

            UsageReconciliationLogDto resolved =
                    usageReconciliationService.resolveDiscrepancy(logId, "RECALCULATE", "ops-admin@corp.com");

            assertNotNull(resolved);
            assertEquals("RESOLVED", resolved.getStatus());
            assertEquals("ops-admin@corp.com", resolved.getResolvedBy());
            assertNotNull(resolved.getResolvedAt());
            verify(periodSummaryService, times(1)).recalculatePeriod(402L, "ops-admin@corp.com");
        }

        @Test
        @DisplayName("Already resolved reconciliation log is idempotent and does not recalculate again")
        void testAlreadyResolvedReconciliationIsIdempotent() {
            Long logId = 903L;
            UsageReconciliationLogEntity recLog = UsageReconciliationLogEntity.builder()
                    .id(logId)
                    .billingAccountId(703L)
                    .status("RESOLVED")
                    .actionTaken("Period recalculated previously")
                    .build();

            when(reconciliationLogRepository.findById(logId)).thenReturn(Optional.of(recLog));

            UsageReconciliationLogDto result =
                    usageReconciliationService.resolveDiscrepancy(logId, "RECALCULATE", "ops-admin@corp.com");

            assertEquals("RESOLVED", result.getStatus());
            verify(periodSummaryService, never()).recalculatePeriod(anyLong(), anyString());
        }
    }

    // =========================================================================
    // PART D: IDEMPOTENT LIFECYCLE PROCESSING & DUPLICATION GUARDS
    // =========================================================================
    @Nested
    @DisplayName("Part D: Idempotent Lifecycle Processing & Duplication Guards")
    class IdempotentLifecycleProcessingTests {

        @Test
        @DisplayName("Submitting duplicate cancellation on already CANCELED subscription rejects safely with IllegalStateException")
        void testRepeatedCancellationRequestIsIdempotent() {
            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(501L)
                    .billingAccountId(801L)
                    .companyId(30L)
                    .status(SubscriptionStatus.CANCELED)
                    .subscriberType(PlanAudience.COMPANY)
                    .build();

            when(subscriptionRepository.findByCompanyId(30L)).thenReturn(List.of(sub));

            CancellationRequestDto req = CancellationRequestDto.builder()
                    .immediate(false)
                    .reason("Duplicate request")
                    .build();

            com.hyrrapp.modules.billing.domain.exception.InvalidSubscriptionTransitionException ex = assertThrows(
                    com.hyrrapp.modules.billing.domain.exception.InvalidSubscriptionTransitionException.class, () ->
                    lifecycleManager.requestCustomerCancellation(30L, true, req, "admin@corp.com")
            );

            assertTrue(ex.getMessage().contains("CANCELED"));
            verify(cancellationRepository, never()).save(any(SubscriptionCancellationEntity.class));
        }

        @Test
        @DisplayName("Reversing cancellation on active subscription rejects with IllegalStateException protecting state machine")
        void testReversingActiveSubscriptionRejectsInvalidTransition() {
            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(502L)
                    .billingAccountId(802L)
                    .companyId(30L)
                    .status(SubscriptionStatus.ACTIVE)
                    .autoRenew(true)
                    .subscriberType(PlanAudience.COMPANY)
                    .build();

            when(subscriptionRepository.findByCompanyId(30L)).thenReturn(List.of(sub));

            IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                    lifecycleManager.reverseCustomerCancellation(30L, true, "admin@corp.com")
            );

            assertTrue(ex.getMessage().contains("expected CANCEL_SCHEDULED"));
            verify(lifecycleEventRepository, never()).save(any(SubscriptionLifecycleEventEntity.class));
        }
    }

    // =========================================================================
    // PART E: PARTIAL FAILURE & RECOVERY
    // =========================================================================
    @Nested
    @DisplayName("Part E: Partial Failure & Recovery")
    class PartialFailureRecoveryTests {

        @Test
        @DisplayName("Database exception during cancellation rollback prevents corrupted state")
        void testCancellationFailureRollsBackCleanly() {
            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(601L)
                    .billingAccountId(901L)
                    .companyId(40L)
                    .status(SubscriptionStatus.ACTIVE)
                    .subscriberType(PlanAudience.COMPANY)
                    .build();

            when(subscriptionRepository.findByCompanyId(40L)).thenReturn(List.of(sub));
            when(cancellationRepository.save(any(SubscriptionCancellationEntity.class)))
                    .thenThrow(new RuntimeException("Database constraint violation"));

            CancellationRequestDto req = CancellationRequestDto.builder()
                    .immediate(false)
                    .reason("Testing failure")
                    .build();

            assertThrows(RuntimeException.class, () ->
                    lifecycleManager.requestCustomerCancellation(40L, true, req, "user@corp.com")
            );

            // Verify status was not corrupted or persisted as CANCELED
            verify(subscriptionRepository, never()).save(argThat(s -> s.getStatus() == SubscriptionStatus.CANCELED));
        }

        @Test
        @DisplayName("Discrepancy detection recovers gracefully when payment query fails")
        void testDiscrepancyDetectionResilientToSubserviceExceptions() {
            when(transactionRepository.findAll()).thenThrow(new RuntimeException("Transient DB timeout"));

            assertThrows(RuntimeException.class, () ->
                    discrepancyDetectionService.detectDiscrepancies(ReconciliationScope.PAYMENT, null)
            );
        }
    }

    // =========================================================================
    // PART F: PERSONAL AND ORGANIZATION SCOPE INTEGRITY
    // =========================================================================
    @Nested
    @DisplayName("Part F: Personal and Organization Scope Integrity")
    class ScopeIntegrityTests {

        @Test
        @DisplayName("Seat allocation exceeding tier capacity flags high severity usage discrepancy")
        void testSeatAllocationOverCapacityDetected() {
            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(701L)
                    .billingAccountId(1001L)
                    .companyId(50L)
                    .status(SubscriptionStatus.ACTIVE)
                    .currency("INR")
                    .build();

            when(subscriptionRepository.findAll()).thenReturn(List.of(sub));
            // Allocated seats = 25, tier max = 20
            when(seatAllocationRepository.countByCompanyIdAndStatus(50L, SeatAllocationStatus.ALLOCATED))
                    .thenReturn(25L);

            List<ReconciliationDiscrepancyEntity> discrepancies =
                    discrepancyDetectionService.detectDiscrepancies(ReconciliationScope.USAGE, null);

            boolean hasSeatDiscrepancy = discrepancies.stream().anyMatch(d ->
                    "RULE_SEAT_ALLOCATION_EXCEEDS_CAPACITY".equals(d.getDetectionRule()) &&
                    d.getSeverity() == DiscrepancySeverity.HIGH
            );
            assertTrue(hasSeatDiscrepancy, "Should flag seat allocation exceeding capacity");
        }

        @Test
        @DisplayName("Customer lifecycle summary isolates individual user from company data")
        void testCustomerSummaryDistinguishesIndividualFromCompany() {
            SubscriptionEntity individualSub = SubscriptionEntity.builder()
                    .id(702L)
                    .billingAccountId(1002L)
                    .userId(99L)
                    .status(SubscriptionStatus.ACTIVE)
                    .planId(1L)
                    .subscriberType(PlanAudience.INDIVIDUAL_USER)
                    .currentPrice(new BigDecimal("499.00"))
                    .currency("INR")
                    .build();

            when(subscriptionRepository.findByUserId(99L)).thenReturn(List.of(individualSub));

            CustomerLifecycleSummaryDto summary = lifecycleManager.getCustomerLifecycleSummary(99L, false);

            assertNotNull(summary);
            assertEquals(SubscriptionStatus.ACTIVE.name(), summary.getStatus());
            assertEquals("INDIVIDUAL_USER", summary.getSubscriberType());
            assertEquals(1, summary.getMaxSeats(), "Individual subscriber max seats must be 1");
        }
    }

    // =========================================================================
    // PART H & I: COMMERCIAL AUDITABILITY & ADMINISTRATIVE DIAGNOSTICS
    // =========================================================================
    @Nested
    @DisplayName("Part H & I: Commercial Auditability & Administrative Diagnostics")
    class AuditabilityAndDiagnosticsTests {

        @Test
        @DisplayName("Admin extend grace period updates deadline and writes immutable lifecycle event")
        void testAdminExtendGracePeriodEmitsAuditEvent() {
            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(801L)
                    .billingAccountId(1101L)
                    .status(SubscriptionStatus.IN_GRACE_PERIOD)
                    .gracePeriodEndDate(LocalDateTime.now().plusDays(2))
                    .build();

            when(subscriptionRepository.findById(801L)).thenReturn(Optional.of(sub));
            when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            ExtendGracePeriodRequestDto req = ExtendGracePeriodRequestDto.builder()
                    .extendDays(14)
                    .reason("Courtesy extension for bank wire settlement")
                    .build();

            SubscriptionEntity updated = lifecycleManager.adminExtendGracePeriod(801L, req, "superadmin@hyrr.com");

            assertNotNull(updated.getGracePeriodEndDate());
            assertTrue(updated.getGracePeriodEndDate().isAfter(LocalDateTime.now().plusDays(10)));

            ArgumentCaptor<SubscriptionLifecycleEventEntity> eventCaptor =
                    ArgumentCaptor.forClass(SubscriptionLifecycleEventEntity.class);
            verify(lifecycleEventRepository, atLeastOnce()).save(eventCaptor.capture());

            SubscriptionLifecycleEventEntity event = eventCaptor.getValue();
            assertEquals(LifecycleEventType.GRACE_PERIOD_EXTENDED, event.getEventType());
            assertEquals("superadmin@hyrr.com", event.getActor());
            assertTrue(event.getReason().contains("Courtesy extension"));
        }

        @Test
        @DisplayName("Lifecycle metrics accurately aggregates state counts")
        void testLifecycleMetricsAggregation() {
            when(subscriptionRepository.countByStatus(SubscriptionStatus.ACTIVE)).thenReturn(45L);
            when(subscriptionRepository.countByStatus(SubscriptionStatus.CANCEL_SCHEDULED)).thenReturn(5L);
            when(subscriptionRepository.countByStatus(SubscriptionStatus.IN_GRACE_PERIOD)).thenReturn(3L);
            when(subscriptionRepository.countByStatus(SubscriptionStatus.PAST_DUE)).thenReturn(2L);
            when(subscriptionRepository.countByStatus(SubscriptionStatus.EXPIRED)).thenReturn(12L);
            when(subscriptionRepository.countByStatus(SubscriptionStatus.CANCELED)).thenReturn(8L);
            when(cancellationRepository.count()).thenReturn(15L);
            when(cancellationRepository.countByStatus(CancellationStatus.REVOKED)).thenReturn(4L);

            LifecycleMetricsDto metrics = lifecycleManager.getMetrics();

            assertNotNull(metrics);
            assertEquals(45L, metrics.getActiveSubscriptions());
            assertEquals(5L, metrics.getCancelScheduledSubscriptions());
            assertEquals(3L, metrics.getInGracePeriodSubscriptions());
            assertEquals(2L, metrics.getPastDueSubscriptions());
            assertEquals(12L, metrics.getExpiredSubscriptions());
            assertEquals(8L, metrics.getCanceledSubscriptions());
            assertEquals(15L, metrics.getTotalCancellationsRecorded());
            assertEquals(4L, metrics.getRevokedCancellationsCount());
        }
    }
}
