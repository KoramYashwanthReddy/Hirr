package com.hyrrapp.modules.recruitment.analytics;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.metering.UsageMeteringService;
import com.hyrrapp.modules.billing.metering.UsageRecordRepository;
import com.hyrrapp.modules.billing.metering.UsageRecordStatus;
import com.hyrrapp.modules.billing.metering.dto.RecordUsageRequest;
import com.hyrrapp.modules.billing.quota.QuotaExceededException;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewEvaluation;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recruitment.analytics.dto.*;
import com.hyrrapp.modules.recruitment.analytics.entity.RecruitmentAnalyticsDailyMetric;
import com.hyrrapp.modules.recruitment.analytics.repository.RecruitmentAnalyticsDailyMetricRepository;
import com.hyrrapp.modules.recruitment.analytics.service.impl.RecruitmentAdvancedAnalyticsServiceImpl;
import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import com.hyrrapp.modules.recruitment.governance.service.RecruitmentAuditLogService;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 65 — Enterprise Recruitment Analytics, Team Performance & Subscription Entitlements")
public class EnterpriseRecruitmentAnalyticsSubscriptionTest {

    @Mock private RecruitmentAnalyticsDailyMetricRepository dailyMetricRepository;
    @Mock private JobApplicationRepository jobApplicationRepository;
    @Mock private InterviewRepository interviewRepository;
    @Mock private InterviewEvaluationRepository interviewEvaluationRepository;
    @Mock private JobOfferRepository jobOfferRepository;
    @Mock private RecruitmentAuditLogService recruitmentAuditLogService;

    @Mock private BillingAccountRepository billingAccountRepository;
    @Mock private EntitlementEvaluationService entitlementEvaluationService;
    @Mock private UsageMeteringService usageMeteringService;
    @Mock private UsageRecordRepository usageRecordRepository;

    @Mock private ObjectProvider<BillingAccountRepository> billingAccountRepositoryProvider;
    @Mock private ObjectProvider<EntitlementEvaluationService> entitlementEvaluationServiceProvider;
    @Mock private ObjectProvider<UsageMeteringService> usageMeteringServiceProvider;
    @Mock private ObjectProvider<UsageRecordRepository> usageRecordRepositoryProvider;

    private RecruitmentAdvancedAnalyticsServiceImpl analyticsService;

    private final Long companyId = 42L;
    private final Long billingAccountId = 1042L;
    private BillingAccountEntity billingAccount;

    @BeforeEach
    void setUp() {
        when(billingAccountRepositoryProvider.getIfAvailable()).thenReturn(billingAccountRepository);
        when(entitlementEvaluationServiceProvider.getIfAvailable()).thenReturn(entitlementEvaluationService);
        when(usageMeteringServiceProvider.getIfAvailable()).thenReturn(usageMeteringService);
        when(usageRecordRepositoryProvider.getIfAvailable()).thenReturn(usageRecordRepository);

        billingAccount = new BillingAccountEntity();
        billingAccount.setId(billingAccountId);
        billingAccount.setCompanyId(companyId);

        when(billingAccountRepository.findByCompanyId(companyId)).thenReturn(Optional.of(billingAccount));

        analyticsService = new RecruitmentAdvancedAnalyticsServiceImpl(
                dailyMetricRepository,
                jobApplicationRepository,
                interviewRepository,
                interviewEvaluationRepository,
                jobOfferRepository,
                recruitmentAuditLogService,
                null,
                null,
                billingAccountRepositoryProvider,
                entitlementEvaluationServiceProvider,
                usageMeteringServiceProvider,
                usageRecordRepositoryProvider
        );
    }

    @Nested
    @DisplayName("1. Recruitment Funnel & Conversion Calculations")
    class FunnelAndConversionCalculations {

        @Test
        @DisplayName("Funnel metrics calculate accurate conversion rates across stages")
        void testFunnelConversionRates() {
            when(entitlementEvaluationService.hasCapability(billingAccountId, "analytics.reporting.standard"))
                    .thenReturn(true);

            LocalDateTime now = LocalDateTime.now();
            List<JobApplication> applications = new ArrayList<>();
            // 10 Applied: 2 APPLIED, 4 SCREENING, 2 INTERVIEW, 1 OFFER, 1 HIRED
            for (long i = 1; i <= 10; i++) {
                JobApplication app = new JobApplication();
                app.setId(i);
                app.setCompanyId(companyId);
                app.setJobId(100L);
                app.setStatus(i <= 2 ? ApplicationStatus.APPLIED :
                              i <= 6 ? ApplicationStatus.SCREENING :
                              i <= 8 ? ApplicationStatus.INTERVIEW :
                              i == 9 ? ApplicationStatus.OFFER : ApplicationStatus.HIRED);
                app.setCreatedAt(now.minusDays(10));
                app.setUpdatedAt(now.minusDays(2));
                applications.add(app);
            }

            when(jobApplicationRepository.findByCompanyIdAndCreatedAtBetween(eq(companyId), any(), any()))
                    .thenReturn(applications);
            when(jobApplicationRepository.summarizeFunnel(eq(companyId), isNull(), any(), any()))
                    .thenReturn(new Object[]{10L, 10L, 0.0, 0.0});
            when(jobApplicationRepository.countFunnelStages(eq(companyId), isNull(), any(), any()))
                    .thenReturn(List.of(new Object[]{"APPLIED", 2L}, new Object[]{"SCREENING", 4L},
                            new Object[]{"INTERVIEW", 2L}, new Object[]{"OFFER", 1L},
                            new Object[]{"HIRED", 1L}));

            RecruitmentFunnelAnalyticsDto funnel = analyticsService.getFunnelAnalytics(
                    companyId, LocalDate.now().minusDays(30), LocalDate.now(), null
            );

            assertThat(funnel).isNotNull();
            assertThat(funnel.getTotalApplications()).isEqualTo(10);
            assertThat(funnel.getHistoricalStageEntries().get("SCREENED")).isEqualTo(8); // SCREENING(4) + INTERVIEW(2) + OFFER(1) + HIRED(1)
            assertThat(funnel.getHistoricalStageEntries().get("INTERVIEWED")).isEqualTo(4); // INTERVIEW(2) + OFFER(1) + HIRED(1)
            assertThat(funnel.getHistoricalStageEntries().get("OFFERED")).isEqualTo(2); // OFFER(1) + HIRED(1)
            assertThat(funnel.getHistoricalStageEntries().get("HIRED")).isEqualTo(1); // HIRED(1)

            // Conversions
            assertThat(funnel.getApplicationToScreeningRate()).isEqualTo(80.0);
            assertThat(funnel.getScreeningToInterviewRate()).isEqualTo(50.0);
            assertThat(funnel.getInterviewToOfferRate()).isEqualTo(50.0);
            assertThat(funnel.getOfferToHireRate()).isEqualTo(50.0);
            assertThat(funnel.getOverallHireConversionRate()).isEqualTo(10.0);
            assertThat(funnel.getDropOffRate()).isEqualTo(0.0);
        }

        @Test
        @DisplayName("Zero candidate pool does not throw ArithmeticException and returns zeros safely")
        void testZeroCandidateSafety() {
            when(entitlementEvaluationService.hasCapability(billingAccountId, "analytics.reporting.standard"))
                    .thenReturn(true);

            when(jobApplicationRepository.findByCompanyIdAndCreatedAtBetween(eq(companyId), any(), any()))
                    .thenReturn(Collections.emptyList());
            when(jobApplicationRepository.findByCompanyId(eq(companyId), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(Collections.emptyList()));

            RecruitmentFunnelAnalyticsDto funnel = analyticsService.getFunnelAnalytics(
                    companyId, LocalDate.now().minusDays(7), LocalDate.now(), null
            );

            assertThat(funnel).isNotNull();
            assertThat(funnel.getTotalApplications()).isEqualTo(0);
            assertThat(funnel.getApplicationToScreeningRate()).isEqualTo(0.0);
            assertThat(funnel.getScreeningToInterviewRate()).isEqualTo(0.0);
            assertThat(funnel.getInterviewToOfferRate()).isEqualTo(0.0);
            assertThat(funnel.getOfferToHireRate()).isEqualTo(0.0);
            assertThat(funnel.getOverallHireConversionRate()).isEqualTo(0.0);
            assertThat(funnel.getDropOffRate()).isEqualTo(0.0);
        }
    }

    @Nested
    @DisplayName("2. Time-to-Hire SLA & Percentiles Calculation")
    class DurationAndSlaMetrics {

        @Test
        @DisplayName("Duration percentiles handle missing or null dates safely")
        void testDurationPercentilesWithNullDates() {
            when(entitlementEvaluationService.hasCapability(billingAccountId, "analytics.recruitment.time_metrics"))
                    .thenReturn(true);

            LocalDateTime base = LocalDateTime.now().minusDays(20);
            List<JobApplication> apps = new ArrayList<>();

            // App with null updatedAt
            JobApplication appNullUpdate = new JobApplication();
            appNullUpdate.setId(1L);
            appNullUpdate.setCompanyId(companyId);
            appNullUpdate.setStatus(ApplicationStatus.HIRED);
            appNullUpdate.setCreatedAt(base);
            appNullUpdate.setUpdatedAt(null);
            apps.add(appNullUpdate);

            // Apps with valid durations: 10, 20, 30 days
            for (int days : List.of(10, 20, 30)) {
                JobApplication app = new JobApplication();
                app.setId((long) (days + 10));
                app.setCompanyId(companyId);
                app.setStatus(ApplicationStatus.HIRED);
                app.setCreatedAt(base);
                app.setUpdatedAt(base.plusDays(days));
                apps.add(app);
            }

            when(jobApplicationRepository.findByCompanyIdAndCreatedAtBetween(eq(companyId), any(), any()))
                    .thenReturn(apps);
            when(interviewRepository.findByCompanyId(eq(companyId)))
                    .thenReturn(Collections.emptyList());
            when(jobOfferRepository.findByCompanyId(eq(companyId)))
                    .thenReturn(Collections.emptyList());

            RecruitmentDurationMetricsDto metrics = analyticsService.getDurationMetrics(
                    companyId, LocalDate.now().minusDays(30), LocalDate.now()
            );

            assertThat(metrics).isNotNull();
            assertThat(metrics.getTimeToHireDays()).isNotNull();
            assertThat(metrics.getTimeToHireDays().getMedian()).isGreaterThan(0.0);
            assertThat(metrics.getTimeToHireDays().getP75()).isGreaterThanOrEqualTo(metrics.getTimeToHireDays().getMedian());
            assertThat(metrics.getTimeToHireDays().getP90()).isGreaterThanOrEqualTo(metrics.getTimeToHireDays().getP75());
        }
    }

    @Nested
    @DisplayName("3. Recruiter Operational Workload & Overdue SLA")
    class OperationalWorkloadAndSla {

        @Test
        @DisplayName("Detects unreviewed applications, overdue evaluations, and stale offers")
        void testOperationalWorkloadDetection() {
            when(entitlementEvaluationService.hasCapability(billingAccountId, "analytics.recruitment.team_performance"))
                    .thenReturn(true);

            LocalDateTime now = LocalDateTime.now();

            // Unreviewed application (> 48h ago)
            JobApplication oldApplied = new JobApplication();
            oldApplied.setId(101L);
            oldApplied.setCompanyId(companyId);
            oldApplied.setStatus(ApplicationStatus.APPLIED);
            oldApplied.setCreatedAt(now.minusHours(72));

            when(jobApplicationRepository.findByCompanyId(eq(companyId), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(oldApplied)));

            // Overdue evaluation (> 24h since scheduledAt of completed interview with no evaluation)
            Interview completedInterview = new Interview();
            completedInterview.setId(201L);
            completedInterview.setCompanyId(companyId);
            completedInterview.setStatus(InterviewStatus.COMPLETED);
            completedInterview.setRound(InterviewRound.TECHNICAL);
            completedInterview.setScheduledAt(now.minusHours(48));

            when(interviewRepository.findByCompanyId(eq(companyId)))
                    .thenReturn(List.of(completedInterview));
            when(interviewEvaluationRepository.findByInterviewIdIn(anyList()))
                    .thenReturn(Collections.emptyList());

            // Stale offer (> 7 days in EXTENDED status)
            JobOffer staleOffer = new JobOffer();
            staleOffer.setId(301L);
            staleOffer.setCompanyId(companyId);
            staleOffer.setStatus(OfferStatus.EXTENDED);
            staleOffer.setCreatedAt(now.minusDays(10));

            when(jobOfferRepository.findByCompanyId(companyId)).thenReturn(List.of(staleOffer));
            when(jobApplicationRepository.summarizeOperationalAging(eq(companyId), any()))
                    .thenReturn(new Object[]{1L, 1L, 0L, 0L, 0L});
            when(jobOfferRepository.countByCompanyIdAndStatusAndCreatedAtBefore(
                    eq(companyId), eq(OfferStatus.EXTENDED), any())).thenReturn(1L);
            when(interviewRepository.countOverdueUnevaluatedByCompany(
                    eq(companyId), eq(InterviewStatus.COMPLETED), any())).thenReturn(1L);
            when(jobApplicationRepository.summarizeRecruiterWorkloads(companyId)).thenReturn(List.of());

            RecruiterOperationalAnalyticsDto ops = analyticsService.getOperationalAnalytics(companyId);

            assertThat(ops).isNotNull();
            assertThat(ops.getUnreviewedApplicationsCount()).isEqualTo(1);
            assertThat(ops.getOverdueInterviewEvaluationsCount()).isEqualTo(1);
            assertThat(ops.getStaleOffersCount()).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("4. Formula Injection Sanitization in CSV Export")
    class FormulaInjectionSanitization {

        @Test
        @DisplayName("Formula prefixes (=, +, -, @) are sanitized with leading single quote")
        void testSanitizeForCsv() {
            com.hyrrapp.modules.analytics.service.impl.AnalyticsExportServiceImpl exportService =
                    new com.hyrrapp.modules.analytics.service.impl.AnalyticsExportServiceImpl(null, null, null, null);

            assertThat(exportService.sanitizeForCsv("=SUM(A1:A10)")).isEqualTo("'=SUM(A1:A10)");
            assertThat(exportService.sanitizeForCsv("+12345")).isEqualTo("'+12345");
            assertThat(exportService.sanitizeForCsv("-cmd|' /C calc'!A0")).isEqualTo("'-cmd|' /C calc'!A0");
            assertThat(exportService.sanitizeForCsv("@SUM(B1:B5)")).isEqualTo("'@SUM(B1:B5)");
            assertThat(exportService.sanitizeForCsv("  =2+2")).isEqualTo("'  =2+2");
            assertThat(exportService.sanitizeForCsv("Normal Text")).isEqualTo("Normal Text");
            assertThat(exportService.sanitizeForCsv("Text with \"quotes\"")).isEqualTo("Text with \"\"quotes\"\"");
        }
    }

    @Nested
    @DisplayName("5. Subscription Entitlement Enforcement")
    class SubscriptionEntitlementEnforcement {

        @Test
        @DisplayName("Plan 8 (Starter): Advanced funnel by jobId is blocked with FeatureNotEntitledException")
        void testStarterPlanBlocksAdvancedFunnel() {
            when(entitlementEvaluationService.hasCapability(billingAccountId, "analytics.recruitment.advanced_funnel"))
                    .thenReturn(false);

            assertThatThrownBy(() -> analyticsService.getFunnelAnalytics(
                    companyId, LocalDate.now().minusDays(30), LocalDate.now(), 100L
            ))
            .isInstanceOf(FeatureNotEntitledException.class)
            .hasMessageContaining("analytics.recruitment.advanced_funnel");
        }

        @Test
        @DisplayName("Plan 8 (Starter): Time metrics are blocked with FeatureNotEntitledException")
        void testStarterPlanBlocksTimeMetrics() {
            when(entitlementEvaluationService.hasCapability(billingAccountId, "analytics.recruitment.time_metrics"))
                    .thenReturn(false);

            assertThatThrownBy(() -> analyticsService.getDurationMetrics(
                    companyId, LocalDate.now().minusDays(30), LocalDate.now()
            ))
            .isInstanceOf(FeatureNotEntitledException.class)
            .hasMessageContaining("analytics.recruitment.time_metrics");
        }

        @Test
        @DisplayName("Plan 8 (Starter): Team performance is blocked with FeatureNotEntitledException")
        void testStarterPlanBlocksTeamPerformance() {
            when(entitlementEvaluationService.hasCapability(billingAccountId, "analytics.recruitment.team_performance"))
                    .thenReturn(false);

            assertThatThrownBy(() -> analyticsService.getOperationalAnalytics(companyId))
                    .isInstanceOf(FeatureNotEntitledException.class)
                    .hasMessageContaining("analytics.recruitment.team_performance");
        }

        @Test
        @DisplayName("Plan 8 (Starter): CSV Export is blocked with FeatureNotEntitledException")
        void testStarterPlanBlocksCsvExport() {
            when(entitlementEvaluationService.hasCapability(billingAccountId, "analytics.recruitment.export"))
                    .thenReturn(false);

            assertThatThrownBy(() -> analyticsService.exportAnalyticsCsv(
                    companyId, "funnel", LocalDate.now().minusDays(7), LocalDate.now(), 1L, "admin@company.com"
            ))
            .isInstanceOf(FeatureNotEntitledException.class)
            .hasMessageContaining("analytics.recruitment.export");
        }

        @Test
        @DisplayName("Plan 9 (Enterprise): All features are accessible when entitled")
        void testEnterprisePlanAllowsAllFeatures() {
            when(entitlementEvaluationService.hasCapability(eq(billingAccountId), anyString()))
                    .thenReturn(true);
            when(entitlementEvaluationService.getNumericLimit(billingAccountId, "analytics.recruitment.monthly_export_limit"))
                    .thenReturn(999999L);
            when(jobApplicationRepository.findByCompanyIdAndCreatedAtBetween(eq(companyId), any(), any()))
                    .thenReturn(Collections.emptyList());
            when(jobApplicationRepository.findByCompanyId(eq(companyId), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(Collections.emptyList()));
            when(interviewRepository.findByCompanyId(eq(companyId)))
                    .thenReturn(Collections.emptyList());
            when(jobOfferRepository.findByCompanyId(eq(companyId)))
                    .thenReturn(Collections.emptyList());
            when(dailyMetricRepository.findByCompanyIdAndMetricDateBetweenOrderByMetricDateAsc(eq(companyId), any(), any()))
                    .thenReturn(Collections.emptyList());

            // 1. Funnel
            RecruitmentFunnelAnalyticsDto funnel = analyticsService.getFunnelAnalytics(
                    companyId, LocalDate.now().minusDays(7), LocalDate.now(), 50L
            );
            assertThat(funnel).isNotNull();

            // 2. Durations
            RecruitmentDurationMetricsDto durations = analyticsService.getDurationMetrics(
                    companyId, LocalDate.now().minusDays(7), LocalDate.now()
            );
            assertThat(durations).isNotNull();

            // 3. Operational
            RecruiterOperationalAnalyticsDto ops = analyticsService.getOperationalAnalytics(companyId);
            assertThat(ops).isNotNull();

            // 4. Export
            byte[] csv = analyticsService.exportAnalyticsCsv(
                    companyId, "funnel", LocalDate.now().minusDays(7), LocalDate.now(), 1L, "admin@company.com"
            );
            assertThat(csv).isNotEmpty();
        }
    }

    @Nested
    @DisplayName("6. Export Quota & Metering Enforcement")
    class ExportQuotaAndMetering {

        @Test
        @DisplayName("Exceeding monthly export limit throws QuotaExceededException")
        void testExportQuotaExceededThrowsException() {
            when(entitlementEvaluationService.hasCapability(billingAccountId, "analytics.recruitment.export"))
                    .thenReturn(true);
            when(entitlementEvaluationService.getNumericLimit(billingAccountId, "analytics.recruitment.monthly_export_limit"))
                    .thenReturn(10L);

            // Current usage is 10 (limit reached)
            when(usageRecordRepository.sumQuantityForPeriod(
                    eq(billingAccountId),
                    eq("company.analytics.reports_exported"),
                    any(LocalDateTime.class),
                    any(LocalDateTime.class),
                    eq(UsageRecordStatus.RECORDED)
            )).thenReturn(BigDecimal.valueOf(10));

            assertThatThrownBy(() -> analyticsService.exportAnalyticsCsv(
                    companyId, "funnel", LocalDate.now().minusDays(7), LocalDate.now(), 1L, "admin@company.com"
            ))
            .isInstanceOf(QuotaExceededException.class)
            .hasMessageContaining("company.analytics.reports_exported");

            verify(usageMeteringService, never()).recordUsage(any());
        }

        @Test
        @DisplayName("Valid export within quota records usage atomically")
        void testValidExportRecordsUsage() {
            when(entitlementEvaluationService.hasCapability(billingAccountId, "analytics.recruitment.export"))
                    .thenReturn(true);
            when(entitlementEvaluationService.hasCapability(billingAccountId, "analytics.reporting.standard"))
                    .thenReturn(true);
            when(entitlementEvaluationService.getNumericLimit(billingAccountId, "analytics.recruitment.monthly_export_limit"))
                    .thenReturn(50L);

            // Current usage is 5 (well under limit)
            when(usageRecordRepository.sumQuantityForPeriod(
                    eq(billingAccountId),
                    eq("company.analytics.reports_exported"),
                    any(LocalDateTime.class),
                    any(LocalDateTime.class),
                    eq(UsageRecordStatus.RECORDED)
            )).thenReturn(BigDecimal.valueOf(5));

            when(dailyMetricRepository.findByCompanyIdAndMetricDateBetweenOrderByMetricDateAsc(eq(companyId), any(), any()))
                    .thenReturn(Collections.emptyList());

            byte[] csv = analyticsService.exportAnalyticsCsv(
                    companyId, "funnel", LocalDate.now().minusDays(7), LocalDate.now(), 99L, "recruiter@company.com"
            );

            assertThat(csv).isNotEmpty();

            ArgumentCaptor<RecordUsageRequest> requestCaptor = ArgumentCaptor.forClass(RecordUsageRequest.class);
            verify(usageMeteringService, times(1)).recordUsage(requestCaptor.capture());

            RecordUsageRequest captured = requestCaptor.getValue();
            assertThat(captured.getBillingAccountId()).isEqualTo(billingAccountId);
            assertThat(captured.getMetricKey()).isEqualTo("company.analytics.reports_exported");
            assertThat(captured.getQuantity()).isEqualTo(BigDecimal.ONE);
            assertThat(captured.getMetadataJson()).contains("\"companyId\":42");
            assertThat(captured.getMetadataJson()).contains("\"actorId\":99");
            assertThat(captured.getMetadataJson()).contains("\"reportType\":\"FUNNEL\"");
        }
    }
}
