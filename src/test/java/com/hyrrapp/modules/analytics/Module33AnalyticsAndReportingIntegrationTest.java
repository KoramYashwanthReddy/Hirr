package com.hyrrapp.modules.analytics;

import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.analytics.controller.CanonicalAnalyticsController;
import com.hyrrapp.modules.analytics.dto.*;
import com.hyrrapp.modules.analytics.service.AnalyticsExportService;
import com.hyrrapp.modules.analytics.service.RecruitmentAnalyticsService;
import com.hyrrapp.modules.analytics.service.impl.AnalyticsExportServiceImpl;
import com.hyrrapp.modules.analytics.service.impl.RecruitmentAnalyticsServiceImpl;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.metering.UsageAggregationService;
import com.hyrrapp.modules.billing.metering.UsageMeteringService;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class Module33AnalyticsAndReportingIntegrationTest {

    private JobPostingRepository jobPostingRepository;
    private JobApplicationRepository jobApplicationRepository;
    private InterviewRepository interviewRepository;
    private UserRepository userRepository;
    private CompanyRepository companyRepository;
    private SubscriptionRepository subscriptionRepository;
    private SubscriptionPlanRepository subscriptionPlanRepository;
    private PaymentTransactionRepository paymentTransactionRepository;
    private UsageAggregationService usageAggregationService;
    private UsageMeteringService usageMeteringService;
    private SuperAdminAuditLogService superAdminAuditLogService;
    private CompanyMemberRepository companyMemberRepository;

    private RecruitmentAnalyticsService recruitmentAnalyticsService;
    private AnalyticsExportService analyticsExportService;
    private CanonicalAnalyticsController analyticsController;

    private final Long TEST_COMPANY_ID = 100L;
    private final Long TEST_USER_ID = 500L;

    @BeforeEach
    void setUp() {
        jobPostingRepository = mock(JobPostingRepository.class);
        jobApplicationRepository = mock(JobApplicationRepository.class);
        interviewRepository = mock(InterviewRepository.class);
        userRepository = mock(UserRepository.class);
        companyRepository = mock(CompanyRepository.class);
        subscriptionRepository = mock(SubscriptionRepository.class);
        subscriptionPlanRepository = mock(SubscriptionPlanRepository.class);
        paymentTransactionRepository = mock(PaymentTransactionRepository.class);
        usageAggregationService = mock(UsageAggregationService.class);
        usageMeteringService = mock(UsageMeteringService.class);
        superAdminAuditLogService = mock(SuperAdminAuditLogService.class);
        companyMemberRepository = mock(CompanyMemberRepository.class);

        recruitmentAnalyticsService = new RecruitmentAnalyticsServiceImpl(
                jobPostingRepository,
                jobApplicationRepository,
                interviewRepository,
                userRepository,
                companyRepository,
                subscriptionRepository,
                subscriptionPlanRepository,
                paymentTransactionRepository,
                usageAggregationService,
                usageMeteringService
        );

        analyticsExportService = new AnalyticsExportServiceImpl(
                jobApplicationRepository,
                jobPostingRepository,
                recruitmentAnalyticsService,
                superAdminAuditLogService
        );

        analyticsController = new CanonicalAnalyticsController(
                recruitmentAnalyticsService,
                analyticsExportService,
                userRepository,
                companyMemberRepository
        );

        // Setup tenant context
        TenantContextHolder.setContext(TenantContextDescriptor.builder()
                .tenantId(TEST_COMPANY_ID)
                .tenantName("Acme Recruitment Corp")
                .globalAdmin(false)
                .build());
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    @Test
    void testRecruitmentOverviewCalculationWithRealCounts() {
        // Arrange
        when(jobPostingRepository.countByCompanyId(TEST_COMPANY_ID)).thenReturn(10L);
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(TEST_COMPANY_ID, "ACTIVE")).thenReturn(6L);
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(TEST_COMPANY_ID, "DRAFT")).thenReturn(2L);
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(TEST_COMPANY_ID, "CLOSED")).thenReturn(2L);

        when(jobApplicationRepository.countByCompanyId(TEST_COMPANY_ID)).thenReturn(20L);
        when(jobApplicationRepository.countByCompanyIdAndStatus(TEST_COMPANY_ID, ApplicationStatus.APPLIED)).thenReturn(8L);
        when(jobApplicationRepository.countByCompanyIdAndStatus(TEST_COMPANY_ID, ApplicationStatus.SCREENING)).thenReturn(4L);
        when(jobApplicationRepository.countByCompanyIdAndStatus(TEST_COMPANY_ID, ApplicationStatus.INTERVIEW)).thenReturn(4L);
        when(jobApplicationRepository.countByCompanyIdAndStatus(TEST_COMPANY_ID, ApplicationStatus.OFFER)).thenReturn(2L);
        when(jobApplicationRepository.countByCompanyIdAndStatus(TEST_COMPANY_ID, ApplicationStatus.HIRED)).thenReturn(2L);
        when(jobApplicationRepository.countByCompanyIdAndStatus(TEST_COMPANY_ID, ApplicationStatus.REJECTED)).thenReturn(0L);
        when(jobApplicationRepository.countByCompanyIdAndStatus(TEST_COMPANY_ID, ApplicationStatus.WITHDRAWN)).thenReturn(0L);

        when(interviewRepository.countByCompanyId(TEST_COMPANY_ID)).thenReturn(6L);
        when(interviewRepository.countByCompanyIdAndStatus(TEST_COMPANY_ID, InterviewStatus.COMPLETED)).thenReturn(4L);

        when(jobApplicationRepository.findByCompanyId(TEST_COMPANY_ID)).thenReturn(Collections.emptyList());

        // Act
        RecruitmentOverviewMetricsDto overview = recruitmentAnalyticsService.getRecruitmentOverview(
                TEST_COMPANY_ID, "30d", null, null
        );

        // Assert
        assertNotNull(overview);
        assertEquals(10L, overview.getTotalJobs());
        assertEquals(6L, overview.getActiveJobs());
        assertEquals(20L, overview.getTotalApplications());
        assertEquals(6L, overview.getInterviewCount());
        assertEquals(4L, overview.getCompletedInterviewsCount());
        assertEquals(2L, overview.getOfferCount());
        assertEquals(2L, overview.getHiredCount());

        // Rates:
        // App to interview: 6 / 20 = 30.00%
        assertEquals(new BigDecimal("30.00"), overview.getApplicationToInterviewRate());
        // Interview to offer: 2 / 6 = 33.33%
        assertEquals(new BigDecimal("33.33"), overview.getInterviewToOfferRate());
        // Offer to hire: 2 / 2 = 100.00%
        assertEquals(new BigDecimal("100.00"), overview.getOfferAcceptanceRate());
        // Overall conversion: 2 / 20 = 10.00%
        assertEquals(new BigDecimal("10.00"), overview.getOverallConversionRate());
    }

    @Test
    void testZeroDenominatorSafeguards() {
        // Arrange: All repository counts return 0
        when(jobPostingRepository.countByCompanyId(TEST_COMPANY_ID)).thenReturn(0L);
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(anyLong(), anyString())).thenReturn(0L);
        when(jobApplicationRepository.countByCompanyId(TEST_COMPANY_ID)).thenReturn(0L);
        when(jobApplicationRepository.countByCompanyIdAndStatus(anyLong(), any())).thenReturn(0L);
        when(interviewRepository.countByCompanyId(TEST_COMPANY_ID)).thenReturn(0L);
        when(interviewRepository.countByCompanyIdAndStatus(anyLong(), any())).thenReturn(0L);
        when(jobApplicationRepository.findByCompanyId(TEST_COMPANY_ID)).thenReturn(Collections.emptyList());

        // Act
        RecruitmentOverviewMetricsDto overview = recruitmentAnalyticsService.getRecruitmentOverview(
                TEST_COMPANY_ID, "30d", null, null
        );

        // Assert: Defends against ArithmeticException / division by zero
        assertNotNull(overview);
        assertEquals(0L, overview.getTotalJobs());
        assertEquals(0L, overview.getTotalApplications());
        assertEquals(new BigDecimal("0.00"), overview.getApplicationToInterviewRate());
        assertEquals(new BigDecimal("0.00"), overview.getInterviewToOfferRate());
        assertEquals(new BigDecimal("0.00"), overview.getOfferAcceptanceRate());
        assertEquals(new BigDecimal("0.00"), overview.getOverallConversionRate());
        assertEquals(0.0, overview.getAverageTimeToInterviewDays());
        assertEquals(0.0, overview.getAverageTimeToHireDays());
    }

    @Test
    void testCsvFormulaInjectionSanitization() {
        // Assert formula prefixes are neutralized with a leading single-quote
        assertEquals("'=SUM(A1:A10)", analyticsExportService.sanitizeForCsv("=SUM(A1:A10)"));
        assertEquals("'+cmd|' /C calc'!A0", analyticsExportService.sanitizeForCsv("+cmd|' /C calc'!A0"));
        assertEquals("'-2+3*4", analyticsExportService.sanitizeForCsv("-2+3*4"));
        assertEquals("'@SUM(1,2)", analyticsExportService.sanitizeForCsv("@SUM(1,2)"));
        assertEquals("'\tcalc", analyticsExportService.sanitizeForCsv("\tcalc"));
        assertEquals("'\rcalc", analyticsExportService.sanitizeForCsv("\rcalc"));

        // Benign text should remain unmodified
        assertEquals("Senior Java Engineer", analyticsExportService.sanitizeForCsv("Senior Java Engineer"));
        assertEquals("Acme Corporation", analyticsExportService.sanitizeForCsv("Acme Corporation"));
    }

    @Test
    void testCsvExportAuditLogging() {
        // Arrange
        JobApplication testApp = JobApplication.builder()
                .id(1L)
                .jobTitle("Senior Architect")
                .companyName("Acme")
                .status(ApplicationStatus.APPLIED)
                .appliedDate(LocalDate.now())
                .createdAt(LocalDateTime.now())
                .build();
        when(jobApplicationRepository.findByCompanyIdAndCreatedAtBetween(anyLong(), any(), any()))
                .thenReturn(List.of(testApp));

        // Act
        byte[] csvBytes = analyticsExportService.exportApplicationsCsv(
                TEST_COMPANY_ID, null, LocalDate.now().minusDays(10), LocalDate.now(), 99L, "recruiter@acme.com"
        );

        // Assert
        assertNotNull(csvBytes);
        String csvContent = new String(csvBytes, StandardCharsets.UTF_8);
        assertTrue(csvContent.contains("Senior Architect"));
        assertTrue(csvContent.contains("Acme"));

        // Verify audit log service was called
        verify(superAdminAuditLogService, times(1)).logAction(
                eq(99L), eq("recruiter@acme.com"), isNull(), isNull(),
                eq("EXPORT_ANALYTICS_REPORT"), contains("APPLICATIONS_CSV"),
                eq("ANALYTICS_REPORT"), any(), eq("SUCCESS"), eq(TEST_COMPANY_ID), anyString()
        );
    }

    @Test
    void testCompanyTenantIsolationEnforcement() {
        // Active tenant is TEST_COMPANY_ID (100L).
        // Attempting to query company 200L must be rejected.
        UserPrincipal recruiter = UserPrincipal.builder()
                .id(TEST_USER_ID)
                .email("recruiter@acme.com")
                .role(Role.COMPANY_ADMIN)
                .build();

        assertThrows(AccessDeniedException.class, () ->
                analyticsController.getCompanyDashboard(200L, "30d", null, null, recruiter)
        );
    }

    @Test
    void testCandidatePrivacySummary() {
        // Arrange
        when(jobApplicationRepository.countByUserId(TEST_USER_ID)).thenReturn(5L);
        when(jobApplicationRepository.countByUserIdAndStatus(TEST_USER_ID, ApplicationStatus.APPLIED)).thenReturn(2L);
        when(jobApplicationRepository.countByUserIdAndStatus(TEST_USER_ID, ApplicationStatus.INTERVIEW)).thenReturn(1L);
        when(jobApplicationRepository.countByUserIdAndStatus(TEST_USER_ID, ApplicationStatus.OFFER)).thenReturn(1L);
        when(jobApplicationRepository.countByUserIdAndStatus(TEST_USER_ID, ApplicationStatus.REJECTED)).thenReturn(1L);
        when(interviewRepository.countByApplicationUserId(TEST_USER_ID)).thenReturn(1L);
        when(interviewRepository.countByApplicationUserIdAndStatus(TEST_USER_ID, InterviewStatus.COMPLETED)).thenReturn(1L);

        when(interviewRepository.findUpcomingInterviews(eq(TEST_USER_ID), anyCollection(), any(), any()))
                .thenReturn(Collections.emptyList());

        // Act
        CandidateActivitySummaryDto summary = recruitmentAnalyticsService.getCandidateActivitySummary(TEST_USER_ID);

        // Assert
        assertNotNull(summary);
        assertEquals(TEST_USER_ID, summary.getCandidateId());
        assertEquals(5L, summary.getTotalApplicationsSubmitted());
        assertEquals(1L, summary.getOffersReceived());
        assertEquals(1L, summary.getRejectionsReceived());
    }

    @Test
    void testPlatformOverviewZeroStateNoSimulatedFallbacks() {
        // When all repositories are completely empty, verify counts are 0 and NOT 1248/342
        when(userRepository.count()).thenReturn(0L);
        when(userRepository.countByActive(true)).thenReturn(0L);
        when(userRepository.countByRole(any())).thenReturn(0L);
        when(companyRepository.count()).thenReturn(0L);
        when(companyRepository.countByVerification(anyString())).thenReturn(0L);
        when(companyRepository.countPendingVerification()).thenReturn(0L);
        when(jobPostingRepository.count()).thenReturn(0L);
        when(jobPostingRepository.countByStatus(anyString())).thenReturn(0L);
        when(jobApplicationRepository.count()).thenReturn(0L);
        when(interviewRepository.count()).thenReturn(0L);
        when(paymentTransactionRepository.calculateGrossRevenueBetween(any(), any())).thenReturn(BigDecimal.ZERO);
        when(paymentTransactionRepository.calculateTotalRevenue()).thenReturn(BigDecimal.ZERO);
        when(subscriptionRepository.countActiveSubscriptionsByPlan()).thenReturn(Collections.emptyList());

        PlatformOverviewAnalyticsDto platform = recruitmentAnalyticsService.getPlatformOverview("30d", null, null);

        assertNotNull(platform);
        assertEquals(0L, platform.getTotalUsers());
        assertEquals(0L, platform.getActiveUsers());
        assertEquals(0L, platform.getTotalCompanies());
        assertEquals(0L, platform.getTotalJobs());
        assertEquals(0L, platform.getTotalApplications());
        assertEquals(0L, platform.getTotalInterviews());
        assertEquals(BigDecimal.ZERO, platform.getTotalSettledRevenueInr());
    }

    @Test
    void testCompanyUsageMetricsCalculation() {
        // Arrange: 3 active jobs posted
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(TEST_COMPANY_ID, "ACTIVE")).thenReturn(3L);
        when(jobApplicationRepository.countByCompanyId(TEST_COMPANY_ID)).thenReturn(15L);
        when(interviewRepository.countByCompanyId(TEST_COMPANY_ID)).thenReturn(5L);

        // Company has Free plan with quota of 5 active jobs
        SubscriptionEntity subscription = SubscriptionEntity.builder()
                .id(1L)
                .companyId(TEST_COMPANY_ID)
                .billingAccountId(88L)
                .planId(10L)
                .status(SubscriptionStatus.ACTIVE)
                .build();
        SubscriptionPlanEntity freePlan = SubscriptionPlanEntity.builder()
                .id(10L)
                .code("COMPANY_FREE")
                .name("Free Organization")
                .price(new BigDecimal("1.00"))
                .build();

        when(subscriptionRepository.findByCompanyIdAndStatus(TEST_COMPANY_ID, SubscriptionStatus.ACTIVE))
                .thenReturn(Optional.of(subscription));
        when(subscriptionPlanRepository.findById(10L)).thenReturn(Optional.of(freePlan));

        // Act
        CompanyUsageMetricsDto usage = recruitmentAnalyticsService.getCompanyUsageMetrics(TEST_COMPANY_ID);

        // Assert
        assertNotNull(usage);
        assertEquals(TEST_COMPANY_ID, usage.getCompanyId());
        assertEquals(88L, usage.getBillingAccountId());
        assertEquals("COMPANY_FREE", usage.getPlanCode());
        assertEquals(3L, usage.getActiveJobsCount());
        assertEquals(5L, usage.getActiveJobsLimit());
        assertEquals(2L, usage.getActiveJobsRemaining());
        assertEquals(new BigDecimal("60.00"), usage.getActiveJobsPercentageConsumed());
        assertEquals("MONTHLY", usage.getBillingInterval());
    }
}
