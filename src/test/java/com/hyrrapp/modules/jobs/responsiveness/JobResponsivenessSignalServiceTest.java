package com.hyrrapp.modules.jobs.responsiveness;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.jobs.responsiveness.classification.MeaningfulResponseClassifierService;
import com.hyrrapp.modules.jobs.responsiveness.classification.MeaningfulResponseEventType;
import com.hyrrapp.modules.jobs.responsiveness.classification.QualifyingResponseEvent;
import com.hyrrapp.modules.jobs.responsiveness.dto.HistoricalResponsivenessEvidenceDto;
import com.hyrrapp.modules.jobs.responsiveness.dto.JobResponsivenessSignalDto;
import com.hyrrapp.modules.jobs.responsiveness.dto.ResponsivenessMeasurementDetailDto;
import com.hyrrapp.modules.jobs.responsiveness.entity.RecruiterResponseCommitment;
import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentDurationUnit;
import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentLifecycleStatus;
import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentScope;
import com.hyrrapp.modules.jobs.responsiveness.enums.PublicDisplayMode;
import com.hyrrapp.modules.jobs.responsiveness.enums.ResponsivenessEvidenceLevel;
import com.hyrrapp.modules.jobs.responsiveness.enums.ResponsivenessEvidenceSufficiency;
import com.hyrrapp.modules.jobs.responsiveness.repository.RecruiterResponsivenessSnapshotRepository;
import com.hyrrapp.modules.jobs.responsiveness.service.RecruiterResponseCommitmentService;
import com.hyrrapp.modules.jobs.responsiveness.service.impl.JobResponsivenessSignalServiceImpl;
import com.hyrrapp.modules.recruitment.repository.RecruitmentCommunicationRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobResponsivenessSignalServiceTest {

    @Mock
    private RecruiterResponseCommitmentService commitmentService;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private JobApplicationRepository applicationRepository;

    @Mock
    private ApplicationStatusHistoryRepository statusHistoryRepository;

    @Mock
    private MeaningfulResponseClassifierService classifierService;

    @Mock
    private ObjectProvider<RecruitmentCommunicationRepository> communicationRepositoryProvider;

    @Mock
    private ObjectProvider<InterviewRepository> interviewRepositoryProvider;

    @Mock
    private ObjectProvider<RecruiterResponsivenessSnapshotRepository> snapshotRepositoryProvider;

    @InjectMocks
    private JobResponsivenessSignalServiceImpl responsivenessSignalService;

    private JobPosting sampleJob;
    private LocalDateTime baseTime;

    @BeforeEach
    void setUp() {
        baseTime = LocalDateTime.now().minusDays(30);

        sampleJob = JobPosting.builder()
                .id(101L)
                .companyId(500L)
                .company("Acme Corp")
                .title("Full Stack Engineer")
                .build();
    }

    @Test
    @DisplayName("Sample size < 3 yields INSUFFICIENT_EVIDENCE and SUPPRESSED public display mode")
    void resolveJobResponsivenessSignal_fewerThanThreeApplications_yieldsSuppressedDisplay() {
        when(jobPostingRepository.findById(101L)).thenReturn(Optional.of(sampleJob));
        when(commitmentService.resolveEffectiveCommitmentEntity(101L, 500L)).thenReturn(Optional.empty());

        // Only 2 applications in 180-day window
        JobApplication app1 = JobApplication.builder()
                .id(1L)
                .jobId(101L)
                .createdAt(baseTime.minusDays(10))
                .status(ApplicationStatus.APPLIED)
                .build();
        JobApplication app2 = JobApplication.builder()
                .id(2L)
                .jobId(101L)
                .createdAt(baseTime.minusDays(5))
                .status(ApplicationStatus.APPLIED)
                .build();

        when(applicationRepository.findByJobId(eq(101L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Arrays.asList(app1, app2)));
        when(applicationRepository.findByCompanyId(500L))
                .thenReturn(Arrays.asList(app1, app2));

        JobResponsivenessSignalDto signal = responsivenessSignalService.resolveJobResponsivenessSignal(101L);

        assertNotNull(signal);
        assertEquals("INSUFFICIENT_DATA", signal.getCompactBadgeType());
        assertEquals(PublicDisplayMode.SUPPRESSED, signal.getPublicDisplayMode());
        assertFalse(signal.getIsPubliclyDisplayable());

        HistoricalResponsivenessEvidenceDto evidence = signal.getHistoricalEvidence();
        assertNotNull(evidence);
        assertFalse(evidence.getHasSufficientEvidence());
        assertEquals(ResponsivenessEvidenceLevel.INSUFFICIENT_DATA, evidence.getEvidenceLevel());
        assertEquals(ResponsivenessEvidenceSufficiency.INSUFFICIENT_EVIDENCE, evidence.getEvidenceSufficiency());
        assertEquals(PublicDisplayMode.SUPPRESSED, evidence.getPublicDisplayMode());
        assertNull(evidence.getMedianResponseDays());
        assertNull(evidence.getAverageResponseDays());
        assertNull(evidence.getMedianResponseHours());
        assertNull(evidence.getAverageResponseHours());
        assertTrue(evidence.getEvidenceDescription().contains("Fewer than 3 applications"));
        assertTrue(evidence.getEvidenceCaveatText().contains("statistical threshold (<3)"));
    }

    @Test
    @DisplayName("Candidate withdrawal before recruiter response is excluded from eligible denominator")
    void resolveJobResponsivenessSignal_candidateWithdrawal_excludedFromEligible() {
        JobApplication app = JobApplication.builder()
                .id(1L)
                .jobId(101L)
                .createdAt(baseTime.minusDays(2))
                .status(ApplicationStatus.WITHDRAWN)
                .build();

        when(applicationRepository.findByJobId(eq(101L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.singletonList(app)));
        when(applicationRepository.findByCompanyId(500L))
                .thenReturn(Collections.singletonList(app));

        HistoricalResponsivenessEvidenceDto evidence = responsivenessSignalService.computeHistoricalEvidence(500L, 101L, null);

        assertNotNull(evidence);
        assertEquals(1, evidence.getWithdrawnApplicationsCount());
        assertEquals(0, evidence.getEligibleApplicationsCount());
        assertEquals(0, evidence.getRespondedApplicationsCount());
        assertEquals(0, evidence.getUnansweredApplicationsCount());
        assertEquals(PublicDisplayMode.SUPPRESSED, evidence.getPublicDisplayMode());
    }

    @Test
    @DisplayName("Unanswered applications factor into response rate; medians computed strictly over responded")
    void resolveJobResponsivenessSignal_withUnansweredApplications_calculatesAccurateRates() {
        when(jobPostingRepository.findById(101L)).thenReturn(Optional.of(sampleJob));

        RecruiterResponseCommitment activeCommitment = RecruiterResponseCommitment.builder()
                .id(1L)
                .companyId(500L)
                .jobId(101L)
                .scope(CommitmentScope.JOB)
                .expectedDurationValue(3)
                .expectedDurationUnit(CommitmentDurationUnit.BUSINESS_DAYS)
                .status(CommitmentLifecycleStatus.ACTIVE)
                .effectiveFrom(LocalDateTime.now().minusDays(60))
                .candidateExplanation("Review within 3 business days")
                .build();

        when(commitmentService.resolveEffectiveCommitmentEntity(101L, 500L)).thenReturn(Optional.of(activeCommitment));

        // 4 applications: 3 responded, 1 unanswered (remains APPLIED)
        JobApplication app1 = JobApplication.builder().id(1L).jobId(101L).createdAt(baseTime.minusDays(10)).status(ApplicationStatus.SCREENING).build();
        JobApplication app2 = JobApplication.builder().id(2L).jobId(101L).createdAt(baseTime.minusDays(8)).status(ApplicationStatus.SHORTLISTED).build();
        JobApplication app3 = JobApplication.builder().id(3L).jobId(101L).createdAt(baseTime.minusDays(6)).status(ApplicationStatus.INTERVIEW).build();
        JobApplication app4 = JobApplication.builder().id(4L).jobId(101L).createdAt(baseTime.minusDays(4)).status(ApplicationStatus.APPLIED).build();

        when(applicationRepository.findByJobId(eq(101L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Arrays.asList(app1, app2, app3, app4)));

        // Classifier stubs for qualifying events
        QualifyingResponseEvent event1 = QualifyingResponseEvent.builder()
                .applicationId(1L)
                .eventType(MeaningfulResponseEventType.STATUS_ADVANCEMENT)
                .eventTimestamp(baseTime.minusDays(10).plusHours(24)) // 24h
                .actorRole("RECRUITER")
                .sourceReference("STATUS_CHANGE")
                .eventSummary("SCREENING")
                .isCandidateFacing(true)
                .build();

        QualifyingResponseEvent event2 = QualifyingResponseEvent.builder()
                .applicationId(2L)
                .eventType(MeaningfulResponseEventType.STATUS_ADVANCEMENT)
                .eventTimestamp(baseTime.minusDays(8).plusHours(48)) // 48h
                .actorRole("RECRUITER")
                .sourceReference("STATUS_CHANGE")
                .eventSummary("SHORTLISTED")
                .isCandidateFacing(true)
                .build();

        QualifyingResponseEvent event3 = QualifyingResponseEvent.builder()
                .applicationId(3L)
                .eventType(MeaningfulResponseEventType.STATUS_ADVANCEMENT)
                .eventTimestamp(baseTime.minusDays(6).plusHours(72)) // 72h
                .actorRole("RECRUITER")
                .sourceReference("STATUS_CHANGE")
                .eventSummary("INTERVIEW")
                .isCandidateFacing(true)
                .build();

        when(classifierService.findFirstMeaningfulResponse(eq(app1), any())).thenReturn(Optional.of(event1));
        when(classifierService.findFirstMeaningfulResponse(eq(app2), any())).thenReturn(Optional.of(event2));
        when(classifierService.findFirstMeaningfulResponse(eq(app3), any())).thenReturn(Optional.of(event3));
        when(classifierService.findFirstMeaningfulResponse(eq(app4), any())).thenReturn(Optional.empty()); // unanswered

        JobResponsivenessSignalDto signal = responsivenessSignalService.resolveJobResponsivenessSignal(101L);

        assertNotNull(signal);
        HistoricalResponsivenessEvidenceDto evidence = signal.getHistoricalEvidence();
        assertNotNull(evidence);

        assertEquals(4, evidence.getTotalApplicationsObserved());
        assertEquals(4, evidence.getEligibleApplicationsCount());
        assertEquals(3, evidence.getRespondedApplicationsCount());
        assertEquals(1, evidence.getUnansweredApplicationsCount());
        assertEquals(0, evidence.getWithdrawnApplicationsCount());

        // Response rate: 3/4 = 75.0%
        assertEquals(75.0, evidence.getResponseRatePct(), 0.01);

        // 4 total apps (between 3 and 9) -> LIMITED_EVIDENCE, LIMITED_CAVEAT
        assertEquals(ResponsivenessEvidenceSufficiency.LIMITED_EVIDENCE, evidence.getEvidenceSufficiency());
        assertEquals(PublicDisplayMode.LIMITED_CAVEAT, evidence.getPublicDisplayMode());
        assertTrue(evidence.getEvidenceCaveatText().contains("limited sample of 4 applications"));

        // Medians & Averages strictly over responded (24h, 48h, 72h) -> 48h = 2.0 days
        assertEquals(48.0, evidence.getMedianResponseHours(), 0.01);
        assertEquals(2.0, evidence.getMedianResponseDays(), 0.01);
        assertEquals(48.0, evidence.getAverageResponseHours(), 0.01);
        assertEquals(2.0, evidence.getAverageResponseDays(), 0.01);

        // All 3 responded within 3 business days -> 100% compliance among responded
        assertEquals(100.0, evidence.getComplianceRatePct(), 0.01);
    }

    @Test
    @DisplayName("Detailed measurement endpoint provides comprehensive audit breakdown")
    void getDetailedMeasurement_returnsFullMeasurementBreakdown() {
        when(jobPostingRepository.findById(101L)).thenReturn(Optional.of(sampleJob));

        JobApplication app1 = JobApplication.builder().id(1L).jobId(101L).createdAt(baseTime.minusDays(10)).status(ApplicationStatus.SCREENING).build();
        when(applicationRepository.findByJobId(eq(101L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.singletonList(app1)));
        when(applicationRepository.findByCompanyId(500L))
                .thenReturn(Collections.singletonList(app1));

        QualifyingResponseEvent event1 = QualifyingResponseEvent.builder()
                .applicationId(1L)
                .eventType(MeaningfulResponseEventType.STATUS_ADVANCEMENT)
                .eventTimestamp(baseTime.minusDays(10).plusHours(24))
                .actorRole("RECRUITER")
                .sourceReference("STATUS_CHANGE")
                .isCandidateFacing(true)
                .build();
        when(classifierService.findFirstMeaningfulResponse(eq(app1), any())).thenReturn(Optional.of(event1));

        ResponsivenessMeasurementDetailDto detail = responsivenessSignalService.getDetailedMeasurement(101L, 500L);

        assertNotNull(detail);
        assertEquals(101L, detail.getJobId());
        assertEquals(500L, detail.getCompanyId());
        assertEquals(1, detail.getTotalApplicationsInWindow());
        assertEquals(1, detail.getRespondedApplicationsCount());
        assertEquals(0, detail.getUnansweredApplicationsCount());
        assertEquals(ResponsivenessEvidenceSufficiency.INSUFFICIENT_EVIDENCE, detail.getEvidenceSufficiency());
        assertEquals(PublicDisplayMode.SUPPRESSED, detail.getPublicDisplayMode());
        assertNotNull(detail.getMethodologyExplanation());
    }
}
