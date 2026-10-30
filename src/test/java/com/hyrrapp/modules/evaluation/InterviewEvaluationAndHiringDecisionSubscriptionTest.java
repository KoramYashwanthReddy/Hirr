package com.hyrrapp.modules.evaluation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.BillingAccountStatus;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.metering.UsageMeteringService;
import com.hyrrapp.modules.billing.metering.dto.RecordUsageRequest;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.evaluation.dto.*;
import com.hyrrapp.modules.evaluation.entity.*;
import com.hyrrapp.modules.evaluation.repository.EvaluationRevisionHistoryRepository;
import com.hyrrapp.modules.evaluation.repository.ScorecardCriterionRepository;
import com.hyrrapp.modules.evaluation.repository.ScorecardRepository;
import com.hyrrapp.modules.evaluation.service.InterviewEvaluationEngine;
import com.hyrrapp.modules.evaluation.service.InterviewFeedbackTrackingService;
import com.hyrrapp.modules.evaluation.service.ScorecardService;
import com.hyrrapp.modules.evaluation.service.impl.InterviewEvaluationEngineImpl;
import com.hyrrapp.modules.evaluation.service.impl.InterviewFeedbackTrackingServiceImpl;
import com.hyrrapp.modules.evaluation.service.impl.ScorecardServiceImpl;
import com.hyrrapp.modules.interview.entity.EvaluationRecommendation;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewAssignment;
import com.hyrrapp.modules.interview.entity.InterviewEvaluation;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.enums.AssignmentStatus;
import com.hyrrapp.modules.interview.enums.InterviewRoundType;
import com.hyrrapp.modules.interview.enums.InterviewerAssignmentRole;
import com.hyrrapp.modules.interview.repository.InterviewAssignmentRepository;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationDraftRepository;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.entity.HiringDecision;
import com.hyrrapp.modules.recruitment.entity.HiringDecisionAction;
import com.hyrrapp.modules.recruitment.enums.HiringDecisionStatus;
import com.hyrrapp.modules.recruitment.enums.HiringDecisionWorkflowStatus;
import com.hyrrapp.modules.recruitment.repository.HiringDecisionActionRepository;
import com.hyrrapp.modules.recruitment.repository.HiringDecisionRepository;
import com.hyrrapp.modules.recruitment.service.HiringDecisionEngine;
import com.hyrrapp.modules.recruitment.service.impl.HiringDecisionEngineImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 63 — Advanced Interview Evaluation, Scorecards, Hiring Decisions & Subscription Entitlement Management Tests")
public class InterviewEvaluationAndHiringDecisionSubscriptionTest {

    // Repositories
    @Mock private ScorecardRepository scorecardRepository;
    @Mock private ScorecardCriterionRepository scorecardCriterionRepository;
    @Mock private InterviewRepository interviewRepository;
    @Mock private InterviewAssignmentRepository interviewAssignmentRepository;
    @Mock private InterviewEvaluationRepository interviewEvaluationRepository;
    @Mock private InterviewEvaluationDraftRepository interviewEvaluationDraftRepository;
    @Mock private EvaluationRevisionHistoryRepository evaluationRevisionHistoryRepository;
    @Mock private UserRepository userRepository;
    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private BillingAccountRepository billingAccountRepository;
    @Mock private EntitlementEvaluationService entitlementEvaluationService;
    @Mock private UsageMeteringService usageMeteringService;
    @Mock private ObjectProvider<UsageMeteringService> usageMeteringServiceProvider;
    @Mock private NotificationService notificationService;
    @Mock private ObjectProvider<NotificationService> notificationServiceProvider;
    @Mock private JobApplicationRepository jobApplicationRepository;
    @Mock private JobPostingRepository jobPostingRepository;
    @Mock private CompanyAccessPolicyService companyAccessPolicyService;
    @Mock private ApplicationLifecycleEngine applicationLifecycleEngine;
    @Mock private HiringDecisionRepository hiringDecisionRepository;
    @Mock private HiringDecisionActionRepository hiringDecisionActionRepository;
    @Mock private SuperAdminAuditLogRepository auditLogRepository;
    @Mock private ObjectProvider<SuperAdminAuditLogRepository> auditLogRepositoryProvider;

    private ObjectMapper objectMapper;
    private ScorecardService scorecardService;
    private InterviewEvaluationEngine evaluationEngine;
    private InterviewFeedbackTrackingService feedbackTrackingService;
    private HiringDecisionEngine hiringDecisionEngine;

    // Test Data
    private final Long companyId = 101L;
    private final Long billingAccountId = 501L;
    private BillingAccountEntity billingAccount;
    private User recruiter;
    private User interviewer;
    private User peerInterviewer;
    private User candidate;
    private Company company;
    private JobPosting job;
    private JobApplication application;
    private Interview interview;
    private Scorecard scorecard;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();

        lenient().when(usageMeteringServiceProvider.getIfAvailable()).thenReturn(usageMeteringService);
        lenient().when(notificationServiceProvider.getIfAvailable()).thenReturn(notificationService);

        scorecardService = new ScorecardServiceImpl(
                scorecardRepository,
                scorecardCriterionRepository,
                billingAccountRepository,
                entitlementEvaluationService
        );

        evaluationEngine = new InterviewEvaluationEngineImpl(
                interviewRepository,
                interviewAssignmentRepository,
                interviewEvaluationRepository,
                interviewEvaluationDraftRepository,
                evaluationRevisionHistoryRepository,
                userRepository,
                companyMemberRepository,
                scorecardService,
                scorecardRepository,
                billingAccountRepository,
                entitlementEvaluationService,
                usageMeteringServiceProvider,
                objectMapper
        );

        ObjectProvider<InterviewEvaluationEngine> evalEngineProvider = mock(ObjectProvider.class);
        lenient().when(evalEngineProvider.getIfAvailable()).thenReturn(evaluationEngine);

        ObjectProvider<InterviewRepository> interviewRepoProvider = mock(ObjectProvider.class);
        lenient().when(interviewRepoProvider.getIfAvailable()).thenReturn(interviewRepository);

        ObjectProvider<EntitlementEvaluationService> entitlementProvider = mock(ObjectProvider.class);
        lenient().when(entitlementProvider.getIfAvailable()).thenReturn(entitlementEvaluationService);

        ObjectProvider<BillingAccountRepository> billingAccountRepoProvider = mock(ObjectProvider.class);
        lenient().when(billingAccountRepoProvider.getIfAvailable()).thenReturn(billingAccountRepository);

        feedbackTrackingService = new InterviewFeedbackTrackingServiceImpl(
                interviewRepository,
                interviewEvaluationRepository,
                jobApplicationRepository,
                userRepository,
                companyMemberRepository,
                billingAccountRepository,
                entitlementEvaluationService,
                notificationServiceProvider,
                objectMapper
        );

        hiringDecisionEngine = new HiringDecisionEngineImpl(
                hiringDecisionRepository,
                hiringDecisionActionRepository,
                jobApplicationRepository,
                jobPostingRepository,
                userRepository,
                companyMemberRepository,
                companyAccessPolicyService,
                applicationLifecycleEngine,
                evalEngineProvider,
                interviewRepoProvider,
                notificationServiceProvider,
                auditLogRepositoryProvider,
                entitlementProvider,
                billingAccountRepoProvider
        );

        // Setup Entities
        billingAccount = BillingAccountEntity.builder()
                .id(billingAccountId)
                .companyId(companyId)
                .status(BillingAccountStatus.ACTIVE)
                .build();

        company = Company.builder()
                .id(companyId)
                .name("Enterprise Corp")
                .build();

        recruiter = User.builder()
                .id(1L)
                .email("recruiter@enterprise.com")
                .role(Role.RECRUITER)
                .name("Alice Recruiter")
                .build();

        interviewer = User.builder()
                .id(2L)
                .email("dev@enterprise.com")
                .role(Role.INTERVIEWER)
                .name("Bob Interviewer")
                .build();

        peerInterviewer = User.builder()
                .id(99L)
                .email("peer@enterprise.com")
                .role(Role.INTERVIEWER)
                .name("Peter Peer")
                .build();

        candidate = User.builder()
                .id(3L)
                .email("candidate@example.com")
                .role(Role.USER)
                .name("Charlie Candidate")
                .build();

        job = JobPosting.builder()
                .id(201L)
                .companyId(companyId)
                .company("Enterprise Corp")
                .title("Senior Full Stack Engineer")
                .build();

        application = JobApplication.builder()
                .id(301L)
                .companyId(companyId)
                .companyName("Enterprise Corp")
                .jobId(201L)
                .jobTitle("Senior Full Stack Engineer")
                .user(candidate)
                .status(ApplicationStatus.INTERVIEW)
                .build();

        interview = Interview.builder()
                .id(401L)
                .application(application)
                .companyId(companyId)
                .interviewer(interviewer)
                .round(InterviewRound.TECHNICAL)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().minusDays(1))
                .evaluationDeadlineAt(LocalDateTime.now().minusHours(4)) // Overdue SLA
                .reminderSentCount(0)
                .build();

        scorecard = Scorecard.builder()
                .id(601L)
                .companyId(companyId)
                .jobId(201L)
                .title("Technical Round Scorecard")
                .roundType(InterviewRoundType.TECHNICAL)
                .version(1)
                .status(ScorecardStatus.PUBLISHED)
                .isCustom(true)
                .criteria(new ArrayList<>())
                .build();

        // Stubs for users
        lenient().when(userRepository.findByEmail(recruiter.getEmail())).thenReturn(Optional.of(recruiter));
        lenient().when(userRepository.findById(recruiter.getId())).thenReturn(Optional.of(recruiter));
        lenient().when(companyMemberRepository.findByUserId(recruiter.getId())).thenReturn(List.of(
                CompanyMember.builder()
                        .company(company)
                        .user(recruiter)
                        .role(CompanyRole.RECRUITER)
                        .status(CompanyMemberStatus.ACTIVE)
                        .build()
        ));

        lenient().when(userRepository.findByEmail(interviewer.getEmail())).thenReturn(Optional.of(interviewer));
        lenient().when(userRepository.findById(interviewer.getId())).thenReturn(Optional.of(interviewer));
        lenient().when(companyMemberRepository.findByUserId(interviewer.getId())).thenReturn(List.of(
                CompanyMember.builder()
                        .company(company)
                        .user(interviewer)
                        .role(CompanyRole.INTERVIEWER)
                        .status(CompanyMemberStatus.ACTIVE)
                        .build()
        ));

        lenient().when(userRepository.findByEmail(peerInterviewer.getEmail())).thenReturn(Optional.of(peerInterviewer));
        lenient().when(userRepository.findById(peerInterviewer.getId())).thenReturn(Optional.of(peerInterviewer));
        lenient().when(companyMemberRepository.findByUserId(peerInterviewer.getId())).thenReturn(List.of(
                CompanyMember.builder()
                        .company(company)
                        .user(peerInterviewer)
                        .role(CompanyRole.INTERVIEWER)
                        .status(CompanyMemberStatus.ACTIVE)
                        .build()
        ));

        // Stubs for job application
        lenient().when(jobApplicationRepository.findById(application.getId())).thenReturn(Optional.of(application));
        lenient().when(jobApplicationRepository.findByIdForUpdate(application.getId())).thenReturn(Optional.of(application));

        // Stubs for scorecard
        lenient().when(scorecardRepository.findById(scorecard.getId())).thenReturn(Optional.of(scorecard));
        lenient().when(scorecardRepository.findFirstByCompanyIdAndRoundTypeAndStatusOrderByVersionDesc(
                eq(companyId), eq(InterviewRoundType.TECHNICAL), eq(ScorecardStatus.PUBLISHED)
        )).thenReturn(Optional.of(scorecard));
    }

    private void mockEntitlement(String featureKey, boolean entitled) {
        lenient().when(billingAccountRepository.findByCompanyId(companyId)).thenReturn(Optional.of(billingAccount));
        lenient().when(entitlementEvaluationService.hasCapability(billingAccountId, featureKey)).thenReturn(entitled);
    }

    // =========================================================================
    // 1. Structured Scorecard Templates & Rubrics
    // =========================================================================
    @Nested
    @DisplayName("1. Structured Scorecards & Custom Template Entitlements")
    class ScorecardTemplateTests {

        @Test
        @DisplayName("Should block custom scorecard creation when custom_templates feature is not entitled")
        void shouldBlockCustomTemplateCreationWhenNotEntitled() {
            mockEntitlement("interview.evaluation.structured_scorecards", true);
            mockEntitlement("interview.evaluation.custom_templates", false);

            ScorecardRequest req = ScorecardRequest.builder()
                    .title("Custom Role Rubric")
                    .jobId(201L)
                    .isCustom(true)
                    .roundType(InterviewRoundType.TECHNICAL)
                    .criteria(List.of())
                    .build();

            assertThatThrownBy(() -> scorecardService.createDraftScorecard(req, companyId, 1L))
                    .isInstanceOf(FeatureNotEntitledException.class);
        }

        @Test
        @DisplayName("Should create draft custom scorecard when entitled")
        void shouldCreateCustomScorecardWhenEntitled() {
            mockEntitlement("interview.evaluation.structured_scorecards", true);
            mockEntitlement("interview.evaluation.custom_templates", true);

            when(scorecardRepository.save(any(Scorecard.class))).thenAnswer(invocation -> {
                Scorecard s = invocation.getArgument(0);
                s.setId(602L);
                return s;
            });

            ScorecardCriterionDto crit1 = ScorecardCriterionDto.builder()
                    .name("Problem Solving")
                    .category(CompetencyCategory.PROBLEM_SOLVING)
                    .weight(new BigDecimal("1.0"))
                    .ratingScaleMin(1)
                    .ratingScaleMax(5)
                    .isRequired(true)
                    .build();

            ScorecardRequest req = ScorecardRequest.builder()
                    .title("Senior Backend Rubric")
                    .jobId(201L)
                    .isCustom(true)
                    .roundType(InterviewRoundType.TECHNICAL)
                    .criteria(List.of(crit1))
                    .build();

            ScorecardResponse response = scorecardService.createDraftScorecard(req, companyId, 1L);

            assertThat(response).isNotNull();
            assertThat(response.getTitle()).isEqualTo("Senior Backend Rubric");
            assertThat(response.getJobId()).isEqualTo(201L);
            assertThat(response.getIsCustom()).isTrue();
        }
    }

    // =========================================================================
    // 2. Structured Interview Evaluation Submission & Metering
    // =========================================================================
    @Nested
    @DisplayName("2. Structured Evaluation Submission & Quota Metering")
    class EvaluationSubmissionTests {

        @Test
        @DisplayName("Should block evaluation submission if structured_scorecards feature is not entitled")
        void shouldBlockSubmissionWhenStructuredScorecardsNotEntitled() {
            mockEntitlement("interview.evaluation.structured_scorecards", false);

            when(userRepository.findById(interviewer.getId())).thenReturn(Optional.of(interviewer));
            when(interviewRepository.findById(interview.getId())).thenReturn(Optional.of(interview));

            EvaluationSubmitRequest submitReq = new EvaluationSubmitRequest();
            submitReq.setTechnicalScore(4);
            submitReq.setCommunicationScore(4);
            submitReq.setProblemSolvingScore(4);
            submitReq.setSystemDesignScore(4);
            submitReq.setRecommendation(EvaluationRecommendation.HIRE);
            submitReq.setCriterionResponses(List.of());

            assertThatThrownBy(() -> evaluationEngine.submitEvaluation(interview.getId(), submitReq, interviewer.getId()))
                    .isInstanceOf(FeatureNotEntitledException.class);
        }

        @Test
        @DisplayName("Should validate ratings within 1-5 scale and reject out-of-bounds scores")
        void shouldRejectInvalidRatingScale() {
            lenient().when(userRepository.findById(interviewer.getId())).thenReturn(Optional.of(interviewer));
            lenient().when(interviewRepository.findById(interview.getId())).thenReturn(Optional.of(interview));
            lenient().when(interviewAssignmentRepository.findByInterviewId(interview.getId())).thenReturn(List.of(
                    InterviewAssignment.builder()
                            .interview(interview)
                            .interviewer(interviewer)
                            .role(InterviewerAssignmentRole.TECHNICAL_EVALUATOR)
                            .status(AssignmentStatus.CONFIRMED)
                            .build()
            ));

            ScorecardCriterion criterion = ScorecardCriterion.builder()
                    .id(1001L)
                    .name("Algorithm Depth")
                    .ratingScaleMin(1)
                    .ratingScaleMax(5)
                    .isRequired(true)
                    .build();

            Scorecard scWithCrit = Scorecard.builder()
                    .id(601L)
                    .companyId(companyId)
                    .roundType(InterviewRoundType.TECHNICAL)
                    .status(ScorecardStatus.PUBLISHED)
                    .criteria(List.of(criterion))
                    .build();

            when(scorecardRepository.findById(601L)).thenReturn(Optional.of(scWithCrit));

            EvaluationSubmitRequest submitReq = new EvaluationSubmitRequest();
            submitReq.setScorecardId(601L);
            submitReq.setRecommendation(EvaluationRecommendation.HIRE);
            EvaluationCriterionResponseDto r = new EvaluationCriterionResponseDto();
            r.setCriterionId(1001L);
            r.setScore(6); // Invalid > 5
            submitReq.setCriterionResponses(List.of(r));

            assertThatThrownBy(() -> evaluationEngine.submitEvaluation(interview.getId(), submitReq, interviewer.getId()))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("between 1 and 5");
        }

        @Test
        @DisplayName("Should successfully submit structured evaluation, record usage metering, and set confidential flag")
        void shouldSubmitEvaluationAndRecordMetering() {
            mockEntitlement("interview.evaluation.structured_scorecards", true);

            when(userRepository.findById(interviewer.getId())).thenReturn(Optional.of(interviewer));
            when(interviewRepository.findById(interview.getId())).thenReturn(Optional.of(interview));
            lenient().when(interviewAssignmentRepository.findByInterviewId(interview.getId())).thenReturn(List.of(
                    InterviewAssignment.builder()
                            .interview(interview)
                            .interviewer(interviewer)
                            .role(InterviewerAssignmentRole.TECHNICAL_EVALUATOR)
                            .status(AssignmentStatus.CONFIRMED)
                            .build()
            ));

            when(scorecardRepository.findById(601L)).thenReturn(Optional.of(scorecard));
            when(interviewEvaluationRepository.findByInterviewIdAndInterviewerId(interview.getId(), interviewer.getId()))
                    .thenReturn(Optional.empty());

            when(interviewEvaluationRepository.save(any(InterviewEvaluation.class))).thenAnswer(invocation -> {
                InterviewEvaluation e = invocation.getArgument(0);
                e.setId(701L);
                return e;
            });

            EvaluationSubmitRequest submitReq = new EvaluationSubmitRequest();
            submitReq.setScorecardId(601L);
            submitReq.setTechnicalScore(4);
            submitReq.setCommunicationScore(4);
            submitReq.setProblemSolvingScore(5);
            submitReq.setSystemDesignScore(4);
            submitReq.setRecommendation(EvaluationRecommendation.STRONG_HIRE);
            submitReq.setFeedback("Superb systems intuition and algorithm mastery.");
            submitReq.setIsConfidential(true);
            submitReq.setCriterionResponses(List.of());

            StructuredEvaluationResponse resp = evaluationEngine.submitEvaluation(interview.getId(), submitReq, interviewer.getId());

            assertThat(resp).isNotNull();
            assertThat(resp.getRecommendation()).isEqualTo(EvaluationRecommendation.STRONG_HIRE);
            assertThat(resp.getIsConfidential()).isTrue();

            // Verify usage metering recorded
            verify(usageMeteringService, times(1)).recordUsage(any(RecordUsageRequest.class));
        }

        @Test
        @DisplayName("Should prevent accidental overwrite of submitted locked evaluation")
        void shouldPreventOverwriteOfSubmittedEvaluation() {
            mockEntitlement("interview.evaluation.structured_scorecards", true);

            when(userRepository.findById(interviewer.getId())).thenReturn(Optional.of(interviewer));
            when(interviewRepository.findById(interview.getId())).thenReturn(Optional.of(interview));

            InterviewEvaluation lockedEval = InterviewEvaluation.builder()
                    .id(702L)
                    .interview(interview)
                    .interviewer(interviewer)
                    .status(EvaluationStatus.SUBMITTED)
                    .isLocked(true)
                    .build();

            when(interviewEvaluationRepository.findByInterviewIdAndInterviewerId(interview.getId(), interviewer.getId()))
                    .thenReturn(Optional.of(lockedEval));

            EvaluationSubmitRequest submitReq = new EvaluationSubmitRequest();
            submitReq.setTechnicalScore(4);
            submitReq.setRecommendation(EvaluationRecommendation.HIRE);

            assertThatThrownBy(() -> evaluationEngine.submitEvaluation(interview.getId(), submitReq, interviewer.getId()))
                    .isInstanceOf(DuplicateResourceException.class)
                    .hasMessageContaining("already submitted an evaluation");
        }
    }

    // =========================================================================
    // 3. Interviewer Feedback SLA & Completion Tracking
    // =========================================================================
    @Nested
    @DisplayName("3. Feedback SLA Tracking & Notifications")
    class FeedbackTrackingTests {

        @Test
        @DisplayName("Should block completion tracking dashboard when completion_tracking feature not entitled")
        void shouldBlockCompletionTrackingWhenNotEntitled() {
            mockEntitlement("interview.evaluation.completion_tracking", false);

            assertThatThrownBy(() -> feedbackTrackingService.getFeedbackDashboard(companyId, recruiter.getEmail()))
                    .isInstanceOf(FeatureNotEntitledException.class);
        }

        @Test
        @DisplayName("Should return feedback dashboard with SLA overdue status and counts")
        void shouldReturnDashboardWithSlaStatus() {
            mockEntitlement("interview.evaluation.completion_tracking", true);

            when(interviewRepository.findAll()).thenReturn(List.of(interview));
            when(interviewEvaluationRepository.findAll()).thenReturn(List.of());

            RecruiterFeedbackDashboardResponse dashboard = feedbackTrackingService.getFeedbackDashboard(companyId, recruiter.getEmail());

            assertThat(dashboard).isNotNull();
            assertThat(dashboard.getTotalPending()).isEqualTo(1);
            assertThat(dashboard.getTotalOverdue()).isEqualTo(1);
            assertThat(dashboard.getPending().get(0).getIsOverdue()).isTrue();
        }

        @Test
        @DisplayName("Should send reminder notification and increment reminder count")
        void shouldSendReminderNotification() {
            mockEntitlement("interview.evaluation.completion_tracking", true);

            when(interviewRepository.findById(interview.getId())).thenReturn(Optional.of(interview));
            when(interviewEvaluationRepository.findByInterviewId(interview.getId())).thenReturn(List.of());

            RecruiterFeedbackItemDto item = feedbackTrackingService.sendInterviewerReminder(companyId, interview.getId(), recruiter.getEmail());

            assertThat(item).isNotNull();
            assertThat(interview.getReminderSentCount()).isEqualTo(1);
            assertThat(interview.getLastRemindedAt()).isNotNull();
            verify(notificationService, times(1)).createNotification(any());
        }
    }

    // =========================================================================
    // 4. Consolidated Evaluation Workspace & Confidentiality Masking
    // =========================================================================
    @Nested
    @DisplayName("4. Consolidated Evaluation Workspace & Confidentiality")
    class ConsolidatedEvaluationTests {

        @Test
        @DisplayName("Should block consolidated synthesis when consolidated_workspace not entitled")
        void shouldBlockConsolidatedWorkspaceWhenNotEntitled() {
            mockEntitlement("interview.evaluation.consolidated_workspace", false);

            assertThatThrownBy(() -> feedbackTrackingService.getConsolidatedEvaluationForApplication(companyId, application.getId(), recruiter.getEmail()))
                    .isInstanceOf(FeatureNotEntitledException.class);
        }

        @Test
        @DisplayName("Should synthesize multi-round evaluation consensus and mask confidential feedback for peer interviewers")
        void shouldSynthesizeConsensusAndMaskConfidentialNotes() {
            mockEntitlement("interview.evaluation.consolidated_workspace", true);

            when(interviewRepository.findByApplicationIdOrderByScheduledAtAsc(application.getId()))
                    .thenReturn(List.of(interview));

            InterviewEvaluation eval1 = InterviewEvaluation.builder()
                    .id(801L)
                    .interview(interview)
                    .interviewer(interviewer)
                    .companyId(companyId)
                    .overallScore(new BigDecimal("4.0"))
                    .technicalScore(4)
                    .recommendation(EvaluationRecommendation.HIRE)
                    .feedback("Highly confidential leadership appraisal.")
                    .isConfidential(true)
                    .status(EvaluationStatus.SUBMITTED)
                    .build();

            when(interviewEvaluationRepository.findByInterviewIdIn(List.of(interview.getId())))
                    .thenReturn(List.of(eval1));

            // Evaluated by a peer interviewer (not author, not admin)
            ConsolidatedApplicationEvaluationDto synthesis =
                    feedbackTrackingService.getConsolidatedEvaluationForApplication(companyId, application.getId(), peerInterviewer.getEmail());

            assertThat(synthesis).isNotNull();
            assertThat(synthesis.getConsensusScore()).isEqualTo(new BigDecimal("4.00"));
            assertThat(synthesis.getEvaluations()).hasSize(1);

            // Verify confidential note is masked
            assertThat(synthesis.getEvaluations().get(0).getFeedback())
                    .isEqualTo("[CONFIDENTIAL FEEDBACK - RESTRICTED ACCESS]");
            assertThat(synthesis.getEvaluations().get(0).getIsMasked()).isTrue();
        }
    }

    // =========================================================================
    // 5. Hiring Decision Workflow Entitlement & Governance
    // =========================================================================
    @Nested
    @DisplayName("5. Hiring Decision Approval Workflow Entitlement")
    class HiringDecisionTests {

        @Test
        @DisplayName("Should block decision approval workflow when approval_workflows feature not entitled")
        void shouldBlockDecisionApprovalWhenNotEntitled() {
            mockEntitlement("interview.decisions.approval_workflows", false);

            HiringDecisionRequest req = new HiringDecisionRequest();
            req.setApplicationId(application.getId());
            req.setDecision(HiringDecisionStatus.APPROVED);
            req.setRationale("Top candidate across rounds.");
            req.setRecommendedTitle("Senior Engineer");

            assertThatThrownBy(() -> hiringDecisionEngine.submitDecision(companyId, req, recruiter.getEmail()))
                    .isInstanceOf(FeatureNotEntitledException.class);
        }

        @Test
        @DisplayName("Should submit decision with PENDING_APPROVAL when approval_workflows is entitled")
        void shouldSubmitDecisionWithApprovalWorkflow() {
            mockEntitlement("interview.decisions.approval_workflows", true);

            when(hiringDecisionRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(application.getId()))
                    .thenReturn(Optional.empty());

            when(hiringDecisionRepository.save(any(HiringDecision.class))).thenAnswer(invocation -> {
                HiringDecision d = invocation.getArgument(0);
                d.setId(901L);
                return d;
            });

            HiringDecisionRequest req = new HiringDecisionRequest();
            req.setApplicationId(application.getId());
            req.setDecision(HiringDecisionStatus.APPROVED);
            req.setRationale("Top candidate across rounds.");
            req.setRecommendedTitle("Senior Engineer");

            HiringDecisionDto dto = hiringDecisionEngine.submitDecision(companyId, req, recruiter.getEmail());

            assertThat(dto).isNotNull();
            assertThat(dto.getDecision()).isEqualTo(HiringDecisionStatus.APPROVED);
            assertThat(dto.getWorkflowStatus()).isEqualTo(HiringDecisionWorkflowStatus.PENDING_APPROVAL);

            // Verify audit action saved
            verify(hiringDecisionActionRepository, atLeastOnce()).save(any(HiringDecisionAction.class));
        }
    }
}
