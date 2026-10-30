package com.hyrrapp.modules.recruitment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine;
import com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.evaluation.dto.EvaluationSummaryContract;
import com.hyrrapp.modules.evaluation.entity.EvaluationCompletenessStatus;
import com.hyrrapp.modules.evaluation.service.InterviewEvaluationEngine;
import com.hyrrapp.modules.interview.entity.EvaluationRecommendation;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.enums.InterviewRoundType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.entity.HiringDecision;
import com.hyrrapp.modules.recruitment.entity.HiringDecisionAction;
import com.hyrrapp.modules.recruitment.enums.*;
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
import org.mockito.ArgumentCaptor;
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
@DisplayName("Module 24 — Hiring Decision, Approval Workflow & Decision Consistency Engine Tests")
class HiringDecisionAndApprovalWorkflowTest {

    @Mock
    private HiringDecisionRepository hiringDecisionRepository;

    @Mock
    private HiringDecisionActionRepository hiringDecisionActionRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private CompanyAccessPolicyService companyAccessPolicyService;

    @Mock
    private ApplicationLifecycleEngine applicationLifecycleEngine;

    @Mock
    private InterviewEvaluationEngine interviewEvaluationEngine;

    @Mock
    private InterviewRepository interviewRepository;

    @Mock
    private NotificationService notificationService;

    @Mock
    private SuperAdminAuditLogRepository auditLogRepository;

    private HiringDecisionEngine hiringDecisionEngine;

    private User recruiterUser;
    private User hiringManagerUser;
    private User companyAdminUser;
    private User candidateUser;
    private Company targetCompany;
    private JobPosting jobPosting;
    private JobApplication application;

    @BeforeEach
    void setUp() {
        ObjectProvider<InterviewEvaluationEngine> evalProvider = mock(ObjectProvider.class);
        lenient().when(evalProvider.getIfAvailable()).thenReturn(interviewEvaluationEngine);

        ObjectProvider<InterviewRepository> interviewProvider = mock(ObjectProvider.class);
        lenient().when(interviewProvider.getIfAvailable()).thenReturn(interviewRepository);

        ObjectProvider<NotificationService> notifProvider = mock(ObjectProvider.class);
        lenient().when(notifProvider.getIfAvailable()).thenReturn(notificationService);

        ObjectProvider<SuperAdminAuditLogRepository> auditProvider = mock(ObjectProvider.class);
        lenient().when(auditProvider.getIfAvailable()).thenReturn(auditLogRepository);

        hiringDecisionEngine = new HiringDecisionEngineImpl(
                hiringDecisionRepository,
                hiringDecisionActionRepository,
                jobApplicationRepository,
                jobPostingRepository,
                userRepository,
                companyMemberRepository,
                companyAccessPolicyService,
                applicationLifecycleEngine,
                evalProvider,
                interviewProvider,
                notifProvider,
                auditProvider
        );

        targetCompany = Company.builder().id(100L).name("Acme Corp").build();

        recruiterUser = User.builder()
                .id(1L)
                .email("recruiter@acme.com")
                .name("Alice Recruiter")
                .role(Role.RECRUITER)
                .build();

        hiringManagerUser = User.builder()
                .id(2L)
                .email("manager@acme.com")
                .name("Bob Hiring Manager")
                .role(Role.HIRING_MANAGER)
                .build();

        companyAdminUser = User.builder()
                .id(3L)
                .email("admin@acme.com")
                .name("Carol Company Owner")
                .role(Role.COMPANY_ADMIN)
                .build();

        candidateUser = User.builder()
                .id(99L)
                .email("candidate@example.com")
                .name("David Candidate")
                .role(Role.USER)
                .build();

        jobPosting = JobPosting.builder()
                .id(50L)
                .title("Senior Cloud Architect")
                .companyId(100L)
                .company("Acme Corp")
                .build();

        application = JobApplication.builder()
                .id(200L)
                .companyId(100L)
                .jobId(50L)
                .user(candidateUser)
                .status(ApplicationStatus.INTERVIEW)
                .version(1L)
                .candidateNameSnapshot("David Candidate")
                .candidateEmailSnapshot("candidate@example.com")
                .build();

        lenient().when(companyMemberRepository.findByUserId(1L)).thenReturn(List.of(
                CompanyMember.builder().company(targetCompany).user(recruiterUser).role(CompanyRole.RECRUITER).status(CompanyMemberStatus.ACTIVE).build()
        ));
        lenient().when(companyMemberRepository.findByUserId(2L)).thenReturn(List.of(
                CompanyMember.builder().company(targetCompany).user(hiringManagerUser).role(CompanyRole.HIRING_MANAGER).status(CompanyMemberStatus.ACTIVE).build()
        ));
        lenient().when(companyMemberRepository.findByUserId(3L)).thenReturn(List.of(
                CompanyMember.builder().company(targetCompany).user(companyAdminUser).role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build()
        ));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 1. DECISION ELIGIBILITY & PRECONDITION TESTS
    // ─────────────────────────────────────────────────────────────────────────
    @Nested
    @DisplayName("1. Decision Eligibility & Precondition Tests")
    class DecisionEligibilityTests {

        @Test
        @DisplayName("Should evaluate eligibility as eligible for application in INTERVIEW stage with completed evaluations")
        void testEvaluateEligibility_Success() {
            when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(recruiterUser));
            when(jobApplicationRepository.findById(200L)).thenReturn(Optional.of(application));

            Interview interview = Interview.builder().id(10L).companyId(100L).applicationId(200L).build();
            when(interviewRepository.findByCompanyIdAndApplicationId(100L, 200L)).thenReturn(List.of(interview));

            EvaluationSummaryContract summary = EvaluationSummaryContract.builder()
                    .interviewId(10L)
                    .roundName("System Architecture")
                    .isComplete(true)
                    .completenessStatus(EvaluationCompletenessStatus.FULLY_EVALUATED)
                    .submittedEvaluationCount(2)
                    .requiredEvaluationCount(2)
                    .aggregateScore(new BigDecimal("4.50"))
                    .consensusRecommendation(EvaluationRecommendation.STRONG_HIRE)
                    .build();
            when(interviewEvaluationEngine.getEvaluationSummaryForHiringDecision(10L, 1L)).thenReturn(summary);
            when(hiringDecisionRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(200L))
                    .thenReturn(Optional.empty());

            DecisionEligibilityResponse response = hiringDecisionEngine.evaluateEligibility(100L, 200L, "recruiter@acme.com");

            assertThat(response).isNotNull();
            assertThat(response.getIsEligible()).isTrue();
            assertThat(response.getBlockingReasons()).isEmpty();
            assertThat(response.getEvaluationsComplete()).isTrue();
            assertThat(response.getCompletedInterviewCount()).isEqualTo(1);
            assertThat(response.getAggregateEvaluationScore()).isEqualByComparingTo("4.50");
            assertThat(response.getConsensusRecommendation()).isEqualTo("STRONG_HIRE");
            assertThat(response.getRequiresApproval()).isTrue(); // recruiter requires approval
            assertThat(response.getPermittedActions()).contains("DRAFT", "SUBMIT");
        }

        @Test
        @DisplayName("Should detect terminal state application as ineligible with blocker")
        void testEvaluateEligibility_TerminalState_Blocked() {
            application.setStatus(ApplicationStatus.REJECTED);
            when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(recruiterUser));
            when(jobApplicationRepository.findById(200L)).thenReturn(Optional.of(application));
            when(interviewRepository.findByCompanyIdAndApplicationId(100L, 200L)).thenReturn(Collections.emptyList());
            when(hiringDecisionRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(200L))
                    .thenReturn(Optional.empty());

            DecisionEligibilityResponse response = hiringDecisionEngine.evaluateEligibility(100L, 200L, "recruiter@acme.com");

            assertThat(response.getIsEligible()).isFalse();
            assertThat(response.getBlockingReasons()).contains("Application is in immutable terminal state: REJECTED");
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when application does not exist")
        void testEvaluateEligibility_ApplicationNotFound() {
            when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(recruiterUser));
            when(jobApplicationRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> hiringDecisionEngine.evaluateEligibility(100L, 999L, "recruiter@acme.com"))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Application not found");
        }

        @Test
        @DisplayName("Should throw UnauthorizedException for cross-tenant application access")
        void testEvaluateEligibility_CrossTenant_Forbidden() {
            when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(recruiterUser));
            application.setCompanyId(999L); // different company
            when(jobApplicationRepository.findById(200L)).thenReturn(Optional.of(application));

            assertThatThrownBy(() -> hiringDecisionEngine.evaluateEligibility(100L, 200L, "recruiter@acme.com"))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("does not belong to specified company");
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 2. DECISION DRAFT & SUBMISSION TESTS
    // ─────────────────────────────────────────────────────────────────────────
    @Nested
    @DisplayName("2. Decision Draft, Submission & Evidence Validation Tests")
    class DecisionDraftAndSubmissionTests {

        @Test
        @DisplayName("Should save decision draft without changing canonical application status")
        void testSaveDraft_Success() {
            when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(recruiterUser));
            when(jobApplicationRepository.findById(200L)).thenReturn(Optional.of(application));
            when(hiringDecisionRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(200L))
                    .thenReturn(Optional.empty());
            when(hiringDecisionRepository.save(any(HiringDecision.class))).thenAnswer(invocation -> {
                HiringDecision d = invocation.getArgument(0);
                d.setId(101L);
                return d;
            });

            HiringDecisionRequest request = HiringDecisionRequest.builder()
                    .applicationId(200L)
                    .decision(HiringDecisionStatus.PENDING_REVIEW)
                    .decisionType(HiringDecisionType.HIRE)
                    .recommendation("Strong Hire recommendation")
                    .rationale("Exceptional system design and problem solving skills")
                    .recommendedSalary(new BigDecimal("185000.00"))
                    .recommendedCurrency("USD")
                    .build();

            HiringDecisionDto dto = hiringDecisionEngine.saveDraft(100L, request, "recruiter@acme.com");

            assertThat(dto).isNotNull();
            assertThat(dto.getId()).isEqualTo(101L);
            assertThat(dto.getWorkflowStatus()).isEqualTo(HiringDecisionWorkflowStatus.DRAFT);
            assertThat(dto.getApprovalStatus()).isEqualTo(ApprovalStatus.NOT_REQUIRED);
            assertThat(dto.getRecommendedSalary()).isEqualByComparingTo("185000.00");

            // Canonical application status must remain untouched
            verify(applicationLifecycleEngine, never()).executeTransition(any());
            verify(hiringDecisionActionRepository, times(1)).save(any(HiringDecisionAction.class));
        }

        @Test
        @DisplayName("Should submit decision requiring approval and snapshot Module 23 evaluation evidence")
        void testSubmitDecision_RequiresApproval_Success() {
            when(userRepository.findByEmail("manager@acme.com")).thenReturn(Optional.of(hiringManagerUser));
            when(jobApplicationRepository.findById(200L)).thenReturn(Optional.of(application));
            when(hiringDecisionRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(200L))
                    .thenReturn(Optional.empty());

            Interview interview = Interview.builder().id(10L).companyId(100L).applicationId(200L).build();
            when(interviewRepository.findByCompanyIdAndApplicationId(100L, 200L)).thenReturn(List.of(interview));

            EvaluationSummaryContract summary = EvaluationSummaryContract.builder()
                    .interviewId(10L)
                    .roundName("Technical Bar Raiser")
                    .roundType(InterviewRoundType.SYSTEM_DESIGN)
                    .isComplete(true)
                    .aggregateScore(new BigDecimal("4.80"))
                    .consensusRecommendation(EvaluationRecommendation.STRONG_HIRE)
                    .build();
            when(interviewEvaluationEngine.getEvaluationSummaryForHiringDecision(10L, 2L)).thenReturn(summary);

            when(hiringDecisionRepository.save(any(HiringDecision.class))).thenAnswer(invocation -> {
                HiringDecision d = invocation.getArgument(0);
                d.setId(102L);
                return d;
            });

            HiringDecisionRequest request = HiringDecisionRequest.builder()
                    .applicationId(200L)
                    .decision(HiringDecisionStatus.APPROVED)
                    .decisionType(HiringDecisionType.HIRE)
                    .rationale("Outstanding interview performance across both algorithmic and distributed systems rounds.")
                    .recommendedSalary(new BigDecimal("210000.00"))
                    .recommendedCurrency("USD")
                    .recommendedTitle("Lead Software Engineer")
                    .requiresApproval(true)
                    .approverId(3L)
                    .build();

            HiringDecisionDto dto = hiringDecisionEngine.submitDecision(100L, request, "manager@acme.com");

            assertThat(dto).isNotNull();
            assertThat(dto.getWorkflowStatus()).isEqualTo(HiringDecisionWorkflowStatus.PENDING_APPROVAL);
            assertThat(dto.getApprovalStatus()).isEqualTo(ApprovalStatus.PENDING_APPROVAL);
            assertThat(dto.getRequiresApproval()).isTrue();
            assertThat(dto.getAggregateEvaluationScore()).isEqualByComparingTo("4.80");
            assertThat(dto.getConsensusRecommendation()).isEqualTo("STRONG_HIRE");
            assertThat(dto.getEvidenceSummary()).contains("Technical Bar Raiser");

            // Not auto-approved -> no transition executed yet
            verify(applicationLifecycleEngine, never()).executeTransition(any());
        }

        @Test
        @DisplayName("Should prevent submitting duplicate active decision without superseding")
        void testSubmitDecision_CompetingActiveDecision_ThrowsBadRequest() {
            when(userRepository.findByEmail("manager@acme.com")).thenReturn(Optional.of(hiringManagerUser));
            when(jobApplicationRepository.findById(200L)).thenReturn(Optional.of(application));

            HiringDecision activePending = HiringDecision.builder()
                    .id(55L)
                    .applicationId(200L)
                    .workflowStatus(HiringDecisionWorkflowStatus.PENDING_APPROVAL)
                    .isSuperseded(false)
                    .build();
            when(hiringDecisionRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(200L))
                    .thenReturn(Optional.of(activePending));

            HiringDecisionRequest request = HiringDecisionRequest.builder()
                    .applicationId(200L)
                    .decision(HiringDecisionStatus.APPROVED)
                    .build();

            assertThatThrownBy(() -> hiringDecisionEngine.submitDecision(100L, request, "manager@acme.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("already pending approval. Use supersede");
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 3. APPROVAL WORKFLOW & SEPARATION OF DUTIES TESTS
    // ─────────────────────────────────────────────────────────────────────────
    @Nested
    @DisplayName("3. Approval Workflow & Separation of Duties Tests")
    class ApprovalWorkflowTests {

        @Test
        @DisplayName("Should block submitter from approving their own decision (Separation of Duties violation)")
        void testApproveDecision_SelfApproval_Violation() {
            when(userRepository.findByEmail("admin@acme.com")).thenReturn(Optional.of(companyAdminUser));

            // Company Admin Carol submitted decision #88 requiring approval
            HiringDecision decision = HiringDecision.builder()
                    .id(88L)
                    .applicationId(200L)
                    .companyId(100L)
                    .decisionMakerId(3L) // Author is user ID 3 (Carol)
                    .requiresApproval(true)
                    .workflowStatus(HiringDecisionWorkflowStatus.PENDING_APPROVAL)
                    .isSuperseded(false)
                    .build();
            when(hiringDecisionRepository.findById(88L)).thenReturn(Optional.of(decision));

            HiringApprovalRequest approval = HiringApprovalRequest.builder()
                    .approved(true)
                    .approvalNotes("Self-approval attempt")
                    .build();

            // Carol attempts to approve her own decision
            assertThatThrownBy(() -> hiringDecisionEngine.approveDecision(100L, 88L, approval, "admin@acme.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Separation of duties violation: Decision author cannot approve their own hiring decision");
        }

        @Test
        @DisplayName("Authorized company owner can approve decision and invoke Module 14 lifecycle transition to OFFER")
        void testApproveDecision_ByCompanyOwner_Success() {
            when(userRepository.findByEmail("admin@acme.com")).thenReturn(Optional.of(companyAdminUser));

            HiringDecision decision = HiringDecision.builder()
                    .id(88L)
                    .applicationId(200L)
                    .companyId(100L)
                    .decisionMakerId(2L) // Author is Bob (ID 2), Approver is Carol (ID 3)
                    .requiresApproval(true)
                    .decision(HiringDecisionStatus.APPROVED)
                    .decisionType(HiringDecisionType.HIRE)
                    .workflowStatus(HiringDecisionWorkflowStatus.PENDING_APPROVAL)
                    .approvalStatus(ApprovalStatus.PENDING_APPROVAL)
                    .isSuperseded(false)
                    .rationale("Approved candidate for staff engineer role")
                    .build();
            when(hiringDecisionRepository.findById(88L)).thenReturn(Optional.of(decision));
            when(jobApplicationRepository.findById(200L)).thenReturn(Optional.of(application));
            when(hiringDecisionRepository.save(any(HiringDecision.class))).thenAnswer(invocation -> invocation.getArgument(0));

            HiringApprovalRequest approval = HiringApprovalRequest.builder()
                    .approved(true)
                    .approvalNotes("Authorized by Executive Committee")
                    .build();

            HiringDecisionDto result = hiringDecisionEngine.approveDecision(100L, 88L, approval, "admin@acme.com");

            assertThat(result.getWorkflowStatus()).isEqualTo(HiringDecisionWorkflowStatus.APPROVED);
            assertThat(result.getApprovalStatus()).isEqualTo(ApprovalStatus.APPROVED);
            assertThat(result.getApproverId()).isEqualTo(3L);
            assertThat(result.getApproverName()).isEqualTo("Carol Company Owner");

            // Canonical Module 14 Lifecycle transition to OFFER verified
            ArgumentCaptor<ApplicationTransitionCommand> captor = ArgumentCaptor.forClass(ApplicationTransitionCommand.class);
            verify(applicationLifecycleEngine, times(1)).executeTransition(captor.capture());
            ApplicationTransitionCommand executed = captor.getValue();
            assertThat(executed.getApplicationId()).isEqualTo(200L);
            assertThat(executed.getTargetStatus()).isEqualTo(ApplicationStatus.OFFER);
            assertThat(executed.getActorEmail()).isEqualTo("admin@acme.com");
        }

        @Test
        @DisplayName("Rejecting decision request should mark decision REJECTED without rejecting candidate application")
        void testRejectDecisionRequest_DoesNotRejectApplication() {
            when(userRepository.findByEmail("admin@acme.com")).thenReturn(Optional.of(companyAdminUser));

            HiringDecision decision = HiringDecision.builder()
                    .id(88L)
                    .applicationId(200L)
                    .companyId(100L)
                    .decisionMakerId(2L)
                    .requiresApproval(true)
                    .workflowStatus(HiringDecisionWorkflowStatus.PENDING_APPROVAL)
                    .isSuperseded(false)
                    .build();
            when(hiringDecisionRepository.findById(88L)).thenReturn(Optional.of(decision));
            when(jobApplicationRepository.findById(200L)).thenReturn(Optional.of(application));
            when(hiringDecisionRepository.save(any(HiringDecision.class))).thenAnswer(invocation -> invocation.getArgument(0));

            HiringDecisionDto result = hiringDecisionEngine.rejectDecisionRequest(100L, 88L, "Compensation expectation exceeds budget", "admin@acme.com");

            assertThat(result.getWorkflowStatus()).isEqualTo(HiringDecisionWorkflowStatus.REJECTED);
            assertThat(result.getApprovalStatus()).isEqualTo(ApprovalStatus.REJECTED);

            // Application lifecycle should NOT be transitioned to REJECTED
            verify(applicationLifecycleEngine, never()).executeTransition(any());
        }

        @Test
        @DisplayName("Returning decision for revision sets RETURNED_FOR_REVISION and records feedback")
        void testReturnForRevision_Success() {
            when(userRepository.findByEmail("admin@acme.com")).thenReturn(Optional.of(companyAdminUser));

            HiringDecision decision = HiringDecision.builder()
                    .id(88L)
                    .applicationId(200L)
                    .companyId(100L)
                    .decisionMakerId(2L)
                    .workflowStatus(HiringDecisionWorkflowStatus.PENDING_APPROVAL)
                    .isSuperseded(false)
                    .build();
            when(hiringDecisionRepository.findById(88L)).thenReturn(Optional.of(decision));
            when(jobApplicationRepository.findById(200L)).thenReturn(Optional.of(application));
            when(hiringDecisionRepository.save(any(HiringDecision.class))).thenAnswer(invocation -> invocation.getArgument(0));

            HiringDecisionDto result = hiringDecisionEngine.returnForRevision(100L, 88L, "Please gather feedback from the secondary panelist first.", "admin@acme.com");

            assertThat(result.getWorkflowStatus()).isEqualTo(HiringDecisionWorkflowStatus.RETURNED_FOR_REVISION);
            assertThat(result.getDecision()).isEqualTo(HiringDecisionStatus.ADDITIONAL_REVIEW_REQUIRED);
            assertThat(result.getApprovalNotes()).isEqualTo("Please gather feedback from the secondary panelist first.");

            verify(hiringDecisionActionRepository, times(1)).save(any(HiringDecisionAction.class));
        }

        @Test
        @DisplayName("Should block approval of an already superseded decision")
        void testApproveDecision_SupersededDecision_ThrowsBadRequest() {
            when(userRepository.findByEmail("admin@acme.com")).thenReturn(Optional.of(companyAdminUser));

            HiringDecision decision = HiringDecision.builder()
                    .id(88L)
                    .applicationId(200L)
                    .companyId(100L)
                    .isSuperseded(true)
                    .workflowStatus(HiringDecisionWorkflowStatus.SUPERSEDED)
                    .build();
            when(hiringDecisionRepository.findById(88L)).thenReturn(Optional.of(decision));

            HiringApprovalRequest approval = HiringApprovalRequest.builder().approved(true).build();

            assertThatThrownBy(() -> hiringDecisionEngine.approveDecision(100L, 88L, approval, "admin@acme.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Cannot approve a superseded hiring decision");
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 4. CANONICAL APPLICATION LIFECYCLE INTEGRATION TESTS (MODULE 14)
    // ─────────────────────────────────────────────────────────────────────────
    @Nested
    @DisplayName("4. Canonical Application Lifecycle Integration Tests")
    class CanonicalLifecycleIntegrationTests {

        @Test
        @DisplayName("Auto-approved hiring decision by Company Owner triggers canonical transition to OFFER")
        void testAutoApprovedDecision_TriggersModule14Transition() {
            when(userRepository.findByEmail("admin@acme.com")).thenReturn(Optional.of(companyAdminUser));
            when(jobApplicationRepository.findById(200L)).thenReturn(Optional.of(application));
            when(hiringDecisionRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(200L))
                    .thenReturn(Optional.empty());
            when(hiringDecisionRepository.save(any(HiringDecision.class))).thenAnswer(invocation -> {
                HiringDecision d = invocation.getArgument(0);
                d.setId(105L);
                return d;
            });

            HiringDecisionRequest request = HiringDecisionRequest.builder()
                    .applicationId(200L)
                    .decision(HiringDecisionStatus.APPROVED)
                    .decisionType(HiringDecisionType.HIRE)
                    .rationale("Executive committee direct approval for Principal Engineer")
                    .requiresApproval(false)
                    .build();

            HiringDecisionDto dto = hiringDecisionEngine.submitDecision(100L, request, "admin@acme.com");

            assertThat(dto.getWorkflowStatus()).isEqualTo(HiringDecisionWorkflowStatus.APPROVED);
            assertThat(dto.getApprovalStatus()).isEqualTo(ApprovalStatus.APPROVED);

            ArgumentCaptor<ApplicationTransitionCommand> captor = ArgumentCaptor.forClass(ApplicationTransitionCommand.class);
            verify(applicationLifecycleEngine, times(1)).executeTransition(captor.capture());
            assertThat(captor.getValue().getTargetStatus()).isEqualTo(ApplicationStatus.OFFER);
        }

        @Test
        @DisplayName("Hiring decision with outcome REJECTED transitions application to REJECTED via Module 14")
        void testRejectedOutcome_TransitionsApplicationToRejected() {
            when(userRepository.findByEmail("admin@acme.com")).thenReturn(Optional.of(companyAdminUser));
            when(jobApplicationRepository.findById(200L)).thenReturn(Optional.of(application));
            when(hiringDecisionRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(200L))
                    .thenReturn(Optional.empty());
            when(hiringDecisionRepository.save(any(HiringDecision.class))).thenAnswer(invocation -> {
                HiringDecision d = invocation.getArgument(0);
                d.setId(106L);
                return d;
            });

            HiringDecisionRequest request = HiringDecisionRequest.builder()
                    .applicationId(200L)
                    .decision(HiringDecisionStatus.REJECTED)
                    .decisionType(HiringDecisionType.REJECT)
                    .rationale("Candidate does not meet technical bar for senior level")
                    .requiresApproval(false)
                    .build();

            HiringDecisionDto dto = hiringDecisionEngine.submitDecision(100L, request, "admin@acme.com");

            assertThat(dto.getWorkflowStatus()).isEqualTo(HiringDecisionWorkflowStatus.APPROVED);
            assertThat(dto.getDecision()).isEqualTo(HiringDecisionStatus.REJECTED);

            ArgumentCaptor<ApplicationTransitionCommand> captor = ArgumentCaptor.forClass(ApplicationTransitionCommand.class);
            verify(applicationLifecycleEngine, times(1)).executeTransition(captor.capture());
            assertThat(captor.getValue().getTargetStatus()).isEqualTo(ApplicationStatus.REJECTED);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 5. DECISION REVISION, SUPERSESSION & AUDIT HISTORY TESTS
    // ─────────────────────────────────────────────────────────────────────────
    @Nested
    @DisplayName("5. Decision Revision, Supersession & Audit History Tests")
    class DecisionRevisionAndSupersessionTests {

        @Test
        @DisplayName("Superseding a decision preserves old record, marks it SUPERSEDED, and links to new decision")
        void testSupersedeDecision_Success() {
            when(userRepository.findByEmail("manager@acme.com")).thenReturn(Optional.of(hiringManagerUser));

            HiringDecision oldDecision = HiringDecision.builder()
                    .id(50L)
                    .applicationId(200L)
                    .companyId(100L)
                    .decision(HiringDecisionStatus.PENDING_REVIEW)
                    .workflowStatus(HiringDecisionWorkflowStatus.RETURNED_FOR_REVISION)
                    .isSuperseded(false)
                    .build();
            when(hiringDecisionRepository.findById(50L)).thenReturn(Optional.of(oldDecision));
            when(jobApplicationRepository.findById(200L)).thenReturn(Optional.of(application));

            when(hiringDecisionRepository.save(any(HiringDecision.class))).thenAnswer(invocation -> {
                HiringDecision d = invocation.getArgument(0);
                if (d.getId() == null) d.setId(51L);
                return d;
            });

            HiringDecisionRequest newRequest = HiringDecisionRequest.builder()
                    .applicationId(200L)
                    .decision(HiringDecisionStatus.APPROVED)
                    .decisionType(HiringDecisionType.HIRE)
                    .rationale("Revised terms with updated compensation and additional architectural justification.")
                    .recommendedSalary(new BigDecimal("225000.00"))
                    .recommendedCurrency("USD")
                    .requiresApproval(true)
                    .approverId(3L)
                    .build();

            HiringDecisionDto newDto = hiringDecisionEngine.supersedeDecision(100L, 50L, newRequest, "manager@acme.com");

            assertThat(newDto).isNotNull();
            assertThat(newDto.getId()).isEqualTo(51L);
            assertThat(newDto.getSupersededDecisionId()).isEqualTo(50L);
            assertThat(newDto.getWorkflowStatus()).isEqualTo(HiringDecisionWorkflowStatus.PENDING_APPROVAL);

            // Old decision must be marked superseded
            assertThat(oldDecision.getIsSuperseded()).isTrue();
            assertThat(oldDecision.getSupersededById()).isEqualTo(51L);
            assertThat(oldDecision.getWorkflowStatus()).isEqualTo(HiringDecisionWorkflowStatus.SUPERSEDED);

            // Verified action logs
            verify(hiringDecisionActionRepository, atLeast(2)).save(any(HiringDecisionAction.class));
        }

        @Test
        @DisplayName("Executive override modifies decision with documented rationale, preserves history, and executes transition")
        void testOverrideDecision_Success() {
            when(userRepository.findByEmail("admin@acme.com")).thenReturn(Optional.of(companyAdminUser));

            HiringDecision decision = HiringDecision.builder()
                    .id(60L)
                    .applicationId(200L)
                    .companyId(100L)
                    .decision(HiringDecisionStatus.REJECTED)
                    .workflowStatus(HiringDecisionWorkflowStatus.REJECTED)
                    .isOverride(false)
                    .build();
            when(hiringDecisionRepository.findById(60L)).thenReturn(Optional.of(decision));
            when(jobApplicationRepository.findById(200L)).thenReturn(Optional.of(application));
            when(hiringDecisionRepository.save(any(HiringDecision.class))).thenAnswer(invocation -> invocation.getArgument(0));

            HiringDecisionOverrideRequest overrideReq = HiringDecisionOverrideRequest.builder()
                    .newDecision(HiringDecisionStatus.APPROVED)
                    .overrideReason("Strategic hire approved directly by CEO for critical generative AI initiative.")
                    .notes("Special exemption granted.")
                    .build();

            HiringDecisionDto result = hiringDecisionEngine.overrideDecision(100L, 60L, overrideReq, "admin@acme.com");

            assertThat(result.getIsOverride()).isTrue();
            assertThat(result.getOriginalDecision()).isEqualTo("REJECTED");
            assertThat(result.getDecision()).isEqualTo(HiringDecisionStatus.APPROVED);
            assertThat(result.getOverrideReason()).contains("Strategic hire approved directly by CEO");

            verify(applicationLifecycleEngine, times(1)).executeTransition(any());
        }

        @Test
        @DisplayName("Should retrieve full sequential action history for decision auditability")
        void testGetDecisionHistory_Success() {
            when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(recruiterUser));

            HiringDecision decision = HiringDecision.builder().id(70L).companyId(100L).build();
            when(hiringDecisionRepository.findByIdAndCompanyId(70L, 100L)).thenReturn(Optional.of(decision));

            HiringDecisionAction a1 = HiringDecisionAction.builder()
                    .id(1L)
                    .decisionId(70L)
                    .actionType(HiringDecisionActionType.DRAFT_CREATED)
                    .actorEmail("recruiter@acme.com")
                    .newStatus("DRAFT")
                    .createdAt(LocalDateTime.now().minusHours(2))
                    .build();
            HiringDecisionAction a2 = HiringDecisionAction.builder()
                    .id(2L)
                    .decisionId(70L)
                    .actionType(HiringDecisionActionType.SUBMITTED)
                    .actorEmail("recruiter@acme.com")
                    .newStatus("PENDING_APPROVAL")
                    .createdAt(LocalDateTime.now().minusHours(1))
                    .build();

            when(hiringDecisionActionRepository.findByDecisionIdOrderByCreatedAtAsc(70L)).thenReturn(List.of(a1, a2));

            List<HiringDecisionActionDto> history = hiringDecisionEngine.getDecisionHistory(100L, 70L, "recruiter@acme.com");

            assertThat(history).hasSize(2);
            assertThat(history.get(0).getActionType()).isEqualTo(HiringDecisionActionType.DRAFT_CREATED);
            assertThat(history.get(1).getActionType()).isEqualTo(HiringDecisionActionType.SUBMITTED);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 6. MODULE 25 DOWNSTREAM OFFER ELIGIBILITY CONTRACT TESTS
    // ─────────────────────────────────────────────────────────────────────────
    @Nested
    @DisplayName("6. Module 25 Downstream Offer Eligibility Contract Tests")
    class Module25OfferEligibilityTests {

        @Test
        @DisplayName("Should return eligible for offer when application is in OFFER state with approved hiring decision")
        void testGetOfferEligibility_Eligible() {
            application.setStatus(ApplicationStatus.OFFER);
            when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(recruiterUser));
            when(jobApplicationRepository.findById(200L)).thenReturn(Optional.of(application));

            HiringDecision approvedDecision = HiringDecision.builder()
                    .id(80L)
                    .applicationId(200L)
                    .companyId(100L)
                    .decision(HiringDecisionStatus.APPROVED)
                    .workflowStatus(HiringDecisionWorkflowStatus.APPROVED)
                    .isSuperseded(false)
                    .recommendedSalary(new BigDecimal("190000.00"))
                    .recommendedCurrency("USD")
                    .recommendedTitle("Staff Systems Architect")
                    .decisionMakerId(2L)
                    .decisionMakerName("Bob Hiring Manager")
                    .approverId(3L)
                    .approverName("Carol Company Owner")
                    .approvedAt(LocalDateTime.now())
                    .build();
            when(hiringDecisionRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(200L))
                    .thenReturn(Optional.of(approvedDecision));
            when(jobPostingRepository.findById(50L)).thenReturn(Optional.of(jobPosting));

            OfferEligibilityResponse response = hiringDecisionEngine.getOfferEligibility(100L, 200L, "recruiter@acme.com");

            assertThat(response).isNotNull();
            assertThat(response.getIsEligibleForOffer()).isTrue();
            assertThat(response.getIneligibilityReasons()).isEmpty();
            assertThat(response.getDecisionId()).isEqualTo(80L);
            assertThat(response.getRecommendedSalary()).isEqualByComparingTo("190000.00");
            assertThat(response.getRecommendedTitle()).isEqualTo("Staff Systems Architect");
            assertThat(response.getCandidateEmail()).isEqualTo("candidate@example.com");
        }

        @Test
        @DisplayName("Should return ineligible when application is not in OFFER state or decision is pending approval")
        void testGetOfferEligibility_Ineligible_NotApproved() {
            application.setStatus(ApplicationStatus.INTERVIEW); // Not yet OFFER
            when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(recruiterUser));
            when(jobApplicationRepository.findById(200L)).thenReturn(Optional.of(application));

            HiringDecision pendingDecision = HiringDecision.builder()
                    .id(81L)
                    .applicationId(200L)
                    .companyId(100L)
                    .workflowStatus(HiringDecisionWorkflowStatus.PENDING_APPROVAL)
                    .decision(HiringDecisionStatus.APPROVED)
                    .isSuperseded(false)
                    .build();
            when(hiringDecisionRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(200L))
                    .thenReturn(Optional.of(pendingDecision));
            when(jobPostingRepository.findById(50L)).thenReturn(Optional.of(jobPosting));

            OfferEligibilityResponse response = hiringDecisionEngine.getOfferEligibility(100L, 200L, "recruiter@acme.com");

            assertThat(response.getIsEligibleForOffer()).isFalse();
            assertThat(response.getIneligibilityReasons()).hasSizeGreaterThanOrEqualTo(2);
            assertThat(response.getIneligibilityReasons()).anyMatch(r -> r.contains("must be in 'OFFER' status"));
            assertThat(response.getIneligibilityReasons()).anyMatch(r -> r.contains("is not approved"));
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 7. TENANT ISOLATION & SECURITY TESTS
    // ─────────────────────────────────────────────────────────────────────────
    @Nested
    @DisplayName("7. Tenant Isolation & Candidate Security Tests")
    class TenantIsolationAndSecurityTests {

        @Test
        @DisplayName("Candidate user (ROLE_USER) is strictly forbidden from accessing hiring decisions")
        void testCandidateUser_DeniedAccess() {
            when(userRepository.findByEmail("candidate@example.com")).thenReturn(Optional.of(candidateUser));

            assertThatThrownBy(() -> hiringDecisionEngine.evaluateEligibility(100L, 200L, "candidate@example.com"))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("candidate accounts cannot view or perform hiring decisions");

            assertThatThrownBy(() -> hiringDecisionEngine.submitDecision(100L, HiringDecisionRequest.builder().applicationId(200L).build(), "candidate@example.com"))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("candidate accounts cannot view or perform hiring decisions");
        }

        @Test
        @DisplayName("Cross-tenant decision query should throw ResourceNotFoundException or UnauthorizedException")
        void testCrossTenantDecision_Denied() {
            when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(recruiterUser));
            when(hiringDecisionRepository.findByIdAndCompanyId(999L, 100L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> hiringDecisionEngine.getDecisionById(100L, 999L, "recruiter@acme.com"))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Hiring decision not found");
        }
    }
}

