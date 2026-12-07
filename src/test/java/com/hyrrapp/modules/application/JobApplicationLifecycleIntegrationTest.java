package com.hyrrapp.modules.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.dto.*;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.service.impl.ApplicationPipelineServiceImpl;
import com.hyrrapp.modules.application.service.impl.JobApplicationServiceImpl;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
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
import com.hyrrapp.modules.jobs.form.dto.JobFormValidationResultDto;
import com.hyrrapp.modules.jobs.form.service.DynamicJobFormService;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.UserDocument;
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
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Enterprise Verification Suite for Module 21:
 * Job Application Lifecycle.
 *
 * Verifies:
 * 1. Candidate Application Submission (active job, resume binding, dynamic form answers)
 * 2. Job Validation & Eligibility (active status check, deadline enforcement)
 * 3. Dynamic Job Form Validation (Module 19 integration, required fields, constraints)
 * 4. Resume Ownership & Default Fallback (Module 20 integration, tamper prevention)
 * 5. Duplicate Submission Prevention & Reapplication Rules
 * 6. Candidate Application Withdrawal with reason tracking
 * 7. Recruiter Multi-Tenant Review & State Machine Transitions (Shortlisted, Hired, etc.)
 * 8. Company & Tenant Isolation (Recruiter unauthorized access prevention)
 * 9. Transactional Outbox Event Publishing (submitted, status_changed, withdrawn)
 * 10. Redis Cache Invalidation on State Changes
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 21: Job Application Lifecycle Verification")
class JobApplicationLifecycleIntegrationTest {

    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private ApplicationStatusHistoryRepository statusHistoryRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private DomainEventPublisher domainEventPublisher;
    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private com.hyrrapp.modules.application.repository.JobApplicationSubmissionLedgerRepository submissionLedgerRepository;
    @Mock
    private NotificationService notificationService;
    @Mock
    private UserDocumentRepository userDocumentRepository;
    @Mock
    private DynamicJobFormService dynamicJobFormService;
    @Mock
    private CompanyAccessPolicyService companyAccessPolicyService;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private TransactionalOutboxService transactionalOutboxService;
    @Mock
    private CacheManager cacheManager;
    @Mock
    private Cache appCache;

    @Mock
    private ObjectProvider<DynamicJobFormService> dynamicJobFormServiceProvider;
    @Mock
    private ObjectProvider<CompanyMemberRepository> companyMemberRepositoryProvider;
    @Mock
    private ObjectProvider<TransactionalOutboxService> outboxServiceProvider;
    @Mock
    private ObjectProvider<CacheManager> cacheManagerProvider;

    private JobApplicationServiceImpl jobApplicationService;

    private User candidateUser;
    private User otherCandidateUser;
    private User recruiterUser;
    private JobPosting activeJob;
    private JobPosting closedJob;
    private JobPosting expiredJob;
    private UserDocument validResume;

    @BeforeEach
    void setUp() {
        when(dynamicJobFormServiceProvider.getIfAvailable()).thenReturn(dynamicJobFormService);
        when(companyMemberRepositoryProvider.getIfAvailable()).thenReturn(companyMemberRepository);
        when(outboxServiceProvider.getIfAvailable()).thenReturn(transactionalOutboxService);
        when(cacheManagerProvider.getIfAvailable()).thenReturn(cacheManager);

        when(cacheManager.getCache("hirr_applications")).thenReturn(appCache);

        jobApplicationService = new JobApplicationServiceImpl(
                jobApplicationRepository,
                statusHistoryRepository,
                userRepository,
                domainEventPublisher,
                jobPostingRepository,
                submissionLedgerRepository,
                new ApplicationRecruiterAuthorization(jobPostingRepository, companyAccessPolicyService, userRepository, companyMemberRepositoryProvider.getIfAvailable()),
                notificationService,
                userDocumentRepository,
                dynamicJobFormServiceProvider,
                companyMemberRepositoryProvider,
                outboxServiceProvider,
                cacheManagerProvider
        );

        candidateUser = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .role(Role.USER)
                .name("Alice Candidate")
                .firstName("Alice")
                .lastName("Candidate")
                .build();

        otherCandidateUser = User.builder()
                .id(102L)
                .email("bob@example.com")
                .role(Role.USER)
                .name("Bob Candidate")
                .firstName("Bob")
                .lastName("Candidate")
                .build();

        recruiterUser = User.builder()
                .id(201L)
                .email("recruiter@acme.com")
                .role(Role.RECRUITER)
                .name("Rachel Recruiter")
                .firstName("Rachel")
                .lastName("Recruiter")
                .build();
        CompanyMember recruiterMembership = CompanyMember.builder()
                .company(Company.builder().id(10L).build())
                .user(recruiterUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        when(companyMemberRepository.findByCompanyIdAndUserId(10L, recruiterUser.getId()))
                .thenReturn(Optional.of(recruiterMembership));

        activeJob = JobPosting.builder()
                .id(501L)
                .companyId(10L)
                .company("Acme Corp")
                .title("Senior Backend Engineer")
                .status("ACTIVE")
                .applicationDeadline(LocalDate.now().plusDays(30).toString())
                .applicationsCount(5)
                .build();

        closedJob = JobPosting.builder()
                .id(502L)
                .companyId(10L)
                .company("Acme Corp")
                .title("Junior Designer")
                .status("CLOSED")
                .build();

        expiredJob = JobPosting.builder()
                .id(503L)
                .companyId(10L)
                .company("Acme Corp")
                .title("Security Architect")
                .status("ACTIVE")
                .applicationDeadline(LocalDate.now().minusDays(2).toString())
                .build();

        validResume = UserDocument.builder()
                .id(901L)
                .user(candidateUser)
                .originalFilename("Alice_Resume_2026.pdf")
                .storageReference("/storage/resumes/901.pdf")
                .fileSize(102400L)
                .mimeType("application/pdf")
                .primary(true)
                .active(true)
                .build();

        when(userRepository.findByEmail(candidateUser.getEmail())).thenReturn(Optional.of(candidateUser));
        when(userRepository.findByEmail(otherCandidateUser.getEmail())).thenReturn(Optional.of(otherCandidateUser));
        when(userRepository.findByEmail(recruiterUser.getEmail())).thenReturn(Optional.of(recruiterUser));
        when(userRepository.findById(candidateUser.getId())).thenReturn(Optional.of(candidateUser));
        when(userRepository.findById(recruiterUser.getId())).thenReturn(Optional.of(recruiterUser));

        when(jobPostingRepository.findById(501L)).thenReturn(Optional.of(activeJob));
        when(jobPostingRepository.findById(502L)).thenReturn(Optional.of(closedJob));
        when(jobPostingRepository.findById(503L)).thenReturn(Optional.of(expiredJob));
        when(jobPostingRepository.findByIdForUpdate(501L)).thenReturn(Optional.of(activeJob));
        when(jobPostingRepository.findByIdForUpdate(502L)).thenReturn(Optional.of(closedJob));
        when(jobPostingRepository.findByIdForUpdate(503L)).thenReturn(Optional.of(expiredJob));

        when(dynamicJobFormService.getPublishedVersionForJob(501L))
                .thenReturn(com.hyrrapp.modules.jobs.form.dto.JobFormVersionDto.builder().id(12L).build());

        when(dynamicJobFormService.validateSubmission(anyLong(), any(), any()))
                .thenReturn(JobFormValidationResultDto.builder().valid(true).sanitizedAnswers(Map.of()).build());

        when(userDocumentRepository.findByIdAndUserIdAndActiveTrue(901L, candidateUser.getId()))
                .thenReturn(Optional.of(validResume));
        when(userDocumentRepository.findByUserIdAndPrimaryTrueAndActiveTrue(candidateUser.getId()))
                .thenReturn(Optional.of(validResume));
    }

    @Nested
    @DisplayName("1. Application Submission & Eligibility Validation")
    class ApplicationSubmissionTests {

        @Test
        @DisplayName("Successfully submit application for active job with valid form answers and primary resume")
        void shouldSubmitApplicationSuccessfully() {
            // Arrange
            Map<String, Object> answers = Map.of("work_auth", "US Citizen", "years_exp", 5);
            JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                    .resumeDocumentId(901L)
                    .formVersionId(12L)
                    .formAnswers(answers)
                    .build();

            when(dynamicJobFormService.validateSubmission(eq(501L), eq(12L), anyMap()))
                    .thenReturn(JobFormValidationResultDto.builder().valid(true).sanitizedAnswers(answers).build());

            when(jobApplicationRepository.existsByJobIdAndUserIdAndStatusNotIn(eq(501L), eq(candidateUser.getId()), anyList()))
                    .thenReturn(false);

            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(invocation -> {
                JobApplication app = invocation.getArgument(0);
                app.setId(1001L);
                app.setCreatedAt(LocalDateTime.now());
                return app;
            });

            // Act
            JobApplicationResponse response = jobApplicationService.applyForJob(501L, request, candidateUser.getEmail());

            // Assert
            assertThat(response).isNotNull();
            assertThat(response.getId()).isEqualTo(1001L);
            assertThat(response.getJobId()).isEqualTo(501L);
            assertThat(response.getCompanyId()).isEqualTo(10L);
            assertThat(response.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
            assertThat(response.getResumeDocumentId()).isEqualTo(901L);
            assertThat(response.getFormVersionId()).isEqualTo(12L);
            assertThat(response.getFormAnswers()).containsEntry("work_auth", "US Citizen");
            assertThat(activeJob.getApplicationsCount()).isEqualTo(6);
            verify(jobPostingRepository, times(1)).save(activeJob);
            verify(submissionLedgerRepository, times(1)).save(any(
                    com.hyrrapp.modules.application.entity.JobApplicationSubmissionLedger.class));

            // Verify outbox envelope recorded
            verify(transactionalOutboxService, times(1)).recordEnvelope(argThat(envelope ->
                    "job_application.submitted".equals(envelope.getEventType()) &&
                    "1001".equals(envelope.getAggregateId())
            ));

            // Verify cache cleared
            verify(appCache, times(1)).evict(eq(candidateUser.getId()));
        }

        @Test
        @DisplayName("Auto-resolves primary resume when resumeDocumentId is not provided")
        void shouldAutoResolvePrimaryResume() {
            // Arrange
            JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                    .formAnswers(Map.of())
                    .build();

            when(jobApplicationRepository.existsByJobIdAndUserIdAndStatusNotIn(anyLong(), anyLong(), anyList()))
                    .thenReturn(false);

            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(invocation -> {
                JobApplication app = invocation.getArgument(0);
                app.setId(1002L);
                return app;
            });

            // Act
            JobApplicationResponse response = jobApplicationService.applyForJob(501L, request, candidateUser.getEmail());

            // Assert
            assertThat(response.getResumeDocumentId()).isEqualTo(901L);
        }

        @Test
        @DisplayName("Reject submission when job does not exist")
        void shouldRejectWhenJobNotFound() {
            when(jobPostingRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> jobApplicationService.applyForJob(999L, new JobApplicationSubmissionRequest(), candidateUser.getEmail()))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("not found");
        }

        @Test
        @DisplayName("Reject submission when job is CLOSED")
        void shouldRejectWhenJobIsClosed() {
            assertThatThrownBy(() -> jobApplicationService.applyForJob(502L, new JobApplicationSubmissionRequest(), candidateUser.getEmail()))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Job is currently closed");
        }

        @Test
        @DisplayName("Reject submission when application deadline has passed")
        void shouldRejectWhenDeadlineExpired() {
            assertThatThrownBy(() -> jobApplicationService.applyForJob(503L, new JobApplicationSubmissionRequest(), candidateUser.getEmail()))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("deadline");
        }

        @Test
        @DisplayName("Reject submission when dynamic form validation fails")
        void shouldRejectWhenDynamicFormValidationFails() {
            JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                    .formVersionId(12L)
                    .formAnswers(Map.of("invalid_field", "xyz"))
                    .build();

            when(dynamicJobFormService.validateSubmission(eq(501L), eq(12L), anyMap()))
                    .thenReturn(JobFormValidationResultDto.builder()
                            .valid(false)
                            .errors(Map.of("work_auth", "Required question 'work_auth' was not answered"))
                            .build());

            assertThatThrownBy(() -> jobApplicationService.applyForJob(501L, request, candidateUser.getEmail()))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Application form validation failed");
        }

        @Test
        @DisplayName("Reject submission when candidate attempts to use another user's resume")
        void shouldRejectForeignResume() {
            when(userDocumentRepository.findByIdAndUserIdAndActiveTrue(999L, candidateUser.getId()))
                    .thenReturn(Optional.empty());

            JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                    .resumeDocumentId(999L)
                    .build();

            assertThatThrownBy(() -> jobApplicationService.applyForJob(501L, request, candidateUser.getEmail()))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Selected resume document not found or inactive for user");
        }

        @Test
        @DisplayName("Reject duplicate active application for same job")
        void shouldRejectDuplicateActiveApplication() {
            when(jobApplicationRepository.existsByJobIdAndUserIdAndStatusNotIn(eq(501L), eq(candidateUser.getId()), anyList()))
                    .thenReturn(true);

            assertThatThrownBy(() -> jobApplicationService.applyForJob(501L, new JobApplicationSubmissionRequest(), candidateUser.getEmail()))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("You have already submitted an active application for this job");
        }

        @Test
        @DisplayName("Idempotency key replay returns the same submission without incrementing again")
        void shouldReplaySubmissionForSameIdempotencyKey() {
            JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                    .formAnswers(Map.of())
                    .build();
            java.util.concurrent.atomic.AtomicReference<com.hyrrapp.modules.application.entity.JobApplicationSubmissionLedger> ledgerRef =
                    new java.util.concurrent.atomic.AtomicReference<>();
            JobApplication stored = JobApplication.builder()
                    .id(1001L)
                    .user(candidateUser)
                    .jobId(501L)
                    .companyId(10L)
                    .companyName("Acme Corp")
                    .jobTitle("Senior Backend Engineer")
                    .status(ApplicationStatus.APPLIED)
                    .createdAt(LocalDateTime.now())
                    .build();
            when(jobApplicationRepository.existsByJobIdAndUserIdAndStatusNotIn(eq(501L), eq(candidateUser.getId()), anyList()))
                    .thenReturn(false);
            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(invocation -> {
                JobApplication app = invocation.getArgument(0);
                app.setId(1001L);
                app.setCreatedAt(LocalDateTime.now());
                return app;
            });
            when(submissionLedgerRepository.findByJobIdAndApplicantUserIdAndIdempotencyKeyHash(
                    eq(501L), eq(candidateUser.getId()), anyString())).thenAnswer(invocation ->
                    Optional.ofNullable(ledgerRef.get()));
            when(submissionLedgerRepository.save(any(
                    com.hyrrapp.modules.application.entity.JobApplicationSubmissionLedger.class))).thenAnswer(invocation -> {
                com.hyrrapp.modules.application.entity.JobApplicationSubmissionLedger saved = invocation.getArgument(0);
                ledgerRef.set(saved);
                return saved;
            });
            when(jobApplicationRepository.findById(1001L)).thenReturn(Optional.of(stored));

            JobApplicationResponse first = jobApplicationService.applyForJob(
                    501L, request, candidateUser.getEmail(), "retry-key");
            JobApplicationResponse replay = jobApplicationService.applyForJob(
                    501L, request, candidateUser.getEmail(), "retry-key");

            assertThat(first.getId()).isEqualTo(1001L);
            assertThat(replay.getId()).isEqualTo(first.getId());
            verify(jobApplicationRepository, times(1)).save(any(JobApplication.class));
            verify(jobPostingRepository, times(1)).save(activeJob);
        }
    }

    @Nested
    @DisplayName("2. Application Withdrawal Flow")
    class ApplicationWithdrawalTests {

        @Test
        @DisplayName("Candidate can withdraw their own application with reason")
        void shouldAllowCandidateWithdrawal() {
            JobApplication application = JobApplication.builder()
                    .id(2001L)
                    .jobId(501L)
                    .user(candidateUser)
                    .companyId(10L)
                    .status(ApplicationStatus.APPLIED)
                    .build();

            when(jobApplicationRepository.findByIdAndUserId(2001L, candidateUser.getId()))
                    .thenReturn(Optional.of(application));
            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(i -> i.getArgument(0));

            ApplicationWithdrawalRequest request = ApplicationWithdrawalRequest.builder()
                    .reason("Accepted another offer")
                    .build();

            JobApplicationResponse response = jobApplicationService.withdrawApplication(2001L, request, candidateUser.getEmail());

            assertThat(response.getStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
            assertThat(response.getWithdrawnAt()).isNotNull();

            // Verify status history recorded
            ArgumentCaptor<ApplicationStatusHistory> historyCaptor = ArgumentCaptor.forClass(ApplicationStatusHistory.class);
            verify(statusHistoryRepository).save(historyCaptor.capture());
            assertThat(historyCaptor.getValue().getNewStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
            assertThat(historyCaptor.getValue().getActorRole()).isEqualTo("CANDIDATE");
            assertThat(historyCaptor.getValue().getReason()).isEqualTo("Accepted another offer");

            // Verify outbox envelope recorded
            verify(transactionalOutboxService).recordEnvelope(argThat(envelope ->
                    "job_application.withdrawn".equals(envelope.getEventType()) &&
                    "2001".equals(envelope.getAggregateId())
            ));
        }

        @Test
        @DisplayName("Prevent Candidate B from withdrawing Candidate A's application")
        void shouldPreventUnauthorizedWithdrawal() {
            when(jobApplicationRepository.findByIdAndUserId(2001L, otherCandidateUser.getId()))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() -> jobApplicationService.withdrawApplication(2001L, new ApplicationWithdrawalRequest(), otherCandidateUser.getEmail()))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("JobApplication");
        }

        @Test
        @DisplayName("Prevent withdrawing an already terminal application")
        void shouldPreventWithdrawingTerminalApplication() {
            JobApplication application = JobApplication.builder()
                    .id(2001L)
                    .jobId(501L)
                    .user(candidateUser)
                    .status(ApplicationStatus.HIRED)
                    .build();

            when(jobApplicationRepository.findByIdAndUserId(2001L, candidateUser.getId()))
                    .thenReturn(Optional.of(application));

            assertThatThrownBy(() -> jobApplicationService.withdrawApplication(2001L, new ApplicationWithdrawalRequest(), candidateUser.getEmail()))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Cannot withdraw");
        }
    }

    @Nested
    @DisplayName("3. Recruiter Review & State Machine Transitions")
    class RecruiterLifecycleTests {

        @Test
        @DisplayName("Recruiter advances application: APPLIED -> SCREENING -> SHORTLISTED -> INTERVIEW -> OFFER -> HIRED")
        void shouldProgressThroughRecruiterLifecycle() {
            JobApplication app = JobApplication.builder()
                    .id(3001L)
                    .assignedRecruiterId(201L)
                    .jobId(501L)
                    .companyId(10L)
                    .user(candidateUser)
                    .status(ApplicationStatus.APPLIED)
                    .build();

            when(jobApplicationRepository.findById(3001L)).thenReturn(Optional.of(app));
            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(i -> i.getArgument(0));

            CompanyMember membership = CompanyMember.builder()
                    .company(Company.builder().id(10L).build())
                    .user(recruiterUser)
                    .role(CompanyRole.RECRUITER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();
            when(companyMemberRepository.findByUserId(recruiterUser.getId()))
                    .thenReturn(List.of(membership));

            // 1. Advance to SCREENING
            JobApplicationResponse r1 = jobApplicationService.updateStatusByRecruiter(
                    3001L,
                    ApplicationStatusTransitionRequest.builder().status(ApplicationStatus.SCREENING).reason("Resume review passed").build(),
                    recruiterUser.getEmail()
            );
            assertThat(r1.getStatus()).isEqualTo(ApplicationStatus.SCREENING);

            // 2. Advance to SHORTLISTED
            JobApplicationResponse r2 = jobApplicationService.updateStatusByRecruiter(
                    3001L,
                    ApplicationStatusTransitionRequest.builder().status(ApplicationStatus.SHORTLISTED).reason("Qualified candidate").build(),
                    recruiterUser.getEmail()
            );
            assertThat(r2.getStatus()).isEqualTo(ApplicationStatus.SHORTLISTED);

            // 3. Advance to INTERVIEW
            JobApplicationResponse r3 = jobApplicationService.updateStatusByRecruiter(
                    3001L,
                    ApplicationStatusTransitionRequest.builder().status(ApplicationStatus.INTERVIEW).reason("Technical round scheduled").build(),
                    recruiterUser.getEmail()
            );
            assertThat(r3.getStatus()).isEqualTo(ApplicationStatus.INTERVIEW);

            // 4. Advance to OFFER
            JobApplicationResponse r4 = jobApplicationService.updateStatusByRecruiter(
                    3001L,
                    ApplicationStatusTransitionRequest.builder().status(ApplicationStatus.OFFER).reason("Strong offer extended").build(),
                    recruiterUser.getEmail()
            );
            assertThat(r4.getStatus()).isEqualTo(ApplicationStatus.OFFER);

            // 5. Advance to HIRED
            JobApplicationResponse r5 = jobApplicationService.updateStatusByRecruiter(
                    3001L,
                    ApplicationStatusTransitionRequest.builder().status(ApplicationStatus.HIRED).reason("Candidate accepted offer").build(),
                    recruiterUser.getEmail()
            );
            assertThat(r5.getStatus()).isEqualTo(ApplicationStatus.HIRED);
        }

        @Test
        @DisplayName("Recruiter rejects candidate with rejection reason")
        void shouldAllowRecruiterRejectionWithReason() {
            JobApplication app = JobApplication.builder()
                    .id(3002L)
                    .assignedRecruiterId(201L)
                    .jobId(501L)
                    .companyId(10L)
                    .user(candidateUser)
                    .status(ApplicationStatus.SCREENING)
                    .build();

            when(jobApplicationRepository.findById(3002L)).thenReturn(Optional.of(app));
            when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(i -> i.getArgument(0));

            CompanyMember membership = CompanyMember.builder()
                    .company(Company.builder().id(10L).build())
                    .user(recruiterUser)
                    .role(CompanyRole.RECRUITER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();
            when(companyMemberRepository.findByUserId(recruiterUser.getId()))
                    .thenReturn(List.of(membership));

            JobApplicationResponse response = jobApplicationService.updateStatusByRecruiter(
                    3002L,
                    ApplicationStatusTransitionRequest.builder()
                            .status(ApplicationStatus.REJECTED)
                            .reason("Not enough experience in Distributed Systems")
                            .build(),
                    recruiterUser.getEmail()
            );

            assertThat(response.getStatus()).isEqualTo(ApplicationStatus.REJECTED);
            assertThat(response.getRejectionReason()).isEqualTo("Not enough experience in Distributed Systems");

            verify(transactionalOutboxService).recordEnvelope(argThat(envelope ->
                    "job_application.status_changed".equals(envelope.getEventType()) &&
                    "3002".equals(envelope.getAggregateId())
            ));
        }

        @Test
        @DisplayName("Reject invalid state transition: APPLIED directly to HIRED")
        void shouldRejectInvalidStateTransition() {
            JobApplication app = JobApplication.builder()
                    .id(3003L)
                    .assignedRecruiterId(201L)
                    .jobId(501L)
                    .companyId(10L)
                    .user(candidateUser)
                    .status(ApplicationStatus.APPLIED)
                    .build();

            when(jobApplicationRepository.findById(3003L)).thenReturn(Optional.of(app));

            CompanyMember membership = CompanyMember.builder()
                    .company(Company.builder().id(10L).build())
                    .user(recruiterUser)
                    .role(CompanyRole.RECRUITER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();
            when(companyMemberRepository.findByUserId(recruiterUser.getId()))
                    .thenReturn(List.of(membership));

            assertThatThrownBy(() -> jobApplicationService.updateStatusByRecruiter(
                    3003L,
                    ApplicationStatusTransitionRequest.builder().status(ApplicationStatus.HIRED).build(),
                    recruiterUser.getEmail()
            )).isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Invalid status transition: Cannot move from APPLIED to HIRED");
        }

        @Test
        @DisplayName("Tenant Isolation: Recruiter from different company cannot view or update application")
        void shouldEnforceTenantIsolation() {
            JobApplication app = JobApplication.builder()
                    .id(3004L)
                    .companyId(999L) // Belongs to company 999
                    .user(candidateUser)
                    .status(ApplicationStatus.APPLIED)
                    .build();

            when(jobApplicationRepository.findById(3004L)).thenReturn(Optional.of(app));

            // Recruiter belongs only to company 10, not company 999
            CompanyMember membership = CompanyMember.builder()
                    .company(Company.builder().id(10L).build())
                    .user(recruiterUser)
                    .role(CompanyRole.RECRUITER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();
            when(companyMemberRepository.findByUserId(recruiterUser.getId()))
                    .thenReturn(List.of(membership));
            doThrow(new AccessDeniedException("User does not have recruiter authorization for company ID 999"))
                    .when(companyAccessPolicyService)
                    .enforceRecruitmentAccess(999L, recruiterUser.getEmail(), "MANAGE_APPLICATIONS");

            assertThatThrownBy(() -> jobApplicationService.updateStatusByRecruiter(
                    3004L,
                    ApplicationStatusTransitionRequest.builder().status(ApplicationStatus.SCREENING).build(),
                    recruiterUser.getEmail()
            )).isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("User does not have recruiter authorization for company ID 999");
        }

        @Test
        @DisplayName("Recruiter can read a manually recorded application with a persisted authorized company")
        void shouldReadManualApplicationWithAuthorizedCompanyOwnership() {
            JobApplication app = JobApplication.builder()
                    .id(3005L)
                    .assignedRecruiterId(201L)
                    .companyId(10L)
                    .companyName("Acme Corp")
                    .jobTitle("Backend Engineer")
                    .user(candidateUser)
                    .status(ApplicationStatus.APPLIED)
                    .build();
            when(jobApplicationRepository.findById(3005L)).thenReturn(Optional.of(app));

            JobApplicationResponse response = jobApplicationService.getRecruiterApplicationById(3005L, recruiterUser.getEmail());

            assertThat(response.getId()).isEqualTo(3005L);
            verify(companyAccessPolicyService).enforceRecruitmentAccess(10L, recruiterUser.getEmail(), "VIEW_APPLICATIONS");
        }

        @Test
        @DisplayName("Recruiter cannot read an unowned manual application even when its free-text company name matches")
        void shouldDenyUnownedManualApplicationRead() {
            JobApplication app = JobApplication.builder()
                    .id(3006L)
                    .companyName("Acme Corp")
                    .jobTitle("Backend Engineer")
                    .user(candidateUser)
                    .status(ApplicationStatus.APPLIED)
                    .build();
            when(jobApplicationRepository.findById(3006L)).thenReturn(Optional.of(app));

            assertThatThrownBy(() -> jobApplicationService.getRecruiterApplicationById(3006L, recruiterUser.getEmail()))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("no authoritative company ownership");
            verifyNoInteractions(companyAccessPolicyService);
        }

        @Test
        @DisplayName("Recruiter cannot update an application whose stored company conflicts with its job")
        void shouldDenyInconsistentJobAndCompanyOwnership() {
            JobApplication app = JobApplication.builder()
                    .id(3007L)
                    .jobId(501L)
                    .companyId(999L)
                    .user(candidateUser)
                    .status(ApplicationStatus.APPLIED)
                    .build();
            when(jobApplicationRepository.findById(3007L)).thenReturn(Optional.of(app));

            assertThatThrownBy(() -> jobApplicationService.updateStatusByRecruiter(
                    3007L,
                    ApplicationStatusTransitionRequest.builder().status(ApplicationStatus.SCREENING).build(),
                    recruiterUser.getEmail()))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("ownership do not match");
            verify(jobApplicationRepository, never()).save(app);
        }

        @Test
        @DisplayName("Recruiter cannot operate on an application whose linked job has no company")
        void shouldDenyApplicationLinkedToJobWithoutCompany() {
            JobPosting unownedJob = JobPosting.builder().id(504L).title("Unowned job").company("Legacy").build();
            JobApplication app = JobApplication.builder()
                    .id(3008L)
                    .jobId(504L)
                    .user(candidateUser)
                    .status(ApplicationStatus.APPLIED)
                    .build();
            when(jobPostingRepository.findById(504L)).thenReturn(Optional.of(unownedJob));
            when(jobApplicationRepository.findById(3008L)).thenReturn(Optional.of(app));

            assertThatThrownBy(() -> jobApplicationService.getRecruiterApplicationById(3008L, recruiterUser.getEmail()))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("authoritative company ownership");
            verifyNoInteractions(companyAccessPolicyService);
        }
    }
}
