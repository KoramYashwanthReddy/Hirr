package com.hyrrapp.modules.recruitment.analytics;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewEvaluation;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recruitment.analytics.controller.RecruitmentAnalyticsController;
import com.hyrrapp.modules.recruitment.analytics.dto.*;
import com.hyrrapp.modules.recruitment.analytics.entity.RecruitmentAnalyticsDailyMetric;
import com.hyrrapp.modules.recruitment.analytics.repository.RecruitmentAnalyticsDailyMetricRepository;
import com.hyrrapp.modules.recruitment.analytics.service.RecruitmentAdvancedAnalyticsService;
import com.hyrrapp.modules.recruitment.analytics.service.impl.RecruitmentAdvancedAnalyticsServiceImpl;
import com.hyrrapp.modules.recruitment.consumer.RecruitmentAnalyticsProjectionConsumer;
import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import com.hyrrapp.modules.recruitment.governance.service.RecruitmentAuditLogService;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 35: Recruitment Analytics, Reporting & Read-Model Optimization Tests")
class RecruitmentAnalyticsReportingAndReadModelTest {

    @AfterEach
    void clearTenantContext() {
        com.hyrrapp.common.tenant.TenantContextHolder.clear();
    }

    @Mock
    private RecruitmentAnalyticsDailyMetricRepository dailyMetricRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private InterviewRepository interviewRepository;

    @Mock
    private InterviewEvaluationRepository interviewEvaluationRepository;

    @Mock
    private JobOfferRepository jobOfferRepository;

    @Mock
    private RecruitmentAuditLogService recruitmentAuditLogService;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    private RecruitmentAdvancedAnalyticsService analyticsService;
    private RecruitmentAnalyticsProjectionConsumer projectionConsumer;

    private final Long companyId = 100L;
    private final LocalDate today = LocalDate.now(java.time.ZoneOffset.UTC);

    @BeforeEach
    void setUp() {
        analyticsService = new RecruitmentAdvancedAnalyticsServiceImpl(
                dailyMetricRepository,
                jobApplicationRepository,
                interviewRepository,
                interviewEvaluationRepository,
                jobOfferRepository,
                recruitmentAuditLogService
        );

        projectionConsumer = new RecruitmentAnalyticsProjectionConsumer(
                dailyMetricRepository,
                jobApplicationRepository
        );
    }

    // ==========================================
    // 1. Funnel Analytics & Conversion Tests
    // ==========================================

    @Test
    @DisplayName("Should correctly calculate recruitment funnel counts, stage conversions, and drop-off rates")
    void testFunnelAnalyticsCalculations() {
        LocalDateTime now = LocalDateTime.now();
        List<JobApplication> applications = List.of(
                createApplication(1L, companyId, 10L, ApplicationStatus.HIRED, now.minusDays(20), now.minusDays(2)),
                createApplication(2L, companyId, 11L, ApplicationStatus.OFFER, now.minusDays(15), now.minusDays(5)),
                createApplication(3L, companyId, 12L, ApplicationStatus.INTERVIEW, now.minusDays(10), now.minusDays(7)),
                createApplication(4L, companyId, 13L, ApplicationStatus.SCREENING, now.minusDays(8), now.minusDays(6)),
                createApplication(5L, companyId, 14L, ApplicationStatus.APPLIED, now.minusDays(3), now.minusDays(3)),
                createApplication(6L, companyId, 15L, ApplicationStatus.REJECTED, now.minusDays(12), now.minusDays(8)),
                createApplication(7L, companyId, 16L, ApplicationStatus.WITHDRAWN, now.minusDays(14), now.minusDays(9))
        );

        when(jobApplicationRepository.summarizeFunnel(eq(companyId), eq(null), any(), any()))
                .thenReturn(new Object[]{7L, 7L, 0.0, 0.0});
        when(jobApplicationRepository.countFunnelStages(eq(companyId), eq(null), any(), any()))
                .thenReturn(applications.stream()
                        .map(app -> new Object[]{app.getStatus().name(), 1L})
                        .toList());
        when(dailyMetricRepository.findByCompanyIdAndMetricDateBetweenOrderByMetricDateAsc(eq(companyId), any(), any()))
                .thenReturn(Collections.emptyList());

        RecruitmentFunnelAnalyticsDto funnel = analyticsService.getFunnelAnalytics(companyId, today.minusDays(30), today, null);

        assertThat(funnel).isNotNull();
        assertThat(funnel.getTotalApplications()).isEqualTo(7);
        assertThat(funnel.getDistinctCandidates()).isEqualTo(7);
        assertThat(funnel.getDropOffCount()).isEqualTo(2); // 1 REJECTED + 1 WITHDRAWN
        assertThat(funnel.getDropOffRate()).isEqualTo(28.57); // 2/7 * 100

        // Stage counts
        assertThat(funnel.getCurrentStageCounts().get("HIRED")).isEqualTo(1);
        assertThat(funnel.getCurrentStageCounts().get("OFFER")).isEqualTo(1);
        assertThat(funnel.getCurrentStageCounts().get("APPLIED")).isEqualTo(1);
        assertThat(funnel.getCurrentStageCounts().get("REJECTED")).isEqualTo(1);
        assertThat(funnel.getCurrentStageCounts().get("WITHDRAWN")).isEqualTo(1);

        // Conversions
        assertThat(funnel.getOverallHireConversionRate()).isEqualTo(14.29); // 1 / 7 * 100
    }

    // ==========================================
    // 2. Offer Acceptance Rate & Decision Tests
    // ==========================================

    @Test
    @DisplayName("Should calculate offer acceptance rate accurately excluding pending offers from denominator")
    void testOfferAcceptanceRateCalculations() {
        LocalDateTime now = LocalDateTime.now();
        List<JobOffer> offers = List.of(
                createOffer(1L, companyId, OfferStatus.ACCEPTED, new BigDecimal("120000"), now),
                createOffer(2L, companyId, OfferStatus.ACCEPTED, new BigDecimal("130000"), now),
                createOffer(3L, companyId, OfferStatus.REJECTED, new BigDecimal("110000"), now),
                createOffer(4L, companyId, OfferStatus.EXPIRED, new BigDecimal("100000"), now),
                createOffer(5L, companyId, OfferStatus.EXTENDED, new BigDecimal("125000"), now), // Pending decision!
                createOffer(6L, companyId, OfferStatus.PENDING_APPROVAL, new BigDecimal("140000"), now) // Pending!
        );

        when(jobOfferRepository.findByCompanyId(companyId)).thenReturn(offers);

        // Call without compensation visibility (Recruiter role)
        RecruitmentOfferAnalyticsDto recruiterView = analyticsService.getOfferAnalytics(companyId, today.minusDays(30), today, false);
        assertThat(recruiterView.getOffersGenerated()).isEqualTo(6);
        assertThat(recruiterView.getOffersAccepted()).isEqualTo(2);
        assertThat(recruiterView.getOffersRejected()).isEqualTo(1);
        assertThat(recruiterView.getOffersExpired()).isEqualTo(1);
        assertThat(recruiterView.getOffersPending()).isEqualTo(2);
        assertThat(recruiterView.getDecidedOffersCount()).isEqualTo(4); // 2 accepted + 1 rejected + 1 expired
        // Acceptance Rate = 2 / 4 * 100 = 50.0% (NOT 2 / 6 = 33.3%)
        assertThat(recruiterView.getAcceptanceRate()).isEqualTo(50.0);
        // Compensation should be masked
        assertThat(recruiterView.isCompensationMetricsVisible()).isFalse();
        assertThat(recruiterView.getAverageAnnualSalary()).isNull();
        assertThat(recruiterView.getMedianAnnualSalary()).isNull();

        // Call with compensation visibility (Company Admin / Owner role)
        RecruitmentOfferAnalyticsDto adminView = analyticsService.getOfferAnalytics(companyId, today.minusDays(30), today, true);
        assertThat(adminView.isCompensationMetricsVisible()).isTrue();
        assertThat(adminView.getAverageAnnualSalary()).isNotNull();
        assertThat(adminView.getMedianAnnualSalary()).isNotNull();
        // Mean of 120k, 130k, 110k, 100k, 125k, 140k = 725k / 6 = 120833.33
        assertThat(adminView.getAverageAnnualSalary()).isEqualByComparingTo(new BigDecimal("120833.33"));
    }

    // ==========================================
    // 3. Interview Analytics & Scorecard Tests
    // ==========================================

    @Test
    @DisplayName("Should calculate interview completion rate, round breakdown, and scorecard turnaround")
    void testInterviewAnalytics() {
        LocalDateTime now = LocalDateTime.now();
        Interview i1 = createInterview(1L, companyId, InterviewRound.TECHNICAL, InterviewStatus.COMPLETED, now.minusDays(5));
        Interview i2 = createInterview(2L, companyId, InterviewRound.TECHNICAL, InterviewStatus.COMPLETED, now.minusDays(4));
        Interview i3 = createInterview(3L, companyId, InterviewRound.HR, InterviewStatus.CANCELLED, now.minusDays(3));
        Interview i4 = createInterview(4L, companyId, InterviewRound.HR, InterviewStatus.SCHEDULED, now.plusDays(1));

        when(interviewRepository.findByCompanyId(companyId)).thenReturn(List.of(i1, i2, i3, i4));

        InterviewEvaluation eval1 = InterviewEvaluation.builder()
                .id(101L)
                .interview(i1)
                .overallScore(new BigDecimal("4.5"))
                .submittedAt(now.minusDays(5).plusHours(2)) // 2 hours turnaround
                .build();
        InterviewEvaluation eval2 = InterviewEvaluation.builder()
                .id(102L)
                .interview(i2)
                .overallScore(new BigDecimal("3.5"))
                .submittedAt(now.minusDays(4).plusHours(4)) // 4 hours turnaround
                .build();

        when(interviewEvaluationRepository.findByInterviewIdIn(anyList())).thenReturn(List.of(eval1, eval2));

        RecruitmentInterviewAnalyticsDto result = analyticsService.getInterviewAnalytics(companyId, today.minusDays(10), today.plusDays(2), null);

        assertThat(result.getInterviewsScheduled()).isEqualTo(1);
        assertThat(result.getInterviewsCompleted()).isEqualTo(2);
        assertThat(result.getInterviewsCancelled()).isEqualTo(1);
        assertThat(result.getCompletionRate()).isEqualTo(50.0); // 2/4 * 100
        assertThat(result.getCancellationRate()).isEqualTo(25.0); // 1/4 * 100
        assertThat(result.getRoundBreakdown().get("TECHNICAL")).isEqualTo(2);
        assertThat(result.getRoundBreakdown().get("HR")).isEqualTo(2);

        // Scorecard metrics
        assertThat(result.getEvaluationsSubmitted()).isEqualTo(2);
        assertThat(result.getAverageEvaluationScore()).isEqualTo(4.0); // (4.5 + 3.5)/2
        assertThat(result.getAvgScorecardTurnaroundHours()).isEqualTo(3.0); // (2h + 4h)/2
    }

    // ==========================================
    // 4. Duration Percentile & Statistical Tests
    // ==========================================

    @Test
    @DisplayName("Should calculate percentiles (mean, median, p75, p90) accurately for duration metrics")
    void testDurationPercentiles() {
        LocalDateTime base = LocalDateTime.now().minusDays(40);
        // 5 hired applications with different durations: 10, 20, 30, 40, 50 days
        List<JobApplication> apps = List.of(
                createApplication(1L, companyId, 1L, ApplicationStatus.HIRED, base, base.plusDays(10)),
                createApplication(2L, companyId, 2L, ApplicationStatus.HIRED, base, base.plusDays(20)),
                createApplication(3L, companyId, 3L, ApplicationStatus.HIRED, base, base.plusDays(30)),
                createApplication(4L, companyId, 4L, ApplicationStatus.HIRED, base, base.plusDays(40)),
                createApplication(5L, companyId, 5L, ApplicationStatus.HIRED, base, base.plusDays(50))
        );

        when(jobApplicationRepository.findByCompanyIdAndCreatedAtBetween(eq(companyId), any(), any())).thenReturn(apps);
        when(interviewRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());
        when(jobOfferRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());

        RecruitmentDurationMetricsDto metrics = analyticsService.getDurationMetrics(companyId, today.minusDays(50), today);

        assertThat(metrics).isNotNull();
        MetricPercentileDto hireStats = metrics.getTimeToHireDays();
        assertThat(hireStats.getSampleSize()).isEqualTo(5);
        assertThat(hireStats.getMean()).isEqualTo(30.0);
        assertThat(hireStats.getMedian()).isEqualTo(30.0);
        assertThat(hireStats.getMin()).isEqualTo(10.0);
        assertThat(hireStats.getMax()).isEqualTo(50.0);
        assertThat(hireStats.getP75()).isEqualTo(40.0);
        assertThat(hireStats.getP90()).isEqualTo(46.0);
    }

    // ==========================================
    // 5. Recruiter Operations & Pipeline Aging Tests
    // ==========================================

    @Test
    @DisplayName("Should bucket pipeline aging into <7d, 7-14d, 14-30d, >30d and identify unreviewed applications")
    void testRecruiterOperationalAnalytics() {
        LocalDateTime now = LocalDateTime.now();
        List<JobApplication> apps = List.of(
                createApplication(1L, companyId, 1L, ApplicationStatus.APPLIED, now.minusDays(2), now.minusDays(2)), // under7, unreviewed
                createApplication(2L, companyId, 2L, ApplicationStatus.SCREENING, now.minusDays(10), now.minusDays(5)), // 7-14
                createApplication(3L, companyId, 3L, ApplicationStatus.INTERVIEW, now.minusDays(22), now.minusDays(15)), // 14-30
                createApplication(4L, companyId, 4L, ApplicationStatus.OFFER, now.minusDays(45), now.minusDays(20)), // over30
                createApplication(5L, companyId, 5L, ApplicationStatus.HIRED, now.minusDays(50), now.minusDays(10)) // terminal (excluded from aging)
        );

        when(jobApplicationRepository.summarizeOperationalAging(eq(companyId), any()))
                .thenReturn(new Object[]{1L, 1L, 1L, 1L, 1L});
        when(jobApplicationRepository.summarizeRecruiterWorkloads(companyId)).thenReturn(Collections.emptyList());

        RecruiterOperationalAnalyticsDto ops = analyticsService.getOperationalAnalytics(companyId);

        assertThat(ops).isNotNull();
        assertThat(ops.getUnreviewedApplicationsCount()).isEqualTo(1);
        Map<String, Integer> aging = ops.getPipelineAging();
        assertThat(aging.get("under7Days")).isEqualTo(1);
        assertThat(aging.get("7To14Days")).isEqualTo(1);
        assertThat(aging.get("14To30Days")).isEqualTo(1);
        assertThat(aging.get("over30Days")).isEqualTo(1);
    }

    // ==========================================
    // 6. Read-Model Event Projection Tests
    // ==========================================

    @Test
    @DisplayName("Should consume domain events and increment daily aggregated metrics atomically")
    void testEventProjectionConsumer() {
        RecruitmentAnalyticsDailyMetric existingMetric = RecruitmentAnalyticsDailyMetric.builder()
                .companyId(companyId)
                .metricDate(today)
                .applicationsReceived(5)
                .interviewsScheduled(2)
                .offersGenerated(1)
                .offersAccepted(0)
                .build();

        when(dailyMetricRepository.findByCompanyIdAndMetricDate(companyId, today))
                .thenReturn(Optional.of(existingMetric));

        // 1. Process APPLICATION_CREATED
        EventEnvelope<Map<String, Object>> appCreatedEnv = EventEnvelope.<Map<String, Object>>builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(EventType.APPLICATION_CREATED.name())
                .occurredAt(java.time.Instant.now())
                .payload(Map.of("companyId", companyId))
                .build();
        projectionConsumer.processEvent(appCreatedEnv);

        assertThat(existingMetric.getApplicationsReceived()).isEqualTo(6);

        // 2. Process JOB_OFFER_ACCEPTED
        EventEnvelope<Map<String, Object>> offerAcceptedEnv = EventEnvelope.<Map<String, Object>>builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(EventType.JOB_OFFER_ACCEPTED.name())
                .occurredAt(java.time.Instant.now())
                .payload(Map.of("companyId", companyId))
                .build();
        projectionConsumer.processEvent(offerAcceptedEnv);

        assertThat(existingMetric.getOffersAccepted()).isEqualTo(1);

        verify(dailyMetricRepository, atLeast(2)).save(existingMetric);
    }

    @Test
    @DisplayName("Consumer must declare correct name and event types")
    void testConsumerContract() {
        assertThat(projectionConsumer.getConsumerName())
                .isEqualTo("hyrrapp-recruitment.analytics-projection");

        assertThat(projectionConsumer.supports(EventType.APPLICATION_CREATED)).isTrue();
        assertThat(projectionConsumer.supports(EventType.APPLICATION_STATUS_CHANGED)).isTrue();
        assertThat(projectionConsumer.supports(EventType.INTERVIEW_COMPLETED)).isTrue();
        assertThat(projectionConsumer.supports(EventType.JOB_OFFER_ACCEPTED)).isTrue();
        assertThat(projectionConsumer.supports(EventType.FINAL_HIRING_CONFIRMED)).isTrue();
        assertThat(projectionConsumer.supports(EventType.USER_REGISTERED)).isFalse();
    }

    // ==========================================
    // 7. Safe Export & Audit Logging Tests
    // ==========================================

    @Test
    @DisplayName("Should export analytics to CSV and record audit trail via Module 33 RecruitmentAuditLogService")
    void testExportAndAuditLogging() {
        when(jobOfferRepository.findByCompanyId(companyId)).thenReturn(List.of(
                createOffer(1L, companyId, OfferStatus.ACCEPTED, new BigDecimal("100000"), LocalDateTime.now())
        ));

        byte[] csv = analyticsService.exportAnalyticsCsv(
                companyId, "OFFERS", today.minusDays(30), today, 999L, "recruiter@hyrrapp.com"
        );

        assertThat(csv).isNotEmpty();
        String content = new String(csv);
        assertThat(content).contains("Metric,Value");
        assertThat(content).contains("Offers Generated,1");
        assertThat(content).contains("Offers Accepted,1");

        // Verify Module 33 Audit Log interaction
        verify(recruitmentAuditLogService, times(1)).logEvent(
                eq(companyId),
                eq("RECRUITMENT_ANALYTICS_EXPORTED"),
                any(),
                eq(999L),
                eq("recruiter@hyrrapp.com"),
                eq("RECRUITMENT_REPORT"),
                eq(companyId),
                eq("EXPORT"),
                eq("SUCCESS"),
                any(),
                anyString(),
                anyMap(),
                anyString()
        );
    }

    // ==========================================
    // 8. Multi-Tenant Isolation Tests
    // ==========================================

    @Test
    @DisplayName("Controller should enforce tenant boundary and forbid cross-tenant analytics access")
    void testCrossTenantAccessForbidden() {
        RecruitmentAnalyticsController controller = new RecruitmentAnalyticsController(
                analyticsService,
                mock(com.hyrrapp.modules.auth.repository.UserRepository.class),
                companyMemberRepository
        );

        // User belongs to Company 100, but requests analytics for Company 200
        Long userCompanyId = 100L;
        Long requestedCompanyId = 200L;

        Company company = Company.builder().id(userCompanyId).build();
        CompanyMember member = CompanyMember.builder()
                .company(company)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        com.hyrrapp.modules.auth.security.UserPrincipal principal = mock(com.hyrrapp.modules.auth.security.UserPrincipal.class);
        when(principal.getId()).thenReturn(50L);
        when(companyMemberRepository.findByUserId(50L)).thenReturn(List.of(member));

        assertThatThrownBy(() -> controller.getFunnelAnalytics(requestedCompanyId, null, null, null, principal))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Cross-tenant access forbidden");
    }

    @Test
    @DisplayName("Platform administration does not bypass a verified tenant analytics boundary")
    void platformAdminCannotReadAnalyticsForAnotherTenant() {
        RecruitmentAnalyticsController controller = new RecruitmentAnalyticsController(
                analyticsService,
                mock(com.hyrrapp.modules.auth.repository.UserRepository.class),
                companyMemberRepository
        );
        com.hyrrapp.modules.auth.security.UserPrincipal principal = mock(com.hyrrapp.modules.auth.security.UserPrincipal.class);
        com.hyrrapp.common.tenant.TenantContextHolder.setContext(
                com.hyrrapp.common.tenant.TenantContextDescriptor.builder().tenantId(100L).globalAdmin(true).build());

        assertThatThrownBy(() -> controller.getFunnelAnalytics(200L, null, null, null, principal))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Cross-tenant access forbidden");
    }

    // ==========================================
    // 9. Additional Edge Cases & Reconciliation
    // ==========================================

    @Test
    @DisplayName("Should return 0.0% acceptance rate without exception when zero offers are decided")
    void testZeroOffersAcceptanceRateEdgeCase() {
        when(jobOfferRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());

        RecruitmentOfferAnalyticsDto dto = analyticsService.getOfferAnalytics(companyId, today.minusDays(7), today, false);
        assertThat(dto.getOffersGenerated()).isEqualTo(0);
        assertThat(dto.getDecidedOffersCount()).isEqualTo(0);
        assertThat(dto.getAcceptanceRate()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("Should handle duration percentiles with empty list and single element gracefully")
    void testDurationPercentilesSingleElementAndEmptyList() {
        when(jobApplicationRepository.findByCompanyIdAndCreatedAtBetween(eq(companyId), any(), any()))
                .thenReturn(Collections.emptyList());
        when(interviewRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());
        when(jobOfferRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());

        RecruitmentDurationMetricsDto emptyMetrics = analyticsService.getDurationMetrics(companyId, today.minusDays(7), today);
        assertThat(emptyMetrics.getTimeToHireDays().getSampleSize()).isEqualTo(0);
        assertThat(emptyMetrics.getTimeToHireDays().getMean()).isEqualTo(0.0);
        assertThat(emptyMetrics.getTimeToHireDays().getMedian()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("Should correctly filter funnel by specific jobId")
    void testJobFilterOnFunnelAnalytics() {
        Long targetJobId = 55L;
        Long otherJobId = 99L;
        LocalDateTime now = LocalDateTime.now();

        JobApplication app1 = createApplication(1L, companyId, 10L, ApplicationStatus.HIRED, now.minusDays(5), now.minusDays(1));
        app1.setJobId(targetJobId);
        JobApplication app2 = createApplication(2L, companyId, 11L, ApplicationStatus.APPLIED, now.minusDays(4), now.minusDays(4));
        app2.setJobId(otherJobId);

        when(jobApplicationRepository.summarizeFunnel(eq(companyId), eq(targetJobId), any(), any()))
                .thenReturn(new Object[]{1L, 1L, 0.0, 0.0});
        when(jobApplicationRepository.countFunnelStages(eq(companyId), eq(targetJobId), any(), any()))
                .thenReturn(List.<Object[]>of(new Object[]{"HIRED", 1L}));
        when(dailyMetricRepository.findByCompanyIdAndMetricDateBetweenOrderByMetricDateAsc(eq(companyId), any(), any()))
                .thenReturn(Collections.emptyList());

        RecruitmentFunnelAnalyticsDto funnel = analyticsService.getFunnelAnalytics(companyId, today.minusDays(10), today, targetJobId);
        assertThat(funnel.getTotalApplications()).isEqualTo(1);
        assertThat(funnel.getCurrentStageCounts().get("HIRED")).isEqualTo(1);
        assertThat(funnel.getCurrentStageCounts().get("APPLIED")).isEqualTo(0);
    }

    @Test
    @DisplayName("Should generate recruiter quick summary with periods and conversion rates for frontend")
    void testRecruiterSummaryPeriodFormatting() {
        LocalDateTime now = LocalDateTime.now();
        List<JobApplication> apps = List.of(
                createApplication(1L, companyId, 1L, ApplicationStatus.HIRED, now.minusDays(5), now.minusDays(1)),
                createApplication(2L, companyId, 2L, ApplicationStatus.APPLIED, now.minusDays(3), now.minusDays(3))
        );

        when(jobApplicationRepository.summarizeFunnel(eq(companyId), eq(null), any(), any()))
                .thenReturn(new Object[]{2L, 2L, 0.0, 0.0});
        when(jobApplicationRepository.countFunnelStages(eq(companyId), eq(null), any(), any()))
                .thenReturn(List.of(new Object[]{"HIRED", 1L}, new Object[]{"APPLIED", 1L}));
        when(jobApplicationRepository.findByCompanyIdAndCreatedAtBetween(eq(companyId), any(), any()))
                .thenReturn(apps);
        when(dailyMetricRepository.findByCompanyIdAndMetricDateBetweenOrderByMetricDateAsc(eq(companyId), any(), any()))
                .thenReturn(Collections.emptyList());
        when(interviewRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());
        when(jobOfferRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());

        RecruitmentAnalyticsSummaryDto summary = analyticsService.getRecruiterSummary(companyId, "30d");
        assertThat(summary).isNotNull();
        assertThat(summary.getPeriod()).isEqualTo("30d");
        assertThat(summary.getMetrics().get("applications")).isEqualTo(2);
        assertThat(summary.getConversions()).containsKey("overallHireRate");
    }

    @Test
    @DisplayName("Should reconcile daily metrics from canonical source-of-truth tables")
    void testReconciliationRebuildsDailyMetricsFromSourceOfTruth() {
        LocalDateTime now = LocalDateTime.now();
        JobApplication app = createApplication(1L, companyId, 1L, ApplicationStatus.SCREENING, now, now);
        when(jobApplicationRepository.findByCompanyIdAndCreatedAtBetween(eq(companyId), any(), any()))
                .thenReturn(List.of(app));
        when(interviewRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());
        when(jobOfferRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());
        when(dailyMetricRepository.findByCompanyIdAndMetricDate(companyId, today))
                .thenReturn(Optional.empty());

        analyticsService.reconcileDailyMetrics(companyId, today);

        verify(dailyMetricRepository, times(1)).save(argThat(metric ->
                metric.getCompanyId().equals(companyId) &&
                metric.getApplicationsReceived() == 1 &&
                metric.getScreeningsCompleted() == 1
        ));
    }

    @Test
    @DisplayName("Should export DURATIONS and OPERATIONS CSV formats cleanly")
    void testExportDurationsAndOperationsCsv() {
        when(jobApplicationRepository.findByCompanyIdAndCreatedAtBetween(eq(companyId), any(), any()))
                .thenReturn(Collections.emptyList());
        when(interviewRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());
        when(jobOfferRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());
        when(jobApplicationRepository.summarizeRecruiterWorkloads(companyId)).thenReturn(Collections.emptyList());

        byte[] durCsv = analyticsService.exportAnalyticsCsv(companyId, "DURATIONS", today.minusDays(7), today, 1L, "admin@test.com");
        assertThat(new String(durCsv)).contains("Milestone,Mean (Days),Median (Days)");

        byte[] opsCsv = analyticsService.exportAnalyticsCsv(companyId, "OPERATIONS", today.minusDays(7), today, 1L, "admin@test.com");
        assertThat(new String(opsCsv)).contains("Metric,Value");
    }

    // ==========================================
    // Helper Factories
    // ==========================================

    private JobApplication createApplication(Long id, Long companyId, Long userId, ApplicationStatus status, LocalDateTime created, LocalDateTime updated) {
        JobApplication app = new JobApplication();
        app.setId(id);
        app.setCompanyId(companyId);
        app.setUserId(userId);
        app.setStatus(status);
        app.setCreatedAt(created);
        app.setUpdatedAt(updated);
        return app;
    }

    private JobOffer createOffer(Long id, Long companyId, OfferStatus status, BigDecimal salary, LocalDateTime created) {
        return JobOffer.builder()
                .id(id)
                .companyId(companyId)
                .applicationId(id)
                .candidateId(id + 1000)
                .status(status)
                .baseSalary(salary)
                .currency("USD")
                .createdAt(created)
                .build();
    }

    private Interview createInterview(Long id, Long companyId, InterviewRound round, InterviewStatus status, LocalDateTime scheduled) {
        JobApplication app = new JobApplication();
        app.setId(id);
        app.setCompanyId(companyId);

        return Interview.builder()
                .id(id)
                .application(app)
                .companyId(companyId)
                .round(round)
                .status(status)
                .scheduledAt(scheduled)
                .createdAt(scheduled.minusDays(1))
                .build();
    }
}

