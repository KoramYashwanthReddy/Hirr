package com.hyrrapp.modules.jobs.responsiveness;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.jobs.responsiveness.classification.MeaningfulResponseClassifierServiceImpl;
import com.hyrrapp.modules.jobs.responsiveness.classification.MeaningfulResponseEventType;
import com.hyrrapp.modules.jobs.responsiveness.classification.QualifyingResponseEvent;
import com.hyrrapp.modules.recruitment.repository.RecruitmentCommunicationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MeaningfulResponseClassifierServiceTest {

    @Mock
    private ApplicationStatusHistoryRepository statusHistoryRepository;

    @Mock
    private ObjectProvider<RecruitmentCommunicationRepository> communicationRepositoryProvider;

    @Mock
    private ObjectProvider<InterviewRepository> interviewRepositoryProvider;

    @InjectMocks
    private MeaningfulResponseClassifierServiceImpl classifierService;

    private JobApplication application;
    private LocalDateTime submissionTime;

    @BeforeEach
    void setUp() {
        submissionTime = LocalDateTime.now().minusDays(10);
        application = JobApplication.builder()
                .id(1001L)
                .jobId(200L)
                .userId(50L)
                .status(ApplicationStatus.APPLIED)
                .createdAt(submissionTime)
                .build();
    }

    @Test
    @DisplayName("Status advancement by RECRUITER to SCREENING qualifies as STATUS_ADVANCEMENT")
    void classify_recruiterScreening_qualifies() {
        LocalDateTime responseTime = submissionTime.plusHours(12);
        ApplicationStatusHistory history = ApplicationStatusHistory.builder()
                .application(application)
                .actorRole("RECRUITER")
                .newStatus(ApplicationStatus.SCREENING)
                .changedAt(responseTime)
                .build();

        when(statusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(1001L))
                .thenReturn(Collections.singletonList(history));

        Optional<QualifyingResponseEvent> result = classifierService.findFirstMeaningfulResponse(application, submissionTime);

        assertTrue(result.isPresent());
        QualifyingResponseEvent event = result.get();
        assertEquals(MeaningfulResponseEventType.STATUS_ADVANCEMENT, event.getEventType());
        assertEquals(responseTime, event.getEventTimestamp());
        assertEquals("RECRUITER", event.getActorRole());
        assertTrue(event.getIsCandidateFacing());
        assertEquals("application_status_history#" + history.getId(), event.getSourceReference());
    }

    @Test
    @DisplayName("Candidate actions (e.g. WITHDRAWN) do not qualify as recruiter responses")
    void classify_candidateWithdrawal_doesNotQualify() {
        LocalDateTime responseTime = submissionTime.plusHours(5);
        ApplicationStatusHistory withdrawal = ApplicationStatusHistory.builder()
                .application(application)
                .actorRole("CANDIDATE")
                .newStatus(ApplicationStatus.WITHDRAWN)
                .changedAt(responseTime)
                .build();

        when(statusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(1001L))
                .thenReturn(Collections.singletonList(withdrawal));

        Optional<QualifyingResponseEvent> result = classifierService.findFirstMeaningfulResponse(application, submissionTime);

        assertFalse(result.isPresent());
    }

    @Test
    @DisplayName("Event before application submission timestamp is strictly rejected")
    void classify_eventBeforeSubmission_rejected() {
        LocalDateTime invalidTime = submissionTime.minusHours(2);
        ApplicationStatusHistory invalidEvent = ApplicationStatusHistory.builder()
                .application(application)
                .actorRole("RECRUITER")
                .newStatus(ApplicationStatus.SHORTLISTED)
                .changedAt(invalidTime)
                .build();

        when(statusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(1001L))
                .thenReturn(Collections.singletonList(invalidEvent));

        Optional<QualifyingResponseEvent> result = classifierService.findFirstMeaningfulResponse(application, submissionTime);

        assertFalse(result.isPresent());
    }

    @Test
    @DisplayName("Earliest qualifying event is selected when multiple events exist")
    void classify_multipleEvents_selectsEarliest() {
        LocalDateTime event1Time = submissionTime.plusHours(20);
        LocalDateTime event2Time = submissionTime.plusHours(40);

        ApplicationStatusHistory event1 = ApplicationStatusHistory.builder()
                .application(application)
                .actorRole("RECRUITER")
                .newStatus(ApplicationStatus.SCREENING)
                .changedAt(event1Time)
                .build();

        ApplicationStatusHistory event2 = ApplicationStatusHistory.builder()
                .application(application)
                .actorRole("HIRING_MANAGER")
                .newStatus(ApplicationStatus.INTERVIEW)
                .changedAt(event2Time)
                .build();

        when(statusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(1001L))
                .thenReturn(Arrays.asList(event1, event2));

        Optional<QualifyingResponseEvent> result = classifierService.findFirstMeaningfulResponse(application, submissionTime);

        assertTrue(result.isPresent());
        assertEquals(event1Time, result.get().getEventTimestamp());
        assertTrue(result.get().getEventSummary().contains("SCREENING"));
    }
}
