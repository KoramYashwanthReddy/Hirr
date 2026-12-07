package com.hyrrapp.modules.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.dto.*;
import com.hyrrapp.modules.application.entity.*;
import com.hyrrapp.modules.application.repository.*;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.application.service.impl.ApplicationPipelineServiceImpl;
import com.hyrrapp.modules.application.service.impl.JobApplicationServiceImpl;
import com.hyrrapp.modules.application.service.impl.RecruitmentPipelineServiceImpl;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.jobs.form.service.DynamicJobFormService;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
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
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cache.CacheManager;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 26: Applicant Pipeline Integration & Job-Linked Hiring Workflow Verification")
public class Module26ApplicantPipelineIntegrationTest {

    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private ApplicationStatusHistoryRepository statusHistoryRepository;
    @Mock
    private ApplicationAssignmentHistoryRepository assignmentHistoryRepository;
    @Mock
    private RecruitmentStageRepository recruitmentStageRepository;
    @Mock
    private CandidateEvaluationRepository candidateEvaluationRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private CompanyAccessPolicyService companyAccessPolicyService;
    @Mock
    private InterviewRepository interviewRepository;
    @Mock
    private TransactionalOutboxService transactionalOutboxService;
    @Mock
    private ObjectProvider<TransactionalOutboxService> outboxProvider;
    @Mock
    private DomainEventPublisher domainEventPublisher;
    @Mock
    private NotificationService notificationService;
    @Mock
    private UserDocumentRepository userDocumentRepository;
    @Mock
    private DynamicJobFormService dynamicJobFormService;
    @Mock
    private ObjectProvider<DynamicJobFormService> dynamicJobFormProvider;
    @Mock
    private ObjectProvider<CompanyMemberRepository> companyMemberRepositoryProvider;
    @Mock
    private JobApplicationSubmissionLedgerRepository submissionLedgerRepository;
    @Mock
    private CacheManager cacheManager;
    @Mock
    private ObjectProvider<CacheManager> cacheManagerProvider;

    private ApplicationRecruiterAuthorization applicationRecruiterAuthorization;
    private RecruitmentPipelineServiceImpl recruitmentPipelineService;
    private JobApplicationServiceImpl jobApplicationService;
    private ApplicationPipelineServiceImpl applicationPipelineService;

    private User candidateUser;
    private User recruiterUser;
    private User otherRecruiterUser;
    private Company targetCompany;
    private Company otherCompany;
    private JobPosting targetJob;
    private JobPosting otherJob;
    private JobApplication targetApplication;

    @BeforeEach
    void setUp() {
        when(outboxProvider.getIfAvailable()).thenReturn(transactionalOutboxService);
        when(cacheManagerProvider.getIfAvailable()).thenReturn(cacheManager);
        when(dynamicJobFormProvider.getIfAvailable()).thenReturn(dynamicJobFormService);
        when(companyMemberRepositoryProvider.getIfAvailable()).thenReturn(companyMemberRepository);

        applicationRecruiterAuthorization = new ApplicationRecruiterAuthorization(
                jobPostingRepository,
                companyAccessPolicyService,
                userRepository,
                companyMemberRepository
        );

        recruitmentPipelineService = new RecruitmentPipelineServiceImpl(
                jobApplicationRepository,
                recruitmentStageRepository,
                candidateEvaluationRepository,
                assignmentHistoryRepository,
                statusHistoryRepository,
                userRepository,
                companyRepository,
                jobPostingRepository,
                companyMemberRepository,
                companyAccessPolicyService,
                applicationRecruiterAuthorization,
                interviewRepository,
                outboxProvider,
                cacheManagerProvider,
                new ObjectMapper()
        );

        jobApplicationService = new JobApplicationServiceImpl(
                jobApplicationRepository,
                statusHistoryRepository,
                userRepository,
                domainEventPublisher,
                jobPostingRepository,
                submissionLedgerRepository,
                applicationRecruiterAuthorization,
                notificationService,
                userDocumentRepository,
                dynamicJobFormProvider,
                companyMemberRepositoryProvider,
                outboxProvider,
                cacheManagerProvider
        );

        ObjectProvider<ApplicationRecruiterAuthorization> authProvider = mock(ObjectProvider.class);
        when(authProvider.getIfAvailable()).thenReturn(applicationRecruiterAuthorization);

        applicationPipelineService = new ApplicationPipelineServiceImpl(
                jobApplicationRepository,
                statusHistoryRepository,
                userRepository,
                domainEventPublisher,
                notificationService,
                authProvider
        );

        // Setup Entities
        candidateUser = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .role(Role.USER)
                .build();

        recruiterUser = User.builder()
                .id(201L)
                .email("recruiter@targetcompany.com")
                .role(Role.RECRUITER)
                .build();

        otherRecruiterUser = User.builder()
                .id(202L)
                .email("recruiter@othercompany.com")
                .role(Role.RECRUITER)
                .build();

        targetCompany = Company.builder()
                .id(501L)
                .name("Acme Corp")
                .build();

        otherCompany = Company.builder()
                .id(502L)
                .name("Competitor Ltd")
                .build();

        targetJob = JobPosting.builder()
                .id(1001L)
                .title("Senior Java Engineer")
                .companyId(501L)
                .company("Acme Corp")
                .build();

        otherJob = JobPosting.builder()
                .id(1002L)
                .title("Frontend Developer")
                .companyId(502L)
                .company("Competitor Ltd")
                .build();

        targetApplication = JobApplication.builder()
                .id(5001L)
                .user(candidateUser)
                .jobId(1001L)
                .companyId(501L)
                .companyName("Acme Corp")
                .jobTitle("Senior Java Engineer")
                .status(ApplicationStatus.APPLIED)
                .version(1L)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(userRepository.findByEmail("candidate@example.com")).thenReturn(Optional.of(candidateUser));
        when(userRepository.findByEmail("recruiter@targetcompany.com")).thenReturn(Optional.of(recruiterUser));
        when(userRepository.findByEmail("recruiter@othercompany.com")).thenReturn(Optional.of(otherRecruiterUser));

        when(jobPostingRepository.findById(1001L)).thenReturn(Optional.of(targetJob));
        when(jobPostingRepository.findById(1002L)).thenReturn(Optional.of(otherJob));
        when(jobApplicationRepository.findById(5001L)).thenReturn(Optional.of(targetApplication));

        // Setup policy checks
        doNothing().when(companyAccessPolicyService)
                .enforceRecruitmentAccess(eq(501L), eq("recruiter@targetcompany.com"), anyString());
        doNothing().when(companyAccessPolicyService)
                .enforceRecruitmentAccess(eq(502L), eq("recruiter@othercompany.com"), anyString());

        doThrow(new AccessDeniedException("User is not an active member of company 501"))
                .when(companyAccessPolicyService)
                .enforceRecruitmentAccess(eq(501L), eq("recruiter@othercompany.com"), anyString());
        doThrow(new AccessDeniedException("User is not an active member of company 502"))
                .when(companyAccessPolicyService)
                .enforceRecruitmentAccess(eq(502L), eq("recruiter@targetcompany.com"), anyString());

        // Company member repository mocks for assignment
        CompanyMember activeMember = CompanyMember.builder()
                .id(1L)
                .company(targetCompany)
                .user(recruiterUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        when(companyMemberRepository.findByCompanyIdAndUserId(501L, 201L)).thenReturn(Optional.of(activeMember));
        when(companyMemberRepository.findByCompanyIdAndUserId(502L, 201L)).thenReturn(Optional.empty());
        when(companyMemberRepository.findByUserId(201L)).thenReturn(List.of(activeMember));

        CompanyMember otherMember = CompanyMember.builder()
                .id(2L)
                .company(otherCompany)
                .user(otherRecruiterUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        when(companyMemberRepository.findByCompanyIdAndUserId(502L, 202L)).thenReturn(Optional.of(otherMember));
        when(companyMemberRepository.findByCompanyIdAndUserId(501L, 202L)).thenReturn(Optional.empty());
        when(companyMemberRepository.findByUserId(202L)).thenReturn(List.of(otherMember));
        targetApplication.setAssignedRecruiterId(201L);
    }

    @Nested
    @DisplayName("1. Job-Scoped Applicant Retrieval & Tenant Boundaries")
    class JobScopedApplicantRetrieval {

        @Test
        @DisplayName("Recruiter can list applicants strictly scoped to canonical Job ID")
        void recruiterCanListJobScopedApplicants() {
            Pageable pageable = PageRequest.of(0, 10);
            Page<JobApplication> page = new PageImpl<>(List.of(targetApplication), pageable, 1);
            when(jobApplicationRepository.findByJobIdAndStatus(eq(1001L), eq(ApplicationStatus.APPLIED), any(Pageable.class)))
                    .thenReturn(page);
            when(jobApplicationRepository.findAll(any(org.springframework.data.jpa.domain.Specification.class), any(Pageable.class)))
                    .thenReturn(page);

            var response = jobApplicationService.getApplicationsForRecruiter(
                    501L, 1001L, ApplicationStatus.APPLIED, pageable, "recruiter@targetcompany.com");

            assertThat(response).isNotNull();
            assertThat(response.getContent()).hasSize(1);
            assertThat(response.getContent().get(0).getId()).isEqualTo(5001L);
            assertThat(response.getContent().get(0).getJobId()).isEqualTo(1001L);
            assertThat(response.getContent().get(0).getCompanyName()).isEqualTo("Acme Corp");
        }

        @Test
        @DisplayName("Cross-company recruiter is denied access to job applicants")
        void crossCompanyRecruiterIsDeniedAccess() {
            Pageable pageable = PageRequest.of(0, 10);

            assertThatThrownBy(() -> jobApplicationService.getApplicationsForRecruiter(
                    501L, 1001L, null, pageable, "recruiter@othercompany.com"))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("not an active member of company");
        }

        @Test
        @DisplayName("Recruiter can retrieve individual applicant details with tenant verification")
        void recruiterCanRetrieveApplicantDetails() {
            var response = jobApplicationService.getRecruiterApplicationById(5001L, "recruiter@targetcompany.com");

            assertThat(response).isNotNull();
            assertThat(response.getId()).isEqualTo(5001L);
            assertThat(response.getApplicantEmail()).isEqualTo("candidate@example.com");
        }

        @Test
        @DisplayName("Recruiter from unauthorized company cannot retrieve applicant details (IDOR prevention)")
        void crossCompanyRecruiterDeniedApplicantDetails() {
            assertThatThrownBy(() -> jobApplicationService.getRecruiterApplicationById(5001L, "recruiter@othercompany.com"))
                    .isInstanceOf(AccessDeniedException.class);
        }
    }

    @Nested
    @DisplayName("2. Recruitment Pipeline Stage Transitions & State Machine Invariants")
    class StageTransitionsAndInvariants {

        @Test
        @DisplayName("Valid transition APPLIED -> SCREENING persists new status, version, and status history")
        void validTransitionAppliedToScreening() {
            PipelineStageMoveRequest request = PipelineStageMoveRequest.builder()
                    .applicationId(5001L)
                    .toStage("SCREENING")
                    .reason("Resume matches technical requirements")
                    .expectedVersion(1L)
                    .build();

            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(i -> i.getArgument(0));

            JobApplicationResponse response = recruitmentPipelineService.moveApplicationStage(
                    5001L, request, "recruiter@targetcompany.com");

            assertThat(response.getStatus()).isEqualTo(ApplicationStatus.SCREENING);

            ArgumentCaptor<JobApplication> appCaptor = ArgumentCaptor.forClass(JobApplication.class);
            verify(jobApplicationRepository).save(appCaptor.capture());
            assertThat(appCaptor.getValue().getStatus()).isEqualTo(ApplicationStatus.SCREENING);

            ArgumentCaptor<ApplicationStatusHistory> historyCaptor = ArgumentCaptor.forClass(ApplicationStatusHistory.class);
            verify(statusHistoryRepository).save(historyCaptor.capture());
            assertThat(historyCaptor.getValue().getPreviousStatus()).isEqualTo(ApplicationStatus.APPLIED);
            assertThat(historyCaptor.getValue().getNewStatus()).isEqualTo(ApplicationStatus.SCREENING);
            assertThat(historyCaptor.getValue().getChangedBy().getEmail()).isEqualTo("recruiter@targetcompany.com");
        }

        @Test
        @DisplayName("Transition to REJECTED requires a non-blank reason")
        void transitionToRejectedRequiresReason() {
            PipelineStageMoveRequest requestWithoutReason = PipelineStageMoveRequest.builder()
                    .applicationId(5001L)
                    .toStage("REJECTED")
                    .reason("")
                    .build();

            assertThatThrownBy(() -> recruitmentPipelineService.moveApplicationStage(
                    5001L, requestWithoutReason, "recruiter@targetcompany.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("rejection reason");
        }

        @Test
        @DisplayName("Terminal HIRED stage cannot be transitioned to any other stage")
        void terminalHiredStageCannotBeMoved() {
            targetApplication.setStatus(ApplicationStatus.HIRED);

            PipelineStageMoveRequest request = PipelineStageMoveRequest.builder()
                    .applicationId(5001L)
                    .toStage("INTERVIEW")
                    .build();

            assertThatThrownBy(() -> recruitmentPipelineService.moveApplicationStage(
                    5001L, request, "recruiter@targetcompany.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("terminal status HIRED and cannot be moved");
        }

        @Test
        @DisplayName("Recruiter cannot move a candidate-withdrawn application")
        void withdrawnApplicationCannotBeMovedByRecruiter() {
            targetApplication.setStatus(ApplicationStatus.WITHDRAWN);

            PipelineStageMoveRequest request = PipelineStageMoveRequest.builder()
                    .applicationId(5001L)
                    .toStage("SCREENING")
                    .build();

            assertThatThrownBy(() -> recruitmentPipelineService.moveApplicationStage(
                    5001L, request, "recruiter@targetcompany.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("withdrawn by the candidate and cannot be moved");
        }

        @Test
        @DisplayName("Recruiter cannot transition application to WITHDRAWN status directly")
        void recruiterCannotTransitionToWithdrawn() {
            PipelineStageMoveRequest request = PipelineStageMoveRequest.builder()
                    .applicationId(5001L)
                    .toStage("WITHDRAWN")
                    .build();

            assertThatThrownBy(() -> recruitmentPipelineService.moveApplicationStage(
                    5001L, request, "recruiter@targetcompany.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Recruiters cannot transition an application to WITHDRAWN");
        }
    }

    @Nested
    @DisplayName("3. Concurrency Protection & Optimistic Locking")
    class ConcurrencyAndOptimisticLocking {

        @Test
        @DisplayName("Stale expectedVersion throws OptimisticLockingFailureException and prevents silent overwrite")
        void staleVersionThrowsOptimisticLockingException() {
            targetApplication.setVersion(2L);

            PipelineStageMoveRequest staleRequest = PipelineStageMoveRequest.builder()
                    .applicationId(5001L)
                    .toStage("SCREENING")
                    .expectedVersion(1L)
                    .build();

            assertThatThrownBy(() -> recruitmentPipelineService.moveApplicationStage(
                    5001L, staleRequest, "recruiter@targetcompany.com"))
                    .isInstanceOf(OptimisticLockingFailureException.class)
                    .hasMessageContaining("concurrently modified");

            verify(jobApplicationRepository, never()).save(any());
        }

        @Test
        @DisplayName("Matching expectedVersion succeeds without conflict")
        void matchingVersionSucceeds() {
            targetApplication.setVersion(1L);

            PipelineStageMoveRequest request = PipelineStageMoveRequest.builder()
                    .applicationId(5001L)
                    .toStage("SHORTLISTED")
                    .expectedVersion(1L)
                    .build();

            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(i -> i.getArgument(0));

            JobApplicationResponse response = recruitmentPipelineService.moveApplicationStage(
                    5001L, request, "recruiter@targetcompany.com");

            assertThat(response.getStatus()).isEqualTo(ApplicationStatus.SHORTLISTED);
        }
    }

    @Nested
    @DisplayName("4. Recruiter Assignment & Assignment History")
    class RecruiterAssignment {

        @Test
        @DisplayName("Authorized recruiter can assign another active company member and record assignment history")
        void assignRecruiterSuccessfully() {
            User colleagueRecruiter = User.builder()
                    .id(203L)
                    .email("colleague@targetcompany.com")
                    .role(Role.RECRUITER)
                    .build();

            when(userRepository.findById(203L)).thenReturn(Optional.of(colleagueRecruiter));

            CompanyMember colleagueMember = CompanyMember.builder()
                    .id(3L)
                    .company(targetCompany)
                    .user(colleagueRecruiter)
                    .role(CompanyRole.RECRUITER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();
            when(companyMemberRepository.findByCompanyIdAndUserId(501L, 203L))
                    .thenReturn(Optional.of(colleagueMember));
            when(companyMemberRepository.findByUserId(203L))
                    .thenReturn(List.of(colleagueMember));

            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(i -> i.getArgument(0));

            RecruiterAssignmentRequest request = RecruiterAssignmentRequest.builder()
                    .recruiterUserId(203L)
                    .notes("Assigned for initial phone screening")
                    .build();

            JobApplicationResponse response = recruitmentPipelineService.assignRecruiter(
                    5001L, request, "recruiter@targetcompany.com");

            assertThat(response.getAssignedRecruiterId()).isEqualTo(203L);

            ArgumentCaptor<ApplicationAssignmentHistory> assignCaptor = ArgumentCaptor.forClass(ApplicationAssignmentHistory.class);
            verify(assignmentHistoryRepository).save(assignCaptor.capture());
            assertThat(assignCaptor.getValue().getAssignedRecruiterId()).isEqualTo(203L);
            assertThat(assignCaptor.getValue().getAssignedBy().getId()).isEqualTo(201L);
            assertThat(assignCaptor.getValue().getNotes()).isEqualTo("Assigned for initial phone screening");
        }

        @Test
        @DisplayName("Cannot assign recruiter from a different company")
        void cannotAssignRecruiterFromOtherCompany() {
            when(userRepository.findById(202L)).thenReturn(Optional.of(otherRecruiterUser));
            when(companyMemberRepository.findByCompanyIdAndUserId(501L, 202L)).thenReturn(Optional.empty());

            RecruiterAssignmentRequest request = RecruiterAssignmentRequest.builder()
                    .recruiterUserId(202L)
                    .build();

            assertThatThrownBy(() -> recruitmentPipelineService.assignRecruiter(
                    5001L, request, "recruiter@targetcompany.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("not an authorized recruiter or member of company ID 501");
        }
    }

    @Nested
    @DisplayName("5. Internal Notes & Confidentiality")
    class InternalNotesAndPrivacy {

        @Test
        @DisplayName("Authorized recruiter can add confidential hiring notes to application")
        void authorizedRecruiterCanAddNote() {
            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(i -> i.getArgument(0));

            var response = jobApplicationService.addNote(
                    5001L, "Candidate has strong SQL and Spring experience", "recruiter@targetcompany.com");

            assertThat(response).isNotNull();
            ArgumentCaptor<JobApplication> captor = ArgumentCaptor.forClass(JobApplication.class);
            verify(jobApplicationRepository).save(captor.capture());
            assertThat(captor.getValue().getNotes()).contains("[recruiter@targetcompany.com]: Candidate has strong SQL and Spring experience");
        }

        @Test
        @DisplayName("Unauthorized cross-tenant recruiter is rejected when attempting to add internal note")
        void crossTenantCannotAddNote() {
            assertThatThrownBy(() -> jobApplicationService.addNote(
                    5001L, "Unauthorized note attempt", "recruiter@othercompany.com"))
                    .isInstanceOf(AccessDeniedException.class);

            verify(jobApplicationRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("6. Stage History Audit Trail & Access Scoping")
    class StageHistoryAuditTrail {

        @Test
        @DisplayName("Candidate owner can view their application stage history")
        void candidateCanViewOwnStatusHistory() {
            ApplicationStatusHistory historyItem = ApplicationStatusHistory.builder()
                    .id(1L)
                    .application(targetApplication)
                    .previousStatus(ApplicationStatus.APPLIED)
                    .newStatus(ApplicationStatus.SCREENING)
                    .changedBy(recruiterUser)
                    .actorRole("RECRUITER")
                    .reason("Shortlisted for interview")
                    .changedAt(LocalDateTime.now())
                    .build();

            when(statusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(5001L))
                    .thenReturn(List.of(historyItem));

            List<ApplicationStatusHistoryResponse> history = applicationPipelineService.getStatusHistory(
                    5001L, "candidate@example.com");

            assertThat(history).hasSize(1);
            assertThat(history.get(0).getNewStatus()).isEqualTo(ApplicationStatus.SCREENING);
        }

        @Test
        @DisplayName("Authorized recruiter can view applicant stage history")
        void authorizedRecruiterCanViewStatusHistory() {
            ApplicationStatusHistory historyItem = ApplicationStatusHistory.builder()
                    .id(1L)
                    .application(targetApplication)
                    .previousStatus(ApplicationStatus.APPLIED)
                    .newStatus(ApplicationStatus.SCREENING)
                    .changedBy(recruiterUser)
                    .actorRole("RECRUITER")
                    .changedAt(LocalDateTime.now())
                    .build();

            when(statusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(5001L))
                    .thenReturn(List.of(historyItem));

            List<ApplicationStatusHistoryResponse> history = applicationPipelineService.getStatusHistory(
                    5001L, "recruiter@targetcompany.com");

            assertThat(history).hasSize(1);
            assertThat(history.get(0).getNewStatus()).isEqualTo(ApplicationStatus.SCREENING);
        }

        @Test
        @DisplayName("Unrelated user cannot view applicant stage history (403 Forbidden)")
        void unrelatedUserCannotViewStatusHistory() {
            User stranger = User.builder()
                    .id(999L)
                    .email("stranger@otherdomain.com")
                    .role(Role.USER)
                    .build();
            when(userRepository.findByEmail("stranger@otherdomain.com")).thenReturn(Optional.of(stranger));
            doThrow(new AccessDeniedException("User is not an active member of company 501"))
                    .when(companyAccessPolicyService)
                    .enforceRecruitmentAccess(eq(501L), eq("stranger@otherdomain.com"), anyString());

            assertThatThrownBy(() -> applicationPipelineService.getStatusHistory(
                    5001L, "stranger@otherdomain.com"))
                    .isInstanceOf(AccessDeniedException.class);
        }
    }
}
