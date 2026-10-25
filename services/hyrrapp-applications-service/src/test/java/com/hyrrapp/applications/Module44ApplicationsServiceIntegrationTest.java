package com.hyrrapp.applications;

import com.hyrrapp.applications.dto.ApplicationStatusTransitionRequest;
import com.hyrrapp.applications.dto.ApplicationWithdrawalRequest;
import com.hyrrapp.applications.dto.JobApplicationResponse;
import com.hyrrapp.applications.dto.JobApplicationSubmissionRequest;
import com.hyrrapp.applications.dto.JobSummaryDto;
import com.hyrrapp.applications.exception.BadRequestException;
import com.hyrrapp.applications.exception.IdempotencyConflictException;
import com.hyrrapp.applications.model.ApplicationStatus;
import com.hyrrapp.applications.model.JobApplication;
import com.hyrrapp.applications.repository.JobApplicationRepository;
import com.hyrrapp.applications.repository.JobApplicationSubmissionLedgerRepository;
import com.hyrrapp.applications.service.ApplicationOutboxService;
import com.hyrrapp.applications.service.JobApplicationLifecycleService;
import com.hyrrapp.applications.service.impl.JobsServiceClientImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(classes = ApplicationsServiceApplication.class)
@ActiveProfiles("test")
@Transactional
@DisplayName("Module 44: Applications Service Extraction, Lifecycle & Submission Integrity Integration Tests")
class Module44ApplicationsServiceIntegrationTest {

    @Autowired
    private Environment environment;

    @Autowired
    private JobApplicationLifecycleService applicationService;

    @Autowired
    private JobApplicationRepository applicationRepository;

    @Autowired
    private JobApplicationSubmissionLedgerRepository ledgerRepository;

    @Autowired
    private JobsServiceClientImpl jobsServiceClient;

    @Autowired
    private ApplicationOutboxService outboxService;

    private static final Long TEST_JOB_ID = 2001L;
    private static final Long TEST_COMPANY_ID = 1001L;
    private static final Long TEST_CANDIDATE_ID = 501L;

    @BeforeEach
    void setUp() {
        applicationRepository.deleteAll();
        ledgerRepository.deleteAll();
        outboxService.clearEvents();
        jobsServiceClient.clearJobsForTest();

        // Register default mock active job
        jobsServiceClient.registerJobForTest(JobSummaryDto.builder()
                .id(TEST_JOB_ID)
                .companyId(TEST_COMPANY_ID)
                .companyName("Acme Corp")
                .title("Senior Cloud Architect")
                .status("ACTIVE")
                .applicationDeadline(LocalDate.now().plusMonths(1).toString())
                .requireResume(true)
                .dynamicFormId(301L)
                .formVersion(1)
                .isPublic(true)
                .build());
    }

    @Test
    @DisplayName("0. Architecture Safety - Database port 5432 is never accessed")
    void testArchitectureSafety_ZeroAccessToPort5432() {
        String dbUrl = environment.getProperty("spring.datasource.url");
        assertThat(dbUrl).isNotNull();
        assertThat(dbUrl).doesNotContain(":5432");
        assertThat(dbUrl).contains("h2:mem");
    }

    @Test
    @DisplayName("1. Submit Application - Success with form answers and ledger entry")
    void testSubmitApplication_Success() {
        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(801L)
                .formVersionId(301L)
                .formAnswers(Map.of("yearsOfExperience", 5, "githubUrl", "https://github.com/candidate"))
                .notes("Excited about this opportunity!")
                .build();

        JobApplicationResponse response = applicationService.submitApplication(
                TEST_JOB_ID, request, TEST_CANDIDATE_ID, "candidate@example.com", "John Doe", "idemp-001");

        assertThat(response).isNotNull();
        assertThat(response.getId()).isNotNull();
        assertThat(response.getJobId()).isEqualTo(TEST_JOB_ID);
        assertThat(response.getCompanyId()).isEqualTo(TEST_COMPANY_ID);
        assertThat(response.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
        assertThat(response.getResumeDocumentId()).isEqualTo(801L);
        assertThat(response.getFormVersionId()).isEqualTo(301L);
        assertThat(response.getFormAnswers()).containsKey("yearsOfExperience");

        // Verify ledger recorded submission
        assertThat(ledgerRepository.countByJobId(TEST_JOB_ID)).isEqualTo(1L);

        // Verify outbox event published
        assertThat(outboxService.getPublishedEvents()).anyMatch(e ->
                "job_application.submitted".equals(e.getEventType()) &&
                TEST_JOB_ID.equals(((Map<?, ?>) e.getPayload()).get("jobId")));
    }

    @Test
    @DisplayName("2. Duplicate Application Prevention - Active application blocks duplicate submission")
    void testSubmitApplication_DuplicateActiveSubmission_Rejected() {
        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(801L)
                .build();

        // First submission
        applicationService.submitApplication(
                TEST_JOB_ID, request, TEST_CANDIDATE_ID, "candidate@example.com", "John Doe", "key-first");

        // Second submission attempt for same job without idempotency replay
        assertThatThrownBy(() -> applicationService.submitApplication(
                TEST_JOB_ID, request, TEST_CANDIDATE_ID, "candidate@example.com", "John Doe", "key-second"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already submitted an active application");
    }

    @Test
    @DisplayName("3. Reapplication Allowed - Resubmission succeeds if previous application was WITHDRAWN or REJECTED")
    void testSubmitApplication_WithdrawnOrRejectedCanReapply() {
        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(801L)
                .build();

        // 1. Initial submission
        JobApplicationResponse firstApp = applicationService.submitApplication(
                TEST_JOB_ID, request, TEST_CANDIDATE_ID, "candidate@example.com", "John Doe", "key-initial");

        // 2. Candidate withdraws
        applicationService.withdrawApplication(firstApp.getId(),
                ApplicationWithdrawalRequest.builder().reason("Accepted another offer").build(),
                TEST_CANDIDATE_ID, "candidate@example.com");

        // 3. Candidate reapplies later
        JobApplicationResponse secondApp = applicationService.submitApplication(
                TEST_JOB_ID, request, TEST_CANDIDATE_ID, "candidate@example.com", "John Doe", "key-reapply");

        assertThat(secondApp).isNotNull();
        assertThat(secondApp.getId()).isNotEqualTo(firstApp.getId());
        assertThat(secondApp.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
    }

    @Test
    @DisplayName("4. Idempotency Replay - Replaying submission with same key returns original response")
    void testSubmitApplication_IdempotencyReplay_SamePayload() {
        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(801L)
                .notes("Original submission")
                .build();

        JobApplicationResponse first = applicationService.submitApplication(
                TEST_JOB_ID, request, TEST_CANDIDATE_ID, "candidate@example.com", "John Doe", "idemp-replay-key");

        // Replay request with exact same key & payload
        JobApplicationResponse replayed = applicationService.submitApplication(
                TEST_JOB_ID, request, TEST_CANDIDATE_ID, "candidate@example.com", "John Doe", "idemp-replay-key");

        assertThat(replayed.getId()).isEqualTo(first.getId());
        assertThat(applicationRepository.count()).isEqualTo(1L);
        assertThat(ledgerRepository.count()).isEqualTo(1L);
    }

    @Test
    @DisplayName("5. Idempotency Conflict - Reusing key with different payload throws 409 Conflict")
    void testSubmitApplication_IdempotencyConflict_DifferentPayload() {
        JobApplicationSubmissionRequest req1 = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(801L)
                .notes("Payload 1")
                .build();

        JobApplicationSubmissionRequest req2 = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(802L)
                .notes("Payload 2 - Altered")
                .build();

        applicationService.submitApplication(
                TEST_JOB_ID, req1, TEST_CANDIDATE_ID, "candidate@example.com", "John Doe", "conflict-key");

        assertThatThrownBy(() -> applicationService.submitApplication(
                TEST_JOB_ID, req2, TEST_CANDIDATE_ID, "candidate@example.com", "John Doe", "conflict-key"))
                .isInstanceOf(IdempotencyConflictException.class)
                .hasMessageContaining("different application request payload");
    }

    @Test
    @DisplayName("6. Inactive Job Rejection - Cannot apply to DRAFT or CLOSED job")
    void testSubmitApplication_InactiveJob_Rejected() {
        jobsServiceClient.registerJobForTest(JobSummaryDto.builder()
                .id(2002L)
                .companyId(TEST_COMPANY_ID)
                .title("Draft Job")
                .status("DRAFT")
                .build());

        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(801L)
                .build();

        assertThatThrownBy(() -> applicationService.submitApplication(
                2002L, request, TEST_CANDIDATE_ID, "candidate@example.com", "John Doe", null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("not accepting applications");
    }

    @Test
    @DisplayName("7. Passed Deadline Rejection - Submitting after deadline is rejected")
    void testSubmitApplication_PassedDeadline_Rejected() {
        jobsServiceClient.registerJobForTest(JobSummaryDto.builder()
                .id(2003L)
                .companyId(TEST_COMPANY_ID)
                .title("Expired Job")
                .status("ACTIVE")
                .applicationDeadline(LocalDate.now().minusDays(2).toString())
                .build());

        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(801L)
                .build();

        assertThatThrownBy(() -> applicationService.submitApplication(
                2003L, request, TEST_CANDIDATE_ID, "candidate@example.com", "John Doe", null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("deadline")
                .hasMessageContaining("has passed");
    }

    @Test
    @DisplayName("8. Resume Required Check - Missing resume on resume-required job throws BadRequest")
    void testSubmitApplication_ResumeRequired_MissingResume_Rejected() {
        JobApplicationSubmissionRequest requestWithoutResume = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(null)
                .build();

        assertThatThrownBy(() -> applicationService.submitApplication(
                TEST_JOB_ID, requestWithoutResume, TEST_CANDIDATE_ID, "candidate@example.com", "John Doe", null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("A resume is required");
    }

    @Test
    @DisplayName("9. Candidate Withdrawal - Candidate withdraws application and records status history")
    void testCandidate_WithdrawApplication_Success() {
        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(801L)
                .build();

        JobApplicationResponse app = applicationService.submitApplication(
                TEST_JOB_ID, request, TEST_CANDIDATE_ID, "candidate@example.com", "John Doe", null);

        JobApplicationResponse withdrawn = applicationService.withdrawApplication(
                app.getId(), ApplicationWithdrawalRequest.builder().reason("Relocating").build(),
                TEST_CANDIDATE_ID, "candidate@example.com");

        assertThat(withdrawn.getStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
        assertThat(withdrawn.getWithdrawnAt()).isNotNull();

        // Verify outbox event
        assertThat(outboxService.getPublishedEvents()).anyMatch(e ->
                "job_application.withdrawn".equals(e.getEventType()) &&
                app.getId().equals(((Map<?, ?>) e.getPayload()).get("applicationId")));
    }

    @Test
    @DisplayName("10. Withdrawal Restrictions - Already withdrawn or rejected applications cannot be withdrawn")
    void testCandidate_WithdrawAlreadyWithdrawnOrRejected_Rejected() {
        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(801L)
                .build();

        JobApplicationResponse app = applicationService.submitApplication(
                TEST_JOB_ID, request, TEST_CANDIDATE_ID, "candidate@example.com", "John Doe", null);

        applicationService.withdrawApplication(app.getId(), null, TEST_CANDIDATE_ID, "candidate@example.com");

        // Attempting to withdraw again
        assertThatThrownBy(() -> applicationService.withdrawApplication(
                app.getId(), null, TEST_CANDIDATE_ID, "candidate@example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already withdrawn");
    }

    @Test
    @DisplayName("11. Recruiter Status Transitions - Valid lifecycle progression")
    void testRecruiter_ValidStatusTransitions() {
        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(801L)
                .build();

        JobApplicationResponse app = applicationService.submitApplication(
                TEST_JOB_ID, request, TEST_CANDIDATE_ID, "candidate@example.com", "John Doe", null);

        Long recruiterId = 99L;
        String recruiterEmail = "recruiter@acme.com";

        // APPLIED -> SCREENING
        JobApplicationResponse s1 = applicationService.updateStatusByRecruiter(
                app.getId(),
                ApplicationStatusTransitionRequest.builder().status(ApplicationStatus.SCREENING).build(),
                recruiterId, recruiterEmail, TEST_COMPANY_ID, "RECRUITER");
        assertThat(s1.getStatus()).isEqualTo(ApplicationStatus.SCREENING);

        // SCREENING -> SHORTLISTED
        JobApplicationResponse s2 = applicationService.updateStatusByRecruiter(
                app.getId(),
                ApplicationStatusTransitionRequest.builder().status(ApplicationStatus.SHORTLISTED).build(),
                recruiterId, recruiterEmail, TEST_COMPANY_ID, "RECRUITER");
        assertThat(s2.getStatus()).isEqualTo(ApplicationStatus.SHORTLISTED);

        // SHORTLISTED -> INTERVIEW
        JobApplicationResponse s3 = applicationService.updateStatusByRecruiter(
                app.getId(),
                ApplicationStatusTransitionRequest.builder().status(ApplicationStatus.INTERVIEW).build(),
                recruiterId, recruiterEmail, TEST_COMPANY_ID, "RECRUITER");
        assertThat(s3.getStatus()).isEqualTo(ApplicationStatus.INTERVIEW);

        // INTERVIEW -> OFFER
        JobApplicationResponse s4 = applicationService.updateStatusByRecruiter(
                app.getId(),
                ApplicationStatusTransitionRequest.builder().status(ApplicationStatus.OFFER).build(),
                recruiterId, recruiterEmail, TEST_COMPANY_ID, "RECRUITER");
        assertThat(s4.getStatus()).isEqualTo(ApplicationStatus.OFFER);

        // OFFER -> HIRED
        JobApplicationResponse s5 = applicationService.updateStatusByRecruiter(
                app.getId(),
                ApplicationStatusTransitionRequest.builder().status(ApplicationStatus.HIRED).build(),
                recruiterId, recruiterEmail, TEST_COMPANY_ID, "RECRUITER");
        assertThat(s5.getStatus()).isEqualTo(ApplicationStatus.HIRED);
    }

    @Test
    @DisplayName("12. Invalid Transition Rejection - Direct illegal transitions are rejected with 400")
    void testRecruiter_InvalidStatusTransition_Rejected() {
        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(801L)
                .build();

        JobApplicationResponse app = applicationService.submitApplication(
                TEST_JOB_ID, request, TEST_CANDIDATE_ID, "candidate@example.com", "John Doe", null);

        // Cannot jump directly from APPLIED to HIRED
        assertThatThrownBy(() -> applicationService.updateStatusByRecruiter(
                app.getId(),
                ApplicationStatusTransitionRequest.builder().status(ApplicationStatus.HIRED).build(),
                99L, "recruiter@acme.com", TEST_COMPANY_ID, "RECRUITER"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Invalid status transition");
    }

    @Test
    @DisplayName("13. Tenant Isolation - Cross-company recruiter modifications are rejected with 403 Forbidden")
    void testTenantIsolation_RecruiterCannotModifyOtherCompanyApplication() {
        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(801L)
                .build();

        JobApplicationResponse app = applicationService.submitApplication(
                TEST_JOB_ID, request, TEST_CANDIDATE_ID, "candidate@example.com", "John Doe", null);

        Long maliciousCompanyId = 9999L;

        // Recruiter from malicious company tries to access/modify application
        assertThatThrownBy(() -> applicationService.updateStatusByRecruiter(
                app.getId(),
                ApplicationStatusTransitionRequest.builder().status(ApplicationStatus.SCREENING).build(),
                88L, "attacker@othercompany.com", maliciousCompanyId, "RECRUITER"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("another company");
    }

    @Test
    @DisplayName("14. S2S Internal Contracts - Application count and status queries work as expected")
    void testInternalS2S_Contracts() {
        JobApplicationSubmissionRequest request = JobApplicationSubmissionRequest.builder()
                .resumeDocumentId(801L)
                .build();

        applicationService.submitApplication(
                TEST_JOB_ID, request, TEST_CANDIDATE_ID, "candidate@example.com", "John Doe", null);

        long count = applicationService.getApplicationCountForJob(TEST_JOB_ID);
        assertThat(count).isEqualTo(1L);

        boolean hasApplied = applicationService.hasCandidateApplied(TEST_CANDIDATE_ID, TEST_JOB_ID);
        assertThat(hasApplied).isTrue();

        boolean notApplied = applicationService.hasCandidateApplied(9999L, TEST_JOB_ID);
        assertThat(notApplied).isFalse();
    }
}
