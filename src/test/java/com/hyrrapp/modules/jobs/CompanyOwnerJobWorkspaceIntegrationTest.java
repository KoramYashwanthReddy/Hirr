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
@DisplayName("Module 10 — Company Owner Job Management Workspace Integration & Architecture Tests")
class CompanyOwnerJobWorkspaceIntegrationTest {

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

    private UserPrincipal ownerPrincipal;
    private Company companyA;
    private Company companyB;
    private JobPosting activeJob;
    private JobPosting draftJob;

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

        companyJobController = new CompanyJobController(companyJobService, companyAccessPolicyService, dynamicJobFormService);

        // Security Principals
        ownerPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("owner@companya.com")
                .role(Role.COMPANY_OWNER)
                .enabled(true)
                .authorities(List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_COMPANY_OWNER")))
                .build();

        // Companies
        companyA = new Company();
        companyA.setId(10L);
        companyA.setName("Acme Global");

        companyB = new Company();
        companyB.setId(20L);
        companyB.setName("Beta Corp");

        // Job fixtures
        activeJob = new JobPosting();
        activeJob.setId(101L);
        activeJob.setCompanyId(10L);
        activeJob.setCompany("Acme Global");
        activeJob.setTitle("Staff Backend Engineer");
        activeJob.setDepartment("Engineering");
        activeJob.setStatus("ACTIVE");
        activeJob.setPublishedAt(LocalDateTime.now().minusDays(5));
        activeJob.setExpiresAt(LocalDateTime.now().plusDays(25));
        activeJob.setApplicationsCount(15);
        activeJob.setViewsCount(240);

        draftJob = new JobPosting();
        draftJob.setId(102L);
        draftJob.setCompanyId(10L);
        draftJob.setCompany("Acme Global");
        draftJob.setTitle("Product Designer");
        draftJob.setDepartment("Design");
        draftJob.setStatus("DRAFT");
        draftJob.setApplicationsCount(0);
        draftJob.setViewsCount(0);
    }

    @Nested
    @DisplayName("1. Dashboard Summary & Recruitment Metrics")
    class DashboardSummaryTests {

        @Test
        @DisplayName("Returns company-scoped dashboard summary with accurate KPIs and plan quotas")
        void testGetDashboardSummary_Success() {
            when(companyRepository.findById(10L)).thenReturn(Optional.of(companyA));
            when(jobPostingRepository.findByCompanyId(10L)).thenReturn(List.of(activeJob, draftJob));
            when(entitlementService.getMaxConcurrentActiveJobs(10L)).thenReturn(10);

            CompanyJobDashboardDto summary = companyJobService.getDashboardSummary(10L);

            assertThat(summary).isNotNull();
            assertThat(summary.getCompanyId()).isEqualTo(10L);
            assertThat(summary.getCompanyName()).isEqualTo("Acme Global");
            assertThat(summary.getStats()).isNotNull();
            assertThat(summary.getStats().getTotalJobs()).isEqualTo(2);
            assertThat(summary.getStats().getActiveJobs()).isEqualTo(1);
            assertThat(summary.getStats().getDraftJobs()).isEqualTo(1);
            assertThat(summary.getStats().getTotalApplicants()).isEqualTo(15);
            assertThat(summary.getStats().getQuotaUsed()).isEqualTo(1);
            assertThat(summary.getStats().getQuotaLimit()).isEqualTo(10);
            assertThat(summary.getStats().getQuotaRemaining()).isEqualTo(9);
            assertThat(summary.getFunnelOverview()).isNotNull();
            assertThat(summary.getFunnelOverview().get("applications")).isEqualTo(15L);
        }

        @Test
        @DisplayName("Dashboard summary flags expiring soon jobs correctly")
        void testGetDashboardSummary_ExpiringSoon() {
            JobPosting expiringJob = new JobPosting();
            expiringJob.setId(103L);
            expiringJob.setCompanyId(10L);
            expiringJob.setCompany("Acme Global");
            expiringJob.setTitle("DevOps Lead");
            expiringJob.setStatus("ACTIVE");
            expiringJob.setExpiresAt(LocalDateTime.now().plusDays(3)); // Within 7 days

            when(companyRepository.findById(10L)).thenReturn(Optional.of(companyA));
            when(jobPostingRepository.findByCompanyId(10L)).thenReturn(List.of(activeJob, expiringJob));
            when(entitlementService.getMaxConcurrentActiveJobs(10L)).thenReturn(5);

            CompanyJobDashboardDto summary = companyJobService.getDashboardSummary(10L);

            assertThat(summary.getExpiringSoonJobs()).hasSize(1);
            assertThat(summary.getStats().getExpiringSoonJobs()).isEqualTo(1);
        }

        @Test
        @DisplayName("Throws ResourceNotFoundException when company does not exist")
        void testGetDashboardSummary_CompanyNotFound() {
            when(companyRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> companyJobService.getDashboardSummary(999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Company not found");
        }
    }

    @Nested
    @DisplayName("2. Job Duplication Workflow")
    class JobDuplicationTests {

        @Test
        @DisplayName("Duplicates job cleanly into DRAFT, resetting applications and views")
        void testDuplicateJob_Success() {
            when(companyRepository.findById(10L)).thenReturn(Optional.of(companyA));
            when(jobPostingRepository.findById(101L)).thenReturn(Optional.of(activeJob));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(invocation -> {
                JobPosting saved = invocation.getArgument(0);
                saved.setId(201L);
                return saved;
            });

            CompanyJobDto duplicated = companyJobService.duplicateJob(10L, 101L, "owner@companya.com");

            assertThat(duplicated).isNotNull();
            assertThat(duplicated.getTitle()).isEqualTo("Staff Backend Engineer (Copy)");
            assertThat(duplicated.getStatus()).isEqualTo("DRAFT");
            assertThat(duplicated.getApplicationsCount()).isEqualTo(0);
            assertThat(duplicated.getPublishedAt()).isNull();
            assertThat(duplicated.getExpiresAt()).isNull();

            verify(jobPostingRepository).save(argThat(job ->
                    job.getTitle().equals("Staff Backend Engineer (Copy)") &&
                    "DRAFT".equals(job.getStatus()) &&
                    job.getApplicationsCount() == 0 &&
                    job.getViewsCount() == 0 &&
                    job.getCompanyId().equals(10L)
            ));
        }

        @Test
        @DisplayName("Fails duplication if job belongs to a different company (Tenant Isolation)")
        void testDuplicateJob_TenantMismatch() {
            when(companyRepository.findById(20L)).thenReturn(Optional.of(companyB));
            when(jobPostingRepository.findById(101L)).thenReturn(Optional.of(activeJob)); // activeJob belongs to companyA (10L)

            assertThatThrownBy(() -> companyJobService.duplicateJob(20L, 101L, "owner@companya.com"))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("does not belong to company");

            verify(jobPostingRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("3. Recruiter & Hiring Manager Assignment")
    class TeamAssignmentTests {

        private User recruiterUser;
        private User hiringManagerUser;
        private CompanyMember recruiterMember;
        private CompanyMember hmMember;

        @BeforeEach
        void initTeam() {
            recruiterUser = new User();
            recruiterUser.setId(301L);
            recruiterUser.setName("Ananya Recruiter");

            hiringManagerUser = new User();
            hiringManagerUser.setId(302L);
            hiringManagerUser.setName("Vikram Manager");

            recruiterMember = new CompanyMember();
            recruiterMember.setCompany(companyA);
            recruiterMember.setUser(recruiterUser);
            recruiterMember.setRole(CompanyRole.RECRUITER);
            recruiterMember.setStatus(CompanyMemberStatus.ACTIVE);

            hmMember = new CompanyMember();
            hmMember.setCompany(companyA);
            hmMember.setUser(hiringManagerUser);
            hmMember.setRole(CompanyRole.HIRING_MANAGER);
            hmMember.setStatus(CompanyMemberStatus.ACTIVE);
        }

        @Test
        @DisplayName("Successfully assigns recruiter with active RECRUITER membership")
        void testAssignRecruiter_Success() {
            when(jobPostingRepository.findById(101L)).thenReturn(Optional.of(activeJob));
            when(companyMemberRepository.findByCompanyIdAndUserId(10L, 301L)).thenReturn(Optional.of(recruiterMember));
            when(userRepository.findById(301L)).thenReturn(Optional.of(recruiterUser));
            when(jobPostingRepository.save(any(JobPosting.class))).thenReturn(activeJob);

            CompanyJobDto dto = companyJobService.assignRecruiter(10L, 101L, 301L, "owner@companya.com");

            assertThat(dto).isNotNull();
            assertThat(activeJob.getAssignedRecruiterId()).isEqualTo(301L);
            assertThat(activeJob.getAssignedRecruiterName()).isEqualTo("Ananya Recruiter");
            verify(jobPostingRepository).save(activeJob);
        }

        @Test
        @DisplayName("Successfully unassigns recruiter when assignedUserId is null")
        void testUnassignRecruiter_Success() {
            activeJob.setAssignedRecruiterId(301L);
            activeJob.setAssignedRecruiterName("Ananya Recruiter");

            when(jobPostingRepository.findById(101L)).thenReturn(Optional.of(activeJob));
            when(jobPostingRepository.save(any(JobPosting.class))).thenReturn(activeJob);

            CompanyJobDto dto = companyJobService.assignRecruiter(10L, 101L, null, "owner@companya.com");

            assertThat(dto).isNotNull();
            assertThat(activeJob.getAssignedRecruiterId()).isNull();
            assertThat(activeJob.getAssignedRecruiterName()).isNull();
        }

        @Test
        @DisplayName("Successfully assigns hiring manager with active HIRING_MANAGER membership")
        void testAssignHiringManager_Success() {
            when(jobPostingRepository.findById(101L)).thenReturn(Optional.of(activeJob));
            when(companyMemberRepository.findByCompanyIdAndUserId(10L, 302L)).thenReturn(Optional.of(hmMember));
            when(userRepository.findById(302L)).thenReturn(Optional.of(hiringManagerUser));
            when(jobPostingRepository.save(any(JobPosting.class))).thenReturn(activeJob);

            CompanyJobDto dto = companyJobService.assignHiringManager(10L, 101L, 302L, "owner@companya.com");

            assertThat(dto).isNotNull();
            assertThat(activeJob.getAssignedHiringManagerId()).isEqualTo(302L);
            assertThat(activeJob.getAssignedHiringManagerName()).isEqualTo("Vikram Manager");
            verify(jobPostingRepository).save(activeJob);
        }

        @Test
        @DisplayName("Rejects assigning user who is NOT a member of the company")
        void testAssignRecruiter_NonMember() {
            when(jobPostingRepository.findById(101L)).thenReturn(Optional.of(activeJob));
            when(companyMemberRepository.findByCompanyIdAndUserId(10L, 999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> companyJobService.assignRecruiter(10L, 101L, 999L, "owner@companya.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Target user is not an active member of this company");

            verify(jobPostingRepository, never()).save(any());
        }

        @Test
        @DisplayName("Rejects assigning member whose status is INACTIVE or SUSPENDED")
        void testAssignRecruiter_InactiveMember() {
            recruiterMember.setStatus(CompanyMemberStatus.INACTIVE);

            when(jobPostingRepository.findById(101L)).thenReturn(Optional.of(activeJob));
            when(companyMemberRepository.findByCompanyIdAndUserId(10L, 301L)).thenReturn(Optional.of(recruiterMember));

            assertThatThrownBy(() -> companyJobService.assignRecruiter(10L, 101L, 301L, "owner@companya.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Member 301 is not active");

            verify(jobPostingRepository, never()).save(any());
        }

        @Test
        @DisplayName("Rejects assigning user who lacks appropriate recruitment role")
        void testAssignRecruiter_IneligibleRole() {
            recruiterMember.setRole(CompanyRole.INTERVIEWER); // Only recruiter, admin, owner permitted

            when(jobPostingRepository.findById(101L)).thenReturn(Optional.of(activeJob));
            when(companyMemberRepository.findByCompanyIdAndUserId(10L, 301L)).thenReturn(Optional.of(recruiterMember));

            assertThatThrownBy(() -> companyJobService.assignRecruiter(10L, 101L, 301L, "owner@companya.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Target member does not have Recruiter privileges");

            verify(jobPostingRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("4. Job Activity History & Controller Integration")
    class ActivityAndControllerTests {

        @Test
        @DisplayName("Retrieves structured activity history for job")
        void testGetJobActivity_Success() {
            when(jobPostingRepository.findById(101L)).thenReturn(Optional.of(activeJob));

            List<JobActivityDto> activities = companyJobService.getJobActivity(10L, 101L);

            assertThat(activities).isNotEmpty();
            assertThat(activities.get(0).getJobId()).isEqualTo(101L);
            assertThat(activities.get(0).getAction()).isNotNull();
        }

        @Test
        @DisplayName("Controller endpoint POST /duplicate returns 201 CREATED")
        void testController_DuplicateEndpoint() {
            when(companyRepository.findById(10L)).thenReturn(Optional.of(companyA));
            when(jobPostingRepository.findById(101L)).thenReturn(Optional.of(activeJob));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(i -> {
                JobPosting j = i.getArgument(0);
                j.setId(202L);
                return j;
            });

            ResponseEntity<ApiResponse<CompanyJobDto>> response = companyJobController.duplicateJob(10L, 101L, ownerPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().isSuccess()).isTrue();
            assertThat(response.getBody().getData().getTitle()).contains("(Copy)");
        }

        @Test
        @DisplayName("Controller endpoint GET /dashboard-summary returns 200 OK with data")
        void testController_DashboardSummaryEndpoint() {
            when(companyRepository.findById(10L)).thenReturn(Optional.of(companyA));
            when(jobPostingRepository.findByCompanyId(10L)).thenReturn(List.of(activeJob));
            when(entitlementService.getMaxConcurrentActiveJobs(10L)).thenReturn(10);

            ResponseEntity<ApiResponse<CompanyJobDashboardDto>> response = companyJobController.getDashboardSummary(10L);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData().getStats().getActiveJobs()).isEqualTo(1);
        }
    }
}
