package com.hyrrapp.modules.recruitment.consistency;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.saga.SagaCompensationResult;
import com.hyrrapp.common.saga.SagaInstanceRepository;
import com.hyrrapp.common.saga.SagaStep;
import com.hyrrapp.common.saga.SagaStepResult;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.automation.repository.ConsumerInboxRepository;
import com.hyrrapp.modules.calendar.entity.CalendarSyncStatus;
import com.hyrrapp.modules.calendar.entity.ExternalCalendarEvent;
import com.hyrrapp.modules.calendar.repository.ExternalCalendarEventRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recruitment.consistency.controller.RecruitmentConsistencyOperationsController;
import com.hyrrapp.modules.recruitment.consistency.dto.*;
import com.hyrrapp.modules.recruitment.consistency.entity.RecruitmentReconciliationLog;
import com.hyrrapp.modules.recruitment.consistency.enums.CompensationEligibility;
import com.hyrrapp.modules.recruitment.consistency.enums.ReconciliationStatus;
import com.hyrrapp.modules.recruitment.consistency.enums.ReconciliationType;
import com.hyrrapp.modules.recruitment.consistency.repository.RecruitmentReconciliationLogRepository;
import com.hyrrapp.modules.recruitment.consistency.saga.RecruitmentOnboardingContext;
import com.hyrrapp.modules.recruitment.consistency.saga.RecruitmentOnboardingSagaDefinition;
import com.hyrrapp.modules.recruitment.consistency.service.RecruitmentCompensationGuard;
import com.hyrrapp.modules.recruitment.consistency.service.impl.RecruitmentDistributedConsistencyServiceImpl;
import com.hyrrapp.modules.recruitment.entity.FinalHiringConfirmation;
import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.entity.PreHireWorkflow;
import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import com.hyrrapp.modules.recruitment.enums.PreHireWorkflowStatus;
import com.hyrrapp.modules.recruitment.repository.FinalHiringConfirmationRepository;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import com.hyrrapp.modules.recruitment.repository.PreHireWorkflowRepository;
import com.hyrrapp.modules.recruitment.service.RecruitmentCommunicationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Enterprise Recruitment Distributed Consistency, Compensation & Recovery Verification Suite (Module 31).
 *
 * Verifies:
 * 1. Offer Acceptance to Onboarding Reconciliation (Cross-boundary forward recovery)
 * 2. Final Hiring Confirmation to Application Pipeline Status Reconciliation
 * 3. Scheduled Interview to External Calendar Sync Reconciliation & Timeout Recovery
 * 4. Compensation Policy Guard:
 *    - Interview cancellation authorized compensation (calendar invite cancellation)
 *    - Pre-acceptance offer retraction authorized compensation
 *    - Post-acceptance offer retraction rejection (Manual HR/Legal Intervention Required)
 *    - Final hiring confirmation reversal prohibition (Strictly Forbidden by Policy)
 * 5. Full Multi-Workflow Automated Reconciliation Sweep
 * 6. Recruitment Onboarding Saga Orchestration & Reversible Step Compensation
 * 7. Operational REST Controller Telemetry, Sweeps & Compensations
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 31: Recruitment Distributed Consistency, Compensation & Recovery Verification")
public class RecruitmentDistributedConsistencyAndRecoveryTest {

    private static final Long COMPANY_ID = 500L;
    private static final Long OFFER_ID = 3001L;
    private static final Long APPLICATION_ID = 1001L;
    private static final Long CANDIDATE_ID = 2002L;
    private static final Long INTERVIEW_ID = 4001L;
    private static final Long CONFIRMATION_ID = 5001L;

    @Mock private JobOfferRepository jobOfferRepository;
    @Mock private PreHireWorkflowRepository preHireWorkflowRepository;
    @Mock private FinalHiringConfirmationRepository finalHiringConfirmationRepository;
    @Mock private JobApplicationRepository jobApplicationRepository;
    @Mock private InterviewRepository interviewRepository;
    @Mock private ExternalCalendarEventRepository externalCalendarEventRepository;
    @Mock private RecruitmentReconciliationLogRepository reconciliationLogRepository;
    @Mock private SagaInstanceRepository sagaInstanceRepository;
    @Mock private ConsumerInboxRepository consumerInboxRepository;
    @Mock private RecruitmentCommunicationService communicationService;

    private RecruitmentCompensationGuard compensationGuard;
    private RecruitmentDistributedConsistencyServiceImpl consistencyService;
    private RecruitmentOnboardingSagaDefinition onboardingSagaDefinition;
    private RecruitmentConsistencyOperationsController operationsController;

    private final List<RecruitmentReconciliationLog> persistedLogs = new ArrayList<>();

    @BeforeEach
    void setUp() {
        persistedLogs.clear();

        compensationGuard = new RecruitmentCompensationGuard();
        consistencyService = new RecruitmentDistributedConsistencyServiceImpl(
                jobOfferRepository,
                preHireWorkflowRepository,
                finalHiringConfirmationRepository,
                jobApplicationRepository,
                interviewRepository,
                externalCalendarEventRepository,
                reconciliationLogRepository,
                compensationGuard
        );

        onboardingSagaDefinition = new RecruitmentOnboardingSagaDefinition(
                jobOfferRepository,
                preHireWorkflowRepository,
                jobApplicationRepository,
                communicationService
        );

        operationsController = new RecruitmentConsistencyOperationsController(consistencyService);

        when(reconciliationLogRepository.save(any(RecruitmentReconciliationLog.class)))
                .thenAnswer(inv -> {
                    RecruitmentReconciliationLog log = inv.getArgument(0);
                    if (log.getId() == null) {
                        log.setId((long) (persistedLogs.size() + 1));
                    }
                    persistedLogs.add(log);
                    return log;
                });
    }

    @Nested
    @DisplayName("1. Offer Acceptance & Onboarding Staging Reconciliation")
    class OfferAcceptanceReconciliationTests {

        @Test
        @DisplayName("Reconciliation detects missing PreHireWorkflow for accepted offer and forward-recovers cleanly")
        void testReconcileMissingPreHireWorkflowForwardRecovers() {
            JobOffer acceptedOffer = JobOffer.builder()
                    .id(OFFER_ID)
                    .companyId(COMPANY_ID)
                    .applicationId(APPLICATION_ID)
                    .candidateId(CANDIDATE_ID)
                    .version(1L)
                    .status(OfferStatus.ACCEPTED)
                    .build();

            when(jobOfferRepository.findByIdAndCompanyId(OFFER_ID, COMPANY_ID)).thenReturn(Optional.of(acceptedOffer));
            when(preHireWorkflowRepository.existsByApplicationId(APPLICATION_ID)).thenReturn(false);

            ReconciliationDiscrepancyDto result = consistencyService.reconcileOfferAcceptance(COMPANY_ID, OFFER_ID, "RECRUITER");

            assertThat(result.getStatus()).isEqualTo(ReconciliationStatus.RECONCILED);
            assertThat(result.getActionTaken()).isEqualTo("FORWARD_RECOVERY_PREHIRE_STAGED");
            verify(preHireWorkflowRepository, times(1)).save(any(PreHireWorkflow.class));
        }

        @Test
        @DisplayName("Reconciliation returns CONSISTENT when PreHireWorkflow already exists for accepted offer")
        void testReconcileExistingPreHireWorkflowIsConsistent() {
            JobOffer acceptedOffer = JobOffer.builder()
                    .id(OFFER_ID)
                    .companyId(COMPANY_ID)
                    .applicationId(APPLICATION_ID)
                    .candidateId(CANDIDATE_ID)
                    .version(1L)
                    .status(OfferStatus.ACCEPTED)
                    .build();

            when(jobOfferRepository.findByIdAndCompanyId(OFFER_ID, COMPANY_ID)).thenReturn(Optional.of(acceptedOffer));
            when(preHireWorkflowRepository.existsByApplicationId(APPLICATION_ID)).thenReturn(true);

            ReconciliationDiscrepancyDto result = consistencyService.reconcileOfferAcceptance(COMPANY_ID, OFFER_ID, "RECRUITER");

            assertThat(result.getStatus()).isEqualTo(ReconciliationStatus.CONSISTENT);
            assertThat(result.getActionTaken()).isEqualTo("NONE");
            verify(preHireWorkflowRepository, never()).save(any(PreHireWorkflow.class));
        }

        @Test
        @DisplayName("Reconciliation returns CONSISTENT when offer is in EXTENDED or DRAFT state")
        void testReconcileUnacceptedOfferIsConsistent() {
            JobOffer pendingOffer = JobOffer.builder()
                    .id(OFFER_ID)
                    .companyId(COMPANY_ID)
                    .applicationId(APPLICATION_ID)
                    .status(OfferStatus.EXTENDED)
                    .build();

            when(jobOfferRepository.findByIdAndCompanyId(OFFER_ID, COMPANY_ID)).thenReturn(Optional.of(pendingOffer));

            ReconciliationDiscrepancyDto result = consistencyService.reconcileOfferAcceptance(COMPANY_ID, OFFER_ID, "RECRUITER");

            assertThat(result.getStatus()).isEqualTo(ReconciliationStatus.CONSISTENT);
            verify(preHireWorkflowRepository, never()).save(any(PreHireWorkflow.class));
        }
    }

    @Nested
    @DisplayName("2. Final Hiring Confirmation to Application Pipeline Reconciliation")
    class FinalHiringReconciliationTests {

        @Test
        @DisplayName("Reconciliation forward-recovers JobApplication to HIRED when FinalHiringConfirmation exists")
        void testReconcileFinalHiringConfirmationForwardRecovers() {
            FinalHiringConfirmation confirmation = FinalHiringConfirmation.builder()
                    .id(CONFIRMATION_ID)
                    .workflowId(999L)
                    .applicationId(APPLICATION_ID)
                    .companyId(COMPANY_ID)
                    .confirmedAt(LocalDateTime.now())
                    .build();

            JobApplication application = JobApplication.builder()
                    .id(APPLICATION_ID)
                    .companyId(COMPANY_ID)
                    .status(ApplicationStatus.OFFER) // Downstream sync previously lagged
                    .build();

            when(finalHiringConfirmationRepository.findById(CONFIRMATION_ID)).thenReturn(Optional.of(confirmation));
            when(jobApplicationRepository.findById(APPLICATION_ID)).thenReturn(Optional.of(application));

            ReconciliationDiscrepancyDto result = consistencyService.reconcileFinalHiring(COMPANY_ID, CONFIRMATION_ID, "RECRUITER");

            assertThat(result.getStatus()).isEqualTo(ReconciliationStatus.RECONCILED);
            assertThat(result.getActionTaken()).isEqualTo("FORWARD_RECOVERY_APPLICATION_HIRED_SET");
            assertThat(application.getStatus()).isEqualTo(ApplicationStatus.HIRED);
            verify(jobApplicationRepository, times(1)).save(application);
        }

        @Test
        @DisplayName("Reconciliation returns CONSISTENT when JobApplication is already HIRED")
        void testReconcileFinalHiringAlreadyConsistent() {
            FinalHiringConfirmation confirmation = FinalHiringConfirmation.builder()
                    .id(CONFIRMATION_ID)
                    .workflowId(999L)
                    .applicationId(APPLICATION_ID)
                    .companyId(COMPANY_ID)
                    .build();

            JobApplication application = JobApplication.builder()
                    .id(APPLICATION_ID)
                    .companyId(COMPANY_ID)
                    .status(ApplicationStatus.HIRED)
                    .build();

            when(finalHiringConfirmationRepository.findById(CONFIRMATION_ID)).thenReturn(Optional.of(confirmation));
            when(jobApplicationRepository.findById(APPLICATION_ID)).thenReturn(Optional.of(application));

            ReconciliationDiscrepancyDto result = consistencyService.reconcileFinalHiring(COMPANY_ID, CONFIRMATION_ID, "RECRUITER");

            assertThat(result.getStatus()).isEqualTo(ReconciliationStatus.CONSISTENT);
            verify(jobApplicationRepository, never()).save(any(JobApplication.class));
        }
    }

    @Nested
    @DisplayName("3. Scheduled Interview to External Calendar Sync Reconciliation")
    class InterviewCalendarReconciliationTests {

        @Test
        @DisplayName("Reconciliation resets FAILED external calendar sync status to PENDING for retry")
        void testReconcileFailedCalendarSyncResetsToPending() {
            Interview interview = Interview.builder()
                    .id(INTERVIEW_ID)
                    .companyId(COMPANY_ID)
                    .status(InterviewStatus.SCHEDULED)
                    .build();

            ExternalCalendarEvent mapping = ExternalCalendarEvent.builder()
                    .id(88L)
                    .interview(interview)
                    .syncStatus(CalendarSyncStatus.FAILED)
                    .build();

            when(interviewRepository.findByIdAndCompanyId(INTERVIEW_ID, COMPANY_ID)).thenReturn(Optional.of(interview));
            when(externalCalendarEventRepository.findByInterviewId(INTERVIEW_ID)).thenReturn(List.of(mapping));

            ReconciliationDiscrepancyDto result = consistencyService.reconcileInterviewCalendarSync(COMPANY_ID, INTERVIEW_ID, "RECRUITER");

            assertThat(result.getStatus()).isEqualTo(ReconciliationStatus.RECONCILED);
            assertThat(result.getActionTaken()).isEqualTo("CALENDAR_SYNC_RETRY_SCHEDULED");
            assertThat(mapping.getSyncStatus()).isEqualTo(CalendarSyncStatus.PENDING);
            verify(externalCalendarEventRepository, times(1)).save(mapping);
        }

        @Test
        @DisplayName("Reconciliation returns CONSISTENT when external calendar mapping is SYNCED")
        void testReconcileCalendarSyncAlreadySynced() {
            Interview interview = Interview.builder()
                    .id(INTERVIEW_ID)
                    .companyId(COMPANY_ID)
                    .status(InterviewStatus.SCHEDULED)
                    .build();

            ExternalCalendarEvent mapping = ExternalCalendarEvent.builder()
                    .id(88L)
                    .interview(interview)
                    .syncStatus(CalendarSyncStatus.SYNCED)
                    .build();

            when(interviewRepository.findByIdAndCompanyId(INTERVIEW_ID, COMPANY_ID)).thenReturn(Optional.of(interview));
            when(externalCalendarEventRepository.findByInterviewId(INTERVIEW_ID)).thenReturn(List.of(mapping));

            ReconciliationDiscrepancyDto result = consistencyService.reconcileInterviewCalendarSync(COMPANY_ID, INTERVIEW_ID, "RECRUITER");

            assertThat(result.getStatus()).isEqualTo(ReconciliationStatus.CONSISTENT);
            verify(externalCalendarEventRepository, never()).save(any(ExternalCalendarEvent.class));
        }
    }

    @Nested
    @DisplayName("4. Compensation Safety & Policy Guard Enforcement")
    class CompensationPolicyTests {

        @Test
        @DisplayName("Authorized interview cancellation marks interview CANCELLED and revokes external calendar events")
        void testCompensateInterviewCancellationAuthorized() {
            Interview interview = Interview.builder()
                    .id(INTERVIEW_ID)
                    .companyId(COMPANY_ID)
                    .status(InterviewStatus.SCHEDULED)
                    .build();

            ExternalCalendarEvent mapping = ExternalCalendarEvent.builder()
                    .id(88L)
                    .interview(interview)
                    .syncStatus(CalendarSyncStatus.SYNCED)
                    .build();

            when(interviewRepository.findByIdAndCompanyId(INTERVIEW_ID, COMPANY_ID)).thenReturn(Optional.of(interview));
            when(externalCalendarEventRepository.findByInterviewId(INTERVIEW_ID)).thenReturn(List.of(mapping));

            CompensationResultDto result = consistencyService.compensateInterviewCancellation(
                    COMPANY_ID, INTERVIEW_ID, "Candidate requested reschedule", "RECRUITER"
            );

            assertThat(result.isEligible()).isTrue();
            assertThat(result.getEligibilityStatus()).isEqualTo(CompensationEligibility.PERMITTED);
            assertThat(interview.getStatus()).isEqualTo(InterviewStatus.CANCELLED);
            assertThat(mapping.getSyncStatus()).isEqualTo(CalendarSyncStatus.CANCELLED);
            verify(interviewRepository, times(1)).save(interview);
            verify(externalCalendarEventRepository, times(1)).save(mapping);
        }

        @Test
        @DisplayName("Interview compensation is rejected if interview is already COMPLETED")
        void testCompensateCompletedInterviewRejected() {
            Interview interview = Interview.builder()
                    .id(INTERVIEW_ID)
                    .companyId(COMPANY_ID)
                    .status(InterviewStatus.COMPLETED)
                    .build();

            when(interviewRepository.findByIdAndCompanyId(INTERVIEW_ID, COMPANY_ID)).thenReturn(Optional.of(interview));

            CompensationResultDto result = consistencyService.compensateInterviewCancellation(
                    COMPANY_ID, INTERVIEW_ID, "Attempted rollback", "RECRUITER"
            );

            assertThat(result.isEligible()).isFalse();
            assertThat(result.getEligibilityStatus()).isEqualTo(CompensationEligibility.FORBIDDEN_POLICY);
            verify(interviewRepository, never()).save(any(Interview.class));
        }

        @Test
        @DisplayName("Pre-acceptance offer retraction is authorized and marks offer WITHDRAWN")
        void testCompensatePreAcceptanceOfferRetractionAuthorized() {
            JobOffer offer = JobOffer.builder()
                    .id(OFFER_ID)
                    .companyId(COMPANY_ID)
                    .status(OfferStatus.EXTENDED)
                    .build();

            when(jobOfferRepository.findByIdAndCompanyId(OFFER_ID, COMPANY_ID)).thenReturn(Optional.of(offer));

            CompensationResultDto result = consistencyService.compensateOfferRetraction(
                    COMPANY_ID, OFFER_ID, "Position budget frozen", "RECRUITER"
            );

            assertThat(result.isEligible()).isTrue();
            assertThat(result.getEligibilityStatus()).isEqualTo(CompensationEligibility.PERMITTED);
            assertThat(offer.getStatus()).isEqualTo(OfferStatus.WITHDRAWN);
            verify(jobOfferRepository, times(1)).save(offer);
        }

        @Test
        @DisplayName("Post-acceptance offer retraction is BLOCKED and flags MANUAL_INTERVENTION_REQUIRED")
        void testCompensatePostAcceptanceOfferRetractionBlockedByPolicy() {
            JobOffer acceptedOffer = JobOffer.builder()
                    .id(OFFER_ID)
                    .companyId(COMPANY_ID)
                    .status(OfferStatus.ACCEPTED)
                    .build();

            when(jobOfferRepository.findByIdAndCompanyId(OFFER_ID, COMPANY_ID)).thenReturn(Optional.of(acceptedOffer));

            CompensationResultDto result = consistencyService.compensateOfferRetraction(
                    COMPANY_ID, OFFER_ID, "Attempted unilateral revocation", "RECRUITER"
            );

            // Approved Rule: Automated reversal of candidate accepted offer is strictly forbidden!
            assertThat(result.isEligible()).isFalse();
            assertThat(result.getEligibilityStatus()).isEqualTo(CompensationEligibility.REQUIRES_MANUAL_INTERVENTION);
            assertThat(acceptedOffer.getStatus()).isEqualTo(OfferStatus.ACCEPTED); // Status preserved!
            verify(jobOfferRepository, never()).save(any(JobOffer.class));
        }

        @Test
        @DisplayName("Final hiring confirmation reversal is strictly FORBIDDEN by policy")
        void testCompensateFinalHiringConfirmationForbidden() {
            FinalHiringConfirmation confirmation = FinalHiringConfirmation.builder()
                    .id(CONFIRMATION_ID)
                    .build();

            CompensationEligibility eligibility = compensationGuard.evaluateFinalHiringCompensation(confirmation);

            assertThat(eligibility).isEqualTo(CompensationEligibility.FORBIDDEN_POLICY);
        }
    }

    @Nested
    @DisplayName("5. Comprehensive Multi-Workflow Reconciliation Sweep")
    class FullReconciliationSweepTests {

        @Test
        @DisplayName("Reconciliation sweep processes offers, hiring confirmations, and interviews cleanly")
        void testExecuteFullReconciliationSweep() {
            JobOffer acceptedOffer = JobOffer.builder()
                    .id(OFFER_ID)
                    .companyId(COMPANY_ID)
                    .applicationId(APPLICATION_ID)
                    .candidateId(CANDIDATE_ID)
                    .version(1L)
                    .status(OfferStatus.ACCEPTED)
                    .build();

            FinalHiringConfirmation confirmation = FinalHiringConfirmation.builder()
                    .id(CONFIRMATION_ID)
                    .applicationId(APPLICATION_ID)
                    .companyId(COMPANY_ID)
                    .build();

            JobApplication application = JobApplication.builder()
                    .id(APPLICATION_ID)
                    .companyId(COMPANY_ID)
                    .status(ApplicationStatus.HIRED)
                    .build();

            when(jobOfferRepository.findByCompanyId(COMPANY_ID)).thenReturn(List.of(acceptedOffer));
            when(jobOfferRepository.findByIdAndCompanyId(OFFER_ID, COMPANY_ID)).thenReturn(Optional.of(acceptedOffer));
            when(preHireWorkflowRepository.existsByApplicationId(APPLICATION_ID)).thenReturn(true);

            when(finalHiringConfirmationRepository.findAll()).thenReturn(List.of(confirmation));
            when(finalHiringConfirmationRepository.findById(CONFIRMATION_ID)).thenReturn(Optional.of(confirmation));
            when(jobApplicationRepository.findById(APPLICATION_ID)).thenReturn(Optional.of(application));

            when(interviewRepository.findAll()).thenReturn(Collections.emptyList());

            ReconciliationSummaryDto summary = consistencyService.executeReconciliationSweep(COMPANY_ID, "RECRUITER");

            assertThat(summary.getTotalChecked()).isEqualTo(2);
            assertThat(summary.getConsistentCount()).isEqualTo(2);
            assertThat(summary.getDiscrepanciesDetected()).isEqualTo(0);
        }
    }

    @Nested
    @DisplayName("6. Recruitment Onboarding Saga Orchestration & Step Execution")
    class OnboardingSagaTests {

        @Test
        @DisplayName("Saga forward execution executes steps 1 to 4 successfully")
        void testSagaForwardExecution() {
            JobOffer offer = JobOffer.builder()
                    .id(OFFER_ID)
                    .companyId(COMPANY_ID)
                    .applicationId(APPLICATION_ID)
                    .candidateId(CANDIDATE_ID)
                    .version(1L)
                    .status(OfferStatus.ACCEPTED)
                    .build();

            JobApplication application = JobApplication.builder()
                    .id(APPLICATION_ID)
                    .companyId(COMPANY_ID)
                    .status(ApplicationStatus.SHORTLISTED)
                    .build();

            when(jobOfferRepository.findByIdAndCompanyId(OFFER_ID, COMPANY_ID)).thenReturn(Optional.of(offer));
            when(preHireWorkflowRepository.existsByApplicationId(APPLICATION_ID)).thenReturn(false);
            when(preHireWorkflowRepository.save(any(PreHireWorkflow.class))).thenAnswer(inv -> {
                PreHireWorkflow w = inv.getArgument(0);
                w.setId(777L);
                return w;
            });
            when(jobApplicationRepository.findById(APPLICATION_ID)).thenReturn(Optional.of(application));

            RecruitmentOnboardingContext ctx = RecruitmentOnboardingContext.builder()
                    .companyId(COMPANY_ID)
                    .offerId(OFFER_ID)
                    .build();

            List<SagaStep<RecruitmentOnboardingContext>> steps = onboardingSagaDefinition.getSteps();
            assertThat(steps).hasSize(4);

            // Execute Step 1: Verify offer
            SagaStepResult r1 = steps.get(0).execute("saga-001", ctx);
            assertThat(r1.isSuccess()).isTrue();
            assertThat(ctx.getApplicationId()).isEqualTo(APPLICATION_ID);

            // Execute Step 2: Stage pre-hire
            SagaStepResult r2 = steps.get(1).execute("saga-001", ctx);
            assertThat(r2.isSuccess()).isTrue();
            assertThat(ctx.getPreHireWorkflowId()).isEqualTo(777L);

            // Execute Step 3: Sync application
            SagaStepResult r3 = steps.get(2).execute("saga-001", ctx);
            assertThat(r3.isSuccess()).isTrue();
            assertThat(application.getStatus()).isEqualTo(ApplicationStatus.OFFER);

            // Execute Step 4: Dispatch communication
            SagaStepResult r4 = steps.get(3).execute("saga-001", ctx);
            assertThat(r4.isSuccess()).isTrue();
        }

        @Test
        @DisplayName("Saga step 2 compensation marks PreHireWorkflow as CANCELLED")
        void testSagaStep2Compensation() {
            PreHireWorkflow workflow = PreHireWorkflow.builder()
                    .id(777L)
                    .companyId(COMPANY_ID)
                    .status(PreHireWorkflowStatus.INITIATED)
                    .build();

            when(preHireWorkflowRepository.findById(777L)).thenReturn(Optional.of(workflow));

            RecruitmentOnboardingContext ctx = RecruitmentOnboardingContext.builder()
                    .preHireWorkflowId(777L)
                    .build();

            SagaStep<RecruitmentOnboardingContext> step2 = onboardingSagaDefinition.getSteps().get(1);
            assertThat(step2.isCompensatable()).isTrue();

            SagaCompensationResult compResult = step2.compensate("saga-001", ctx);

            assertThat(compResult.isSuccess()).isTrue();
            assertThat(workflow.getStatus()).isEqualTo(PreHireWorkflowStatus.CANCELLED);
            verify(preHireWorkflowRepository, times(1)).save(workflow);
        }
    }

    @Nested
    @DisplayName("7. Operational Controller Telemetry & API Endpoints")
    class OperationsControllerTests {

        @Test
        @DisplayName("GET /health returns distributed workflow telemetry summary")
        void testGetWorkflowHealth() {
            when(reconciliationLogRepository.countByCompanyIdAndStatus(COMPANY_ID, ReconciliationStatus.MANUAL_INTERVENTION_REQUIRED))
                    .thenReturn(0L);
            when(reconciliationLogRepository.countByCompanyIdAndStatus(COMPANY_ID, ReconciliationStatus.DISCREPANCY_DETECTED))
                    .thenReturn(2L);

            ResponseEntity<ApiResponse<DistributedWorkflowHealthDto>> response =
                    operationsController.getWorkflowHealth(COMPANY_ID);

            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
            DistributedWorkflowHealthDto health = response.getBody().getData();
            assertThat(health.getStatus()).isEqualTo("HEALTHY");
            assertThat(health.getReconciliationRequiredCount()).isEqualTo(2L);
        }

        @Test
        @DisplayName("POST /reconcile/offer/{id} executes offer reconciliation through REST endpoint")
        void testReconcileOfferEndpoint() {
            JobOffer acceptedOffer = JobOffer.builder()
                    .id(OFFER_ID)
                    .companyId(COMPANY_ID)
                    .applicationId(APPLICATION_ID)
                    .candidateId(CANDIDATE_ID)
                    .version(1L)
                    .status(OfferStatus.ACCEPTED)
                    .build();

            when(jobOfferRepository.findByIdAndCompanyId(OFFER_ID, COMPANY_ID)).thenReturn(Optional.of(acceptedOffer));
            when(preHireWorkflowRepository.existsByApplicationId(APPLICATION_ID)).thenReturn(true);

            ResponseEntity<ApiResponse<ReconciliationDiscrepancyDto>> response =
                    operationsController.reconcileOffer(OFFER_ID, COMPANY_ID, null);

            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(response.getBody().getData().getStatus()).isEqualTo(ReconciliationStatus.CONSISTENT);
        }

        @Test
        @DisplayName("POST /compensate/offer/{id} executes offer retraction and rejects post-acceptance through REST")
        void testCompensateOfferEndpoint() {
            JobOffer acceptedOffer = JobOffer.builder()
                    .id(OFFER_ID)
                    .companyId(COMPANY_ID)
                    .status(OfferStatus.ACCEPTED)
                    .build();

            when(jobOfferRepository.findByIdAndCompanyId(OFFER_ID, COMPANY_ID)).thenReturn(Optional.of(acceptedOffer));

            ResponseEntity<ApiResponse<CompensationResultDto>> response =
                    operationsController.compensateOffer(OFFER_ID, "Attempted revocation", COMPANY_ID, null);

            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
            CompensationResultDto result = response.getBody().getData();
            assertThat(result.isEligible()).isFalse();
            assertThat(result.getEligibilityStatus()).isEqualTo(CompensationEligibility.REQUIRES_MANUAL_INTERVENTION);
        }
    }
}

