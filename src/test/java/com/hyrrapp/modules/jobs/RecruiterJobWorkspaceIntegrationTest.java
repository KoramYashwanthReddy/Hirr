package com.hyrrapp.modules.jobs;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.calendar.repository.CalendarEventRepository;
import com.hyrrapp.modules.calendar.repository.CalendarRepository;
import com.hyrrapp.modules.company.dto.JobActivityDto;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.jobs.dto.*;
import com.hyrrapp.modules.jobs.enums.JobPostingStatus;
import com.hyrrapp.modules.jobs.service.JobManagementService;
import com.hyrrapp.modules.recruiter.controller.RecruiterController;
import com.hyrrapp.modules.recommendation.service.HiringActionRecommendationService;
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
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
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
@DisplayName("Module 12 — Recruiter Job Management Workspace Integration & Security Tests")
class RecruiterJobWorkspaceIntegrationTest {

    @Mock private JobPostingRepository jobPostingRepository;
    @Mock private JobApplicationRepository jobApplicationRepository;
    @Mock private InterviewRepository interviewRepository;
    @Mock private UserRepository userRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private CompanyAccessPolicyService companyAccessPolicyService;
    @Mock private CacheInvalidationService cacheInvalidationService;
    @Mock private CalendarRepository calendarRepository;
    @Mock private CalendarEventRepository calendarEventRepository;
    @Mock private HiringActionRecommendationService actionService;
    @Mock private ApplicationRecruiterAuthorization applicationRecruiterAuthorization;
    @Mock private JobManagementService jobManagementService;

    private RecruiterController recruiterController;

    private UserPrincipal recruiterPrincipal;
    private UserPrincipal adminPrincipal;
    private User recruiterUser;
    private User adminUser;
    private Company companyA;
    private Company companyB;
    private JobPosting activeJob;
    private JobPosting draftJob;
    private JobPosting pendingJob;

    @BeforeEach
    void setUp() {
        recruiterController = new RecruiterController(
                jobPostingRepository,
                jobApplicationRepository,
                interviewRepository,
                userRepository,
                companyRepository,
                companyMemberRepository,
                companyAccessPolicyService,
                cacheInvalidationService,
                calendarRepository,
                calendarEventRepository,
                actionService,
                applicationRecruiterAuthorization,
                jobManagementService
        );

        companyA = new Company();
        companyA.setId(10L);
        companyA.setName("Acme Corporation");

        companyB = new Company();
        companyB.setId(20L);
        companyB.setName("Globex Corp");

        recruiterUser = new User();
        recruiterUser.setId(201L);
        recruiterUser.setEmail("recruiter@acme.com");
        recruiterUser.setName("Jane Recruiter");
        recruiterUser.setRole(Role.RECRUITER);
        recruiterUser.setEnabled(true);

        recruiterPrincipal = UserPrincipal.builder()
                .id(201L)
                .email("recruiter@acme.com")
                .role(Role.RECRUITER)
                .enabled(true)
                .authorities(List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_RECRUITER")))
                .build();

        adminUser = new User();
        adminUser.setId(101L);
        adminUser.setEmail("admin@acme.com");
        adminUser.setName("Alex Admin");
        adminUser.setRole(Role.COMPANY_ADMIN);
        adminUser.setEnabled(true);

        adminPrincipal = UserPrincipal.builder()
                .id(101L)
                .email("admin@acme.com")
                .role(Role.COMPANY_ADMIN)
                .enabled(true)
                .authorities(List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_COMPANY_ADMIN")))
                .build();

        CompanyMember recruiterMember = new CompanyMember();
        recruiterMember.setId(1L);
        recruiterMember.setCompany(companyA);
        recruiterMember.setUser(recruiterUser);
        recruiterMember.setRole(CompanyRole.RECRUITER);
        recruiterMember.setStatus(CompanyMemberStatus.ACTIVE);

        CompanyMember adminMember = new CompanyMember();
        adminMember.setId(2L);
        adminMember.setCompany(companyA);
        adminMember.setUser(adminUser);
        adminMember.setRole(CompanyRole.COMPANY_ADMIN);
        adminMember.setStatus(CompanyMemberStatus.ACTIVE);

        when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(recruiterUser));
        when(userRepository.findByEmail("admin@acme.com")).thenReturn(Optional.of(adminUser));
        when(companyMemberRepository.findByUserId(201L)).thenReturn(List.of(recruiterMember));
        when(companyMemberRepository.findByUserId(101L)).thenReturn(List.of(adminMember));
        when(companyMemberRepository.findByCompanyIdAndUserId(10L, 201L)).thenReturn(Optional.of(recruiterMember));
        when(companyMemberRepository.findByCompanyIdAndUserId(10L, 101L)).thenReturn(Optional.of(adminMember));

        activeJob = new JobPosting();
        activeJob.setId(1001L);
        activeJob.setCompanyId(10L);
        activeJob.setCompany("Acme Corporation");
        activeJob.setTitle("Senior Full Stack Engineer");
        activeJob.setDepartment("Engineering");
        activeJob.setLocation("Bangalore, KA");
        activeJob.setEmploymentType("Full-time");
        activeJob.setStatus("ACTIVE");
        activeJob.setAssignedRecruiterId(201L);
        activeJob.setAssignedRecruiterName("Jane Recruiter");
        activeJob.setApplicationsCount(12);
        activeJob.setViewsCount(140);
        activeJob.setPublishedAt(LocalDateTime.now().minusDays(3));
        activeJob.setCreatedAt(LocalDateTime.now().minusDays(5));
        activeJob.setVersion(1L);

        draftJob = new JobPosting();
        draftJob.setId(1002L);
        draftJob.setCompanyId(10L);
        draftJob.setCompany("Acme Corporation");
        draftJob.setTitle("Backend Engineer (Java)");
        draftJob.setDepartment("Engineering");
        draftJob.setLocation("Remote");
        draftJob.setEmploymentType("Full-time");
        draftJob.setStatus("DRAFT");
        draftJob.setAssignedRecruiterId(201L);
        draftJob.setAssignedRecruiterName("Jane Recruiter");
        draftJob.setApplicationsCount(0);
        draftJob.setViewsCount(0);
        draftJob.setCreatedAt(LocalDateTime.now().minusDays(1));
        draftJob.setVersion(0L);

        pendingJob = new JobPosting();
        pendingJob.setId(1003L);
        pendingJob.setCompanyId(10L);
        pendingJob.setCompany("Acme Corporation");
        pendingJob.setTitle("DevOps Architect");
        pendingJob.setDepartment("Infrastructure");
        pendingJob.setLocation("Hyderabad, TS");
        pendingJob.setEmploymentType("Full-time");
        pendingJob.setStatus("PENDING_APPROVAL");
        pendingJob.setAssignedRecruiterId(201L);
        pendingJob.setAssignedRecruiterName("Jane Recruiter");
        pendingJob.setApplicationsCount(0);
        pendingJob.setViewsCount(0);
        pendingJob.setCreatedAt(LocalDateTime.now().minusDays(1));
        pendingJob.setVersion(0L);
    }

    @Nested
    @DisplayName("1. Dashboard Metrics & Zero-State Tests")
    class DashboardTests {

        @Test
        @DisplayName("Should compute live recruiter dashboard KPIs with assigned job statistics")
        void testComputeRecruiterDashboardKPIs() {
            when(jobPostingRepository.countByCompanyId(10L)).thenReturn(10L);
            when(jobPostingRepository.countByCompanyIdAndStatus(10L, "ACTIVE")).thenReturn(5L);
            when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(10L, "DRAFT")).thenReturn(2L);
            when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(10L, "PENDING_APPROVAL")).thenReturn(1L);
            when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(10L, "PAUSED")).thenReturn(1L);
            when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(10L, "CLOSED")).thenReturn(1L);

            when(jobPostingRepository.countByCompanyIdAndAssignedRecruiterId(10L, 201L)).thenReturn(4L);
            when(jobPostingRepository.countByCompanyIdAndAssignedRecruiterIdAndStatusIgnoreCase(10L, 201L, "ACTIVE")).thenReturn(3L);

            when(jobApplicationRepository.countByCompanyId(10L)).thenReturn(45L);
            when(interviewRepository.countByApplicationCompanyIdAndStatus(10L, InterviewStatus.SCHEDULED)).thenReturn(8L);

            ResponseEntity<ApiResponse<Map<String, Object>>> response = recruiterController.getRecruiterDashboard(recruiterPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            Map<String, Object> stats = response.getBody().getData();
            assertThat(stats.get("totalJobs")).isEqualTo(10L);
            assertThat(stats.get("activeJobs")).isEqualTo(5L);
            assertThat(stats.get("assignedJobs")).isEqualTo(4L);
            assertThat(stats.get("activeAssignedJobs")).isEqualTo(3L);
            assertThat(stats.get("draftJobs")).isEqualTo(2L);
            assertThat(stats.get("pendingApprovalJobs")).isEqualTo(1L);
            assertThat(stats.get("pausedJobs")).isEqualTo(1L);
            assertThat(stats.get("closedJobs")).isEqualTo(1L);
            assertThat(stats.get("totalApplications")).isEqualTo(45L);
            assertThat(stats.get("scheduledInterviews")).isEqualTo(8L);
        }

        @Test
        @DisplayName("Should return clean zeros for empty company zero-state without mock data")
        void testZeroStateRecruiterDashboard() {
            when(jobPostingRepository.countByCompanyId(10L)).thenReturn(0L);
            when(jobPostingRepository.countByCompanyIdAndStatus(10L, "ACTIVE")).thenReturn(0L);
            when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(10L, "DRAFT")).thenReturn(0L);
            when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(10L, "PENDING_APPROVAL")).thenReturn(0L);
            when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(10L, "PAUSED")).thenReturn(0L);
            when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(10L, "CLOSED")).thenReturn(0L);
            when(jobPostingRepository.countByCompanyIdAndAssignedRecruiterId(10L, 201L)).thenReturn(0L);
            when(jobPostingRepository.countByCompanyIdAndAssignedRecruiterIdAndStatusIgnoreCase(10L, 201L, "ACTIVE")).thenReturn(0L);
            when(jobApplicationRepository.countByCompanyId(10L)).thenReturn(0L);
            when(interviewRepository.countByApplicationCompanyIdAndStatus(10L, InterviewStatus.SCHEDULED)).thenReturn(0L);

            ResponseEntity<ApiResponse<Map<String, Object>>> response = recruiterController.getRecruiterDashboard(recruiterPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            Map<String, Object> stats = response.getBody().getData();
            assertThat(stats.get("totalJobs")).isEqualTo(0L);
            assertThat(stats.get("assignedJobs")).isEqualTo(0L);
            assertThat(stats.get("activeAssignedJobs")).isEqualTo(0L);
            assertThat(stats.get("totalApplications")).isEqualTo(0L);
        }
    }

    @Nested
    @DisplayName("2. Assigned Jobs & Search Filtering Tests")
    class SearchAndFilterTests {

        @Test
        @DisplayName("Should filter jobs with assignedOnly flag matching authenticated recruiter ID")
        void testSearchJobsWithAssignedOnly() {
            JobResponse assignedResp = JobDtoMapper.toResponse(activeJob);
            PageResponse<JobResponse> pageResponse = PageResponse.<JobResponse>builder()
                    .content(List.of(assignedResp))
                    .page(0)
                    .size(10)
                    .totalElements(1L)
                    .totalPages(1)
                    .last(true)
                    .build();

            when(jobManagementService.searchJobs(
                    eq(10L), eq(201L), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), any()))
                    .thenReturn(pageResponse);

            ResponseEntity<ApiResponse<PageResponse<JobResponse>>> response = recruiterController.getJobs(
                    0, 10, null, null, null, null, true, null, recruiterPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody().getData().getContent()).hasSize(1);
            assertThat(response.getBody().getData().getContent().get(0).getAssignedRecruiterId()).isEqualTo(201L);

            verify(jobManagementService).searchJobs(
                    eq(10L), eq(201L), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), any());
        }

        @Test
        @DisplayName("Should pass multi-dimensional filters (query, department, status, location) to search service")
        void testSearchJobsWithFilters() {
            PageResponse<JobResponse> pageResponse = PageResponse.<JobResponse>builder()
                    .content(List.of(JobDtoMapper.toResponse(activeJob)))
                    .page(0)
                    .size(10)
                    .totalElements(1L)
                    .totalPages(1)
                    .last(true)
                    .build();

            when(jobManagementService.searchJobs(
                    eq(10L), eq(201L), isNull(), eq("Java"), eq("ACTIVE"), eq("Engineering"), eq("Bangalore"), isNull(), any()))
                    .thenReturn(pageResponse);

            ResponseEntity<ApiResponse<PageResponse<JobResponse>>> response = recruiterController.getJobs(
                    0, 10, "Java", "ACTIVE", "Engineering", "Bangalore", true, null, recruiterPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            verify(jobManagementService).searchJobs(
                    eq(10L), eq(201L), isNull(), eq("Java"), eq("ACTIVE"), eq("Engineering"), eq("Bangalore"), isNull(), any());
        }
    }

    @Nested
    @DisplayName("3. Draft Creation & Clean Duplication Tests")
    class CreationAndDuplicationTests {

        @Test
        @DisplayName("Should create job requisition with assigned recruiter context")
        void testCreateDraftRequisition() {
            JobCreateRequest request = JobCreateRequest.builder()
                    .companyId(10L)
                    .title("Cloud Infrastructure Engineer")
                    .department("Infrastructure")
                    .location("Remote")
                    .employmentType("Full-time")
                    .status("DRAFT")
                    .assignedRecruiterId(201L)
                    .assignedRecruiterName("Jane Recruiter")
                    .build();

            JobPosting created = new JobPosting();
            created.setId(1004L);
            created.setCompanyId(10L);
            created.setTitle(request.getTitle());
            created.setStatus("DRAFT");
            created.setAssignedRecruiterId(201L);
            created.setAssignedRecruiterName("Jane Recruiter");

            when(jobManagementService.createJob(any(JobCreateRequest.class), eq("recruiter@acme.com"), eq(201L)))
                    .thenReturn(JobDtoMapper.toResponse(created));

            ResponseEntity<ApiResponse<JobResponse>> response = recruiterController.createJob(request, recruiterPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody().getData().getTitle()).isEqualTo("Cloud Infrastructure Engineer");
            assertThat(response.getBody().getData().getAssignedRecruiterId()).isEqualTo(201L);
        }

        @Test
        @DisplayName("Should duplicate job cleanly into fresh DRAFT with reset metrics and (Copy) title")
        void testCleanJobDuplication() {
            when(jobPostingRepository.findById(1001L)).thenReturn(Optional.of(activeJob));

            JobPosting copied = new JobPosting();
            copied.setId(1005L);
            copied.setCompanyId(10L);
            copied.setTitle("Senior Full Stack Engineer (Copy)");
            copied.setStatus("DRAFT");
            copied.setApplicationsCount(0);
            copied.setViewsCount(0);
            copied.setAssignedRecruiterId(201L);

            when(jobManagementService.createJob(any(JobCreateRequest.class), eq("recruiter@acme.com"), eq(201L)))
                    .thenReturn(JobDtoMapper.toResponse(copied));

            ResponseEntity<ApiResponse<JobResponse>> response = recruiterController.duplicateJob(1001L, recruiterPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            JobResponse duplicated = response.getBody().getData();
            assertThat(duplicated.getTitle()).contains("(Copy)");
            assertThat(duplicated.getStatus()).isEqualTo("DRAFT");
            assertThat(duplicated.getApplicationsCount()).isEqualTo(0);
            assertThat(duplicated.getViewsCount()).isEqualTo(0);
        }
    }

    @Nested
    @DisplayName("4. Job Lifecycle & Approval Boundary Tests")
    class LifecycleTests {

        @Test
        @DisplayName("Should submit draft job for approval transitioning to PENDING_APPROVAL")
        void testSubmitForApprovalLifecycle() {
            when(jobPostingRepository.findById(1002L)).thenReturn(Optional.of(draftJob));

            JobPosting submitted = new JobPosting();
            submitted.setId(1002L);
            submitted.setCompanyId(10L);
            submitted.setStatus("PENDING_APPROVAL");

            when(jobManagementService.submitForApproval(eq(1002L), eq("recruiter@acme.com"), eq(201L), eq(10L), any()))
                    .thenReturn(JobDtoMapper.toResponse(submitted));

            ResponseEntity<ApiResponse<JobResponse>> response = recruiterController.submitForApproval(
                    1002L, JobApprovalRequest.builder().version(0L).build(), recruiterPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody().getData().getStatus()).isEqualTo("PENDING_APPROVAL");
        }

        @Test
        @DisplayName("Standard Recruiter cannot approve requisition: should throw AccessDeniedException")
        void testRecruiterCannotApproveRequisition() {
            when(jobPostingRepository.findById(1003L)).thenReturn(Optional.of(pendingJob));

            assertThatThrownBy(() -> recruiterController.approveJob(1003L, JobApprovalRequest.builder().build(), recruiterPrincipal))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Recruiters cannot approve requisitions");
        }

        @Test
        @DisplayName("Standard Recruiter cannot reject requisition: should throw AccessDeniedException")
        void testRecruiterCannotRejectRequisition() {
            when(jobPostingRepository.findById(1003L)).thenReturn(Optional.of(pendingJob));

            assertThatThrownBy(() -> recruiterController.rejectJob(1003L, JobApprovalRequest.builder().reason("Budget cuts").build(), recruiterPrincipal))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Recruiters cannot reject requisitions");
        }

        @Test
        @DisplayName("Company Admin can approve requisition successfully")
        void testCompanyAdminCanApproveRequisition() {
            when(jobPostingRepository.findById(1003L)).thenReturn(Optional.of(pendingJob));

            JobPosting approved = new JobPosting();
            approved.setId(1003L);
            approved.setCompanyId(10L);
            approved.setStatus("ACTIVE");

            when(jobManagementService.approveJob(eq(1003L), anyString(), eq("admin@acme.com"), eq(101L), eq(10L), any()))
                    .thenReturn(JobDtoMapper.toResponse(approved));

            ResponseEntity<ApiResponse<JobResponse>> response = recruiterController.approveJob(
                    1003L, JobApprovalRequest.builder().notes("Looks good").build(), adminPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody().getData().getStatus()).isEqualTo("ACTIVE");
        }

        @Test
        @DisplayName("Should pause and resume active job requisition")
        void testPauseAndResumeLifecycle() {
            when(jobPostingRepository.findById(1001L)).thenReturn(Optional.of(activeJob));

            JobPosting paused = new JobPosting();
            paused.setId(1001L);
            paused.setStatus("PAUSED");

            when(jobManagementService.pauseJob(eq(1001L), anyString(), eq(201L), eq(10L)))
                    .thenReturn(JobDtoMapper.toResponse(paused));

            ResponseEntity<ApiResponse<JobResponse>> pauseResp = recruiterController.pauseJob(1001L, recruiterPrincipal);
            assertThat(pauseResp.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(pauseResp.getBody().getData().getStatus()).isEqualTo("PAUSED");

            JobPosting resumed = new JobPosting();
            resumed.setId(1001L);
            resumed.setStatus("ACTIVE");

            when(jobManagementService.resumeJob(eq(1001L), anyString(), eq(201L), eq(10L), any()))
                    .thenReturn(JobDtoMapper.toResponse(resumed));

            ResponseEntity<ApiResponse<JobResponse>> resumeResp = recruiterController.resumeJob(
                    1001L, JobStatusUpdateRequest.builder().build(), recruiterPrincipal);
            assertThat(resumeResp.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(resumeResp.getBody().getData().getStatus()).isEqualTo("ACTIVE");
        }

        @Test
        @DisplayName("Should close and reopen job requisition")
        void testCloseAndReopenLifecycle() {
            when(jobPostingRepository.findById(1001L)).thenReturn(Optional.of(activeJob));

            JobPosting closed = new JobPosting();
            closed.setId(1001L);
            closed.setStatus("CLOSED");

            when(jobManagementService.closeJob(eq(1001L), anyString(), anyString(), eq(201L), eq(10L), any()))
                    .thenReturn(JobDtoMapper.toResponse(closed));

            ResponseEntity<ApiResponse<JobResponse>> closeResp = recruiterController.closeJob(
                    1001L, JobStatusUpdateRequest.builder().reason("Position filled").build(), recruiterPrincipal);
            assertThat(closeResp.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(closeResp.getBody().getData().getStatus()).isEqualTo("CLOSED");

            JobPosting reopened = new JobPosting();
            reopened.setId(1001L);
            reopened.setStatus("ACTIVE");

            when(jobManagementService.reopenJob(eq(1001L), anyString(), eq(201L), eq(10L), any()))
                    .thenReturn(JobDtoMapper.toResponse(reopened));

            ResponseEntity<ApiResponse<JobResponse>> reopenResp = recruiterController.reopenJob(
                    1001L, JobStatusUpdateRequest.builder().build(), recruiterPrincipal);
            assertThat(reopenResp.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(reopenResp.getBody().getData().getStatus()).isEqualTo("ACTIVE");
        }
    }

    @Nested
    @DisplayName("5. Tenant Isolation & Activity Tests")
    class SecurityAndActivityTests {

        @Test
        @DisplayName("Recruiter cannot read or pause a job assigned to a teammate")
        void testAssignedJobBoundary() {
            JobPosting teammateJob = new JobPosting();
            teammateJob.setId(2002L);
            teammateJob.setCompanyId(10L);
            teammateJob.setAssignedRecruiterId(202L);
            when(jobPostingRepository.findById(2002L)).thenReturn(Optional.of(teammateJob));

            assertThatThrownBy(() -> recruiterController.getJobById(2002L, recruiterPrincipal))
                    .isInstanceOf(ResourceNotFoundException.class);
            assertThatThrownBy(() -> recruiterController.pauseJob(2002L, recruiterPrincipal))
                    .isInstanceOf(ResourceNotFoundException.class);
            verify(jobManagementService, never()).pauseJob(eq(2002L), any(), any(), any());
        }

        @Test
        @DisplayName("Cross-tenant isolation: recruiter from Company A accessing Company B job should be blocked")
        void testCrossTenantIsolation() {
            JobPosting foreignJob = new JobPosting();
            foreignJob.setId(2001L);
            foreignJob.setCompanyId(20L); // Company B
            foreignJob.setTitle("Foreign Job Requisition");

            when(jobPostingRepository.findById(2001L)).thenReturn(Optional.of(foreignJob));

            assertThatThrownBy(() -> recruiterController.pauseJob(2001L, recruiterPrincipal))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("Access denied: you do not have active membership in company 20");
        }

        @Test
        @DisplayName("Should retrieve formatted audit timeline events for job")
        void testGetJobActivity() {
            when(jobPostingRepository.findById(1001L)).thenReturn(Optional.of(activeJob));

            ResponseEntity<ApiResponse<List<JobActivityDto>>> response = recruiterController.getJobActivity(1001L, recruiterPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            List<JobActivityDto> activities = response.getBody().getData();
            assertThat(activities).isNotEmpty();
            assertThat(activities.stream().anyMatch(a -> a.getAction().equals("CREATED"))).isTrue();
            assertThat(activities.stream().anyMatch(a -> a.getAction().equals("PUBLISHED"))).isTrue();
        }

        @Test
        @DisplayName("Should retrieve active company team members for collaboration")
        void testGetRecruiterTeam() {
            CompanyMember member1 = new CompanyMember();
            member1.setUser(recruiterUser);
            member1.setRole(CompanyRole.RECRUITER);

            CompanyMember member2 = new CompanyMember();
            member2.setUser(adminUser);
            member2.setRole(CompanyRole.COMPANY_ADMIN);

            when(companyMemberRepository.findByCompanyIdAndStatus(10L, CompanyMemberStatus.ACTIVE))
                    .thenReturn(List.of(member1, member2));

            ResponseEntity<ApiResponse<List<Map<String, Object>>>> response = recruiterController.getRecruiterTeam(10L, recruiterPrincipal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            List<Map<String, Object>> team = response.getBody().getData();
            assertThat(team).hasSize(2);
            assertThat(team.get(0).get("name")).isEqualTo("Jane Recruiter");
            assertThat(team.get(0).get("role")).isEqualTo("RECRUITER");
        }
    }
}
