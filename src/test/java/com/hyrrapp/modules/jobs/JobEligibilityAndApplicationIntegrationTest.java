package com.hyrrapp.modules.jobs;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.dto.ApplicationEligibilityResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.jobs.eligibility.impl.JobEligibilityEngineImpl;
import com.hyrrapp.modules.jobs.form.dto.JobFormFieldDto;
import com.hyrrapp.modules.jobs.form.dto.JobFormVersionDto;
import com.hyrrapp.modules.jobs.form.service.DynamicJobFormService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 16 — Job Eligibility & Application Integration Tests")
class JobEligibilityAndApplicationIntegrationTest {

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ObjectProvider<UserDocumentRepository> userDocumentRepositoryProvider;

    @Mock
    private ObjectProvider<DynamicJobFormService> dynamicJobFormServiceProvider;

    @Mock
    private UserDocumentRepository userDocumentRepository;

    @Mock
    private DynamicJobFormService dynamicJobFormService;

    private JobEligibilityEngineImpl eligibilityEngine;

    private User candidateUser;
    private JobPosting activeJob;

    @BeforeEach
    void setUp() {
        candidateUser = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .role(Role.USER)
                .active(true)
                .enabled(true)
                .deleted(false)
                .status("ACTIVE")
                .build();

        activeJob = JobPosting.builder()
                .id(501L)
                .title("Senior Java Engineer")
                .company("Acme Corp")
                .companyId(10L)
                .status("PUBLISHED")
                .approvalStatus("APPROVED")
                .requireResume(true)
                .build();

        lenient().when(userDocumentRepositoryProvider.getIfAvailable()).thenReturn(userDocumentRepository);
        lenient().when(dynamicJobFormServiceProvider.getIfAvailable()).thenReturn(dynamicJobFormService);

        eligibilityEngine = new JobEligibilityEngineImpl(
                jobPostingRepository,
                jobApplicationRepository,
                userRepository,
                userDocumentRepositoryProvider,
                dynamicJobFormServiceProvider
        );
    }

    @Nested
    @DisplayName("1. Canonical Job Lifecycle & Visibility Decisions")
    class JobLifecycleEligibilityTests {

        @Test
        @DisplayName("Published, approved job with no restrictions is eligible")
        void testEligiblePublishedJob() {
            when(jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(501L, 101L))
                    .thenReturn(List.of());

            UserDocument resume = UserDocument.builder().id(201L).primary(true).active(true).build();
            when(userDocumentRepository.findByUserIdAndPrimaryTrueAndActiveTrue(101L))
                    .thenReturn(Optional.of(resume));

            ApplicationEligibilityResponse response = eligibilityEngine.evaluateEligibility(activeJob, candidateUser);

            assertThat(response).isNotNull();
            assertThat(response.isEligible()).isTrue();
            assertThat(response.getReasonCodes()).contains("ELIGIBLE");
            assertThat(response.isCanReapply()).isTrue();
            assertThat(response.isHasActiveApplication()).isFalse();
            assertThat(response.isCooldownActive()).isFalse();
        }

        @Test
        @DisplayName("Draft job is not accepting applications")
        void testDraftJobIneligible() {
            activeJob.setStatus("DRAFT");

            ApplicationEligibilityResponse response = eligibilityEngine.evaluateEligibility(activeJob, candidateUser);

            assertThat(response.isEligible()).isFalse();
            assertThat(response.getReasonCodes()).contains("JOB_NOT_ACCEPTING_APPLICATIONS");
            assertThat(response.getReason()).contains("draft and not accepting applications");
        }

        @Test
        @DisplayName("Closed job is not accepting applications")
        void testClosedJobIneligible() {
            activeJob.setStatus("CLOSED");

            ApplicationEligibilityResponse response = eligibilityEngine.evaluateEligibility(activeJob, candidateUser);

            assertThat(response.isEligible()).isFalse();
            assertThat(response.getReasonCodes()).contains("JOB_CLOSED");
            assertThat(response.getReason()).contains("closed and not accepting applications");
        }

        @Test
        @DisplayName("Suspended job is not accepting applications")
        void testSuspendedJobIneligible() {
            activeJob.setStatus("SUSPENDED");

            ApplicationEligibilityResponse response = eligibilityEngine.evaluateEligibility(activeJob, candidateUser);

            assertThat(response.isEligible()).isFalse();
            assertThat(response.getReasonCodes()).contains("JOB_SUSPENDED");
        }

        @Test
        @DisplayName("Job pending approval is not accepting applications")
        void testUnapprovedJobIneligible() {
            activeJob.setApprovalStatus("PENDING_APPROVAL");

            ApplicationEligibilityResponse response = eligibilityEngine.evaluateEligibility(activeJob, candidateUser);

            assertThat(response.isEligible()).isFalse();
            assertThat(response.getReasonCodes()).contains("JOB_NOT_APPROVED");
        }

        @Test
        @DisplayName("Deleted job throws ResourceNotFoundException")
        void testDeletedJobThrowsNotFound() {
            activeJob.setStatus("DELETED");

            assertThatThrownBy(() -> eligibilityEngine.evaluateEligibility(activeJob, candidateUser))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("2. Publication Windows & Deadline Boundaries")
    class PublicationWindowAndDeadlineTests {

        @Test
        @DisplayName("Job scheduled for future publication is not open for applications")
        void testScheduledPublicationInFutureIneligible() {
            activeJob.setScheduledPublishAt(LocalDateTime.now().plusDays(2));

            ApplicationEligibilityResponse response = eligibilityEngine.evaluateEligibility(activeJob, candidateUser);

            assertThat(response.isEligible()).isFalse();
            assertThat(response.getReasonCodes()).contains("JOB_NOT_PUBLISHED_SCHEDULED");
            assertThat(response.getReason()).contains("scheduled for future publication");
        }

        @Test
        @DisplayName("Expired job listing is not accepting applications")
        void testExpiredJobIneligible() {
            activeJob.setExpiresAt(LocalDateTime.now().minusHours(1));

            ApplicationEligibilityResponse response = eligibilityEngine.evaluateEligibility(activeJob, candidateUser);

            assertThat(response.isEligible()).isFalse();
            assertThat(response.getReasonCodes()).contains("JOB_EXPIRED");
            assertThat(response.getReason()).contains("listing has expired");
        }

        @Test
        @DisplayName("Job with past application deadline date is ineligible")
        void testPastDeadlineIneligible() {
            activeJob.setApplicationDeadline(LocalDate.now().minusDays(1).toString());

            ApplicationEligibilityResponse response = eligibilityEngine.evaluateEligibility(activeJob, candidateUser);

            assertThat(response.isEligible()).isFalse();
            assertThat(response.getReasonCodes()).contains("APPLICATION_DEADLINE_PASSED");
            assertThat(response.getReason()).contains("application deadline");
        }

        @Test
        @DisplayName("Job with future application deadline date remains eligible")
        void testFutureDeadlineEligible() {
            activeJob.setApplicationDeadline(LocalDate.now().plusDays(10).toString());
            when(jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(501L, 101L))
                    .thenReturn(List.of());

            ApplicationEligibilityResponse response = eligibilityEngine.evaluateEligibility(activeJob, candidateUser);

            assertThat(response.isEligible()).isTrue();
            assertThat(response.getReasonCodes()).contains("ELIGIBLE");
        }
    }

    @Nested
    @DisplayName("3. Duplicate Application & 90-Day Cooldown Policy Integration")
    class DuplicateAndCooldownPolicyTests {

        @Test
        @DisplayName("Candidate with active application cannot reapply")
        void testActiveApplicationBlocksSubmission() {
            JobApplication activeApp = JobApplication.builder()
                    .id(901L)
                    .jobId(501L)
                    .userId(101L)
                    .status(ApplicationStatus.INTERVIEW)
                    .build();

            when(jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(501L, 101L))
                    .thenReturn(List.of(activeApp));

            ApplicationEligibilityResponse response = eligibilityEngine.evaluateEligibility(activeJob, candidateUser);

            assertThat(response.isEligible()).isFalse();
            assertThat(response.isHasActiveApplication()).isTrue();
            assertThat(response.getReasonCodes()).contains("ACTIVE_APPLICATION_EXISTS");
            assertThat(response.getExistingApplicationId()).isEqualTo(901L);
            assertThat(response.getExistingApplicationStatus()).isEqualTo(ApplicationStatus.INTERVIEW);
        }

        @Test
        @DisplayName("Candidate already hired cannot reapply")
        void testHiredCandidateCannotReapply() {
            JobApplication hiredApp = JobApplication.builder()
                    .id(801L)
                    .jobId(501L)
                    .userId(101L)
                    .status(ApplicationStatus.HIRED)
                    .build();

            when(jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(501L, 101L))
                    .thenReturn(List.of(hiredApp));

            ApplicationEligibilityResponse response = eligibilityEngine.evaluateEligibility(activeJob, candidateUser);

            assertThat(response.isEligible()).isFalse();
            assertThat(response.getReasonCodes()).contains("ALREADY_HIRED");
        }

        @Test
        @DisplayName("Candidate rejected within 90 days is blocked by cooldown")
        void testRejectedWithin90DaysCooldownActive() {
            JobApplication rejectedApp = JobApplication.builder()
                    .id(701L)
                    .jobId(501L)
                    .userId(101L)
                    .status(ApplicationStatus.REJECTED)
                    .rejectedAt(LocalDateTime.now().minusDays(30))
                    .build();

            when(jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(501L, 101L))
                    .thenReturn(List.of(rejectedApp));

            ApplicationEligibilityResponse response = eligibilityEngine.evaluateEligibility(activeJob, candidateUser);

            assertThat(response.isEligible()).isFalse();
            assertThat(response.isCooldownActive()).isTrue();
            assertThat(response.getCooldownRemainingDays()).isEqualTo(60L);
            assertThat(response.getReasonCodes()).contains("REAPPLICATION_COOLDOWN_ACTIVE");
        }

        @Test
        @DisplayName("Candidate rejected over 90 days ago can reapply")
        void testRejectedOver90DaysCanReapply() {
            JobApplication oldRejectedApp = JobApplication.builder()
                    .id(601L)
                    .jobId(501L)
                    .userId(101L)
                    .status(ApplicationStatus.REJECTED)
                    .rejectedAt(LocalDateTime.now().minusDays(95))
                    .build();

            when(jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(501L, 101L))
                    .thenReturn(List.of(oldRejectedApp));

            ApplicationEligibilityResponse response = eligibilityEngine.evaluateEligibility(activeJob, candidateUser);

            assertThat(response.isEligible()).isTrue();
            assertThat(response.isCooldownActive()).isFalse();
            assertThat(response.isCanReapply()).isTrue();
        }
    }

    @Nested
    @DisplayName("4. Dynamic Form and Document Integration")
    class DynamicFormAndDocumentTests {

        @Test
        @DisplayName("Identifies dynamic form version and required screening questions")
        void testDynamicFormIntegration() {
            when(jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(501L, 101L))
                    .thenReturn(List.of());

            JobFormVersionDto formVersion = JobFormVersionDto.builder()
                    .id(401L)
                    .versionNumber(2)
                    .fields(List.of(
                            JobFormFieldDto.builder().fieldKey("years_exp").label("Years of Experience").required(true).build()
                    ))
                    .build();
            when(dynamicJobFormService.getPublishedVersionForJob(501L)).thenReturn(formVersion);

            ApplicationEligibilityResponse response = eligibilityEngine.evaluateEligibility(activeJob, candidateUser);

            assertThat(response.isEligible()).isTrue();
            assertThat(response.getHasDynamicForm()).isTrue();
            assertThat(response.getFormVersionId()).isEqualTo(401L);
            assertThat(response.getRequirements()).contains("Complete job-specific screening questions");
        }

        @Test
        @DisplayName("Flags requirement when candidate has no resume and job requires resume")
        void testMissingResumeRequirementFlagged() {
            when(jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(501L, 101L))
                    .thenReturn(List.of());
            when(userDocumentRepository.findByUserIdAndPrimaryTrueAndActiveTrue(101L)).thenReturn(Optional.empty());
            when(userDocumentRepository.findByUserIdAndActiveTrueOrderByCreatedAtDesc(101L)).thenReturn(List.of());

            ApplicationEligibilityResponse response = eligibilityEngine.evaluateEligibility(activeJob, candidateUser);

            assertThat(response.isEligible()).isTrue();
            assertThat(response.getCandidateHasResume()).isFalse();
            assertThat(response.getRequirements()).contains("Upload or select a primary resume document");
        }
    }
}
