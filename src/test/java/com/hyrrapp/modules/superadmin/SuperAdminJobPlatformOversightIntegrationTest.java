package com.hyrrapp.modules.superadmin;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.service.EntitlementService;
import com.hyrrapp.modules.jobs.dto.JobResponse;
import com.hyrrapp.modules.jobs.entity.JobPostingQuota;
import com.hyrrapp.modules.jobs.repository.JobPostingQuotaRepository;
import com.hyrrapp.modules.jobs.service.JobManagementService;
import com.hyrrapp.modules.superadmin.controller.SuperAdminController;
import com.hyrrapp.modules.superadmin.dto.*;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.entity.ModerationReport;
import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.repository.ModerationReportRepository;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import com.hyrrapp.modules.superadmin.service.SuperAdminJobService;
import com.hyrrapp.modules.superadmin.service.impl.SuperAdminJobServiceImpl;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 16 — Super Admin Job Management, Moderation & Platform Oversight Integration Tests")
class SuperAdminJobPlatformOversightIntegrationTest {

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    @Mock
    private SuperAdminAuditLogRepository superAdminAuditLogRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private JobManagementService jobManagementService;

    @Mock
    private ModerationReportRepository moderationReportRepository;

    @Mock
    private JobPostingQuotaRepository jobPostingQuotaRepository;

    @Mock
    private EntitlementService entitlementService;

    @Mock
    private ObjectProvider<CacheInvalidationService> cacheInvalidationServiceProvider;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    private SuperAdminJobService superAdminJobService;
    private SuperAdminController superAdminController;

    private UserPrincipal superAdminPrincipal;
    private UserPrincipal adminPrincipal;
    private Company testCompany;
    private JobPosting testJob;

    @BeforeEach
    void setUp() {
        when(cacheInvalidationServiceProvider.getIfAvailable()).thenReturn(cacheInvalidationService);

        superAdminJobService = new SuperAdminJobServiceImpl(
                jobPostingRepository,
                auditLogService,
                superAdminAuditLogRepository,
                jobApplicationRepository,
                companyRepository,
                jobManagementService,
                moderationReportRepository,
                jobPostingQuotaRepository,
                entitlementService,
                cacheInvalidationServiceProvider
        );

        superAdminController = new SuperAdminController(
                mock(com.hyrrapp.modules.superadmin.service.SuperAdminService.class),
                auditLogService,
                mock(com.hyrrapp.modules.superadmin.service.SuperAdminDiagnosticsService.class),
                mock(com.hyrrapp.modules.superadmin.service.SuperAdminSettingsService.class),
                mock(com.hyrrapp.modules.superadmin.service.EmailTemplateService.class),
                mock(com.hyrrapp.modules.superadmin.service.SuperAdminCompanyService.class),
                superAdminJobService,
                mock(com.hyrrapp.modules.superadmin.service.SuperAdminAnalyticsService.class),
                mock(com.hyrrapp.modules.company.service.CompanyApprovalService.class),
                mock(com.hyrrapp.modules.company.service.CompanyRegistrationService.class),
                mock(com.hyrrapp.modules.application.service.JobApplicationService.class)
        );

        User superAdminUser = User.builder()
                .id(1L)
                .email("superadmin@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .build();
        superAdminPrincipal = UserPrincipal.create(superAdminUser);

        User adminUser = User.builder()
                .id(2L)
                .email("admin@acme.com")
                .role(Role.ADMIN)
                .build();
        adminPrincipal = UserPrincipal.create(adminUser);

        testCompany = Company.builder()
                .id(10L)
                .name("Acme Corporation")
                .domain("acme.com")
                .verification("VERIFIED")
                .verificationStatus("APPROVED")
                .createdAt(LocalDateTime.now().minusDays(30))
                .build();

        testJob = JobPosting.builder()
                .id(101L)
                .companyId(10L)
                .company("Acme Corporation")
                .companyDomain("acme.com")
                .title("Principal Cloud Security Architect")
                .department("Engineering")
                .location("Remote")
                .employmentType("Full-time")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .version(1L)
                .openingsCount(2)
                .applicationsCount(14)
                .viewsCount(250)
                .savedCount(35)
                .createdAt(LocalDateTime.now().minusDays(10))
                .updatedAt(LocalDateTime.now().minusDays(2))
                .publishedAt(LocalDateTime.now().minusDays(10))
                .expiresAt(LocalDateTime.now().plusDays(20))
                .postedBy("Acme Admin")
                .contactEmail("recruiter@acme.com")
                .build();

        when(jobPostingRepository.findById(101L)).thenReturn(Optional.of(testJob));
        when(jobManagementService.getJobEntityById(101L, null, null)).thenReturn(testJob);
        when(companyRepository.findById(10L)).thenReturn(Optional.of(testCompany));
        when(jobApplicationRepository.findByCompanyNameIgnoreCase(anyString(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
    }

    @Nested
    @DisplayName("1. Platform Dashboard Oversight Tests")
    class PlatformDashboardTests {

        @Test
        @DisplayName("Dashboard aggregates accurate platform-wide job, moderation, and quota metrics")
        void getPlatformDashboard_returnsRealPersistedMetrics() {
            when(jobPostingRepository.count()).thenReturn(150L);
            when(jobPostingRepository.countByStatus("ACTIVE")).thenReturn(80L);
            when(jobPostingRepository.countByStatus("PUBLISHED")).thenReturn(10L);
            when(jobPostingRepository.countByStatus("DRAFT")).thenReturn(25L);
            when(jobPostingRepository.countByStatus("PENDING_APPROVAL")).thenReturn(12L);
            when(jobPostingRepository.countByStatus("PAUSED")).thenReturn(8L);
            when(jobPostingRepository.countByStatus("CLOSED")).thenReturn(10L);
            when(jobPostingRepository.countByStatus("EXPIRED")).thenReturn(3L);
            when(jobPostingRepository.countByStatus("SUSPENDED")).thenReturn(2L);

            when(moderationReportRepository.countByTargetType("JOB")).thenReturn(4L);
            when(moderationReportRepository.countByStatus("PENDING")).thenReturn(2L);
            when(moderationReportRepository.countByStatus("UNDER_REVIEW")).thenReturn(1L);

            when(companyRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(testCompany)));
            when(jobPostingRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(testJob)));

            JobPostingQuota freeQuota = JobPostingQuota.builder()
                    .planTier("FREE")
                    .postsConsumed(1)
                    .activeJobsCount(1)
                    .build();
            when(jobPostingQuotaRepository.count()).thenReturn(1L);
            when(jobPostingQuotaRepository.findAll()).thenReturn(List.of(freeQuota));

            ResponseEntity<ApiResponse<SuperAdminPlatformJobDashboardDto>> response = superAdminController.getPlatformDashboard();

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            SuperAdminPlatformJobDashboardDto dashboard = response.getBody().getData();

            assertThat(dashboard.getStats().getTotalJobs()).isEqualTo(150L);
            assertThat(dashboard.getStats().getActiveJobs()).isEqualTo(90L); // active (80) + published (10)
            assertThat(dashboard.getStats().getDraftJobs()).isEqualTo(25L);
            assertThat(dashboard.getStats().getPendingApprovalJobs()).isEqualTo(12L);
            assertThat(dashboard.getStats().getPausedJobs()).isEqualTo(8L);
            assertThat(dashboard.getStats().getClosedJobs()).isEqualTo(10L);
            assertThat(dashboard.getStats().getExpiredJobs()).isEqualTo(3L);
            assertThat(dashboard.getStats().getSuspendedJobs()).isEqualTo(2L);
            assertThat(dashboard.getStats().getFlaggedJobs()).isEqualTo(4L);
            assertThat(dashboard.getStats().getModerationQueueCount()).isEqualTo(3L); // pending (2) + in review (1)

            assertThat(dashboard.getCompanyActivitySummaries()).hasSize(1);
            assertThat(dashboard.getCompanyActivitySummaries().get(0).getCompanyName()).isEqualTo("Acme Corporation");

            assertThat(dashboard.getQuotaOversight().getTotalIndividualQuotasTracked()).isEqualTo(1L);
            assertThat(dashboard.getQuotaOversight().getIndividualFreePostsAllowed()).isEqualTo(1);
            assertThat(dashboard.getQuotaOversight().getIndividualPremiumPostsAllowed()).isEqualTo(5);
            assertThat(dashboard.getQuotaOversight().getIndividualProPostsAllowed()).isEqualTo(10);
        }
    }

    @Nested
    @DisplayName("2. Cross-Company Job Search & Inspection Tests")
    class JobSearchAndInspectionTests {

        @Test
        @DisplayName("Search jobs across companies with multi-filters and pagination returns rich response")
        void getJobs_withMultiFilters_returnsFilteredAndPaginatedResults() {
            JobResponse mockCanonicalResponse = JobResponse.builder()
                    .id(101L)
                    .title("Principal Cloud Security Architect")
                    .company("Acme Corporation")
                    .status("ACTIVE")
                    .build();

            when(jobManagementService.searchJobs(isNull(), isNull(), eq("Security"), eq("ACTIVE"), isNull(), eq("Remote"), eq("Full-time"), any(Pageable.class)))
                    .thenReturn(PageResponse.<JobResponse>builder()
                            .content(List.of(mockCanonicalResponse))
                            .page(0)
                            .size(20)
                            .totalElements(1)
                            .totalPages(1)
                            .build());

            when(moderationReportRepository.countByTargetTypeAndTargetId("JOB", 101L)).thenReturn(1L);

            ResponseEntity<ApiResponse<PageResponse<SuperAdminJobResponse>>> response =
                    superAdminController.getJobs("Security", "ACTIVE", null, "Remote", "Full-time", 0, 20);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            PageResponse<SuperAdminJobResponse> page = response.getBody().getData();
            assertThat(page.getContent()).hasSize(1);
            SuperAdminJobResponse job = page.getContent().get(0);

            assertThat(job.getId()).isEqualTo(101L);
            assertThat(job.getTitle()).isEqualTo("Principal Cloud Security Architect");
            assertThat(job.getCompanyId()).isEqualTo(10L);
            assertThat(job.getVersion()).isEqualTo(1L);
            assertThat(job.getFlagsCount()).isEqualTo(1);
            assertThat(job.getPubliclyDiscoverable()).isTrue();
        }

        @Test
        @DisplayName("Detailed job inspection returns company, applications, moderation reports, and real audit logs")
        void getJobDetail_returnsComprehensiveDetail() {
            SuperAdminAuditLog auditLog = SuperAdminAuditLog.builder()
                    .id(501L)
                    .action("LIFECYCLE_SUSPEND")
                    .actorEmail("superadmin@hyrrapp.com")
                    .targetId(101L)
                    .timestamp(LocalDateTime.now().minusHours(2))
                    .details("Suspended due to critical investigation")
                    .build();

            when(superAdminAuditLogRepository.findByTargetIdOrderByTimestampDesc(101L))
                    .thenReturn(List.of(auditLog));

            ModerationReport report = ModerationReport.builder()
                    .id(201L)
                    .reportCode("MOD-JOB-001")
                    .targetType("JOB")
                    .targetId(101L)
                    .targetTitle("Principal Cloud Security Architect")
                    .reporter("compliance@candidate.org")
                    .reason("Misleading salary disclosure")
                    .status("PENDING")
                    .createdAt(LocalDateTime.now().minusDays(1))
                    .build();

            when(moderationReportRepository.findByTargetTypeAndTargetIdOrderByCreatedAtDesc("JOB", 101L))
                    .thenReturn(List.of(report));

            ResponseEntity<ApiResponse<Map<String, Object>>> response = superAdminController.getJobDetail(101L);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            Map<String, Object> detail = response.getBody().getData();
            assertThat(detail.get("job")).isNotNull();
            assertThat(detail.get("company")).isNotNull();

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> activityLogs = (List<Map<String, Object>>) detail.get("activityLogs");
            assertThat(activityLogs).hasSize(1);
            assertThat(activityLogs.get(0).get("title")).isEqualTo("LIFECYCLE_SUSPEND");
            assertThat(activityLogs.get(0).get("type")).isEqualTo("red");

            @SuppressWarnings("unchecked")
            Map<String, Object> moderation = (Map<String, Object>) detail.get("moderation");
            assertThat(moderation.get("flagsCount")).isEqualTo(1);
            assertThat(moderation.get("contentReviewStatus")).isEqualTo("Action Required");
        }
    }

    @Nested
    @DisplayName("3. Super Admin RBAC & Role Enforcement Tests")
    class AuthorizationTests {

        @Test
        @DisplayName("SuperAdminController class has @PreAuthorize enforcing ROLE_SUPER_ADMIN")
        void superAdminController_strictlyAnnotatedWithSuperAdminRole() {
            PreAuthorize classAnnotation = SuperAdminController.class.getAnnotation(PreAuthorize.class);
            assertThat(classAnnotation).isNotNull();
            assertThat(classAnnotation.value()).isEqualTo("hasRole('SUPER_ADMIN')");
        }

        @Test
        @DisplayName("Endpoints check actor identity and do not trust client-supplied credentials")
        void endpoint_usesAuthenticatedPrincipalActor() {
            SuperAdminJobActionRequest req = SuperAdminJobActionRequest.builder()
                    .action("PAUSE")
                    .build();

            ResponseEntity<ApiResponse<SuperAdminJobResponse>> response =
                    superAdminController.performJobAction(101L, req, superAdminPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            verify(jobManagementService).pauseJob(101L, "superadmin@hyrrapp.com", null, null);
        }
    }

    @Nested
    @DisplayName("4. Centralized Job Lifecycle Interventions Tests")
    class LifecycleInterventionTests {

        @Test
        @DisplayName("Pause and Resume job transitions requisition and records audit")
        void lifecycleInterventions_pauseAndResumeJob() {
            // Pause
            superAdminController.pauseJob(101L, superAdminPrincipal);
            verify(jobManagementService).pauseJob(101L, "superadmin@hyrrapp.com", null, null);

            // Resume
            superAdminController.resumeJob(101L, 1L, superAdminPrincipal);
            verify(jobManagementService).resumeJob(101L, "superadmin@hyrrapp.com", null, null, 1L);

            verify(auditLogService, atLeastOnce()).logAction(
                    isNull(), eq("superadmin@hyrrapp.com"), eq(101L), any(),
                    anyString(), anyString(), eq("JOB_LIFECYCLE"), eq(AuditSeverity.HIGH), eq("SUCCESS"), eq(10L), anyString()
            );
            verify(cacheInvalidationService, atLeastOnce()).invalidateJobCache(10L, 101L);
        }

        @Test
        @DisplayName("Close job requires mandatory reason; reopen restores requisition")
        void lifecycleInterventions_closeAndReopenJob_withReasonValidation() {
            SuperAdminJobActionRequest closeWithoutReason = SuperAdminJobActionRequest.builder()
                    .action("CLOSE")
                    .reason("")
                    .build();

            assertThatThrownBy(() -> superAdminController.performJobAction(101L, closeWithoutReason, superAdminPrincipal))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Closure reason is mandatory");

            superAdminController.closeJob(101L, "Position filled by external executive hire", 1L, superAdminPrincipal);
            verify(jobManagementService).closeJob(101L, "Position filled by external executive hire", "superadmin@hyrrapp.com", null, null, 1L);

            superAdminController.reopenJob(101L, 2L, superAdminPrincipal);
            verify(jobManagementService).reopenJob(101L, "superadmin@hyrrapp.com", null, null, 2L);
        }

        @Test
        @DisplayName("Suspend job requires mandatory policy violation reason and transitions status to SUSPENDED")
        void lifecycleInterventions_suspendJob_requiresMandatoryReason() {
            SuperAdminJobActionRequest suspendWithoutReason = SuperAdminJobActionRequest.builder()
                    .action("SUSPEND")
                    .reason("   ")
                    .build();

            assertThatThrownBy(() -> superAdminController.performJobAction(101L, suspendWithoutReason, superAdminPrincipal))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Policy violation reason is mandatory");

            superAdminController.suspendJob(101L, "Suspected fraudulent recruitment campaign violating policy 12.A", 1L, superAdminPrincipal);
            verify(jobManagementService).updateJobStatus(101L, "SUSPENDED", "Suspected fraudulent recruitment campaign violating policy 12.A", null, "superadmin@hyrrapp.com", null, 1L);
        }

        @Test
        @DisplayName("Restore job requires mandatory clearance reason and transitions status to ACTIVE")
        void lifecycleInterventions_restoreJob_requiresMandatoryClearanceReason() {
            testJob.setStatus("SUSPENDED");

            SuperAdminJobActionRequest restoreWithoutReason = SuperAdminJobActionRequest.builder()
                    .action("RESTORE")
                    .reason("")
                    .build();

            assertThatThrownBy(() -> superAdminController.performJobAction(101L, restoreWithoutReason, superAdminPrincipal))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Clearance reason is mandatory");

            superAdminController.restoreJob(101L, "Employer verification completed and credentials cleared", 1L, superAdminPrincipal);
            verify(jobManagementService).updateJobStatus(101L, "ACTIVE", "Employer verification completed and credentials cleared", null, "superadmin@hyrrapp.com", null, 1L);
        }

        @Test
        @DisplayName("Requisition approval succeeds and rejection enforces mandatory reason")
        void lifecycleInterventions_approveAndRejectRequisition() {
            testJob.setStatus("PENDING_APPROVAL");

            superAdminController.approveJob(101L, "Requisition satisfies all tier and compensation criteria", 1L, superAdminPrincipal);
            verify(jobManagementService).approveJob(101L, "Requisition satisfies all tier and compensation criteria", "superadmin@hyrrapp.com", null, null, 1L);

            SuperAdminJobActionRequest rejectWithoutReason = SuperAdminJobActionRequest.builder()
                    .action("REJECT")
                    .reason(null)
                    .build();

            assertThatThrownBy(() -> superAdminController.performJobAction(101L, rejectWithoutReason, superAdminPrincipal))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Rejection reason is mandatory");

            superAdminController.rejectJob(101L, "Insufficient job responsibilities detailed", 1L, superAdminPrincipal);
            verify(jobManagementService).rejectJob(101L, "Insufficient job responsibilities detailed", "superadmin@hyrrapp.com", null, null, 1L);
        }
    }

    @Nested
    @DisplayName("5. Moderation Oversight & Escalation Tests")
    class ModerationOversightTests {

        @Test
        @DisplayName("Job moderation cases can be reviewed, marked under review, and escalated")
        void moderationCases_reviewAndEscalate() {
            ModerationReport report = ModerationReport.builder()
                    .id(301L)
                    .reportCode("MOD-301")
                    .targetType("JOB")
                    .targetId(101L)
                    .targetTitle("Principal Cloud Security Architect")
                    .reporter("auditor@gov.in")
                    .reason("Questionable recruitment practices")
                    .status("PENDING")
                    .build();

            when(moderationReportRepository.findById(301L)).thenReturn(Optional.of(report));
            when(moderationReportRepository.save(any(ModerationReport.class))).thenAnswer(i -> i.getArgument(0));

            SuperAdminModerationDecisionRequest reviewReq = SuperAdminModerationDecisionRequest.builder()
                    .action("UNDER_REVIEW")
                    .assignedTo("lead-moderator@hyrrapp.com")
                    .build();

            ResponseEntity<ApiResponse<SuperAdminJobModerationCaseDto>> reviewRes =
                    superAdminController.recordJobModerationDecision(301L, reviewReq, superAdminPrincipal);

            assertThat(reviewRes.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(reviewRes.getBody().getData().getStatus()).isEqualTo("UNDER_REVIEW");
            assertThat(reviewRes.getBody().getData().getAssignedTo()).isEqualTo("lead-moderator@hyrrapp.com");

            SuperAdminModerationDecisionRequest escalateReq = SuperAdminModerationDecisionRequest.builder()
                    .action("ESCALATE")
                    .reason("Disputed case involving cross-border compliance")
                    .build();

            ResponseEntity<ApiResponse<SuperAdminJobModerationCaseDto>> escalateRes =
                    superAdminController.recordJobModerationDecision(301L, escalateReq, superAdminPrincipal);

            assertThat(escalateRes.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(escalateRes.getBody().getData().getStatus()).isEqualTo("ESCALATED");
            assertThat(escalateRes.getBody().getData().getAssignedTo()).isEqualTo("Super Admin Platform Operations");
        }

        @Test
        @DisplayName("Moderation decision SUSPEND_JOB automatically triggers job suspension")
        void moderationDecision_suspendJob_triggersJobSuspension() {
            ModerationReport report = ModerationReport.builder()
                    .id(302L)
                    .reportCode("MOD-302")
                    .targetType("JOB")
                    .targetId(101L)
                    .targetTitle("Principal Cloud Security Architect")
                    .reporter("victim@email.com")
                    .reason("Confirmed advance-fee phishing scheme")
                    .status("UNDER_REVIEW")
                    .build();

            when(moderationReportRepository.findById(302L)).thenReturn(Optional.of(report));
            when(moderationReportRepository.save(any(ModerationReport.class))).thenAnswer(i -> i.getArgument(0));

            SuperAdminModerationDecisionRequest decision = SuperAdminModerationDecisionRequest.builder()
                    .action("SUSPEND_JOB")
                    .reason("Confirmed phishing fraud scheme")
                    .build();

            ResponseEntity<ApiResponse<SuperAdminJobModerationCaseDto>> response =
                    superAdminController.recordJobModerationDecision(302L, decision, superAdminPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody().getData().getStatus()).isEqualTo("RESOLVED");
            verify(jobManagementService).updateJobStatus(eq(101L), eq("SUSPENDED"), contains("Confirmed phishing fraud scheme"), isNull(), eq("superadmin@hyrrapp.com"), isNull(), isNull());
        }
    }

    @Nested
    @DisplayName("6. Company Job Activity & Quota Oversight Tests")
    class CompanyActivityAndQuotaTests {

        @Test
        @DisplayName("Company job activity oversight inspects job volume and subscription posting quota")
        void companyJobActivity_inspectsMetricsAndQuotaStatus() {
            when(jobPostingRepository.countByCompanyId(10L)).thenReturn(12L);
            when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(10L, "ACTIVE")).thenReturn(8L);
            when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(10L, "DRAFT")).thenReturn(2L);
            when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(10L, "PAUSED")).thenReturn(1L);
            when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(10L, "CLOSED")).thenReturn(1L);
            when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(10L, "SUSPENDED")).thenReturn(0L);

            when(entitlementService.canPostJob(10L, 8)).thenReturn(true);
            when(entitlementService.getMaxConcurrentActiveJobs(10L)).thenReturn(15);

            ResponseEntity<ApiResponse<CompanyJobActivitySummaryDto>> response =
                    superAdminController.getCompanyJobActivity(10L);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            CompanyJobActivitySummaryDto activity = response.getBody().getData();
            assertThat(activity.getCompanyId()).isEqualTo(10L);
            assertThat(activity.getTotalJobs()).isEqualTo(12L);
            assertThat(activity.getActiveJobs()).isEqualTo(8L);
            assertThat(activity.getActiveJobLimit()).isEqualTo(15);
            assertThat(activity.isPostingAllowed()).isTrue();
            assertThat(activity.isVerified()).isTrue();
        }

        @Test
        @DisplayName("Quota oversight returns established individual poster limits and persisted usage")
        void quotaOversight_verifiesIndividualPosterLimits() {
            JobPostingQuota freeQuota = JobPostingQuota.builder().planTier("FREE").postsConsumed(1).activeJobsCount(1).build();
            JobPostingQuota premQuota = JobPostingQuota.builder().planTier("PREMIUM").postsConsumed(4).activeJobsCount(2).build();

            when(jobPostingQuotaRepository.count()).thenReturn(2L);
            when(jobPostingQuotaRepository.findAll()).thenReturn(List.of(freeQuota, premQuota));
            when(companyRepository.count()).thenReturn(25L);
            when(jobPostingRepository.countByStatus("ACTIVE")).thenReturn(40L);

            ResponseEntity<ApiResponse<PlatformQuotaOversightDto>> response = superAdminController.getQuotaOversight();

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            PlatformQuotaOversightDto quota = response.getBody().getData();

            assertThat(quota.getIndividualFreePostsAllowed()).isEqualTo(1);
            assertThat(quota.getIndividualFreeMaxActive()).isEqualTo(1);
            assertThat(quota.getIndividualPremiumPostsAllowed()).isEqualTo(5);
            assertThat(quota.getIndividualPremiumMaxActive()).isEqualTo(3);
            assertThat(quota.getIndividualProPostsAllowed()).isEqualTo(10);
            assertThat(quota.getIndividualProMaxActive()).isEqualTo(7);

            assertThat(quota.getTotalIndividualQuotasTracked()).isEqualTo(2L);
            assertThat(quota.getTotalIndividualPostsConsumed()).isEqualTo(5L); // 1 + 4
            assertThat(quota.getTotalIndividualActiveJobs()).isEqualTo(3L); // 1 + 2
            assertThat(quota.getTotalCompaniesWithJobs()).isEqualTo(25L);
        }
    }
}
