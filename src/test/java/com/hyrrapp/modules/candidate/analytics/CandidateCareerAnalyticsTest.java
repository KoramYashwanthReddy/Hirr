package com.hyrrapp.modules.candidate.analytics;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.EmploymentType;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.matrix.FeatureAccessEvaluationDto;
import com.hyrrapp.modules.billing.matrix.FeatureEntitlementMatrixService;
import com.hyrrapp.modules.candidate.analytics.dto.*;
import com.hyrrapp.modules.candidate.analytics.entity.CandidateAnalyticsPreferences;
import com.hyrrapp.modules.candidate.analytics.repository.CandidateAnalyticsPreferencesRepository;
import com.hyrrapp.modules.candidate.analytics.service.impl.CandidateCareerAnalyticsServiceImpl;
import com.hyrrapp.modules.candidate.interviewprep.repository.CandidateInterviewPracticeSessionRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 53: Candidate Application Outcome & Career Progress Analytics Tests")
class CandidateCareerAnalyticsTest {

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private ApplicationStatusHistoryRepository statusHistoryRepository;

    @Mock
    private InterviewRepository interviewRepository;

    @Mock
    private JobOfferRepository jobOfferRepository;

    @Mock
    private CandidateAnalyticsPreferencesRepository preferencesRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private FeatureEntitlementMatrixService matrixService;

    @Mock
    private CandidateInterviewPracticeSessionRepository practiceSessionRepository;

    @InjectMocks
    private CandidateCareerAnalyticsServiceImpl analyticsService;

    private User candidateUser;
    private Long candidateId = 42L;

    @BeforeEach
    void setUp() {
        candidateUser = User.builder()
                .id(candidateId)
                .email("candidate@example.com")
                .role(Role.USER)
                .build();
    }

    private void mockUserExists() {
        lenient().when(userRepository.existsById(candidateId)).thenReturn(true);
        lenient().when(userRepository.findById(candidateId)).thenReturn(Optional.of(candidateUser));
        lenient().when(preferencesRepository.save(any(CandidateAnalyticsPreferences.class)))
                .thenAnswer(i -> i.getArgument(0));
        CandidateAnalyticsPreferences defaultPrefs = CandidateAnalyticsPreferences.builder()
                .id(1L).user(candidateUser).defaultPeriod("LAST_90_DAYS")
                .targetApplicationsMonthly(10).targetInterviewsMonthly(3).benchmarkVisibility(true)
                .build();
        lenient().when(preferencesRepository.findByUserId(candidateId)).thenReturn(Optional.of(defaultPrefs));
    }

    private void mockProEntitlements(boolean granted) {
        FeatureAccessEvaluationDto eval = FeatureAccessEvaluationDto.builder()
                .featureCode("CANDIDATE_CAREER_ANALYTICS_ADVANCED")
                .overallAllowed(granted)
                .denialReason(granted ? null : "Pro subscription required")
                .build();
        lenient().when(matrixService.evaluateAccess(eq(candidateUser), eq("CANDIDATE_CAREER_ANALYTICS_ADVANCED"), any(), eq(candidateId), any()))
                .thenReturn(eval);
    }

    @Nested
    @DisplayName("Overview & Metric Aggregations")
    class OverviewTests {

        @Test
        @DisplayName("Calculates accurate application outcomes and conversion rates")
        void testOverviewAggregation_ComputesAccurateCountsAndRates() {
            mockUserExists();

            LocalDateTime now = LocalDateTime.now();

            JobApplication app1 = JobApplication.builder()
                    .id(101L).user(candidateUser).jobTitle("Backend Engineer").companyName("Acme Corp")
                    .status(ApplicationStatus.APPLIED).createdAt(now.minusDays(20)).updatedAt(now.minusDays(20))
                    .build();

            JobApplication app2 = JobApplication.builder()
                    .id(102L).user(candidateUser).jobTitle("Java Architect").companyName("FinTech Ltd")
                    .status(ApplicationStatus.INTERVIEW).createdAt(now.minusDays(15)).updatedAt(now.minusDays(5))
                    .build();

            JobApplication app3 = JobApplication.builder()
                    .id(103L).user(candidateUser).jobTitle("Cloud Specialist").companyName("Cloud Global")
                    .status(ApplicationStatus.OFFER).createdAt(now.minusDays(10)).updatedAt(now.minusDays(2))
                    .build();

            JobApplication app4 = JobApplication.builder()
                    .id(104L).user(candidateUser).jobTitle("DevOps Lead").companyName("SaaS Inc")
                    .status(ApplicationStatus.REJECTED).createdAt(now.minusDays(25)).updatedAt(now.minusDays(18))
                    .build();

            when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(candidateId))
                    .thenReturn(List.of(app1, app2, app3, app4));

            Interview int1 = Interview.builder()
                    .id(201L).application(app2).round(InterviewRound.TECHNICAL).status(InterviewStatus.COMPLETED)
                    .interviewType(InterviewType.VIDEO).durationMinutes(60).scheduledAt(now.minusDays(5))
                    .build();

            when(interviewRepository.findByApplicationUserIdOrderByCreatedAtDesc(eq(candidateId), any(Pageable.class)))
                    .thenReturn(List.of(int1));

            JobOffer offer1 = JobOffer.builder()
                    .id(301L).applicationId(103L).candidateId(candidateId).status(OfferStatus.EXTENDED).createdAt(now.minusDays(2))
                    .build();

            when(jobOfferRepository.findByCandidateId(candidateId))
                    .thenReturn(List.of(offer1));

            when(statusHistoryRepository.findByApplicationUserIdOrderByChangedAtDesc(eq(candidateId), any(Pageable.class)))
                    .thenReturn(Collections.emptyList());

            CandidateAnalyticsPreferences prefs = CandidateAnalyticsPreferences.builder()
                    .id(1L).user(candidateUser).defaultPeriod("LAST_90_DAYS").targetApplicationsMonthly(10).targetInterviewsMonthly(3)
                    .build();
            when(preferencesRepository.findByUserId(candidateId)).thenReturn(Optional.of(prefs));

            CandidateAnalyticsOverviewDto overview = analyticsService.getOverview(candidateId, AnalyticsTimeWindow.LAST_90_DAYS, null, null);

            assertNotNull(overview);
            assertEquals(4, overview.getTotalApplications());
            assertEquals(3, overview.getActiveApplications()); // APPLIED, INTERVIEW, OFFER
            assertEquals(1, overview.getInterviewApplications());
            assertEquals(1, overview.getOfferApplications());
            assertEquals(1, overview.getRejectedApplications());

            // 3 progressed beyond APPLIED out of 4 = 75.0%
            assertEquals(75.0, overview.getResponseRate());
            // 2 reached interview (app2 + app3) out of 4 = 50.0%
            assertEquals(50.0, overview.getInterviewRate());
            // 1 offer out of 4 = 25.0%
            assertEquals(25.0, overview.getOfferRate());
            assertEquals(1, overview.getTotalInterviews());
            assertEquals(1, overview.getCompletedInterviews());
        }

        @Test
        @DisplayName("Zero applications returns zero rates without arithmetic division errors")
        void testOverview_ZeroApplications_SafeZeros() {
            mockUserExists();

            when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(candidateId)).thenReturn(Collections.emptyList());
            when(interviewRepository.findByApplicationUserIdOrderByCreatedAtDesc(eq(candidateId), any(Pageable.class))).thenReturn(Collections.emptyList());
            when(jobOfferRepository.findByCandidateId(candidateId)).thenReturn(Collections.emptyList());
            when(statusHistoryRepository.findByApplicationUserIdOrderByChangedAtDesc(eq(candidateId), any(Pageable.class))).thenReturn(Collections.emptyList());

            CandidateAnalyticsOverviewDto overview = analyticsService.getOverview(candidateId, AnalyticsTimeWindow.LAST_90_DAYS, null, null);

            assertNotNull(overview);
            assertEquals(0, overview.getTotalApplications());
            assertEquals(0.0, overview.getResponseRate());
            assertEquals(0.0, overview.getInterviewRate());
            assertEquals(0.0, overview.getOfferRate());
            assertNull(overview.getAvgDaysToFirstResponse());
        }
    }

    @Nested
    @DisplayName("Funnel Progression & Invariants")
    class FunnelTests {

        @Test
        @DisplayName("Funnel enforces monotonicity and calculates previous-stage conversion rates")
        void testFunnelProgression_MonotonicStagesAndConversionRates() {
            mockUserExists();

            LocalDateTime now = LocalDateTime.now();

            JobApplication a1 = JobApplication.builder().id(1L).user(candidateUser).status(ApplicationStatus.APPLIED).createdAt(now.minusDays(5)).build();
            JobApplication a2 = JobApplication.builder().id(2L).user(candidateUser).status(ApplicationStatus.SCREENING).createdAt(now.minusDays(8)).build();
            JobApplication a3 = JobApplication.builder().id(3L).user(candidateUser).status(ApplicationStatus.INTERVIEW).createdAt(now.minusDays(10)).build();
            JobApplication a4 = JobApplication.builder().id(4L).user(candidateUser).status(ApplicationStatus.OFFER).createdAt(now.minusDays(12)).build();

            when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(candidateId)).thenReturn(List.of(a1, a2, a3, a4));
            when(interviewRepository.findByApplicationUserIdOrderByCreatedAtDesc(eq(candidateId), any(Pageable.class))).thenReturn(Collections.emptyList());
            when(jobOfferRepository.findByCandidateId(candidateId)).thenReturn(Collections.emptyList());
            when(statusHistoryRepository.findByApplicationUserIdOrderByChangedAtDesc(eq(candidateId), any(Pageable.class))).thenReturn(Collections.emptyList());

            ApplicationFunnelMetricsDto funnel = analyticsService.getApplicationFunnel(candidateId, AnalyticsTimeWindow.LAST_90_DAYS, null, null);

            assertNotNull(funnel);
            assertEquals(4, funnel.getTotalApplications());
            assertEquals(5, funnel.getStages().size());

            ApplicationFunnelStageDto stageApplied = funnel.getStages().get(0);
            ApplicationFunnelStageDto stageScreening = funnel.getStages().get(1);
            ApplicationFunnelStageDto stageInterview = funnel.getStages().get(2);
            ApplicationFunnelStageDto stageOffer = funnel.getStages().get(3);
            ApplicationFunnelStageDto stageHired = funnel.getStages().get(4);

            assertEquals("APPLIED", stageApplied.getStageKey());
            assertEquals(4, stageApplied.getCount());
            assertEquals(100.0, stageApplied.getPercentageOfTotal());

            assertEquals("SCREENING", stageScreening.getStageKey());
            assertEquals(3, stageScreening.getCount()); // a2, a3, a4 reached screening
            assertEquals(75.0, stageScreening.getPercentageOfTotal());
            assertEquals(75.0, stageScreening.getConversionFromPrevious()); // 3/4 = 75%

            assertEquals("INTERVIEW", stageInterview.getStageKey());
            assertEquals(2, stageInterview.getCount()); // a3, a4 reached interview
            assertEquals(66.7, stageInterview.getConversionFromPrevious()); // 2/3 = 66.7%

            assertEquals("OFFER", stageOffer.getStageKey());
            assertEquals(1, stageOffer.getCount()); // a4 reached offer
            assertEquals(50.0, stageOffer.getConversionFromPrevious()); // 1/2 = 50%

            assertEquals("HIRED", stageHired.getStageKey());
            assertEquals(0, stageHired.getCount());

            // Monotonicity verification
            assertTrue(stageApplied.getCount() >= stageScreening.getCount());
            assertTrue(stageScreening.getCount() >= stageInterview.getCount());
            assertTrue(stageInterview.getCount() >= stageOffer.getCount());
            assertTrue(stageOffer.getCount() >= stageHired.getCount());
        }
    }

    @Nested
    @DisplayName("Response Time & Distribution")
    class ResponseTimeTests {

        @Test
        @DisplayName("Calculates median and average response times and places into distribution buckets")
        void testResponseTimeCalculation_AveragesAndBuckets() {
            mockUserExists();

            LocalDateTime now = LocalDateTime.now();

            JobApplication a1 = JobApplication.builder().id(1L).user(candidateUser).status(ApplicationStatus.SCREENING).createdAt(now.minusDays(10)).build();
            JobApplication a2 = JobApplication.builder().id(2L).user(candidateUser).status(ApplicationStatus.INTERVIEW).createdAt(now.minusDays(15)).build();
            JobApplication a3 = JobApplication.builder().id(3L).user(candidateUser).status(ApplicationStatus.APPLIED).createdAt(now.minusDays(5)).build();

            when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(candidateId)).thenReturn(List.of(a1, a2, a3));

            ApplicationStatusHistory h1 = ApplicationStatusHistory.builder()
                    .id(10L).application(a1).previousStatus(ApplicationStatus.APPLIED).newStatus(ApplicationStatus.SCREENING)
                    .changedAt(now.minusDays(8)) // 2 days elapsed -> UNDER_3_DAYS
                    .build();

            ApplicationStatusHistory h2 = ApplicationStatusHistory.builder()
                    .id(11L).application(a2).previousStatus(ApplicationStatus.APPLIED).newStatus(ApplicationStatus.SCREENING)
                    .changedAt(now.minusDays(10)) // 5 days elapsed -> DAYS_3_TO_7
                    .build();

            when(statusHistoryRepository.findByApplicationUserIdOrderByChangedAtDesc(eq(candidateId), any(Pageable.class)))
                    .thenReturn(List.of(h1, h2));

            when(interviewRepository.findByApplicationUserIdOrderByCreatedAtDesc(eq(candidateId), any(Pageable.class)))
                    .thenReturn(Collections.emptyList());

            ResponseTimeMetricsDto resp = analyticsService.getResponseTimeMetrics(candidateId, AnalyticsTimeWindow.LAST_90_DAYS, null, null);

            assertNotNull(resp);
            assertEquals(3, resp.getTotalApplicationsSampled());
            assertEquals(2, resp.getApplicationsWithResponse());
            assertEquals(1, resp.getApplicationsAwaitingResponse());

            // Days are 2.0 and 5.0 -> Mean 3.5, Median 3.5
            assertEquals(3.5, resp.getAvgDaysToFirstResponse());
            assertEquals(3.5, resp.getMedianDaysToFirstResponse());
            assertEquals(2.0, resp.getMinDaysToFirstResponse());
            assertEquals(5.0, resp.getMaxDaysToFirstResponse());

            assertEquals(1L, resp.getResponseTimeBuckets().get("UNDER_3_DAYS"));
            assertEquals(1L, resp.getResponseTimeBuckets().get("DAYS_3_TO_7"));
            assertEquals(0L, resp.getResponseTimeBuckets().get("DAYS_8_TO_14"));
        }
    }

    @Nested
    @DisplayName("Period Comparison & Zero Denominator Protection")
    class PeriodComparisonTests {

        @Test
        @DisplayName("Requires Pro subscription and calculates positive delta correctly")
        void testPeriodComparison_CalculatesDeltasAndDirections() {
            mockUserExists();
            mockProEntitlements(true);

            LocalDateTime now = LocalDateTime.now();
            LocalDateTime startOfCurrentMonth = now.withDayOfMonth(1).withHour(0).withMinute(0);

            // 2 apps in current month
            JobApplication cur1 = JobApplication.builder().id(1L).user(candidateUser).status(ApplicationStatus.APPLIED).createdAt(startOfCurrentMonth.plusDays(1)).build();
            JobApplication cur2 = JobApplication.builder().id(2L).user(candidateUser).status(ApplicationStatus.APPLIED).createdAt(startOfCurrentMonth.plusDays(2)).build();

            // 1 app in previous month
            JobApplication prev1 = JobApplication.builder().id(3L).user(candidateUser).status(ApplicationStatus.APPLIED).createdAt(startOfCurrentMonth.minusDays(10)).build();

            when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(candidateId))
                    .thenReturn(List.of(cur1, cur2, prev1));

            when(interviewRepository.findByApplicationUserIdOrderByCreatedAtDesc(eq(candidateId), any(Pageable.class)))
                    .thenReturn(Collections.emptyList());
            when(jobOfferRepository.findByCandidateId(candidateId))
                    .thenReturn(Collections.emptyList());
            when(statusHistoryRepository.findByApplicationUserIdOrderByChangedAtDesc(eq(candidateId), any(Pageable.class)))
                    .thenReturn(Collections.emptyList());

            PeriodComparisonDto comparison = analyticsService.comparePeriods(candidateId, "CURRENT_MONTH", "PREVIOUS_MONTH");

            assertNotNull(comparison);
            PeriodComparisonDto.ComparisonMetric appsMetric = comparison.getApplicationsSubmitted();

            assertEquals(2.0, appsMetric.getCurrentValue());
            assertEquals(1.0, appsMetric.getPreviousValue());
            assertEquals(1.0, appsMetric.getAbsoluteDelta());
            assertEquals(100.0, appsMetric.getPercentageDelta()); // (2 - 1) / 1 * 100 = 100%
            assertEquals("UP", appsMetric.getDirection());
        }

        @Test
        @DisplayName("Zero previous baseline handled safely without NaN or division by zero")
        void testPeriodComparison_ZeroBaseline_HandledSafely() {
            mockUserExists();
            mockProEntitlements(true);

            LocalDateTime now = LocalDateTime.now();
            LocalDateTime startOfCurrentMonth = now.withDayOfMonth(1).withHour(0).withMinute(0);

            JobApplication cur1 = JobApplication.builder().id(1L).user(candidateUser).status(ApplicationStatus.APPLIED).createdAt(startOfCurrentMonth.plusDays(1)).build();

            when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(candidateId))
                    .thenReturn(List.of(cur1));
            when(interviewRepository.findByApplicationUserIdOrderByCreatedAtDesc(eq(candidateId), any(Pageable.class)))
                    .thenReturn(Collections.emptyList());
            when(jobOfferRepository.findByCandidateId(candidateId))
                    .thenReturn(Collections.emptyList());
            when(statusHistoryRepository.findByApplicationUserIdOrderByChangedAtDesc(eq(candidateId), any(Pageable.class)))
                    .thenReturn(Collections.emptyList());

            PeriodComparisonDto comparison = analyticsService.comparePeriods(candidateId, "CURRENT_MONTH", "PREVIOUS_MONTH");

            assertNotNull(comparison);
            PeriodComparisonDto.ComparisonMetric appsMetric = comparison.getApplicationsSubmitted();

            assertEquals(1.0, appsMetric.getCurrentValue());
            assertEquals(0.0, appsMetric.getPreviousValue());
            assertEquals(100.0, appsMetric.getPercentageDelta());
            assertEquals("UP", appsMetric.getDirection());
        }

        @Test
        @DisplayName("Rejects period comparison when user lacks Pro entitlement")
        void testPeriodComparison_FreeTier_Denied() {
            mockUserExists();
            mockProEntitlements(false);

            assertThrows(AccessDeniedException.class, () ->
                    analyticsService.comparePeriods(candidateId, "CURRENT_MONTH", "PREVIOUS_MONTH"));
        }
    }

    @Nested
    @DisplayName("Security & CSV Formula Injection Sanitization")
    class SecurityAndExportTests {

        @Test
        @DisplayName("CSV export prepends single quote on formula characters (=, +, -, @, tab)")
        void testExportCsv_FormulaInjectionSanitization() {
            mockUserExists();
            mockProEntitlements(true);

            JobApplication maliciousApp1 = JobApplication.builder()
                    .id(1L).user(candidateUser).companyName("=cmd|' /C calc'!A0").jobTitle("+2+5").location("-TestLocation")
                    .employmentType(EmploymentType.FULL_TIME).status(ApplicationStatus.APPLIED).createdAt(LocalDateTime.now().minusDays(5))
                    .build();

            JobApplication maliciousApp2 = JobApplication.builder()
                    .id(2L).user(candidateUser).companyName("@SUM(1+1)").jobTitle("\tTabbedTitle")
                    .status(ApplicationStatus.APPLIED).createdAt(LocalDateTime.now().minusDays(2))
                    .build();

            when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(candidateId))
                    .thenReturn(List.of(maliciousApp1, maliciousApp2));
            when(interviewRepository.findByApplicationUserIdOrderByCreatedAtDesc(eq(candidateId), any(Pageable.class)))
                    .thenReturn(Collections.emptyList());
            when(jobOfferRepository.findByCandidateId(candidateId))
                    .thenReturn(Collections.emptyList());
            when(statusHistoryRepository.findByApplicationUserIdOrderByChangedAtDesc(eq(candidateId), any(Pageable.class)))
                    .thenReturn(Collections.emptyList());

            byte[] csvBytes = analyticsService.exportAnalyticsCsv(candidateId, AnalyticsTimeWindow.LAST_90_DAYS, null, null);

            assertNotNull(csvBytes);
            String csvContent = new String(csvBytes, StandardCharsets.UTF_8);

            // Verify formula triggers are neutralized with leading apostrophe '
            assertTrue(csvContent.contains("\"'=cmd|' /C calc'!A0\""));
            assertTrue(csvContent.contains("\"'+2+5\""));
            assertTrue(csvContent.contains("\"'-TestLocation\""));
            assertTrue(csvContent.contains("\"'@SUM(1+1)\""));
            assertTrue(csvContent.contains("\"'\tTabbedTitle\""));
        }

        @Test
        @DisplayName("Rejects CSV export on Free tier")
        void testExportCsv_FreeTier_Denied() {
            mockUserExists();
            mockProEntitlements(false);

            assertThrows(AccessDeniedException.class, () ->
                    analyticsService.exportAnalyticsCsv(candidateId, AnalyticsTimeWindow.LAST_90_DAYS, null, null));
        }

        @Test
        @DisplayName("Non-existent candidate throws ResourceNotFoundException")
        void testNonExistentCandidate_ThrowsException() {
            when(userRepository.existsById(999L)).thenReturn(false);

            assertThrows(ResourceNotFoundException.class, () ->
                    analyticsService.getOverview(999L, AnalyticsTimeWindow.LAST_90_DAYS, null, null));
        }
    }

    @Nested
    @DisplayName("Preferences & Target Goals")
    class PreferencesTests {

        @Test
        @DisplayName("Updates and retrieves candidate monthly application and interview targets")
        void testPreferences_SaveAndRetrieveTargets() {
            mockUserExists();

            CandidateAnalyticsPreferences existing = CandidateAnalyticsPreferences.builder()
                    .id(1L).user(candidateUser).defaultPeriod("LAST_90_DAYS").targetApplicationsMonthly(10).targetInterviewsMonthly(3)
                    .build();
            when(preferencesRepository.findByUserId(candidateId)).thenReturn(Optional.of(existing));
            when(preferencesRepository.save(any(CandidateAnalyticsPreferences.class))).thenAnswer(i -> i.getArgument(0));

            CandidateAnalyticsPreferencesDto updateDto = CandidateAnalyticsPreferencesDto.builder()
                    .defaultPeriod("LAST_30_DAYS")
                    .targetApplicationsMonthly(25)
                    .targetInterviewsMonthly(5)
                    .benchmarkVisibility(false)
                    .build();

            CandidateAnalyticsPreferencesDto result = analyticsService.updatePreferences(candidateId, updateDto);

            assertNotNull(result);
            assertEquals("LAST_30_DAYS", result.getDefaultPeriod());
            assertEquals(25, result.getTargetApplicationsMonthly());
            assertEquals(5, result.getTargetInterviewsMonthly());
            assertFalse(result.getBenchmarkVisibility());
        }

        @Test
        @DisplayName("Rejects invalid default period string")
        void testPreferences_InvalidPeriod_ThrowsBadRequest() {
            mockUserExists();

            CandidateAnalyticsPreferences existing = CandidateAnalyticsPreferences.builder()
                    .id(1L).user(candidateUser).defaultPeriod("LAST_90_DAYS")
                    .build();
            when(preferencesRepository.findByUserId(candidateId)).thenReturn(Optional.of(existing));

            CandidateAnalyticsPreferencesDto updateDto = CandidateAnalyticsPreferencesDto.builder()
                    .defaultPeriod("INVALID_PERIOD_STRING")
                    .build();

            assertThrows(BadRequestException.class, () ->
                    analyticsService.updatePreferences(candidateId, updateDto));
        }
    }
}
