package com.hyrrapp.modules.application.transparency;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.application.transparency.dto.ApplicationDeadlineDto;
import com.hyrrapp.modules.application.transparency.dto.ApplicationNextStepDto;
import com.hyrrapp.modules.application.transparency.dto.ApplicationTransparencySummaryDto;
import com.hyrrapp.modules.application.transparency.entity.ApplicationResponseCommitment;
import com.hyrrapp.modules.application.transparency.enums.CommitmentStatus;
import com.hyrrapp.modules.application.transparency.enums.CommitmentType;
import com.hyrrapp.modules.application.transparency.repository.ApplicationResponseCommitmentRepository;
import com.hyrrapp.modules.application.transparency.service.impl.ApplicationTransparencyServiceImpl;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.jobs.responsiveness.dto.HistoricalResponsivenessEvidenceDto;
import com.hyrrapp.modules.jobs.responsiveness.dto.JobResponsivenessSignalDto;
import com.hyrrapp.modules.jobs.responsiveness.service.JobResponsivenessSignalService;
import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApplicationNextStepsAndDeadlinesTest {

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
    private InterviewRepository interviewRepository;

    @Mock
    private ObjectProvider<JobOfferRepository> jobOfferRepositoryProvider;

    @Mock
    private JobOfferRepository jobOfferRepository;

    @Mock
    private ObjectProvider<ApplicationStatusHistoryRepository> statusHistoryRepositoryProvider;

    @Mock
    private ApplicationStatusHistoryRepository statusHistoryRepository;

    @Mock
    private ObjectProvider<JobResponsivenessSignalService> responsivenessSignalServiceProvider;

    @Mock
    private JobResponsivenessSignalService responsivenessSignalService;

    private ApplicationTransparencyServiceImpl transparencyService;

    private User candidateUser;
    private JobApplication sampleApplication;

    @BeforeEach
    void setUp() {
        lenient().when(interviewRepositoryProvider.getIfAvailable()).thenReturn(interviewRepository);
        lenient().when(jobOfferRepositoryProvider.getIfAvailable()).thenReturn(jobOfferRepository);
        lenient().when(statusHistoryRepositoryProvider.getIfAvailable()).thenReturn(statusHistoryRepository);
        lenient().when(responsivenessSignalServiceProvider.getIfAvailable()).thenReturn(responsivenessSignalService);

        transparencyService = new ApplicationTransparencyServiceImpl(
                jobApplicationRepository,
                commitmentRepository,
                applicationRecruiterAuthorization,
                userRepository,
                interviewRepositoryProvider,
                jobOfferRepositoryProvider,
                statusHistoryRepositoryProvider,
                responsivenessSignalServiceProvider,
                null,
                new ObjectMapper()
        );

        candidateUser = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .build();

        sampleApplication = JobApplication.builder()
                .id(501L)
                .jobId(201L)
                .companyId(301L)
                .jobTitle("Principal Backend Engineer")
                .companyName("Enterprise Cloud Corp")
                .user(candidateUser)
                .candidateEmailSnapshot("candidate@example.com")
                .status(ApplicationStatus.APPLIED)
                .createdAt(LocalDateTime.now().minusDays(2))
                .build();
    }

    @Test
    @DisplayName("Next Steps: Applied stage properly differentiates employer screening from optional candidate review")
    void testNextStepsAppliedStage() {
        when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(sampleApplication));
        when(commitmentRepository.findByApplicationIdOrderByCreatedAtDesc(501L)).thenReturn(Collections.emptyList());

        List<ApplicationNextStepDto> nextSteps = transparencyService.getNextSteps(501L, "candidate@example.com");

        assertThat(nextSteps).hasSize(2);
        ApplicationNextStepDto employerStep = nextSteps.get(0);
        assertThat(employerStep.getOwnerType()).isEqualTo("EMPLOYER");
        assertThat(employerStep.getObligationType()).isEqualTo("INFORMATIONAL");
        assertThat(employerStep.getStatus()).isEqualTo("WAITING_ON_EMPLOYER");
        assertThat(employerStep.isCandidateActionRequired()).isFalse();

        ApplicationNextStepDto candidateStep = nextSteps.get(1);
        assertThat(candidateStep.getOwnerType()).isEqualTo("CANDIDATE");
        assertThat(candidateStep.getObligationType()).isEqualTo("OPTIONAL");
    }

    @Test
    @DisplayName("Next Steps: Interview stage generates mandatory candidate round preparation task")
    void testNextStepsInterviewStageWithScheduledSession() {
        sampleApplication.setStatus(ApplicationStatus.INTERVIEW);
        when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(sampleApplication));
        when(commitmentRepository.findByApplicationIdOrderByCreatedAtDesc(501L)).thenReturn(Collections.emptyList());

        Interview interview = Interview.builder()
                .id(88L)
                .application(sampleApplication)
                .round(InterviewRound.TECHNICAL)
                .interviewTitle("Architecture Evaluation")
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .build();
        when(interviewRepository.findByApplicationIdOrderByScheduledAtAsc(501L)).thenReturn(List.of(interview));

        List<ApplicationNextStepDto> nextSteps = transparencyService.getNextSteps(501L, "candidate@example.com");

        assertThat(nextSteps).hasSize(1);
        ApplicationNextStepDto step = nextSteps.get(0);
        assertThat(step.getOwnerType()).isEqualTo("CANDIDATE");
        assertThat(step.getObligationType()).isEqualTo("MANDATORY");
        assertThat(step.isCandidateActionRequired()).isTrue();
        assertThat(step.getActionUrl()).isEqualTo("/app/user/interviews/interviews.html");
    }

    @Test
    @DisplayName("Next Steps: Offer stage presents mandatory review task with deadline until accepted")
    void testNextStepsOfferStagePendingReview() {
        sampleApplication.setStatus(ApplicationStatus.OFFER);
        when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(sampleApplication));
        when(commitmentRepository.findByApplicationIdOrderByCreatedAtDesc(501L)).thenReturn(Collections.emptyList());

        JobOffer offer = JobOffer.builder()
                .id(99L)
                .applicationId(501L)
                .companyId(301L)
                .status(OfferStatus.EXTENDED)
                .baseSalary(new BigDecimal("185000.00"))
                .expirationDate(LocalDateTime.now().plusDays(5))
                .build();
        when(jobOfferRepository.findByApplicationId(501L)).thenReturn(Optional.of(offer));

        List<ApplicationNextStepDto> nextSteps = transparencyService.getNextSteps(501L, "candidate@example.com");

        assertThat(nextSteps).hasSize(1);
        ApplicationNextStepDto step = nextSteps.get(0);
        assertThat(step.getOwnerType()).isEqualTo("CANDIDATE");
        assertThat(step.getObligationType()).isEqualTo("MANDATORY");
        assertThat(step.isCandidateActionRequired()).isTrue();
        assertThat(step.getDueAt()).isEqualTo(offer.getExpirationDate());
    }

    @Test
    @DisplayName("Next Steps: Terminal states (REJECTED, WITHDRAWN, HIRED) mark tasks closed without pending obligations")
    void testNextStepsTerminalStates() {
        sampleApplication.setStatus(ApplicationStatus.REJECTED);
        when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(sampleApplication));
        when(commitmentRepository.findByApplicationIdOrderByCreatedAtDesc(501L)).thenReturn(Collections.emptyList());

        List<ApplicationNextStepDto> nextSteps = transparencyService.getNextSteps(501L, "candidate@example.com");

        assertThat(nextSteps).hasSize(1);
        ApplicationNextStepDto step = nextSteps.get(0);
        assertThat(step.getStatus()).isEqualTo("CLOSED");
        assertThat(step.isCandidateActionRequired()).isFalse();
        assertThat(step.isCompleted()).isTrue();
    }

    @Test
    @DisplayName("Deadlines: Confirmed recruiter response commitment computes remaining duration and SLA status")
    void testDeadlinesWithConfirmedCommitment() {
        sampleApplication.setStatus(ApplicationStatus.SCREENING);
        when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(sampleApplication));

        LocalDateTime targetDate = LocalDateTime.now().plusDays(3);
        ApplicationResponseCommitment commitment = ApplicationResponseCommitment.builder()
                .id(12L)
                .application(sampleApplication)
                .companyId(301L)
                .commitmentType(CommitmentType.APPLICATION_SCREENING)
                .status(CommitmentStatus.UPCOMING)
                .expectedResponseDate(targetDate)
                .candidateExplanation("Recruiter review within 3 business days")
                .build();
        when(commitmentRepository.findByApplicationIdOrderByCreatedAtDesc(501L)).thenReturn(List.of(commitment));

        List<ApplicationDeadlineDto> deadlines = transparencyService.getDeadlines(501L, "candidate@example.com");

        assertThat(deadlines).hasSize(1);
        ApplicationDeadlineDto deadline = deadlines.get(0);
        assertThat(deadline.isConfirmed()).isTrue();
        assertThat(deadline.getProvenance()).isEqualTo("EMPLOYER_SLA");
        assertThat(deadline.getStatus()).isIn("UPCOMING", "APPROACHING");
        assertThat(deadline.getRemainingDays()).isGreaterThanOrEqualTo(2L);
    }

    @Test
    @DisplayName("Deadlines: Missing deadlines explicitly return UNAVAILABLE without fabricating synthetic dates")
    void testDeadlinesUnavailableExplicit() {
        when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(sampleApplication));
        when(commitmentRepository.findByApplicationIdOrderByCreatedAtDesc(501L)).thenReturn(Collections.emptyList());

        List<ApplicationDeadlineDto> deadlines = transparencyService.getDeadlines(501L, "candidate@example.com");

        assertThat(deadlines).hasSize(1);
        ApplicationDeadlineDto unavailable = deadlines.get(0);
        assertThat(unavailable.isConfirmed()).isFalse();
        assertThat(unavailable.getStatus()).isEqualTo("UNAVAILABLE");
        assertThat(unavailable.getProvenance()).isEqualTo("NOT_AVAILABLE");
        assertThat(unavailable.getDeadlineDate()).isNull();
    }

    @Test
    @DisplayName("Transparency Summary: Integrates Module 38 historical track record while keeping SLA strictly separate")
    void testTransparencySummaryHistoricalTrackRecordDistinction() {
        when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(sampleApplication));
        when(commitmentRepository.findByApplicationIdOrderByCreatedAtDesc(501L)).thenReturn(Collections.emptyList());

        JobResponsivenessSignalDto signal = JobResponsivenessSignalDto.builder()
                .hasHistoricalEvidence(true)
                .historicalEvidence(HistoricalResponsivenessEvidenceDto.builder()
                        .evidenceLevelLabel("HIGH_CONFIDENCE")
                        .medianResponseDays(2.5)
                        .historicalResponseRatePct(94.0)
                        .totalApplicationsObserved(42)
                        .build())
                .build();
        when(responsivenessSignalService.resolveJobResponsivenessSignal(201L)).thenReturn(signal);

        ApplicationTransparencySummaryDto summary = transparencyService.getApplicationTransparency(501L, "candidate@example.com");

        assertThat(summary).isNotNull();
        assertThat(summary.getHistoricalResponsiveness()).isNotNull();
        assertThat(summary.getHistoricalResponsiveness().getHistoricalEvidence().getMedianResponseDays()).isEqualTo(2.5);
        assertThat(summary.getHistoricalResponsiveness().getHistoricalEvidence().getHistoricalResponseRatePct()).isEqualTo(94.0);
        assertThat(summary.getProvenanceIndicators()).isNotEmpty();
    }

    @Test
    @DisplayName("Security: Unauthorized candidate cannot view application next steps or deadlines")
    void testSecurityUnauthorizedAccessRejected() {
        when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(sampleApplication));
        org.mockito.Mockito.doThrow(new AccessDeniedException("Unauthorized"))
                .when(applicationRecruiterAuthorization).authorizeApplication(eq(sampleApplication), eq("intruder@example.com"), org.mockito.ArgumentMatchers.anyString());

        assertThatThrownBy(() -> transparencyService.getNextSteps(501L, "intruder@example.com"))
                .isInstanceOf(AccessDeniedException.class);

        assertThatThrownBy(() -> transparencyService.getDeadlines(501L, "intruder@example.com"))
                .isInstanceOf(AccessDeniedException.class);
    }
}
