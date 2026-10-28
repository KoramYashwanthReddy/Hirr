package com.hyrrapp.modules.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.dto.ApplicationWithdrawalRequest;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.dto.JobApplicationSubmissionRequest;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.EmploymentType;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.entity.JobApplicationSubmissionLedger;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.repository.JobApplicationSubmissionLedgerRepository;
import com.hyrrapp.modules.application.service.impl.JobApplicationServiceImpl;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.jobs.form.dto.JobFormFieldDto;
import com.hyrrapp.modules.jobs.form.dto.JobFormValidationResultDto;
import com.hyrrapp.modules.jobs.form.dto.JobFormVersionDto;
import com.hyrrapp.modules.jobs.form.enums.JobFormFieldType;
import com.hyrrapp.modules.jobs.form.enums.JobFormVersionStatus;
import com.hyrrapp.modules.jobs.form.service.DynamicJobFormService;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 25: Job Application Integration, Custom Forms & Stable Job-ID Relationships Tests")
public class Module25JobApplicationIntegrationTest {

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
    private JobApplicationSubmissionLedgerRepository submissionLedgerRepository;

    @Mock
    private NotificationService notificationService;

    @Mock
    private UserDocumentRepository userDocumentRepository;

    @Mock
    private DynamicJobFormService dynamicJobFormService;

    private JobApplicationServiceImpl jobApplicationService;

    private User candidateUser;
    private User otherCandidate;
    private JobPosting activeJob;
    private UserDocument candidateResume;
    private JobFormVersionDto publishedFormVersion;

    @BeforeEach
    void setUp() {
        ObjectProvider<DynamicJobFormService> formServiceProvider = mock(ObjectProvider.class);
        when(formServiceProvider.getIfAvailable()).thenReturn(dynamicJobFormService);

        ObjectProvider companyMemberRepoProvider = mock(ObjectProvider.class);
        ObjectProvider outboxServiceProvider = mock(ObjectProvider.class);
        ObjectProvider cacheManagerProvider = mock(ObjectProvider.class);

        jobApplicationService = new JobApplicationServiceImpl(
                jobApplicationRepository,
                statusHistoryRepository,
                userRepository,
                domainEventPublisher,
                jobPostingRepository,
                submissionLedgerRepository,
                null,
                notificationService,
                userDocumentRepository,
                formServiceProvider,
                companyMemberRepoProvider,
                outboxServiceProvider,
                cacheManagerProvider
        );

        candidateUser = User.builder()
                .id(42L)
                .email("candidate@hyrrapp.com")
                .firstName("Yash")
                .lastName("Reddy")
                .role(Role.USER)
                .enabled(true)
                .build();

        otherCandidate = User.builder()
                .id(99L)
                .email("other@hyrrapp.com")
                .firstName("Other")
                .lastName("Applicant")
                .role(Role.USER)
                .enabled(true)
                .build();

        when(userRepository.findByEmail("candidate@hyrrapp.com")).thenReturn(Optional.of(candidateUser));
        when(userRepository.findByEmail("other@hyrrapp.com")).thenReturn(Optional.of(otherCandidate));

        activeJob = JobPosting.builder()
                .id(101L)
                .title("Senior Backend Architect")
                .company("Acme Enterprise")
                .companyId(10L)
                .location("Hyderabad, India")
                .employmentType("FULL_TIME")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .expiresAt(LocalDateTime.now().plusDays(30))
                .scheduledPublishAt(LocalDateTime.now().minusDays(1))
                .applicationsCount(5)
                .requireResume(true)
                .build();

        when(jobPostingRepository.findById(101L)).thenReturn(Optional.of(activeJob));
        when(jobPostingRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(activeJob));

        candidateResume = UserDocument.builder()
                .id(501L)
                .userId(42L)
                .originalFilename("Yash_Senior_Resume.pdf")
                .active(true)
                .primary(true)
                .build();

        when(userDocumentRepository.findByIdAndUserIdAndActiveTrue(501L, 42L)).thenReturn(Optional.of(candidateResume));
        when(userDocumentRepository.findByUserIdAndPrimaryTrueAndActiveTrue(42L)).thenReturn(Optional.of(candidateResume));

        publishedFormVersion = JobFormVersionDto.builder()
                .id(777L)
                .formId(88L)
                .versionNumber(1)
                .status(JobFormVersionStatus.PUBLISHED)
                .fields(List.of(
                        JobFormFieldDto.builder()
                                .fieldKey("experience_years")
                                .label("Years of Java Experience")
                                .fieldType(JobFormFieldType.NUMBER)
                                .required(true)
                                .build(),
                        JobFormFieldDto.builder()
                                .fieldKey("notice_period")
                                .label("Notice Period (Days)")
                                .fieldType(JobFormFieldType.SHORT_TEXT)
                                .required(true)
                                .build()
                ))
                .build();

        when(dynamicJobFormService.getPublishedVersionForJob(101L)).thenReturn(publishedFormVersion);
        when(dynamicJobFormService.validateSubmission(any(), any(), any()))
                .thenReturn(JobFormValidationResultDto.builder()
                        .valid(true)
                        .errors(Collections.emptyMap())
                        .sanitizedAnswers(Collections.emptyMap())
                        .build());
    }

    @Test
    @DisplayName("1. Successfully submits application with canonical Job ID and valid screening answers")
    void shouldSuccessfullySubmitApplicationWithCanonicalJobIdAndScreeningAnswers() {
        Map<String, Object> answers = Map.of(
                "experience_years", 6,
                "notice_period", "30 Days"
        );

        when(dynamicJobFormService.validateSubmission(eq(101L), eq(777L), any()))
                .thenReturn(JobFormValidationResultDto.builder()
                        .valid(true)
                        .errors(Collections.emptyMap())
                        .sanitizedAnswers(answers)
                        .build());

        when(jobApplicationRepository.existsByJobIdAndUserIdAndStatusNotIn(eq(101L), eq(42L), any())).thenReturn(false);

        when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(inv -> {
            JobApplication app = inv.getArgument(0);
            app.setId(1001L);
            app.setCreatedAt(LocalDateTime.now());
            return app;
        });

        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(501L)
                .formVersionId(777L)
                .formAnswers(answers)
                .coverLetter("Excited about the role!")
                .build();

        JobApplicationResponse response = jobApplicationService.applyForJob(101L, request, "candidate@hyrrapp.com");

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1001L);
        assertThat(response.getJobId()).isEqualTo(101L);
        assertThat(response.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
        assertThat(response.getCompanyName()).isEqualTo("Acme Enterprise");
        assertThat(response.getJobTitle()).isEqualTo("Senior Backend Architect");
        assertThat(response.getResumeDocumentId()).isEqualTo(501L);

        // Verify canonical job application count increment
        assertThat(activeJob.getApplicationsCount()).isEqualTo(6);

        // Verify status history recorded
        verify(statusHistoryRepository).save(argThat(h ->
                h.getNewStatus() == ApplicationStatus.APPLIED &&
                h.getChangedBy().getId().equals(42L) &&
                "CANDIDATE".equals(h.getActorRole())
        ));

        // Verify durable ledger record saved without external FK constraints
        verify(submissionLedgerRepository).save(argThat(l ->
                l.getJobId().equals(101L) &&
                l.getApplicantUserId().equals(42L) &&
                l.getApplicationId().equals(1001L)
        ));
    }

    @Test
    @DisplayName("2. Rejects application when job is expired")
    void shouldRejectApplicationWhenJobIsExpired() {
        activeJob.setExpiresAt(LocalDateTime.now().minusHours(2));

        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder().build();

        assertThatThrownBy(() -> jobApplicationService.applyForJob(101L, request, "candidate@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("expired");

        verify(jobApplicationRepository, never()).save(any());
    }

    @Test
    @DisplayName("3. Rejects application when job is suspended")
    void shouldRejectApplicationWhenJobIsSuspended() {
        activeJob.setStatus("SUSPENDED");

        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder().build();

        assertThatThrownBy(() -> jobApplicationService.applyForJob(101L, request, "candidate@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("suspended");

        verify(jobApplicationRepository, never()).save(any());
    }

    @Test
    @DisplayName("4. Rejects application when job is scheduled for future publication")
    void shouldRejectApplicationWhenJobIsScheduledForFuturePublication() {
        activeJob.setScheduledPublishAt(LocalDateTime.now().plusDays(2));

        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder().build();

        assertThatThrownBy(() -> jobApplicationService.applyForJob(101L, request, "candidate@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("scheduled for future publication");

        verify(jobApplicationRepository, never()).save(any());
    }

    @Test
    @DisplayName("5. Rejects application when job is soft deleted")
    void shouldRejectApplicationWhenJobIsSoftDeleted() {
        activeJob.setStatus("DELETED");

        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder().build();

        assertThatThrownBy(() -> jobApplicationService.applyForJob(101L, request, "candidate@hyrrapp.com"))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(jobApplicationRepository, never()).save(any());
    }

    @Test
    @DisplayName("6. Rejects duplicate active application submission for same job")
    void shouldRejectDuplicateActiveApplicationForSameJob() {
        when(jobApplicationRepository.existsByJobIdAndUserIdAndStatusNotIn(
                eq(101L), eq(42L), any())).thenReturn(true);

        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder().build();

        assertThatThrownBy(() -> jobApplicationService.applyForJob(101L, request, "candidate@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already submitted an active application");

        verify(jobApplicationRepository, never()).save(any());
    }

    @Test
    @DisplayName("7. Allows reapplication after prior application was withdrawn")
    void shouldAllowReapplicationAfterWithdrawal() {
        // When status is WITHDRAWN, existsByJobIdAndUserIdAndStatusNotIn returns false
        when(jobApplicationRepository.existsByJobIdAndUserIdAndStatusNotIn(
                eq(101L), eq(42L), any())).thenReturn(false);

        when(dynamicJobFormService.validateSubmission(eq(101L), any(), any()))
                .thenReturn(JobFormValidationResultDto.builder().valid(true).sanitizedAnswers(Map.of()).build());

        when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(inv -> {
            JobApplication app = inv.getArgument(0);
            app.setId(1002L);
            return app;
        });

        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder().build();
        JobApplicationResponse response = jobApplicationService.applyForJob(101L, request, "candidate@hyrrapp.com");

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1002L);
        assertThat(response.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
    }

    @Test
    @DisplayName("8. Rejects application when screening answers fail server-side validation")
    void shouldRejectApplicationWhenScreeningAnswersFailValidation() {
        when(jobApplicationRepository.existsByJobIdAndUserIdAndStatusNotIn(eq(101L), eq(42L), any())).thenReturn(false);

        when(dynamicJobFormService.validateSubmission(eq(101L), eq(777L), any()))
                .thenReturn(JobFormValidationResultDto.builder()
                        .valid(false)
                        .errors(Map.of("experience_years", "Years of Java Experience is a required field"))
                        .build());

        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .formVersionId(777L)
                .formAnswers(Map.of("notice_period", "Immediate"))
                .build();

        assertThatThrownBy(() -> jobApplicationService.applyForJob(101L, request, "candidate@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Application form validation failed");

        verify(jobApplicationRepository, never()).save(any());
    }

    @Test
    @DisplayName("9. Rejects application referencing another candidate's private resume")
    void shouldRejectApplicationReferencingAnotherCandidatesResume() {
        when(jobApplicationRepository.existsByJobIdAndUserIdAndStatusNotIn(eq(101L), eq(42L), any())).thenReturn(false);

        // Resume 888 belongs to otherCandidate (userId 99), not candidateUser (userId 42)
        when(userDocumentRepository.findByIdAndUserIdAndActiveTrue(888L, 42L)).thenReturn(Optional.empty());

        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(888L)
                .build();

        assertThatThrownBy(() -> jobApplicationService.applyForJob(101L, request, "candidate@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Selected resume document not found or inactive for user");

        verify(jobApplicationRepository, never()).save(any());
    }

    @Test
    @DisplayName("10. Enforces candidate application ownership and strictly prevents IDOR")
    void shouldEnforceCandidateApplicationOwnershipAndPreventIdor() {
        JobApplication app = JobApplication.builder()
                .id(555L)
                .user(candidateUser)
                .jobId(101L)
                .jobTitle("Senior Backend Architect")
                .status(ApplicationStatus.APPLIED)
                .build();

        // When candidate 42 requests their application, repository returns it
        when(jobApplicationRepository.findByIdAndUserId(555L, 42L)).thenReturn(Optional.of(app));

        // When other candidate 99 requests candidate 42's application, repository returns empty
        when(jobApplicationRepository.findByIdAndUserId(555L, 99L)).thenReturn(Optional.empty());

        // Legitimate owner gets their application
        JobApplicationResponse myApp = jobApplicationService.getMyApplicationById(555L, "candidate@hyrrapp.com");
        assertThat(myApp).isNotNull();
        assertThat(myApp.getId()).isEqualTo(555L);

        // Unauthorized user gets ResourceNotFoundException, preventing information leakage
        assertThatThrownBy(() -> jobApplicationService.getMyApplicationById(555L, "other@hyrrapp.com"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("11. Replays identical idempotent application request without creating duplicate submission")
    void shouldReplayIdenticalIdempotentRequestWithoutDuplicateSubmission() {
        JobApplication previousApp = JobApplication.builder()
                .id(2001L)
                .user(candidateUser)
                .jobId(101L)
                .companyName("Acme Enterprise")
                .jobTitle("Senior Backend Architect")
                .status(ApplicationStatus.APPLIED)
                .build();

        JobApplicationSubmissionLedger existingLedger = JobApplicationSubmissionLedger.builder()
                .id(1L)
                .jobId(101L)
                .applicantUserId(42L)
                .applicationId(2001L)
                .recordType("SUBMISSION")
                .submissionCount(1L)
                .build();

        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .coverLetter("Idempotent submission")
                .build();

        try {
            String requestHash = sha256("101:" + new ObjectMapper().writeValueAsString(request));
            existingLedger.setRequestHash(requestHash);
            String keyHash = sha256("idem-key-12345");
            existingLedger.setIdempotencyKeyHash(keyHash);

            when(submissionLedgerRepository.findByJobIdAndApplicantUserIdAndIdempotencyKeyHash(101L, 42L, keyHash))
                    .thenReturn(Optional.of(existingLedger));
            when(jobApplicationRepository.findById(2001L)).thenReturn(Optional.of(previousApp));

            JobApplicationResponse replayed = jobApplicationService.applyForJob(101L, request, "candidate@hyrrapp.com", "idem-key-12345");

            assertThat(replayed).isNotNull();
            assertThat(replayed.getId()).isEqualTo(2001L);

            // Verify no new application was saved during replay
            verify(jobApplicationRepository, never()).save(any());
        } catch (Exception e) {
            org.junit.jupiter.api.Assertions.fail(e);
        }
    }

    @Test
    @DisplayName("12. Withdraws candidate application and records withdrawal timestamp")
    void shouldWithdrawCandidateApplicationSuccessfully() {
        JobApplication app = JobApplication.builder()
                .id(701L)
                .user(candidateUser)
                .jobId(101L)
                .companyName("Acme Enterprise")
                .jobTitle("Senior Backend Architect")
                .status(ApplicationStatus.APPLIED)
                .build();

        when(jobApplicationRepository.findByIdAndUserId(701L, 42L)).thenReturn(Optional.of(app));
        when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(inv -> inv.getArgument(0));

        ApplicationWithdrawalRequest withdrawalRequest = ApplicationWithdrawalRequest.builder()
                .reason("Accepted an offer elsewhere")
                .build();

        JobApplicationResponse response = jobApplicationService.withdrawApplication(701L, withdrawalRequest, "candidate@hyrrapp.com");

        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
        assertThat(app.getStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
        assertThat(app.getWithdrawnAt()).isNotNull();

        verify(statusHistoryRepository).save(argThat(h ->
                h.getNewStatus() == ApplicationStatus.WITHDRAWN &&
                h.getPreviousStatus() == ApplicationStatus.APPLIED &&
                "Accepted an offer elsewhere".equals(h.getReason())
        ));
    }

    private String sha256(String value) {
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
