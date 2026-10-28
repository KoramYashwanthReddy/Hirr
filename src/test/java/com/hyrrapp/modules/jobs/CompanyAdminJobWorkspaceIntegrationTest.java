package com.hyrrapp.modules.jobs;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.billing.service.EntitlementService;
import com.hyrrapp.modules.company.controller.CompanyJobController;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.company.service.impl.CompanyJobServiceImpl;
import com.hyrrapp.modules.jobs.dto.JobApprovalRequest;
import com.hyrrapp.modules.jobs.form.repository.JobFormRepository;
import com.hyrrapp.modules.jobs.form.service.DynamicJobFormService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 11 — Company Admin Job Management Workspace Integration & Architecture Tests")
class CompanyAdminJobWorkspaceIntegrationTest {

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private EntitlementService entitlementService;

    @Mock
    private CompanyAccessPolicyService companyAccessPolicyService;

    @Mock
    private DynamicJobFormService dynamicJobFormService;

    @Mock
    private ObjectProvider<TransactionalOutboxService> outboxServiceProvider;

    @Mock
    private ObjectProvider<CacheInvalidationService> cacheInvalidationServiceProvider;

    @Mock
    private ObjectProvider<JobFormRepository> jobFormRepositoryProvider;

    private CompanyJobServiceImpl companyJobService;
    private CompanyJobController companyJobController;

    private UserPrincipal adminPrincipal;
    private Company companyA;
    private Company companyB;
    private JobPosting activeJob;
    private JobPosting draftJob;
    private JobPosting pendingJob;

    @BeforeEach
    void setUp() {
        companyJobService = new CompanyJobServiceImpl(
                jobPostingRepository,
                companyRepository,
                jobApplicationRepository,
                companyAccessPolicyService,
                entitlementService,
                outboxServiceProvider,
                cacheInvalidationServiceProvider,
                jobFormRepositoryProvider
        );
        companyJobService.setCompanyMemberRepository(companyMemberRepository);
        companyJobService.setUserRepository(userRepository);

        companyJobController = new CompanyJobController(
                companyJobService,
                companyAccessPolicyService,
                dynamicJobFormService
        );

        adminPrincipal = UserPrincipal.builder()
                .id(101L)
                .email("admin@acme.com")
                .role(Role.COMPANY_ADMIN)
                .enabled(true)
                .authorities(List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_COMPANY_ADMIN")))
                .build();

        companyA = new Company();
        companyA.setId(10L);
        companyA.setName("Acme Corporation");

        companyB = new Company();
        companyB.setId(20L);
        companyB.setName("Globex Corp");

        activeJob = new JobPosting();
        activeJob.setId(1001L);
        activeJob.setCompanyId(10L);
        activeJob.setCompany("Acme Corporation");
        activeJob.setTitle("Senior Backend Engineer");
        activeJob.setDepartment("Engineering");
        activeJob.setLocation("Bangalore, KA");
        activeJob.setEmploymentType("Full-time");
        activeJob.setStatus("ACTIVE");
        activeJob.setApplicationsCount(15);
        activeJob.setViewsCount(210);
        activeJob.setPublishedAt(LocalDateTime.now().minusDays(5));
        activeJob.setExpiresAt(LocalDateTime.now().plusDays(25));
        activeJob.setPostedBy("admin@acme.com");
        activeJob.setCreatedAt(LocalDateTime.now().minusDays(10));
        activeJob.setVersion(1L);

        draftJob = new JobPosting();
        draftJob.setId(1002L);
        draftJob.setCompanyId(10L);
        draftJob.setCompany("Acme Corporation");
        draftJob.setTitle("Frontend Tech Lead");
        draftJob.setDepartment("Engineering");
        draftJob.setLocation("Remote");
        draftJob.setEmploymentType("Full-time");
        draftJob.setStatus("DRAFT");
        draftJob.setApplicationsCount(0);
        draftJob.setViewsCount(0);
        draftJob.setPostedBy("admin@acme.com");
        draftJob.setCreatedAt(LocalDateTime.now().minusDays(2));
        draftJob.setVersion(0L);

        pendingJob = new JobPosting();
        pendingJob.setId(1003L);
        pendingJob.setCompanyId(10L);
        pendingJob.setCompany("Acme Corporation");
        pendingJob.setTitle("Staff Data Engineer");
        pendingJob.setDepartment("Data");
        pendingJob.setLocation("Bangalore, KA");
        pendingJob.setEmploymentType("Full-time");
        pendingJob.setStatus("PENDING_APPROVAL");
        pendingJob.setApplicationsCount(0);
        pendingJob.setViewsCount(0);
        pendingJob.setPostedBy("recruiter@acme.com");
        pendingJob.setCreatedAt(LocalDateTime.now().minusDays(1));
        pendingJob.setVersion(1L);

        when(companyRepository.findById(10L)).thenReturn(Optional.of(companyA));
        when(companyRepository.findById(20L)).thenReturn(Optional.of(companyB));
        when(jobPostingRepository.findById(1001L)).thenReturn(Optional.of(activeJob));
        when(jobPostingRepository.findById(1002L)).thenReturn(Optional.of(draftJob));
        when(jobPostingRepository.findById(1003L)).thenReturn(Optional.of(pendingJob));
    }

    @Nested
    @DisplayName("1. Dashboard Summary & Operational KPI Calculations")
    class DashboardSummaryAndMetrics {

        @Test
        @DisplayName("aggregates company recruitment metrics with correct status categories and quota")
        void testGetDashboardSummaryCalculations() {
            when(jobPostingRepository.findByCompanyId(10L)).thenReturn(List.of(activeJob, draftJob, pendingJob));
            when(entitlementService.getMaxConcurrentActiveJobs(10L)).thenReturn(10);

            ResponseEntity<ApiResponse<CompanyJobDashboardDto>> response = companyJobController.getDashboardSummary(10L);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            CompanyJobDashboardDto summary = response.getBody().getData();

            assertThat(summary.getStats().getTotalJobs()).isEqualTo(3);
            assertThat(summary.getStats().getActiveJobs()).isEqualTo(1);
            assertThat(summary.getStats().getDraftJobs()).isEqualTo(1);
            assertThat(summary.getStats().getPendingApprovalJobs()).isEqualTo(1);
            assertThat(summary.getStats().getClosedJobs()).isEqualTo(0);
            assertThat(summary.getStats().getTotalApplicants()).isEqualTo(15);
            assertThat(summary.getStats().getQuotaUsed()).isEqualTo(1);
            assertThat(summary.getStats().getQuotaLimit()).isEqualTo(10);
            assertThat(summary.getStats().getQuotaRemaining()).isEqualTo(9);
        }

        @Test
        @DisplayName("returns truthful zero-state metrics when company has no job requisitions")
        void testZeroStateMetrics() {
            when(jobPostingRepository.findByCompanyId(10L)).thenReturn(List.of());
            when(entitlementService.getMaxConcurrentActiveJobs(10L)).thenReturn(5);

            ResponseEntity<ApiResponse<CompanyJobDashboardDto>> response = companyJobController.getDashboardSummary(10L);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            CompanyJobDashboardDto summary = response.getBody().getData();
            assertThat(summary.getStats().getTotalJobs()).isEqualTo(0);
            assertThat(summary.getStats().getActiveJobs()).isEqualTo(0);
            assertThat(summary.getStats().getTotalApplicants()).isEqualTo(0);
            assertThat(summary.getExpiringSoonJobs()).isEmpty();
        }
    }

    @Nested
    @DisplayName("2. Job Creation, Drafting & Duplication")
    class JobCreationAndDuplication {

        @Test
        @DisplayName("duplicates requisition into a clean DRAFT resetting applicants, views, and identifiers")
        void testDuplicateJobWorkflow() {
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(invocation -> {
                JobPosting toSave = invocation.getArgument(0);
                toSave.setId(1004L);
                return toSave;
            });

            ResponseEntity<ApiResponse<CompanyJobDto>> response = companyJobController.duplicateJob(10L, 1001L, adminPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            CompanyJobDto duplicated = response.getBody().getData();

            assertThat(duplicated.getId()).isEqualTo(1004L);
            assertThat(duplicated.getTitle()).isEqualTo("Senior Backend Engineer (Copy)");
            assertThat(duplicated.getStatus()).isEqualTo("DRAFT");
            assertThat(duplicated.getApplicationsCount()).isEqualTo(0);
            assertThat(duplicated.getDepartment()).isEqualTo("Engineering");
            verify(jobPostingRepository).save(any(JobPosting.class));
        }

        @Test
        @DisplayName("creates draft requisition respecting company allowance")
        void testCreateDraftRequisition() {
            CompanyJobDto req = CompanyJobDto.builder()
                    .title("Cloud Infrastructure Architect")
                    .department("Infrastructure")
                    .location("Remote")
                    .status("DRAFT")
                    .build();

            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> {
                JobPosting j = inv.getArgument(0);
                j.setId(1005L);
                return j;
            });

            ResponseEntity<ApiResponse<CompanyJobDto>> response = companyJobController.createJob(10L, req, adminPrincipal);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody().getData().getStatus()).isEqualTo("DRAFT");
        }
    }

    @Nested
    @DisplayName("3. Lifecycle State Machine & Approval Actions")
    class LifecycleAndApprovalWorkflows {

        @Test
        @DisplayName("submits draft requisition for review and approval")
        void testSubmitDraftForApproval() {
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

            JobApprovalRequest request = JobApprovalRequest.builder()
                    .notes("Draft ready for review by management")
                    .version(0L)
                    .build();

            ResponseEntity<ApiResponse<CompanyJobDto>> response = companyJobController.submitForApproval(10L, 1002L, request, adminPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody().getData().getStatus()).isEqualTo("PENDING_APPROVAL");
            verify(jobPostingRepository).save(any(JobPosting.class));
        }

        @Test
        @DisplayName("Company Admin approves pending requisition transitioning to ACTIVE")
        void testApproveRequisition() {
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

            JobApprovalRequest request = JobApprovalRequest.builder()
                    .notes("Requisition approved for Q4 hiring")
                    .version(1L)
                    .build();

            ResponseEntity<ApiResponse<CompanyJobDto>> response = companyJobController.approveJob(10L, 1003L, request, adminPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody().getData().getStatus()).isEqualTo("ACTIVE");
            verify(jobPostingRepository).save(any(JobPosting.class));
        }

        @Test
        @DisplayName("Company Admin rejects pending requisition with formal reason")
        void testRejectRequisition() {
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

            JobApprovalRequest request = JobApprovalRequest.builder()
                    .reason("Headcount freeze in department")
                    .version(1L)
                    .build();

            ResponseEntity<ApiResponse<CompanyJobDto>> response = companyJobController.rejectJob(10L, 1003L, request, adminPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody().getData().getStatus()).isEqualTo("REJECTED");
            verify(jobPostingRepository).save(any(JobPosting.class));
        }

        @Test
        @DisplayName("pauses active job and resumes it back to active")
        void testPauseAndResumeLifecycle() {
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

            // Pause
            ResponseEntity<ApiResponse<CompanyJobDto>> pauseResp = companyJobController.pauseJob(10L, 1001L, adminPrincipal);
            assertThat(pauseResp.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(pauseResp.getBody().getData().getStatus()).isEqualTo("PAUSED");

            // Resume
            ResponseEntity<ApiResponse<CompanyJobDto>> resumeResp = companyJobController.resumeJob(10L, 1001L, null, adminPrincipal);
            assertThat(resumeResp.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(resumeResp.getBody().getData().getStatus()).isEqualTo("ACTIVE");
        }

        @Test
        @DisplayName("closes job with reason and reopens it")
        void testCloseAndReopenLifecycle() {
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

            // Close
            ResponseEntity<ApiResponse<CompanyJobDto>> closeResp = companyJobController.closeJob(10L, 1001L, adminPrincipal);
            assertThat(closeResp.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(closeResp.getBody().getData().getStatus()).isEqualTo("CLOSED");

            // Reopen
            ResponseEntity<ApiResponse<CompanyJobDto>> reopenResp = companyJobController.reopenJob(10L, 1001L, null, adminPrincipal);
            assertThat(reopenResp.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(reopenResp.getBody().getData().getStatus()).isEqualTo("ACTIVE");
        }
    }

    @Nested
    @DisplayName("4. Recruiter & Hiring Manager Assignments")
    class TeamAssignmentAndCollaboration {

        @Test
        @DisplayName("successfully assigns active company recruiter to job")
        void testAssignRecruiterSuccess() {
            User recruiter = User.builder().id(201L).firstName("John").lastName("Recruiter").email("john@acme.com").build();
            CompanyMember member = CompanyMember.builder()
                    .companyId(10L)
                    .userId(201L)
                    .user(recruiter)
                    .role(CompanyRole.RECRUITER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();

            when(userRepository.findById(201L)).thenReturn(Optional.of(recruiter));
            when(companyMemberRepository.findByCompanyIdAndUserId(10L, 201L)).thenReturn(Optional.of(member));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

            TeamAssignmentRequest req = TeamAssignmentRequest.builder().userId(201L).build();
            ResponseEntity<ApiResponse<CompanyJobDto>> response = companyJobController.assignRecruiter(10L, 1001L, req, adminPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody().getData().getAssignedRecruiterId()).isEqualTo(201L);
            assertThat(response.getBody().getData().getAssignedRecruiterName()).isEqualTo("John Recruiter");
        }

        @Test
        @DisplayName("successfully unassigns hiring manager when userId is null")
        void testUnassignHiringManager() {
            activeJob.setAssignedHiringManagerId(301L);
            activeJob.setAssignedHiringManagerName("Jane Lead");
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

            TeamAssignmentRequest req = TeamAssignmentRequest.builder().userId(null).build();
            ResponseEntity<ApiResponse<CompanyJobDto>> response = companyJobController.assignHiringManager(10L, 1001L, req, adminPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody().getData().getAssignedHiringManagerId()).isNull();
            assertThat(response.getBody().getData().getAssignedHiringManagerName()).isNull();
        }

        @Test
        @DisplayName("rejects team assignment if target user is not a member of the company")
        void testRejectNonCompanyMemberAssignment() {
            when(userRepository.findById(999L)).thenReturn(Optional.of(User.builder().id(999L).build()));
            when(companyMemberRepository.findByCompanyIdAndUserId(10L, 999L)).thenReturn(Optional.empty());

            TeamAssignmentRequest req = TeamAssignmentRequest.builder().userId(999L).build();
            assertThatThrownBy(() -> companyJobController.assignRecruiter(10L, 1001L, req, adminPrincipal))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("not an active member of this company");
        }
    }

    @Nested
    @DisplayName("5. Multi-Tenant Isolation & Audit Activity")
    class TenantIsolationAndAuditActivity {

        @Test
        @DisplayName("blocks Company Admin of Company A from accessing or mutating jobs of Company B")
        void testCrossTenantIsolation() {
            // Requisition 2001 belongs to Company B (companyId = 20)
            JobPosting foreignJob = new JobPosting();
            foreignJob.setId(2001L);
            foreignJob.setCompanyId(20L);
            foreignJob.setTitle("Foreign Job");
            foreignJob.setStatus("ACTIVE");
            when(jobPostingRepository.findById(2001L)).thenReturn(Optional.of(foreignJob));

            // Admin from Company A requests job 2001 under companyId 10
            assertThatThrownBy(() -> companyJobController.getJobDetails(10L, 2001L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("does not belong to company 10");
        }

        @Test
        @DisplayName("retrieves persisted audit activity history for company job")
        void testGetJobActivityHistory() {
            when(jobPostingRepository.findByCompanyId(10L)).thenReturn(List.of(activeJob));

            ResponseEntity<ApiResponse<List<JobActivityDto>>> response = companyJobController.getJobActivity(10L, 1001L);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody().getData()).isNotEmpty();
            assertThat(response.getBody().getData().getFirst().getJobId()).isEqualTo(1001L);
        }
    }
}
