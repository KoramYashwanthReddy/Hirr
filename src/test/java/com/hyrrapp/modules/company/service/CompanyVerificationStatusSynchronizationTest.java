package com.hyrrapp.modules.company.service;

import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.company.dto.ReconciliationReportResponse;
import com.hyrrapp.modules.company.dto.VerificationSyncStatusResponse;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.event.CompanyVerificationStatusChangedEvent;
import com.hyrrapp.modules.company.repository.CompanyOnboardingRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationSyncEventRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@DisplayName("Module 25: Company Verification Status Synchronization Tests")
class CompanyVerificationStatusSynchronizationTest {

    private CompanyVerificationCaseRepository caseRepository;
    private CompanyRepository companyRepository;
    private CompanyOnboardingRepository onboardingRepository;
    private CompanyVerificationSyncEventRepository syncEventRepository;
    private CacheInvalidationService cacheInvalidationService;
    private DomainEventPublisher domainEventPublisher;
    private ApplicationEventPublisher applicationEventPublisher;

    private CompanyVerificationStatusSynchronizationService syncService;

    private Company testCompany;
    private CompanyVerificationCase testCase;
    private CompanyOnboarding testOnboarding;

    @BeforeEach
    void setUp() {
        caseRepository = mock(CompanyVerificationCaseRepository.class);
        companyRepository = mock(CompanyRepository.class);
        onboardingRepository = mock(CompanyOnboardingRepository.class);
        syncEventRepository = mock(CompanyVerificationSyncEventRepository.class);
        cacheInvalidationService = mock(CacheInvalidationService.class);
        domainEventPublisher = mock(DomainEventPublisher.class);
        applicationEventPublisher = mock(ApplicationEventPublisher.class);

        syncService = new CompanyVerificationStatusSynchronizationService(
                caseRepository,
                companyRepository,
                onboardingRepository,
                syncEventRepository,
                cacheInvalidationService,
                domainEventPublisher,
                applicationEventPublisher
        );

        testCompany = Company.builder()
                .id(100L)
                .name("Acme Enterprise Corp")
                .verificationStatus("SUBMITTED")
                .verification("IN_PROGRESS")
                .status("INACTIVE")
                .build();

        testCase = CompanyVerificationCase.builder()
                .id(200L)
                .company(testCompany)
                .status(VerificationCaseStatus.SUBMITTED)
                .version(1L)
                .syncStatus("SYNCHRONIZED")
                .build();

        testOnboarding = CompanyOnboarding.builder()
                .id(300L)
                .company(testCompany)
                .verificationCompleted(false)
                .build();

        when(companyRepository.findById(100L)).thenReturn(Optional.of(testCompany));
        when(caseRepository.findById(200L)).thenReturn(Optional.of(testCase));
        when(caseRepository.findByCompanyId(100L)).thenReturn(Optional.of(testCase));
        when(onboardingRepository.findByCompanyId(100L)).thenReturn(Optional.of(testOnboarding));
        when(caseRepository.saveAndFlush(any(CompanyVerificationCase.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Nested
    @DisplayName("Status Transition Matrix Validation Tests")
    class TransitionValidationTests {

        @Test
        @DisplayName("Valid transitions are permitted by validator")
        void testValidTransitions() {
            assertTrue(CompanyVerificationStatusValidator.isValidTransition(VerificationCaseStatus.DRAFT, VerificationCaseStatus.SUBMITTED));
            assertTrue(CompanyVerificationStatusValidator.isValidTransition(VerificationCaseStatus.SUBMITTED, VerificationCaseStatus.UNDER_REVIEW));
            assertTrue(CompanyVerificationStatusValidator.isValidTransition(VerificationCaseStatus.UNDER_REVIEW, VerificationCaseStatus.CHANGES_REQUESTED));
            assertTrue(CompanyVerificationStatusValidator.isValidTransition(VerificationCaseStatus.CHANGES_REQUESTED, VerificationCaseStatus.SUBMITTED));
            assertTrue(CompanyVerificationStatusValidator.isValidTransition(VerificationCaseStatus.UNDER_REVIEW, VerificationCaseStatus.APPROVED));
            assertTrue(CompanyVerificationStatusValidator.isValidTransition(VerificationCaseStatus.UNDER_REVIEW, VerificationCaseStatus.REJECTED));
            assertTrue(CompanyVerificationStatusValidator.isValidTransition(VerificationCaseStatus.APPROVED, VerificationCaseStatus.SUSPENDED));
        }

        @Test
        @DisplayName("Invalid transitions are rejected with BadRequestException or boolean false")
        void testInvalidTransitionsThrow() {
            // Cannot jump from DRAFT to APPROVED directly
            assertFalse(CompanyVerificationStatusValidator.isValidTransition(VerificationCaseStatus.DRAFT, VerificationCaseStatus.APPROVED));
            assertThrows(Exception.class, () ->
                    CompanyVerificationStatusValidator.validateTransition(VerificationCaseStatus.DRAFT, VerificationCaseStatus.APPROVED));

            // Cannot jump from REJECTED to APPROVED
            assertFalse(CompanyVerificationStatusValidator.isValidTransition(VerificationCaseStatus.REJECTED, VerificationCaseStatus.APPROVED));
            assertThrows(Exception.class, () ->
                    CompanyVerificationStatusValidator.validateTransition(VerificationCaseStatus.REJECTED, VerificationCaseStatus.APPROVED));

            // Cannot transition from CANCELLED to APPROVED directly
            assertFalse(CompanyVerificationStatusValidator.isValidTransition(VerificationCaseStatus.CANCELLED, VerificationCaseStatus.APPROVED));
            assertThrows(Exception.class, () ->
                    CompanyVerificationStatusValidator.validateTransition(VerificationCaseStatus.CANCELLED, VerificationCaseStatus.APPROVED));
        }
    }

    @Nested
    @DisplayName("Authoritative Status Synchronization Tests")
    class SynchronizationTests {

        @Test
        @DisplayName("Approving a case synchronizes Company, Onboarding, emits event and invalidates cache")
        void testSynchronizeStatusApproved() {
            testCase.setStatus(VerificationCaseStatus.UNDER_REVIEW);

            syncService.synchronizeStatus(testCase, VerificationCaseStatus.APPROVED, "Senior Reviewer", "All KYC and Tax criteria met");

            // 1. Authoritative case updated
            assertEquals(VerificationCaseStatus.APPROVED, testCase.getStatus());
            assertEquals("SYNCED", testCase.getSyncStatus());
            assertNotNull(testCase.getLastSyncedAt());

            // 2. Company record synchronized
            assertEquals("APPROVED", testCompany.getVerificationStatus());
            assertEquals("VERIFIED", testCompany.getVerification());
            assertEquals("ACTIVE", testCompany.getStatus());

            // 3. Onboarding record marked complete
            assertTrue(testOnboarding.isVerificationCompleted());

            // 4. Cache invalidated
            verify(cacheInvalidationService).invalidateCompanyVerification(100L);

            // 5. Sync event logged
            verify(syncEventRepository).save(any(CompanyVerificationSyncEvent.class));

            // 6. Domain event published
            verify(applicationEventPublisher).publishEvent(any(CompanyVerificationStatusChangedEvent.class));
        }

        @Test
        @DisplayName("Rejecting a case sets Company to REJECTED and leaves Onboarding incomplete")
        void testSynchronizeStatusRejected() {
            testCase.setStatus(VerificationCaseStatus.UNDER_REVIEW);

            syncService.synchronizeStatus(testCase, VerificationCaseStatus.REJECTED, "Risk Officer", "Fraudulent incorporation document");

            assertEquals(VerificationCaseStatus.REJECTED, testCase.getStatus());
            assertEquals("REJECTED", testCompany.getVerificationStatus());
            assertEquals("UNVERIFIED", testCompany.getVerification());
            assertFalse(testOnboarding.isVerificationCompleted());
            verify(cacheInvalidationService).invalidateCompanyVerification(100L);
        }

        @Test
        @DisplayName("Requesting changes sets Company to CHANGES_REQUESTED")
        void testSynchronizeStatusChangesRequested() {
            testCase.setStatus(VerificationCaseStatus.UNDER_REVIEW);

            syncService.synchronizeStatus(testCase, VerificationCaseStatus.CHANGES_REQUESTED, "KYC Analyst", "Document blurry");

            assertEquals(VerificationCaseStatus.CHANGES_REQUESTED, testCase.getStatus());
            assertEquals("CHANGES_REQUESTED", testCompany.getVerificationStatus());
            assertEquals("UNVERIFIED", testCompany.getVerification());
            assertFalse(testOnboarding.isVerificationCompleted());
        }
    }

    @Nested
    @DisplayName("Out-of-Order, Stale, and Duplicate Event Handling")
    class EventHandlingTests {

        @Test
        @DisplayName("Stale event with smaller aggregate version is rejected")
        void testStaleEventRejection() {
            testCase.setStatus(VerificationCaseStatus.APPROVED);
            testCase.setVersion(5L);

            CompanyVerificationStatusChangedEvent staleEvent = CompanyVerificationStatusChangedEvent.builder()
                    .eventId("event-stale-001")
                    .caseId(200L)
                    .companyId(100L)
                    .fromStatus(VerificationCaseStatus.SUBMITTED)
                    .toStatus(VerificationCaseStatus.UNDER_REVIEW)
                    .aggregateVersion(3L) // Stale version! (current case version is 5L)
                    .actorEmail("old-actor")
                    .reason("Stale reason")
                    .occurredAt(LocalDateTime.now().minusHours(2))
                    .build();

            boolean processed = syncService.applyIncomingEvent(staleEvent);

            assertFalse(processed, "Stale event must be rejected");
            assertEquals(VerificationCaseStatus.APPROVED, testCase.getStatus(), "Authoritative status must NOT be altered by stale event");
            verify(companyRepository, never()).save(any());
        }

        @Test
        @DisplayName("Duplicate event with same eventId is skipped idempotently")
        void testDuplicateEventIdempotency() {
            testCase.setStatus(VerificationCaseStatus.UNDER_REVIEW);
            testCase.setVersion(2L);

            when(syncEventRepository.existsByEventId("event-dup-999")).thenReturn(true);

            CompanyVerificationStatusChangedEvent dupEvent = CompanyVerificationStatusChangedEvent.builder()
                    .eventId("event-dup-999")
                    .caseId(200L)
                    .companyId(100L)
                    .fromStatus(VerificationCaseStatus.UNDER_REVIEW)
                    .toStatus(VerificationCaseStatus.APPROVED)
                    .aggregateVersion(3L)
                    .actorEmail("reviewer")
                    .reason("Duplicate approval attempt")
                    .occurredAt(LocalDateTime.now())
                    .build();

            boolean processed = syncService.applyIncomingEvent(dupEvent);

            assertFalse(processed, "Duplicate event must be ignored");
            assertEquals(VerificationCaseStatus.UNDER_REVIEW, testCase.getStatus(), "Status must not change on duplicate event");
            verify(companyRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("Status Reconciliation & Drift Detection")
    class ReconciliationTests {

        @Test
        @DisplayName("Reconcile detects status drift and repairs Company and Onboarding")
        void testReconcileCompanyDetectsAndRepairsDrift() {
            // Case is APPROVED, but Company was drifted to PENDING and Onboarding is false
            testCase.setStatus(VerificationCaseStatus.APPROVED);
            testCase.setVersion(4L);
            testCompany.setVerificationStatus("PENDING");
            testCompany.setVerification("PENDING");
            testOnboarding.setVerificationCompleted(false);

            ReconciliationReportResponse report = syncService.reconcileCompany(100L, "ReconciliationJob");

            assertEquals(1, report.getTotalEvaluated());
            assertEquals(1, report.getDriftDetectedCount());
            assertEquals(1, report.getRepairedCount());
            assertEquals(0, report.getFailedCount());

            // Verify company and onboarding were repaired to match authoritative APPROVED case
            assertEquals("APPROVED", testCompany.getVerificationStatus());
            assertEquals("VERIFIED", testCompany.getVerification());
            assertEquals("ACTIVE", testCompany.getStatus());
            assertTrue(testOnboarding.isVerificationCompleted());

            verify(companyRepository).saveAndFlush(testCompany);
            verify(onboardingRepository).saveAndFlush(testOnboarding);
            verify(cacheInvalidationService).invalidateCompanyVerification(100L);
        }

        @Test
        @DisplayName("Reconcile reports in-sync when no drift exists")
        void testReconcileCompanyAlreadyInSync() {
            testCase.setStatus(VerificationCaseStatus.APPROVED);
            testCompany.setVerificationStatus("APPROVED");
            testCompany.setVerification("VERIFIED");
            testCompany.setStatus("ACTIVE");
            testOnboarding.setVerificationCompleted(true);

            ReconciliationReportResponse report = syncService.reconcileCompany(100L, "ReconciliationJob");

            assertEquals(1, report.getTotalEvaluated());
            assertEquals(0, report.getDriftDetectedCount());
            assertEquals(0, report.getRepairedCount());
            assertEquals(0, report.getFailedCount());
        }

        @Test
        @DisplayName("getSyncStatus accurately reports sync status and version")
        void testGetSyncStatus() {
            testCase.setStatus(VerificationCaseStatus.APPROVED);
            testCase.setVersion(3L);
            testCompany.setVerificationStatus("APPROVED");
            testCompany.setVerification("VERIFIED");
            testCompany.setStatus("ACTIVE");
            testOnboarding.setVerificationCompleted(true);

            VerificationSyncStatusResponse syncStatus = syncService.getSyncStatus(200L);

            assertNotNull(syncStatus);
            assertTrue(syncStatus.isInSync());
            assertTrue(syncStatus.isRecruitmentEligible());
            assertEquals("APPROVED", syncStatus.getAuthoritativeStatus());
            assertEquals(3L, syncStatus.getAggregateVersion());
        }
    }
}
