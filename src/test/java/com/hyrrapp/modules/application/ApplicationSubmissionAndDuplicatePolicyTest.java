package com.hyrrapp.modules.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.IdempotencyConflictException;
import com.hyrrapp.modules.application.dto.ApplicationEligibilityResponse;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.dto.JobApplicationSubmissionRequest;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.entity.JobApplicationSubmissionLedger;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.repository.JobApplicationSubmissionLedgerRepository;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.application.service.impl.JobApplicationServiceImpl;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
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
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Enterprise Verification Suite for Module 13:
 * Application Submission, Duplicate Detection & Reapplication Policy Engine (REC-001).
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ApplicationSubmissionAndDuplicatePolicyTest {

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
    private ApplicationRecruiterAuthorization applicationRecruiterAuthorization;
    @Mock
    private NotificationService notificationService;
    @Mock
    private UserDocumentRepository userDocumentRepository;
    @Mock
    private ObjectProvider<DynamicJobFormService> dynamicJobFormServiceProvider;
    @Mock
    private ObjectProvider<CompanyMemberRepository> companyMemberRepositoryProvider;
    @Mock
    private ObjectProvider<TransactionalOutboxService> outboxServiceProvider;
    @Mock
    private ObjectProvider<CacheManager> cacheManagerProvider;
    @Mock
    private CacheManager cacheManager;
    @Mock
    private Cache cache;

    private JobApplicationServiceImpl jobApplicationService;

    private User candidateUser;
    private JobPosting activeJob;
    private UserDocument primaryResume;

    @BeforeEach
    void setUp() {
        when(cacheManagerProvider.getIfAvailable()).thenReturn(cacheManager);
        when(cacheManager.getCache(anyString())).thenReturn(cache);
        when(dynamicJobFormServiceProvider.getIfAvailable()).thenReturn(null);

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
                dynamicJobFormServiceProvider,
                companyMemberRepositoryProvider,
                outboxServiceProvider,
                cacheManagerProvider
        );

        candidateUser = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .name("Jane Candidate")
                .firstName("Jane")
                .lastName("Candidate")
                .phone("+1-555-0199")
                .role(Role.USER)
                .active(true)
                .status("ACTIVE")
                .build();

        activeJob = JobPosting.builder()
                .id(501L)
                .title("Senior Backend Engineer")
                .company("Acme Corp")
                .companyId(201L)
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .location("New York, NY")
                .employmentType("FULL_TIME")
                .applicationsCount(5)
                .requireResume(true)
                .build();

        primaryResume = UserDocument.builder()
                .id(301L)
                .userId(candidateUser.getId())
                .originalFilename("Jane_Resume_2026.pdf")
                .primary(true)
                .active(true)
                .build();

        when(userRepository.findByEmail("candidate@example.com")).thenReturn(Optional.of(candidateUser));
        when(jobPostingRepository.findById(501L)).thenReturn(Optional.of(activeJob));
        when(jobPostingRepository.findByIdForUpdate(501L)).thenReturn(Optional.of(activeJob));
        when(userDocumentRepository.findByUserIdAndPrimaryTrueAndActiveTrue(101L)).thenReturn(Optional.of(primaryResume));
        when(userDocumentRepository.findByIdAndUserIdAndActiveTrue(301L, 101L)).thenReturn(Optional.of(primaryResume));
    }

    @Test
    @DisplayName("REC-M13-01: Successfully submit application and persist candidate profile snapshots")
    void shouldSubmitApplicationSuccessfullyAndPersistSnapshots() {
        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(301L)
                .notes("Eager to join the engineering team.")
                .build();

        when(jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(501L, 101L)).thenReturn(List.of());
        when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(invocation -> {
            JobApplication app = invocation.getArgument(0);
            app.setId(901L);
            app.setCreatedAt(LocalDateTime.now());
            app.setUpdatedAt(LocalDateTime.now());
            return app;
        });

        JobApplicationResponse response = jobApplicationService.applyForJob(501L, request, candidateUser.getEmail());

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(901L);
        assertThat(response.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
        assertThat(response.getJobTitle()).isEqualTo("Senior Backend Engineer");

        ArgumentCaptor<JobApplication> captor = ArgumentCaptor.forClass(JobApplication.class);
        verify(jobApplicationRepository).save(captor.capture());
        JobApplication saved = captor.getValue();

        assertThat(saved.getCandidateNameSnapshot()).isEqualTo("Jane Candidate");
        assertThat(saved.getCandidateEmailSnapshot()).isEqualTo("candidate@example.com");
        assertThat(saved.getCandidatePhoneSnapshot()).isEqualTo("+1-555-0199");
        assertThat(saved.getResumeDocumentId()).isEqualTo(301L);

        verify(statusHistoryRepository).save(any());
        verify(submissionLedgerRepository).save(any(JobApplicationSubmissionLedger.class));
    }

    @Test
    @DisplayName("REC-M13-02: Duplicate active application rejected with HTTP 409 Conflict")
    void shouldRejectDuplicateActiveApplicationWithConflict() {
        JobApplication existingActive = JobApplication.builder()
                .id(888L)
                .jobId(501L)
                .user(candidateUser)
                .status(ApplicationStatus.SCREENING)
                .createdAt(LocalDateTime.now().minusDays(5))
                .build();

        when(jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(501L, 101L))
                .thenReturn(List.of(existingActive));

        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(301L)
                .build();

        assertThatThrownBy(() -> jobApplicationService.applyForJob(501L, request, candidateUser.getEmail()))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("already submitted an active application")
                .hasMessageContaining("SCREENING");

        verify(jobApplicationRepository, never()).save(any());
    }

    @Test
    @DisplayName("REC-M13-03: REC-001 90-day cooldown policy rejects reapplication within cooldown window")
    void shouldEnforce90DayCooldownWhenCandidatePreviouslyRejected() {
        JobApplication previouslyRejected = JobApplication.builder()
                .id(777L)
                .jobId(501L)
                .user(candidateUser)
                .status(ApplicationStatus.REJECTED)
                .rejectedAt(LocalDateTime.now().minusDays(30))
                .createdAt(LocalDateTime.now().minusDays(35))
                .build();

        when(jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(501L, 101L))
                .thenReturn(List.of(previouslyRejected));

        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(301L)
                .build();

        assertThatThrownBy(() -> jobApplicationService.applyForJob(501L, request, candidateUser.getEmail()))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("90-day cooldown period expires")
                .hasMessageContaining("60 days remaining");

        verify(jobApplicationRepository, never()).save(any());
    }

    @Test
    @DisplayName("REC-M13-04: Reapplication permitted after 90-day cooldown window expires")
    void shouldAllowReapplicationWhen90DayCooldownHasExpired() {
        JobApplication pastRejected = JobApplication.builder()
                .id(666L)
                .jobId(501L)
                .user(candidateUser)
                .status(ApplicationStatus.REJECTED)
                .rejectedAt(LocalDateTime.now().minusDays(95)) // 95 days ago (> 90 days)
                .createdAt(LocalDateTime.now().minusDays(100))
                .build();

        when(jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(501L, 101L))
                .thenReturn(List.of(pastRejected));
        when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(invocation -> {
            JobApplication app = invocation.getArgument(0);
            app.setId(902L);
            return app;
        });

        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(301L)
                .build();

        JobApplicationResponse response = jobApplicationService.applyForJob(501L, request, candidateUser.getEmail());

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(902L);
        assertThat(response.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
        verify(jobApplicationRepository).save(any(JobApplication.class));
    }

    @Test
    @DisplayName("REC-M13-05: Reapplication permitted immediately when candidate previously withdrew application")
    void shouldAllowImmediateReapplicationWhenPreviousApplicationWasWithdrawn() {
        JobApplication withdrawnApp = JobApplication.builder()
                .id(555L)
                .jobId(501L)
                .user(candidateUser)
                .status(ApplicationStatus.WITHDRAWN)
                .withdrawnAt(LocalDateTime.now().minusDays(2))
                .createdAt(LocalDateTime.now().minusDays(10))
                .build();

        when(jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(501L, 101L))
                .thenReturn(List.of(withdrawnApp));
        when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(invocation -> {
            JobApplication app = invocation.getArgument(0);
            app.setId(903L);
            return app;
        });

        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(301L)
                .build();

        JobApplicationResponse response = jobApplicationService.applyForJob(501L, request, candidateUser.getEmail());

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(903L);
        assertThat(response.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
        verify(jobApplicationRepository).save(any(JobApplication.class));
    }

    @Test
    @DisplayName("REC-M13-06: Candidate previously HIRED cannot reapply")
    void shouldDisallowReapplicationWhenCandidatePreviouslyHired() {
        JobApplication hiredApp = JobApplication.builder()
                .id(444L)
                .jobId(501L)
                .user(candidateUser)
                .status(ApplicationStatus.HIRED)
                .createdAt(LocalDateTime.now().minusDays(120))
                .build();

        when(jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(501L, 101L))
                .thenReturn(List.of(hiredApp));

        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(301L)
                .build();

        assertThatThrownBy(() -> jobApplicationService.applyForJob(501L, request, candidateUser.getEmail()))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("already been hired for this position");

        verify(jobApplicationRepository, never()).save(any());
    }

    @Test
    @DisplayName("REC-M13-07: Idempotency replay with same key and request returns cached application")
    void shouldReplaySubmissionIdempotentlyWhenSameKeyAndPayload() {
        String idempotencyKey = "app-submit-key-12345";
        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(301L)
                .notes("Hello")
                .build();

        JobApplication existing = JobApplication.builder()
                .id(777L)
                .jobId(501L)
                .user(candidateUser)
                .status(ApplicationStatus.APPLIED)
                .build();

        ObjectMapper om = new ObjectMapper();
        String requestHash;
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest((501L + ":" + om.writeValueAsString(request)).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            requestHash = java.util.HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        JobApplicationSubmissionLedger ledger = JobApplicationSubmissionLedger.builder()
                .id(1L)
                .jobId(501L)
                .applicantUserId(101L)
                .applicationId(777L)
                .idempotencyKeyHash("some-hash")
                .requestHash(requestHash)
                .build();

        // Simulate ledger finding the previous submission
        when(submissionLedgerRepository.findByJobIdAndApplicantUserIdAndIdempotencyKeyHash(eq(501L), eq(101L), anyString()))
                .thenReturn(Optional.of(ledger));
        when(jobApplicationRepository.findById(777L)).thenReturn(Optional.of(existing));

        // When hash matches, returns existing without saving a second application
        // Here we test replay directly by matching fingerprint
        JobApplicationResponse response = jobApplicationService.applyForJob(501L, request, candidateUser.getEmail(), idempotencyKey);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(777L);
        verify(jobApplicationRepository, never()).save(any());
    }

    @Test
    @DisplayName("REC-M13-08: Idempotency conflict when key replayed with modified payload")
    void shouldRejectIdempotencyReplayWhenPayloadDiffers() {
        String idempotencyKey = "app-submit-key-differ";
        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(301L)
                .notes("Different notes")
                .build();

        JobApplicationSubmissionLedger ledger = JobApplicationSubmissionLedger.builder()
                .id(1L)
                .jobId(501L)
                .applicantUserId(101L)
                .applicationId(777L)
                .idempotencyKeyHash("some-hash")
                .requestHash("totally-different-request-hash")
                .build();

        when(submissionLedgerRepository.findByJobIdAndApplicantUserIdAndIdempotencyKeyHash(eq(501L), eq(101L), anyString()))
                .thenReturn(Optional.of(ledger));

        assertThatThrownBy(() -> jobApplicationService.applyForJob(501L, request, candidateUser.getEmail(), idempotencyKey))
                .isInstanceOf(IdempotencyConflictException.class)
                .hasMessageContaining("already been used with a different application request");
    }

    @Test
    @DisplayName("REC-M13-09: Concurrency collision caught via partial unique index translated to 409 Conflict")
    void shouldHandleConcurrencyCollisionGracefully() {
        when(jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(501L, 101L)).thenReturn(List.of());
        when(jobApplicationRepository.save(any(JobApplication.class))).thenThrow(
                new DataIntegrityViolationException("duplicate key value violates unique constraint \"uk_active_job_application\""));

        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(301L)
                .build();

        assertThatThrownBy(() -> jobApplicationService.applyForJob(501L, request, candidateUser.getEmail()))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("An active application for this job posting already exists");
    }

    @Test
    @DisplayName("REC-M13-10: Inactive or locked candidate account cannot submit applications")
    void shouldRejectSubmissionWhenCandidateAccountIsDisabledOrLocked() {
        candidateUser.setEnabled(false);
        candidateUser.setActive(false);

        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(301L)
                .build();

        assertThatThrownBy(() -> jobApplicationService.applyForJob(501L, request, candidateUser.getEmail()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Candidate account is inactive, suspended, or locked");

        verify(jobApplicationRepository, never()).save(any());
    }

    @Test
    @DisplayName("REC-M13-11: Closed or expired job cannot accept applications")
    void shouldRejectSubmissionWhenJobIsClosedOrExpired() {
        activeJob.setStatus("CLOSED");

        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(301L)
                .build();

        assertThatThrownBy(() -> jobApplicationService.applyForJob(501L, request, candidateUser.getEmail()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("currently closed");

        verify(jobApplicationRepository, never()).save(any());
    }

    @Test
    @DisplayName("REC-M13-12: Pre-check returns active application conflict for candidate")
    void shouldReturnAccurateEligibilityPreCheckForActiveApplication() {
        JobApplication existingActive = JobApplication.builder()
                .id(888L)
                .jobId(501L)
                .user(candidateUser)
                .status(ApplicationStatus.INTERVIEW)
                .build();

        when(jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(501L, 101L))
                .thenReturn(List.of(existingActive));

        ApplicationEligibilityResponse response = jobApplicationService.checkEligibility(501L, candidateUser.getEmail());

        assertThat(response).isNotNull();
        assertThat(response.isEligible()).isFalse();
        assertThat(response.isCanReapply()).isFalse();
        assertThat(response.isHasActiveApplication()).isTrue();
        assertThat(response.getExistingApplicationId()).isEqualTo(888L);
        assertThat(response.getExistingApplicationStatus()).isEqualTo(ApplicationStatus.INTERVIEW);
    }

    @Test
    @DisplayName("REC-M13-13: Pre-check returns cooldown information for rejected candidate")
    void shouldReturnAccurateEligibilityPreCheckForCooldown() {
        JobApplication rejectedApp = JobApplication.builder()
                .id(777L)
                .jobId(501L)
                .user(candidateUser)
                .status(ApplicationStatus.REJECTED)
                .rejectedAt(LocalDateTime.now().minusDays(45))
                .build();

        when(jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(501L, 101L))
                .thenReturn(List.of(rejectedApp));

        ApplicationEligibilityResponse response = jobApplicationService.checkEligibility(501L, candidateUser.getEmail());

        assertThat(response).isNotNull();
        assertThat(response.isEligible()).isFalse();
        assertThat(response.isCanReapply()).isFalse();
        assertThat(response.isCooldownActive()).isTrue();
        assertThat(response.getCooldownRemainingDays()).isBetween(44L, 46L);
        assertThat(response.getCooldownExpiresAt()).isNotNull();
    }

    @Test
    @DisplayName("REC-M13-14: Pre-check returns eligible status when candidate is eligible to apply")
    void shouldReturnAccurateEligibilityPreCheckWhenEligible() {
        when(jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(501L, 101L)).thenReturn(List.of());

        ApplicationEligibilityResponse response = jobApplicationService.checkEligibility(501L, candidateUser.getEmail());

        assertThat(response).isNotNull();
        assertThat(response.isEligible()).isTrue();
        assertThat(response.isCanReapply()).isTrue();
        assertThat(response.isHasActiveApplication()).isFalse();
        assertThat(response.isCooldownActive()).isFalse();
        assertThat(response.getCandidateHasResume()).isTrue();
        assertThat(response.getCandidatePrimaryResumeId()).isEqualTo(301L);
    }
}

