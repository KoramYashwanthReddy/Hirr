package com.hyrrapp.modules.application.transparency;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.CandidateEvaluation;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.application.transparency.dto.CandidateTimelineEventDto;
import com.hyrrapp.modules.application.transparency.enums.CandidateTimelineEventType;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ApplicationTimelineIntegrationTest {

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

    @Mock
    private ObjectProvider<ApplicationStatusHistoryRepository> statusHistoryRepositoryProvider;

    @Mock
    private ApplicationStatusHistoryRepository statusHistoryRepository;

    private ObjectMapper objectMapper;
    private ApplicationTransparencyServiceImpl transparencyService;

    private User candidateUser;
    private User otherCandidateUser;
    private User recruiterUser;
    private JobApplication sampleApplication;
    private LocalDateTime baseSubmissionTime;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        when(statusHistoryRepositoryProvider.getIfAvailable()).thenReturn(statusHistoryRepository);

        transparencyService = new ApplicationTransparencyServiceImpl(
                jobApplicationRepository,
                commitmentRepository,
                applicationRecruiterAuthorization,
                userRepository,
                interviewRepositoryProvider,
                jobOfferRepositoryProvider,
                statusHistoryRepositoryProvider,
                objectMapper
        );

        baseSubmissionTime = LocalDateTime.now().minusDays(5);

        candidateUser = User.builder()
                .id(101L)
                .email("candidate.a@example.com")
                .name("Alice Candidate")
                .build();

        otherCandidateUser = User.builder()
                .id(102L)
                .email("candidate.b@example.com")
                .name("Bob Candidate")
                .build();

        recruiterUser = User.builder()
                .id(202L)
                .email("recruiter@enterprise.com")
                .name("Rachel Recruiter")
                .build();

        sampleApplication = JobApplication.builder()
                .id(501L)
                .jobId(42L)
                .companyId(10L)
                .companyName("Enterprise Cloud Corp")
                .jobTitle("Principal Engineer")
                .user(candidateUser)
                .userId(101L)
                .candidateEmailSnapshot("candidate.a@example.com")
                .candidateNameSnapshot("Alice Candidate")
                .status(ApplicationStatus.APPLIED)
                .appliedDate(LocalDate.now().minusDays(5))
                .createdAt(baseSubmissionTime)
                .statusHistory(new ArrayList<>())
                .evaluations(new ArrayList<>())
                .build();

        when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(sampleApplication));
        when(commitmentRepository.findByApplicationIdOrderByCreatedAtDesc(501L)).thenReturn(Collections.emptyList());
        when(applicationRecruiterAuthorization.authorizeApplication(any(), eq("recruiter@enterprise.com"), anyString())).thenReturn(10L);
        doThrow(new AccessDeniedException("Unauthorized recruiter")).when(applicationRecruiterAuthorization).authorizeApplication(any(), eq("candidate.b@example.com"), anyString());
    }

    @Test
    @DisplayName("Journey A: Initial application submission generates authoritative timeline event")
    void testInitialApplicationSubmissionTimelineEvent() {
        // Given: fresh application with initial submission status history
        ApplicationStatusHistory subHist = ApplicationStatusHistory.builder()
                .id(1L)
                .application(sampleApplication)
                .previousStatus(null)
                .newStatus(ApplicationStatus.APPLIED)
                .changedBy(candidateUser)
                .actorRole("CANDIDATE")
                .changedAt(baseSubmissionTime)
                .reason("Candidate initial application submission")
                .build();
        when(statusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(501L)).thenReturn(Collections.singletonList(subHist));

        // When: candidate retrieves timeline
        List<CandidateTimelineEventDto> timeline = transparencyService.getCandidateTimeline(501L, "candidate.a@example.com");

        // Then: exactly 1 submission event exists with authoritative timestamp and metadata
        assertThat(timeline).hasSize(1);
        CandidateTimelineEventDto subEvent = timeline.get(0);
        assertThat(subEvent.getEventType()).isEqualTo(CandidateTimelineEventType.APPLICATION_SUBMITTED);
        assertThat(subEvent.getTimestamp()).isEqualTo(baseSubmissionTime);
        assertThat(subEvent.getActorRole()).isEqualTo("CANDIDATE");
        assertThat(subEvent.getNewStatus()).isEqualTo("APPLIED");
        assertThat(subEvent.getPreviousStatus()).isNull();
        assertThat(subEvent.getIsCurrentState()).isTrue();
    }

    @Test
    @DisplayName("Journey B & C: Recruiter status transitions generate chronological timeline and exclude internal evaluations")
    void testStatusProgressionAndInternalEvaluationExclusion() {
        // Given: status progression events
        LocalDateTime t1 = baseSubmissionTime.plusHours(12);
        LocalDateTime t2 = baseSubmissionTime.plusHours(36);

        ApplicationStatusHistory h1 = ApplicationStatusHistory.builder()
                .id(1L)
                .application(sampleApplication)
                .previousStatus(null)
                .newStatus(ApplicationStatus.APPLIED)
                .changedAt(baseSubmissionTime)
                .actorRole("CANDIDATE")
                .build();

        ApplicationStatusHistory h2 = ApplicationStatusHistory.builder()
                .id(2L)
                .application(sampleApplication)
                .previousStatus(ApplicationStatus.APPLIED)
                .newStatus(ApplicationStatus.SCREENING)
                .changedAt(t1)
                .actorRole("RECRUITER")
                .reason("Resume matched prerequisites")
                .build();

        ApplicationStatusHistory h3 = ApplicationStatusHistory.builder()
                .id(3L)
                .application(sampleApplication)
                .previousStatus(ApplicationStatus.SCREENING)
                .newStatus(ApplicationStatus.SHORTLISTED)
                .changedAt(t2)
                .actorRole("RECRUITER")
                .reason("Shortlisted for tech panel")
                .build();

        sampleApplication.setStatus(ApplicationStatus.SHORTLISTED);
        when(statusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(501L)).thenReturn(Arrays.asList(h1, h2, h3));

        // Confidential internal scorecard (MUST NOT be exposed to candidate)
        CandidateEvaluation confidentialScorecard = CandidateEvaluation.builder()
                .id(999L)
                .application(sampleApplication)
                .reviewer(recruiterUser)
                .rating(3)
                .summaryNotes("Internal confidential feedback: Low ball compensation offer")
                .isConfidential(true)
                .build();
        sampleApplication.getEvaluations().add(confidentialScorecard);

        // When
        List<CandidateTimelineEventDto> timeline = transparencyService.getCandidateTimeline(501L, "candidate.a@example.com");

        // Then: verify 3 events in strict chronological order
        assertThat(timeline).hasSize(3);
        assertThat(timeline.get(0).getEventType()).isEqualTo(CandidateTimelineEventType.APPLICATION_SUBMITTED);
        assertThat(timeline.get(1).getEventType()).isEqualTo(CandidateTimelineEventType.SCREENING_STARTED);
        assertThat(timeline.get(2).getEventType()).isEqualTo(CandidateTimelineEventType.SHORTLISTED);

        // Verify current state is true only for the current status (SHORTLISTED)
        assertThat(timeline.get(0).getIsCurrentState()).isFalse();
        assertThat(timeline.get(1).getIsCurrentState()).isFalse();
        assertThat(timeline.get(2).getIsCurrentState()).isTrue();

        // Verify confidential notes are completely absent
        for (CandidateTimelineEventDto evt : timeline) {
            assertThat(evt.getTitle()).doesNotContain("Internal confidential");
            assertThat(evt.getDescription()).doesNotContain("Low ball compensation offer");
        }
    }

    @Test
    @DisplayName("Journey C: Deduplication filters out redundant or duplicate status events")
    void testDeduplicationOfRepeatedStatusTransitions() {
        LocalDateTime t1 = baseSubmissionTime.plusHours(10);

        ApplicationStatusHistory h1 = ApplicationStatusHistory.builder()
                .id(1L)
                .application(sampleApplication)
                .previousStatus(null)
                .newStatus(ApplicationStatus.APPLIED)
                .changedAt(baseSubmissionTime)
                .build();

        // Duplicate APPLIED row
        ApplicationStatusHistory h1Dup = ApplicationStatusHistory.builder()
                .id(2L)
                .application(sampleApplication)
                .previousStatus(ApplicationStatus.APPLIED)
                .newStatus(ApplicationStatus.APPLIED)
                .changedAt(baseSubmissionTime.plusMinutes(1))
                .build();

        // SCREENING row
        ApplicationStatusHistory h2 = ApplicationStatusHistory.builder()
                .id(3L)
                .application(sampleApplication)
                .previousStatus(ApplicationStatus.APPLIED)
                .newStatus(ApplicationStatus.SCREENING)
                .changedAt(t1)
                .build();

        // Duplicate SCREENING row (retried request)
        ApplicationStatusHistory h2Dup = ApplicationStatusHistory.builder()
                .id(4L)
                .application(sampleApplication)
                .previousStatus(ApplicationStatus.SCREENING)
                .newStatus(ApplicationStatus.SCREENING)
                .changedAt(t1.plusSeconds(2))
                .build();

        sampleApplication.setStatus(ApplicationStatus.SCREENING);
        when(statusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(501L))
                .thenReturn(Arrays.asList(h1, h1Dup, h2, h2Dup));

        List<CandidateTimelineEventDto> timeline = transparencyService.getCandidateTimeline(501L, "candidate.a@example.com");

        // Then: only 2 clean, distinct events (SUBMISSION and SCREENING)
        assertThat(timeline).hasSize(2);
        assertThat(timeline.get(0).getEventType()).isEqualTo(CandidateTimelineEventType.APPLICATION_SUBMITTED);
        assertThat(timeline.get(1).getEventType()).isEqualTo(CandidateTimelineEventType.SCREENING_STARTED);
    }

    @Test
    @DisplayName("Journey D: Legacy application with incomplete history displays inferred milestone without fake events")
    void testLegacyApplicationWithIncompleteHistory() {
        // Given: legacy application with status INTERVIEW but no recorded status history rows
        sampleApplication.setStatus(ApplicationStatus.INTERVIEW);
        sampleApplication.setUpdatedAt(baseSubmissionTime.plusDays(2));
        when(statusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(501L)).thenReturn(Collections.emptyList());

        // When
        List<CandidateTimelineEventDto> timeline = transparencyService.getCandidateTimeline(501L, "candidate.a@example.com");

        // Then: submission event + inferred milestone for current stage
        assertThat(timeline).hasSize(2);
        assertThat(timeline.get(0).getEventType()).isEqualTo(CandidateTimelineEventType.APPLICATION_SUBMITTED);
        assertThat(timeline.get(1).getEventType()).isEqualTo(CandidateTimelineEventType.INTERVIEW_SCHEDULED);
        assertThat(timeline.get(1).getDescription()).contains("Migrated historical record");
        assertThat(timeline.get(1).getIsCurrentState()).isTrue();
    }

    @Test
    @DisplayName("Journey E: Candidate ownership and recruiter authorization enforcement")
    void testAuthorizationEnforcement() {
        // Owner Candidate A can access
        List<CandidateTimelineEventDto> timelineA = transparencyService.getCandidateTimeline(501L, "candidate.a@example.com");
        assertThat(timelineA).isNotNull();

        // Authorized Recruiter can access
        List<CandidateTimelineEventDto> timelineRecruiter = transparencyService.getCandidateTimeline(501L, "recruiter@enterprise.com");
        assertThat(timelineRecruiter).isNotNull();

        // Unauthorized Candidate B is rejected with AccessDeniedException
        assertThatThrownBy(() -> transparencyService.getCandidateTimeline(501L, "candidate.b@example.com"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("not authorized to view this application timeline");
    }

    @Test
    @DisplayName("Timeline pagination returns requested sublist of events")
    void testTimelinePagination() {
        // 4 events
        List<ApplicationStatusHistory> histories = Arrays.asList(
                ApplicationStatusHistory.builder().id(1L).application(sampleApplication).previousStatus(null).newStatus(ApplicationStatus.APPLIED).changedAt(baseSubmissionTime).build(),
                ApplicationStatusHistory.builder().id(2L).application(sampleApplication).previousStatus(ApplicationStatus.APPLIED).newStatus(ApplicationStatus.SCREENING).changedAt(baseSubmissionTime.plusHours(1)).build(),
                ApplicationStatusHistory.builder().id(3L).application(sampleApplication).previousStatus(ApplicationStatus.SCREENING).newStatus(ApplicationStatus.SHORTLISTED).changedAt(baseSubmissionTime.plusHours(2)).build(),
                ApplicationStatusHistory.builder().id(4L).application(sampleApplication).previousStatus(ApplicationStatus.SHORTLISTED).newStatus(ApplicationStatus.INTERVIEW).changedAt(baseSubmissionTime.plusHours(3)).build()
        );
        sampleApplication.setStatus(ApplicationStatus.INTERVIEW);
        when(statusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(501L)).thenReturn(histories);

        // Page 0, Size 2 -> first 2 events
        List<CandidateTimelineEventDto> page0 = transparencyService.getCandidateTimeline(501L, "candidate.a@example.com", 0, 2);
        assertThat(page0).hasSize(2);
        assertThat(page0.get(0).getEventType()).isEqualTo(CandidateTimelineEventType.APPLICATION_SUBMITTED);
        assertThat(page0.get(1).getEventType()).isEqualTo(CandidateTimelineEventType.SCREENING_STARTED);

        // Page 1, Size 2 -> next 2 events
        List<CandidateTimelineEventDto> page1 = transparencyService.getCandidateTimeline(501L, "candidate.a@example.com", 1, 2);
        assertThat(page1).hasSize(2);
        assertThat(page1.get(0).getEventType()).isEqualTo(CandidateTimelineEventType.SHORTLISTED);
        assertThat(page1.get(1).getEventType()).isEqualTo(CandidateTimelineEventType.INTERVIEW_SCHEDULED);

        // Page 2, Size 2 -> empty
        List<CandidateTimelineEventDto> page2 = transparencyService.getCandidateTimeline(501L, "candidate.a@example.com", 2, 2);
        assertThat(page2).isEmpty();
    }
}

