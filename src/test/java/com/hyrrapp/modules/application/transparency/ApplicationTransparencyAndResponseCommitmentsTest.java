package com.hyrrapp.modules.application.transparency;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.CandidateEvaluation;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.application.transparency.dto.*;
import com.hyrrapp.modules.application.transparency.entity.ApplicationResponseCommitment;
import com.hyrrapp.modules.application.transparency.enums.CandidateTimelineEventType;
import com.hyrrapp.modules.application.transparency.enums.CommitmentStatus;
import com.hyrrapp.modules.application.transparency.enums.CommitmentType;
import com.hyrrapp.modules.application.transparency.repository.ApplicationResponseCommitmentRepository;
import com.hyrrapp.modules.application.transparency.service.impl.ApplicationTransparencyServiceImpl;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ApplicationTransparencyAndResponseCommitmentsTest {

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private ApplicationResponseCommitmentRepository commitmentRepository;

    @Mock
    private ApplicationRecruiterAuthorization applicationRecruiterAuthorization;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ObjectProvider<InterviewRepository> interviewRepositoryProvider;

    @Mock
    private ObjectProvider<JobOfferRepository> jobOfferRepositoryProvider;

    private ObjectMapper objectMapper;
    private ApplicationTransparencyServiceImpl transparencyService;

    private User candidateUser;
    private User recruiterUser;
    private JobApplication sampleApplication;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        transparencyService = new ApplicationTransparencyServiceImpl(
                jobApplicationRepository,
                commitmentRepository,
                applicationRecruiterAuthorization,
                userRepository,
                interviewRepositoryProvider,
                jobOfferRepositoryProvider,
                objectMapper
        );

        candidateUser = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .name("Alex Candidate")
                .build();

        recruiterUser = User.builder()
                .id(202L)
                .email("recruiter@enterprise.com")
                .name("Rachel Recruiter")
                .build();

        sampleApplication = JobApplication.builder()
                .id(361L)
                .jobId(50L)
                .companyId(10L)
                .companyName("Enterprise Cloud Corp")
                .jobTitle("Senior Backend Engineer")
                .user(candidateUser)
                .userId(101L)
                .candidateEmailSnapshot("candidate@example.com")
                .candidateNameSnapshot("Alex Candidate")
                .status(ApplicationStatus.APPLIED)
                .appliedDate(LocalDate.now().minusDays(3))
                .createdAt(LocalDateTime.now().minusDays(3))
                .statusHistory(new ArrayList<>())
                .evaluations(new ArrayList<>())
                .formAnswersJson("{\"work_authorization\":\"Yes\",\"years_of_experience\":\"5\"}")
                .build();

        when(jobApplicationRepository.findById(361L)).thenReturn(Optional.of(sampleApplication));
        when(userRepository.findByEmail("recruiter@enterprise.com")).thenReturn(Optional.of(recruiterUser));
        when(userRepository.findByEmail("candidate@example.com")).thenReturn(Optional.of(candidateUser));
        when(applicationRecruiterAuthorization.authorizeApplication(any(), eq("recruiter@enterprise.com"), anyString())).thenReturn(10L);
    }

    @Test
    @DisplayName("1. Canonical status explanation and human-readable next steps map correctly across statuses")
    void testCanonicalStatusExplanationAndHumanReadableMapping() {
        for (ApplicationStatus status : ApplicationStatus.values()) {
            sampleApplication.setStatus(status);

            ApplicationTransparencySummaryDto summary = transparencyService
                    .getApplicationTransparency(361L, "candidate@example.com");

            assertThat(summary.getCanonicalStatus()).isEqualTo(status);
            assertThat(summary.getStatusTitle()).isNotBlank();
            assertThat(summary.getStatusExplanation()).isNotBlank();
            assertThat(summary.getExpectedNextStep()).isNotBlank();

            // Terminal status invariant
            if (status.isTerminal()) {
                assertThat(summary.isTerminal()).isTrue();
                assertThat(summary.getPermittedActions().isCanWithdraw()).isFalse();
            } else {
                assertThat(summary.isTerminal()).isFalse();
                assertThat(summary.getPermittedActions().isCanWithdraw()).isTrue();
            }
        }
    }

    @Test
    @DisplayName("2. Candidate timeline strictly filters out confidential reviewer evaluations and scorecards")
    void testCandidateTimelineExcludesConfidentialScorecards() {
        // Add status history
        ApplicationStatusHistory history = ApplicationStatusHistory.builder()
                .id(1L)
                .application(sampleApplication)
                .previousStatus(ApplicationStatus.APPLIED)
                .newStatus(ApplicationStatus.SCREENING)
                .changedAt(LocalDateTime.now().minusDays(2))
                .build();
        sampleApplication.getStatusHistory().add(history);
        sampleApplication.setStatus(ApplicationStatus.SCREENING);

        // Add confidential evaluation (scorecard, internal notes)
        CandidateEvaluation eval = CandidateEvaluation.builder()
                .id(999L)
                .application(sampleApplication)
                .reviewer(recruiterUser)
                .rating(4)
                .summaryNotes("Internal note: Solid Java knowledge, but negotiate salary down")
                .strengths("Great concurrency understanding")
                .weaknesses("Lacks Kafka experience")
                .isConfidential(true)
                .build();
        sampleApplication.getEvaluations().add(eval);

        ApplicationTransparencySummaryDto summary = transparencyService
                .getApplicationTransparency(361L, "candidate@example.com");

        List<CandidateTimelineEventDto> timeline = summary.getTimeline();
        assertThat(timeline).isNotEmpty();

        // Verify timeline contains public milestones but NO scorecard leak
        boolean hasSubmission = timeline.stream().anyMatch(e -> e.getEventType() == CandidateTimelineEventType.APPLICATION_SUBMITTED);
        boolean hasScreening = timeline.stream().anyMatch(e -> e.getEventType() == CandidateTimelineEventType.SCREENING_STARTED);
        assertThat(hasSubmission).isTrue();
        assertThat(hasScreening).isTrue();

        for (CandidateTimelineEventDto event : timeline) {
            assertThat(event.getTitle()).doesNotContain("Internal note");
            assertThat(event.getDescription()).doesNotContain("Internal note");
            assertThat(event.getDescription()).doesNotContain("negotiate salary down");
            assertThat(event.getDescription()).doesNotContain("Lacks Kafka experience");
        }
    }

    @Test
    @DisplayName("3. Recruiter creates response commitment, persisting candidate explanation and active status")
    void testCreateResponseCommitmentAndStatusTracking() {
        LocalDateTime deadline = LocalDateTime.now().plusDays(4);
        CreateResponseCommitmentRequest req = CreateResponseCommitmentRequest.builder()
                .commitmentType(CommitmentType.APPLICATION_SCREENING)
                .expectedResponseDate(deadline)
                .candidateExplanation("Our engineering recruitment team will review your credentials and provide an update by Friday.")
                .build();

        ApplicationResponseCommitment saved = ApplicationResponseCommitment.builder()
                .id(10L)
                .application(sampleApplication)
                .companyId(10L)
                .createdBy(recruiterUser)
                .commitmentType(CommitmentType.APPLICATION_SCREENING)
                .expectedResponseDate(deadline)
                .candidateExplanation(req.getCandidateExplanation())
                .status(CommitmentStatus.UPCOMING)
                .revisionCount(0)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(commitmentRepository.save(any(ApplicationResponseCommitment.class))).thenReturn(saved);

        ResponseCommitmentDto dto = transparencyService.createCommitment(361L, req, "recruiter@enterprise.com");

        assertThat(dto).isNotNull();
        assertThat(dto.getCommitmentType()).isEqualTo(CommitmentType.APPLICATION_SCREENING);
        assertThat(dto.getStatus()).isEqualTo(CommitmentStatus.UPCOMING);
        assertThat(dto.getCandidateExplanation()).contains("review your credentials");
        assertThat(dto.isOverdue()).isFalse();
    }

    @Test
    @DisplayName("4. Recruiter revises response commitment with auditable justification and preserved history")
    void testReviseResponseCommitmentWithAuditableReason() {
        LocalDateTime originalDate = LocalDateTime.now().plusDays(2);
        LocalDateTime revisedDate = LocalDateTime.now().plusDays(7);

        ApplicationResponseCommitment commitment = ApplicationResponseCommitment.builder()
                .id(10L)
                .application(sampleApplication)
                .companyId(10L)
                .createdBy(recruiterUser)
                .commitmentType(CommitmentType.APPLICATION_SCREENING)
                .expectedResponseDate(originalDate)
                .candidateExplanation("Initial review window.")
                .status(CommitmentStatus.UPCOMING)
                .revisionCount(0)
                .build();

        when(commitmentRepository.findById(10L)).thenReturn(Optional.of(commitment));
        when(commitmentRepository.save(any(ApplicationResponseCommitment.class))).thenAnswer(inv -> inv.getArgument(0));

        ReviseResponseCommitmentRequest reviseReq = ReviseResponseCommitmentRequest.builder()
                .newExpectedResponseDate(revisedDate)
                .revisionReason("Key hiring manager on international business travel")
                .candidateExplanation("Updated review timeline: hiring manager will review on Monday.")
                .build();

        ResponseCommitmentDto revisedDto = transparencyService.reviseCommitment(10L, reviseReq, "recruiter@enterprise.com");

        assertThat(revisedDto.getExpectedResponseDate()).isEqualTo(revisedDate);
        assertThat(revisedDto.getPreviousExpectedDate()).isEqualTo(originalDate);
        assertThat(revisedDto.getRevisionReason()).isEqualTo("Key hiring manager on international business travel");
        assertThat(revisedDto.getRevisionCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("5. Recruiter fulfills commitment, transitioning status to MET with timestamp")
    void testFulfillResponseCommitment() {
        ApplicationResponseCommitment commitment = ApplicationResponseCommitment.builder()
                .id(10L)
                .application(sampleApplication)
                .companyId(10L)
                .createdBy(recruiterUser)
                .commitmentType(CommitmentType.INTERVIEW_FEEDBACK)
                .expectedResponseDate(LocalDateTime.now().plusDays(1))
                .candidateExplanation("Feedback after technical interview round.")
                .status(CommitmentStatus.UPCOMING)
                .build();

        when(commitmentRepository.findById(10L)).thenReturn(Optional.of(commitment));
        when(commitmentRepository.save(any(ApplicationResponseCommitment.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseCommitmentDto fulfilled = transparencyService.fulfillCommitment(10L, "recruiter@enterprise.com");

        assertThat(fulfilled.getStatus()).isEqualTo(CommitmentStatus.MET);
        assertThat(fulfilled.getMetAt()).isNotNull();
    }

    @Test
    @DisplayName("6. Overdue commitment computes OVERDUE status without mutating canonical application status")
    void testOverdueCommitmentDoesNotMutateCanonicalApplicationStatus() {
        LocalDateTime pastDeadline = LocalDateTime.now().minusDays(2);
        ApplicationResponseCommitment overdueCommitment = ApplicationResponseCommitment.builder()
                .id(10L)
                .application(sampleApplication)
                .companyId(10L)
                .createdBy(recruiterUser)
                .commitmentType(CommitmentType.APPLICATION_SCREENING)
                .expectedResponseDate(pastDeadline)
                .candidateExplanation("Response expected shortly.")
                .status(CommitmentStatus.UPCOMING)
                .build();

        when(commitmentRepository.findByApplicationIdOrderByCreatedAtDesc(361L))
                .thenReturn(List.of(overdueCommitment));

        sampleApplication.setStatus(ApplicationStatus.SCREENING);

        ApplicationTransparencySummaryDto summary = transparencyService
                .getApplicationTransparency(361L, "candidate@example.com");

        // Commitment itself is computed as overdue
        assertThat(summary.getActiveCommitment()).isNotNull();
        assertThat(summary.getActiveCommitment().isOverdue()).isTrue();
        assertThat(summary.getActiveCommitment().getComputedStatus()).isEqualTo(CommitmentStatus.OVERDUE);

        // CRITICAL DECOUPLING INVARIANT: The canonical application status remains SCREENING!
        assertThat(summary.getCanonicalStatus()).isEqualTo(ApplicationStatus.SCREENING);
        assertThat(sampleApplication.getStatus()).isEqualTo(ApplicationStatus.SCREENING);
    }

    @Test
    @DisplayName("7. Unauthorized candidate or cross-tenant recruiter access is strictly denied")
    void testCandidateOwnershipEnforcementAndCrossTenantAccessControl() {
        // Unknown candidate attempting access
        doThrow(new AccessDeniedException("Forbidden")).when(applicationRecruiterAuthorization)
                .authorizeApplication(any(), eq("intruder@example.com"), anyString());

        assertThatThrownBy(() -> transparencyService.getApplicationTransparency(361L, "intruder@example.com"))
                .isInstanceOf(AccessDeniedException.class);

        // Recruiter from another company attempting to manage commitments
        doThrow(new AccessDeniedException("Tenant mismatch")).when(applicationRecruiterAuthorization)
                .authorizeApplication(any(), eq("other-recruiter@competitor.com"), eq("MANAGE_COMMITMENTS"));

        CreateResponseCommitmentRequest req = CreateResponseCommitmentRequest.builder()
                .commitmentType(CommitmentType.GENERAL_UPDATE)
                .expectedResponseDate(LocalDateTime.now().plusDays(2))
                .candidateExplanation("Test")
                .build();

        assertThatThrownBy(() -> transparencyService.createCommitment(361L, req, "other-recruiter@competitor.com"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("8. Recruiter cancels commitment with explicit cancellation reason")
    void testCancelResponseCommitment() {
        ApplicationResponseCommitment commitment = ApplicationResponseCommitment.builder()
                .id(10L)
                .application(sampleApplication)
                .companyId(10L)
                .createdBy(recruiterUser)
                .commitmentType(CommitmentType.FINAL_DECISION)
                .expectedResponseDate(LocalDateTime.now().plusDays(3))
                .candidateExplanation("Final decision pending.")
                .status(CommitmentStatus.UPCOMING)
                .build();

        when(commitmentRepository.findById(10L)).thenReturn(Optional.of(commitment));
        when(commitmentRepository.save(any(ApplicationResponseCommitment.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseCommitmentDto cancelled = transparencyService.cancelCommitment(10L, "Position put on hold", "recruiter@enterprise.com");

        assertThat(cancelled.getStatus()).isEqualTo(CommitmentStatus.CANCELLED);
        assertThat(cancelled.getRevisionReason()).isEqualTo("Position put on hold");
    }
}

