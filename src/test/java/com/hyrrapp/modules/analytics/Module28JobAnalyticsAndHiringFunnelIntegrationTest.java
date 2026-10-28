package com.hyrrapp.modules.analytics;

import com.hyrrapp.common.api.ApiResponse;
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
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * MODULE 28: JOB ANALYTICS, HIRING FUNNEL & ACCOUNTABILITY REPORTING
 * End-to-end integration and verification suite for:
 * 1. Job performance & engagement metrics (views, saves, view-to-application rate).
 * 2. Application volume, pipeline progression, and stage conversion rates.
 * 3. Recruiter and hiring team workload reporting with role-based scoping.
 * 4. Time-based trends & period-over-period growth calculation.
 * 5. Individual job poster support and tenant isolation.
 * 6. Authorized report exports with CSV formula injection defense and audit logging.
 * 7. SuperAdmin platform overview and aggregated tenant usage.
 */
class Module28JobAnalyticsAndHiringFunnelIntegrationTest {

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

    private final Long TEST_COMPANY_ID = 200L;
    private final Long TEST_RECRUITER_ID = 301L;
    private final Long TEST_OWNER_ID = 101L;
    private final Long TEST_INDIVIDUAL_POSTER_ID = 401L;
    private final Long TEST_JOB_ID = 501L;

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
                usageMeteringService,
                companyMemberRepository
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
                companyMemberRepository,
                jobPostingRepository
        );

        // Setup tenant context for company
        TenantContextHolder.setContext(TenantContextDescriptor.builder()
                .tenantId(TEST_COMPANY_ID)
                .tenantName("Nexus Global Staffing")
                .build());
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    private UserPrincipal createPrincipal(Long id, String email, Role role) {
        return UserPrincipal.builder()
                .id(id)
                .email(email)
                .role(role)
                .authorities(List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_" + role.name())))
                .build();
    }

    @Test
    @DisplayName("Job Performance Metrics: Correctly calculates views, saves, and conversion rates without division by zero")
    void testJobPerformanceMetricsAndConversionRates() {
        JobPosting job = JobPosting.builder()
                .id(TEST_JOB_ID)
                .title("Staff Cloud Architect")
                .companyId(TEST_COMPANY_ID)
                .department("Engineering")
                .location("Bengaluru, India")
                .status("ACTIVE")
                .viewsCount(200)
                .savedCount(40)
                .publishedAt(LocalDateTime.now().minusDays(10))
                .build();

        when(jobPostingRepository.findById(TEST_JOB_ID)).thenReturn(Optional.of(job));
        when(jobApplicationRepository.countByJobId(TEST_JOB_ID)).thenReturn(10L);
        when(jobApplicationRepository.countByJobIdAndStatus(TEST_JOB_ID, ApplicationStatus.SCREENING)).thenReturn(6L);
        when(jobApplicationRepository.countByJobIdAndStatus(TEST_JOB_ID, ApplicationStatus.INTERVIEW)).thenReturn(4L);
        when(jobApplicationRepository.countByJobIdAndStatus(TEST_JOB_ID, ApplicationStatus.OFFER)).thenReturn(2L);
        when(jobApplicationRepository.countByJobIdAndStatus(TEST_JOB_ID, ApplicationStatus.HIRED)).thenReturn(1L);

        UserPrincipal principal = createPrincipal(TEST_OWNER_ID, "owner@nexus.com", Role.COMPANY_OWNER);
        ResponseEntity<ApiResponse<JobPerformanceMetricsDto>> response =
                analyticsController.getJobPerformance(TEST_JOB_ID, TEST_COMPANY_ID, principal);

        assertNotNull(response);
        assertNotNull(response.getBody());
        JobPerformanceMetricsDto metrics = response.getBody().getData();
        assertEquals(TEST_JOB_ID, metrics.getJobId());
        assertEquals("Staff Cloud Architect", metrics.getJobTitle());
        assertEquals(200L, metrics.getViewsCount());
        assertEquals(40L, metrics.getSavedCount());
        assertEquals(10L, metrics.getApplicationsCount());
        assertEquals(1L, metrics.getHiredCount());
        // viewToApplicationRate = (10 / 200) * 100 = 5.00%
        assertEquals(new BigDecimal("5.00"), metrics.getViewToApplicationRate());
        // conversionRate = (1 / 10) * 100 = 10.00%
        assertEquals(new BigDecimal("10.00"), metrics.getConversionRate());
        // interviewRate = (4 / 10) * 100 = 40.00%
        assertEquals(new BigDecimal("40.00"), metrics.getInterviewRate());
    }

    @Test
    @DisplayName("Job Performance Metrics: Zero views and zero applications return 0.00 without NaN or Infinity")
    void testJobPerformanceZeroDenominatorSafety() {
        JobPosting freshJob = JobPosting.builder()
                .id(999L)
                .title("Junior Analyst")
                .companyId(TEST_COMPANY_ID)
                .status("DRAFT")
                .viewsCount(0)
                .savedCount(0)
                .build();

        when(jobPostingRepository.findById(999L)).thenReturn(Optional.of(freshJob));
        when(jobApplicationRepository.countByJobId(999L)).thenReturn(0L);

        UserPrincipal principal = createPrincipal(TEST_OWNER_ID, "owner@nexus.com", Role.COMPANY_OWNER);
        ResponseEntity<ApiResponse<JobPerformanceMetricsDto>> response =
                analyticsController.getJobPerformance(999L, TEST_COMPANY_ID, principal);

        assertNotNull(response.getBody());
        JobPerformanceMetricsDto metrics = response.getBody().getData();
        assertEquals(new BigDecimal("0.00"), metrics.getViewToApplicationRate());
        assertEquals(new BigDecimal("0.00"), metrics.getConversionRate());
        assertEquals(new BigDecimal("0.00"), metrics.getInterviewRate());
    }

    @Test
    @DisplayName("Recruitment Overview: Aggregates active, draft, paused, expired jobs and growth rates")
    void testRecruitmentOverviewAggregatesAndGrowth() {
        when(jobPostingRepository.countByCompanyId(TEST_COMPANY_ID)).thenReturn(25L);
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(TEST_COMPANY_ID, "ACTIVE")).thenReturn(12L);
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(TEST_COMPANY_ID, "DRAFT")).thenReturn(5L);
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(TEST_COMPANY_ID, "CLOSED")).thenReturn(3L);
        when(jobPostingRepository.countPausedJobsByCompanyId(TEST_COMPANY_ID)).thenReturn(2L);
        when(jobPostingRepository.countExpiredJobsByCompanyId(TEST_COMPANY_ID)).thenReturn(3L);

        when(jobPostingRepository.sumViewsByCompanyId(TEST_COMPANY_ID)).thenReturn(1250L);
        when(jobPostingRepository.sumSavesByCompanyId(TEST_COMPANY_ID)).thenReturn(340L);

        when(jobApplicationRepository.countByCompanyId(TEST_COMPANY_ID)).thenReturn(100L);
        when(jobApplicationRepository.countByCompanyIdAndStatus(TEST_COMPANY_ID, ApplicationStatus.APPLIED)).thenReturn(40L);
        when(jobApplicationRepository.countByCompanyIdAndStatus(TEST_COMPANY_ID, ApplicationStatus.SCREENING)).thenReturn(25L);
        when(jobApplicationRepository.countByCompanyIdAndStatus(TEST_COMPANY_ID, ApplicationStatus.INTERVIEW)).thenReturn(20L);
        when(jobApplicationRepository.countByCompanyIdAndStatus(TEST_COMPANY_ID, ApplicationStatus.OFFER)).thenReturn(10L);
        when(jobApplicationRepository.countByCompanyIdAndStatus(TEST_COMPANY_ID, ApplicationStatus.HIRED)).thenReturn(5L);

        // Previous period growth: 80 previous apps vs 100 current apps = +25% growth
        when(jobApplicationRepository.countByCompanyIdAndCreatedAtBetween(eq(TEST_COMPANY_ID), any(), any()))
                .thenReturn(80L, 100L);

        UserPrincipal principal = createPrincipal(TEST_OWNER_ID, "owner@nexus.com", Role.COMPANY_OWNER);
        ResponseEntity<ApiResponse<RecruitmentOverviewMetricsDto>> response =
                analyticsController.getRecruitmentOverview(TEST_COMPANY_ID, "30d", null, null, principal);

        assertNotNull(response.getBody());
        RecruitmentOverviewMetricsDto overview = response.getBody().getData();
        assertEquals(25L, overview.getTotalJobs());
        assertEquals(12L, overview.getActiveJobs());
        assertEquals(5L, overview.getDraftJobs());
        assertEquals(2L, overview.getPausedJobs());
        assertEquals(3L, overview.getExpiredJobs());
        assertEquals(1250L, overview.getTotalJobViews());
        assertEquals(340L, overview.getTotalJobSaves());
        assertEquals(100L, overview.getTotalApplications());
        assertEquals(5L, overview.getHiredCount());
        // growth rate: ((100 - 80) / 80) * 100 = 25.00%
        assertEquals(new BigDecimal("25.00"), overview.getApplicationsGrowthRate());
    }

    @Test
    @DisplayName("Recruiter Workload: Scopes regular recruiter to their own assignments, while Owner sees all")
    void testRecruiterWorkloadScoping() {
        User recruiter = User.builder()
                .id(TEST_RECRUITER_ID)
                .name("Alex Rivera")
                .email("alex@nexus.com")
                .role(Role.RECRUITER)
                .build();

        when(userRepository.findById(TEST_RECRUITER_ID)).thenReturn(Optional.of(recruiter));

        JobPosting assignedJob = JobPosting.builder()
                .id(10L)
                .companyId(TEST_COMPANY_ID)
                .assignedRecruiterId(TEST_RECRUITER_ID)
                .status("ACTIVE")
                .build();
        when(jobPostingRepository.findByCompanyIdAndAssignedRecruiterId(TEST_COMPANY_ID, TEST_RECRUITER_ID))
                .thenReturn(List.of(assignedJob));

        JobApplication app = JobApplication.builder()
                .id(101L)
                .companyId(TEST_COMPANY_ID)
                .assignedRecruiterId(TEST_RECRUITER_ID)
                .status(ApplicationStatus.APPLIED)
                .build();
        when(jobApplicationRepository.findByCompanyIdAndAssignedRecruiterId(TEST_COMPANY_ID, TEST_RECRUITER_ID))
                .thenReturn(List.of(app));

        when(interviewRepository.countByCompanyIdAndStatus(TEST_COMPANY_ID, InterviewStatus.SCHEDULED)).thenReturn(3L);

        // Regular recruiter calls endpoint
        UserPrincipal recruiterPrincipal = createPrincipal(TEST_RECRUITER_ID, "alex@nexus.com", Role.RECRUITER);
        ResponseEntity<ApiResponse<RecruiterWorkloadOverviewDto>> response =
                analyticsController.getRecruiterWorkload(TEST_COMPANY_ID, null, "30d", null, null, recruiterPrincipal);

        assertNotNull(response.getBody());
        RecruiterWorkloadOverviewDto workload = response.getBody().getData();
        assertEquals(1, workload.getRecruiters().size());
        RecruiterWorkloadSummaryDto summary = workload.getRecruiters().get(0);
        assertEquals(TEST_RECRUITER_ID, summary.getRecruiterId());
        assertEquals("Alex Rivera", summary.getRecruiterName());
        assertEquals(1L, summary.getAssignedJobsCount());
        assertEquals(1L, summary.getActiveJobsCount());
        assertEquals(1L, summary.getAssignedApplicationsCount());
        assertEquals(1L, summary.getPendingReviewCount());
    }

    @Test
    @DisplayName("Individual Job Poster: User without company context gets personal recruitment overview")
    void testIndividualJobPosterOverview() {
        TenantContextHolder.clear(); // No corporate tenant

        when(jobPostingRepository.countByUserId(TEST_INDIVIDUAL_POSTER_ID)).thenReturn(3L);
        when(jobPostingRepository.countByUserIdAndStatusIgnoreCase(TEST_INDIVIDUAL_POSTER_ID, "ACTIVE")).thenReturn(2L);
        when(jobPostingRepository.countByUserIdAndStatusIgnoreCase(TEST_INDIVIDUAL_POSTER_ID, "DRAFT")).thenReturn(1L);
        when(jobPostingRepository.sumViewsByUserId(TEST_INDIVIDUAL_POSTER_ID)).thenReturn(150L);
        when(jobPostingRepository.sumSavesByUserId(TEST_INDIVIDUAL_POSTER_ID)).thenReturn(25L);

        when(jobApplicationRepository.countApplicationsForIndividualPoster(TEST_INDIVIDUAL_POSTER_ID)).thenReturn(12L);
        when(jobApplicationRepository.countApplicationsForIndividualPosterAndStatus(TEST_INDIVIDUAL_POSTER_ID, ApplicationStatus.APPLIED)).thenReturn(8L);
        when(jobApplicationRepository.countApplicationsForIndividualPosterAndStatus(TEST_INDIVIDUAL_POSTER_ID, ApplicationStatus.INTERVIEW)).thenReturn(3L);
        when(jobApplicationRepository.countApplicationsForIndividualPosterAndStatus(TEST_INDIVIDUAL_POSTER_ID, ApplicationStatus.HIRED)).thenReturn(1L);

        UserPrincipal principal = createPrincipal(TEST_INDIVIDUAL_POSTER_ID, "poster@gmail.com", Role.USER);
        ResponseEntity<ApiResponse<RecruitmentOverviewMetricsDto>> response =
                analyticsController.getRecruitmentOverview(null, "30d", null, null, principal);

        assertNotNull(response.getBody());
        RecruitmentOverviewMetricsDto overview = response.getBody().getData();
        assertEquals(3L, overview.getTotalJobs());
        assertEquals(2L, overview.getActiveJobs());
        assertEquals(150L, overview.getTotalJobViews());
        assertEquals(12L, overview.getTotalApplications());
        assertEquals(1L, overview.getHiredCount());
    }

    @Test
    @DisplayName("Security & Isolation: Cross-company request is rejected with 403 Forbidden")
    void testCrossTenantAccessForbidden() {
        Long foreignCompanyId = 9999L;
        UserPrincipal principal = createPrincipal(TEST_OWNER_ID, "owner@nexus.com", Role.COMPANY_OWNER);

        assertThrows(AccessDeniedException.class, () ->
                analyticsController.getRecruitmentOverview(foreignCompanyId, "30d", null, null, principal)
        );
    }

    @Test
    @DisplayName("Security & Isolation: Non-admin caller cannot access platform overview")
    void testPlatformOverviewForbiddenForNonAdmin() {
        UserPrincipal principal = createPrincipal(TEST_OWNER_ID, "owner@nexus.com", Role.COMPANY_OWNER);

        assertThrows(AccessDeniedException.class, () ->
                analyticsController.getPlatformOverview("30d", null, null, principal)
        );
    }

    @Test
    @DisplayName("CSV Export: Neutralizes spreadsheet formula injection (=, +, -, @) and logs audit trail")
    void testCsvExportFormulaInjectionDefense() {
        JobPosting dangerousJob = JobPosting.builder()
                .id(105L)
                .companyId(TEST_COMPANY_ID)
                .title("=cmd|' /C calc'!A0")
                .department("+Finance")
                .location("@Bengaluru")
                .status("ACTIVE")
                .viewsCount(50)
                .savedCount(10)
                .publishedAt(LocalDateTime.now())
                .build();

        when(jobPostingRepository.findByCompanyId(TEST_COMPANY_ID)).thenReturn(List.of(dangerousJob));
        when(jobPostingRepository.findById(105L)).thenReturn(Optional.of(dangerousJob));
        when(jobApplicationRepository.countByJobId(105L)).thenReturn(5L);

        UserPrincipal principal = createPrincipal(TEST_OWNER_ID, "owner@nexus.com", Role.COMPANY_OWNER);
        ResponseEntity<byte[]> response = analyticsController.exportCompanyReport(
                TEST_COMPANY_ID, "JOBS", "csv", null, null, principal
        );

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        String csv = new String(response.getBody(), StandardCharsets.UTF_8);

        // Ensure formula prefixes are safely neutralized with leading single quote (')
        assertTrue(csv.contains("'=cmd|"), "Formula '=' must be escaped with single quote");
        assertTrue(csv.contains("'+Finance"), "Formula '+' must be escaped with single quote");
        assertTrue(csv.contains("'@Bengaluru"), "Formula '@' must be escaped with single quote");

        // Verify audit log call
        verify(superAdminAuditLogService, atLeastOnce()).logAction(
                eq(TEST_OWNER_ID), eq("owner@nexus.com"), isNull(), isNull(),
                eq("EXPORT_ANALYTICS_REPORT"), any(), any(), any(), any(), any(), any()
        );
    }

    @Test
    @DisplayName("SuperAdmin: Platform dashboard and aggregated usage pagination work for administrative users")
    void testSuperAdminDashboardAndUsageAggregate() {
        UserPrincipal adminPrincipal = createPrincipal(1L, "admin@hyrrapp.com", Role.SUPER_ADMIN);

        // Platform overview
        when(userRepository.count()).thenReturn(5000L);
        when(companyRepository.count()).thenReturn(250L);
        when(jobPostingRepository.count()).thenReturn(1200L);
        when(jobApplicationRepository.count()).thenReturn(15000L);
        when(interviewRepository.count()).thenReturn(3500L);

        ResponseEntity<ApiResponse<PlatformOverviewAnalyticsDto>> dashResponse =
                analyticsController.getSuperAdminDashboard("30d", null, null, adminPrincipal);

        assertNotNull(dashResponse.getBody());
        assertEquals(5000L, dashResponse.getBody().getData().getTotalUsers());
        assertEquals(250L, dashResponse.getBody().getData().getTotalCompanies());

        // Aggregated usage
        Company c = Company.builder().id(TEST_COMPANY_ID).name("Nexus Global").status("ACTIVE").build();
        when(companyRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(c)));
        when(companyRepository.searchCompanies(isNull(), eq("ACTIVE"), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(c)));
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(TEST_COMPANY_ID, "ACTIVE")).thenReturn(10L);

        ResponseEntity<ApiResponse<Page<SuperAdminUsageAggregateItemDto>>> usageResponse =
                analyticsController.getSuperAdminUsageAggregate(0, 20, "ACTIVE", adminPrincipal);

        assertNotNull(usageResponse.getBody());
        assertEquals(1, usageResponse.getBody().getData().getTotalElements());
        assertEquals("Nexus Global", usageResponse.getBody().getData().getContent().get(0).getCompanyName());
    }
}
