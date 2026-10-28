package com.hyrrapp.modules.jobs;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.jobs.controller.AdminJobController;
import com.hyrrapp.modules.jobs.dto.*;
import com.hyrrapp.modules.jobs.enums.JobPostingStatus;
import com.hyrrapp.modules.jobs.service.AdminJobService;
import com.hyrrapp.modules.jobs.service.JobManagementService;
import com.hyrrapp.modules.jobs.service.impl.AdminJobServiceImpl;
import com.hyrrapp.modules.superadmin.dto.ModerationReportResponse;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.entity.ModerationReport;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.repository.ModerationReportRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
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
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 15 — Admin Job Operations & Company-Scoped Controls Integration Tests")
class AdminJobOperationsIntegrationTest {

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private ModerationReportRepository moderationReportRepository;

    @Mock
    private JobManagementService jobManagementService;

    @Mock
    private ObjectProvider<SuperAdminAuditLogService> auditLogServiceProvider;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    @Mock
    private ObjectProvider<CacheInvalidationService> cacheInvalidationServiceProvider;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    private AdminJobService adminJobService;
    private AdminJobController adminJobController;

    private UserPrincipal adminPrincipal;
    private UserPrincipal superAdminPrincipal;
    private Company company100;
    private Company company200;
    private JobPosting jobCompany100;
    private JobPosting jobCompany200;

    @BeforeEach
    void setUp() {
        when(auditLogServiceProvider.getIfAvailable()).thenReturn(auditLogService);
        when(cacheInvalidationServiceProvider.getIfAvailable()).thenReturn(cacheInvalidationService);

        adminJobService = new AdminJobServiceImpl(
                jobPostingRepository,
                companyRepository,
                companyMemberRepository,
                moderationReportRepository,
                jobManagementService,
                auditLogServiceProvider,
                cacheInvalidationServiceProvider
        );

        adminJobController = new AdminJobController(adminJobService);

        // Mock users and roles
        User adminUser = User.builder()
                .id(10L)
                .email("admin@company100.com")
                .firstName("Alice")
                .lastName("Admin")
                .role(Role.ADMIN)
                .enabled(true)
                .build();
        adminPrincipal = UserPrincipal.create(adminUser);

        User superAdminUser = User.builder()
                .id(1L)
                .email("superadmin@hyrrapp.com")
                .firstName("Sam")
                .lastName("SuperAdmin")
                .role(Role.SUPER_ADMIN)
                .enabled(true)
                .build();
        superAdminPrincipal = UserPrincipal.create(superAdminUser);

        // Mock companies
        company100 = Company.builder()
                .id(100L)
                .name("Acme Corp")
                .domain("acme.com")
                .status("ACTIVE")
                .build();

        company200 = Company.builder()
                .id(200L)
                .name("Globex Corp")
                .domain("globex.com")
                .status("ACTIVE")
                .build();

        // Company 100 membership for Admin
        CompanyMember activeMembership = CompanyMember.builder()
                .id(1L)
                .user(adminUser)
                .userId(10L)
                .company(company100)
                .companyId(100L)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        when(companyMemberRepository.findByUserId(10L)).thenReturn(List.of(activeMembership));
        when(companyRepository.findById(100L)).thenReturn(Optional.of(company100));
        when(companyRepository.findById(200L)).thenReturn(Optional.of(company200));
        when(companyRepository.existsById(100L)).thenReturn(true);
        when(companyRepository.existsById(200L)).thenReturn(true);
        when(companyRepository.findAllById(Set.of(100L))).thenReturn(List.of(company100));
        when(companyRepository.findAll()).thenReturn(List.of(company100, company200));

        // Mock jobs
        jobCompany100 = JobPosting.builder()
                .id(1001L)
                .version(1L)
                .companyId(100L)
                .company("Acme Corp")
                .companyDomain("acme.com")
                .title("Senior Cloud Architect")
                .department("Engineering")
                .location("San Francisco, CA")
                .employmentType("FULL_TIME")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .applicationsCount(12)
                .viewsCount(145)
                .openingsCount(2)
                .publishedAt(LocalDateTime.now().minusDays(5))
                .expiresAt(LocalDateTime.now().plusDays(25))
                .createdAt(LocalDateTime.now().minusDays(6))
                .updatedAt(LocalDateTime.now().minusHours(2))
                .build();

        jobCompany200 = JobPosting.builder()
                .id(2001L)
                .version(1L)
                .companyId(200L)
                .company("Globex Corp")
                .companyDomain("globex.com")
                .title("Staff Data Engineer")
                .department("Data")
                .location("New York, NY")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .build();

        when(jobPostingRepository.findById(1001L)).thenReturn(Optional.of(jobCompany100));
        when(jobPostingRepository.findById(2001L)).thenReturn(Optional.of(jobCompany200));
    }

    @Nested
    @DisplayName("1. Company-Scoped Authorization & Tenant Isolation")
    class AuthorizationAndScopeTests {

        @Test
        @DisplayName("Admin can view and list jobs within authorized company scope")
        void adminCanViewJobsInScope() {
            when(jobPostingRepository.searchJobsInCompanyIds(eq(Set.of(100L)), any(), any(), any(), any(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(jobCompany100)));

            ResponseEntity<ApiResponse<PageResponse<AdminJobSummaryDto>>> response =
                    adminJobController.listJobs(100L, null, null, null, null, null, 0, 15, "updatedAt,desc", adminPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData().getContent()).hasSize(1);
            assertThat(response.getBody().getData().getContent().get(0).getTitle()).isEqualTo("Senior Cloud Architect");
        }

        @Test
        @DisplayName("Admin requesting jobs for company outside membership is strictly rejected with 403 Forbidden")
        void adminAccessingOutOfScopeCompanyIsForbidden() {
            assertThatThrownBy(() -> adminJobController.listJobs(200L, null, null, null, null, null, 0, 15, "updatedAt,desc", adminPrincipal))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("not authorized for company ID 200");

            verify(auditLogService).logAction(
                    eq(10L), eq("admin@company100.com"), eq(200L), isNull(),
                    eq("SECURITY_DENIAL"), contains("out-of-scope company access"),
                    eq("SECURITY"), eq(AuditSeverity.HIGH), eq("DENIED"), eq(200L), anyString()
            );
        }

        @Test
        @DisplayName("Admin inspecting job belonging to out-of-scope company is rejected with 403 Forbidden")
        void adminInspectingOutOfScopeJobIsForbidden() {
            assertThatThrownBy(() -> adminJobController.getJobDetail(2001L, adminPrincipal))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("does not belong to your authorized company scope");
        }

        @Test
        @DisplayName("Admin performing lifecycle action on out-of-scope job is rejected with 403 Forbidden")
        void adminMutatingOutOfScopeJobIsForbidden() {
            AdminJobActionRequest req = AdminJobActionRequest.builder().action("PAUSE").build();
            assertThatThrownBy(() -> adminJobController.executeAction(2001L, req, adminPrincipal))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("does not belong to your authorized company scope");
        }

        @Test
        @DisplayName("Super Admin has platform-wide authority and can access jobs across all companies")
        void superAdminHasPlatformWideAccess() {
            when(jobPostingRepository.searchJobs(any(), any(), any(), any(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(jobCompany100, jobCompany200)));

            ResponseEntity<ApiResponse<PageResponse<AdminJobSummaryDto>>> response =
                    adminJobController.listJobs(null, null, null, null, null, null, 0, 15, "updatedAt,desc", superAdminPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody().getData().getContent()).hasSize(2);
        }
    }

    @Nested
    @DisplayName("2. Dashboard Operational Metrics & KPI Derivations")
    class DashboardMetricsTests {

        @Test
        @DisplayName("Dashboard calculates real persisted metrics strictly within authorized scope")
        void dashboardCalculatesScopedMetrics() {
            when(jobPostingRepository.countByCompanyIdIn(Set.of(100L))).thenReturn(25L);
            when(jobPostingRepository.countByCompanyIdInAndStatusIgnoreCase(Set.of(100L), "ACTIVE")).thenReturn(15L);
            when(jobPostingRepository.countByCompanyIdInAndStatusIgnoreCase(Set.of(100L), "PENDING_APPROVAL")).thenReturn(3L);
            when(jobPostingRepository.countByCompanyIdInAndStatusIgnoreCase(Set.of(100L), "DRAFT")).thenReturn(4L);
            when(jobPostingRepository.countByCompanyIdInAndStatusIgnoreCase(Set.of(100L), "PAUSED")).thenReturn(1L);
            when(jobPostingRepository.countByCompanyIdInAndStatusIgnoreCase(Set.of(100L), "CLOSED")).thenReturn(2L);
            when(jobPostingRepository.countByCompanyIdInAndStatusIgnoreCase(Set.of(100L), "EXPIRED")).thenReturn(0L);
            when(jobPostingRepository.countByCompanyIdInAndStatusIgnoreCase(Set.of(100L), "SUSPENDED")).thenReturn(0L);

            when(jobPostingRepository.findByCompanyId(100L)).thenReturn(List.of(jobCompany100));
            when(moderationReportRepository.countByTargetTypeAndTargetIdIn("JOB", Set.of(1001L))).thenReturn(2L);
            when(jobPostingRepository.searchJobsInCompanyIds(eq(Set.of(100L)), isNull(), isNull(), isNull(), isNull(), isNull(), any()))
                    .thenReturn(new PageImpl<>(List.of(jobCompany100)));

            ResponseEntity<ApiResponse<AdminJobDashboardDto>> response =
                    adminJobController.getDashboard(100L, adminPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            AdminJobDashboardDto dto = response.getBody().getData();
            assertThat(dto.getTotalJobs()).isEqualTo(25L);
            assertThat(dto.getActiveJobs()).isEqualTo(15L);
            assertThat(dto.getPendingApprovalJobs()).isEqualTo(3L);
            assertThat(dto.getDraftJobs()).isEqualTo(4L);
            assertThat(dto.getPausedJobs()).isEqualTo(1L);
            assertThat(dto.getClosedJobs()).isEqualTo(2L);
            assertThat(dto.getModerationQueueCount()).isEqualTo(2L);
            assertThat(dto.isPlatformScope()).isFalse();
            assertThat(dto.getSelectedCompanyName()).isEqualTo("Acme Corp");
        }
    }

    @Nested
    @DisplayName("3. Job Lifecycle Operations & Integrity Controls")
    class LifecycleOperationsTests {

        @Test
        @DisplayName("Admin can pause active job within authorized scope")
        void adminCanPauseJob() {
            ResponseEntity<ApiResponse<AdminJobDetailDto>> response =
                    adminJobController.pauseJob(1001L, null, adminPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            verify(jobManagementService).pauseJob(1001L, "admin@company100.com", 10L, 100L);
            verify(auditLogService).logAction(
                    eq(10L), eq("admin@company100.com"), eq(1001L), isNull(),
                    eq("JOB_PAUSED"), anyString(), eq("ADMIN_JOB_OPERATION"), eq(AuditSeverity.LOW), eq("SUCCESS"), eq(100L), anyString()
            );
        }

        @Test
        @DisplayName("Admin can resume paused job within authorized scope")
        void adminCanResumeJob() {
            jobCompany100.setStatus("PAUSED");
            ResponseEntity<ApiResponse<AdminJobDetailDto>> response =
                    adminJobController.resumeJob(1001L, null, adminPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            verify(jobManagementService).resumeJob(eq(1001L), eq("admin@company100.com"), eq(10L), eq(100L), any());
            verify(auditLogService).logAction(
                    eq(10L), eq("admin@company100.com"), eq(1001L), isNull(),
                    eq("JOB_RESUMED"), anyString(), eq("ADMIN_JOB_OPERATION"), eq(AuditSeverity.LOW), eq("SUCCESS"), eq(100L), anyString()
            );
        }

        @Test
        @DisplayName("Admin can close job with mandatory or optional reason")
        void adminCanCloseJobWithReason() {
            AdminJobActionRequest req = AdminJobActionRequest.builder().reason("Filled by external agency").build();
            ResponseEntity<ApiResponse<AdminJobDetailDto>> response =
                    adminJobController.closeJob(1001L, req, adminPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            verify(jobManagementService).closeJob(eq(1001L), eq("Filled by external agency"), eq("admin@company100.com"), eq(10L), eq(100L), any());
        }

        @Test
        @DisplayName("Admin can approve pending job requisition")
        void adminCanApprovePendingJob() {
            jobCompany100.setStatus("PENDING_APPROVAL");
            jobCompany100.setApprovalStatus("PENDING");

            ResponseEntity<ApiResponse<AdminJobDetailDto>> response =
                    adminJobController.approveJob(1001L, null, adminPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            verify(jobManagementService).approveJob(eq(1001L), anyString(), eq("admin@company100.com"), eq(10L), eq(100L), any());
        }

        @Test
        @DisplayName("Admin rejecting pending job requires non-blank reason")
        void adminRejectJobRequiresReason() {
            AdminJobActionRequest emptyReasonReq = AdminJobActionRequest.builder().reason("").build();
            assertThatThrownBy(() -> adminJobController.rejectJob(1001L, emptyReasonReq, adminPrincipal))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Rejection reason is required");

            AdminJobActionRequest validReq = AdminJobActionRequest.builder().reason("Budget not approved").build();
            ResponseEntity<ApiResponse<AdminJobDetailDto>> response =
                    adminJobController.rejectJob(1001L, validReq, adminPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            verify(jobManagementService).rejectJob(eq(1001L), eq("Budget not approved"), eq("admin@company100.com"), eq(10L), eq(100L), any());
        }

        @Test
        @DisplayName("Admin can suspend job for compliance and policy enforcement")
        void adminCanSuspendJob() {
            AdminJobActionRequest suspendReq = AdminJobActionRequest.builder()
                    .reason("Misleading salary disclosures violating state policy")
                    .build();

            ResponseEntity<ApiResponse<AdminJobDetailDto>> response =
                    adminJobController.suspendJob(1001L, suspendReq, adminPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(jobCompany100.getStatus()).isEqualTo(JobPostingStatus.SUSPENDED.name());
            assertThat(jobCompany100.getCloseReason()).contains("Misleading salary disclosures");

            verify(jobPostingRepository).save(jobCompany100);
            verify(cacheInvalidationService).invalidateJobCache(100L, 1001L);
            verify(auditLogService).logAction(
                    eq(10L), eq("admin@company100.com"), eq(1001L), isNull(),
                    eq("JOB_SUSPENDED"), contains("Misleading salary"),
                    eq("ADMIN_JOB_OPERATION"), eq(AuditSeverity.HIGH), eq("SUCCESS"), eq(100L), anyString()
            );
        }

        @Test
        @DisplayName("Admin can restore suspended job after review clearance")
        void adminCanRestoreSuspendedJob() {
            jobCompany100.setStatus(JobPostingStatus.SUSPENDED.name());
            jobCompany100.setApprovalStatus("APPROVED");

            AdminJobActionRequest restoreReq = AdminJobActionRequest.builder()
                    .reason("Job listing amended with verified salary range")
                    .build();

            ResponseEntity<ApiResponse<AdminJobDetailDto>> response =
                    adminJobController.restoreJob(1001L, restoreReq, adminPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(jobCompany100.getStatus()).isEqualTo(JobPostingStatus.ACTIVE.name());
            assertThat(jobCompany100.getCloseReason()).isNull();

            verify(jobPostingRepository).save(jobCompany100);
            verify(cacheInvalidationService).invalidateJobCache(100L, 1001L);
        }
    }

    @Nested
    @DisplayName("4. Moderation Queue & Policy Enforcement")
    class ModerationQueueTests {

        @Test
        @DisplayName("Admin can review reports and mark report under review")
        void adminCanMarkReportUnderReview() {
            ModerationReport report = ModerationReport.builder()
                    .id(501L)
                    .reportCode("REP-JOB-501")
                    .targetType("JOB")
                    .targetId(1001L)
                    .targetTitle("Senior Cloud Architect")
                    .reporter("concerned_candidate@gmail.com")
                    .reason("Inaccurate requirements")
                    .status("PENDING")
                    .build();

            when(moderationReportRepository.findById(501L)).thenReturn(Optional.of(report));

            AdminJobModerationDecisionRequest req = AdminJobModerationDecisionRequest.builder()
                    .decision("UNDER_REVIEW")
                    .reason("Assigned to compliance officer")
                    .build();

            ResponseEntity<ApiResponse<ModerationReportResponse>> response =
                    adminJobController.takeDecision(501L, req, adminPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(report.getStatus()).isEqualTo("UNDER_REVIEW");
            assertThat(report.getAssignedTo()).isEqualTo("admin@company100.com");
            verify(moderationReportRepository).save(report);
        }

        @Test
        @DisplayName("Admin resolving report with SUSPEND_JOB automatically suspends the job posting")
        void adminSuspendJobViaModerationDecision() {
            ModerationReport report = ModerationReport.builder()
                    .id(502L)
                    .reportCode("REP-JOB-502")
                    .targetType("JOB")
                    .targetId(1001L)
                    .targetTitle("Senior Cloud Architect")
                    .reason("Fraudulent posting domain")
                    .status("UNDER_REVIEW")
                    .build();

            when(moderationReportRepository.findById(502L)).thenReturn(Optional.of(report));

            AdminJobModerationDecisionRequest req = AdminJobModerationDecisionRequest.builder()
                    .decision("SUSPEND_JOB")
                    .reason("Confirmed fraudulent external domain redirect")
                    .build();

            ResponseEntity<ApiResponse<ModerationReportResponse>> response =
                    adminJobController.takeDecision(502L, req, adminPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(report.getStatus()).isEqualTo("RESOLVED");
            assertThat(jobCompany100.getStatus()).isEqualTo("SUSPENDED");
            assertThat(jobCompany100.getCloseReason()).contains("Confirmed fraudulent external domain");

            verify(jobPostingRepository).save(jobCompany100);
            verify(moderationReportRepository).save(report);
            verify(cacheInvalidationService).invalidateJobCache(100L, 1001L);
        }

        @Test
        @DisplayName("Admin attempting moderation decision on out-of-scope job report is denied with 403 Forbidden")
        void adminModeratingOutOfScopeJobIsForbidden() {
            ModerationReport report = ModerationReport.builder()
                    .id(503L)
                    .reportCode("REP-JOB-503")
                    .targetType("JOB")
                    .targetId(2001L) // Job belongs to Company 200 (out of scope!)
                    .status("PENDING")
                    .build();

            when(moderationReportRepository.findById(503L)).thenReturn(Optional.of(report));

            AdminJobModerationDecisionRequest req = AdminJobModerationDecisionRequest.builder()
                    .decision("RESOLVED")
                    .reason("Clear")
                    .build();

            assertThatThrownBy(() -> adminJobController.takeDecision(503L, req, adminPrincipal))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Job does not belong to your authorized company scope");
        }
    }
}
