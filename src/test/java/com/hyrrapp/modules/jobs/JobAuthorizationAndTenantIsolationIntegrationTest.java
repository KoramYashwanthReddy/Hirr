package com.hyrrapp.modules.jobs;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.CompanyAccessPolicyDto;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.jobs.controller.JobManagementController;
import com.hyrrapp.modules.user.controller.UserJobController;
import com.hyrrapp.modules.jobs.dto.*;
import com.hyrrapp.modules.jobs.repository.JobPostingQuotaRepository;
import com.hyrrapp.modules.jobs.security.JobAuthorizationService;
import com.hyrrapp.modules.jobs.security.JobAuthorizationServiceImpl;
import com.hyrrapp.modules.jobs.service.JobManagementService;
import com.hyrrapp.modules.jobs.service.impl.JobManagementServiceImpl;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 08: Job Authorization, RBAC, Tenant Isolation & Ownership Security Test Suite.
 * Validates:
 * 1. Public user access controls & private job concealment (404 Not Found).
 * 2. Individual job poster ownership and IDOR immunity.
 * 3. Cross-tenant isolation (Company A vs Company B).
 * 4. Role boundaries (Company Owner, Admin, Recruiter, Hiring Manager, Interviewer).
 * 5. Server-side identity enforcement against client-supplied ownership tampering.
 * 6. Audit logging of security denials with HIGH severity.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Module 08: Job Authorization, RBAC & Tenant Isolation Integration Tests")
class JobAuthorizationAndTenantIsolationIntegrationTest {

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private CompanyAccessPolicyService companyAccessPolicyService;

    @Mock
    private SuperAdminAuditLogService superAdminAuditLogService;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    @Mock
    private ObjectProvider<SuperAdminAuditLogService> auditLogServiceProvider;

    @Mock
    private ObjectProvider<CacheInvalidationService> cacheInvalidationServiceProvider;

    private JobAuthorizationService jobAuthorizationService;
    private JobManagementServiceImpl jobManagementService;
    private JobManagementController jobManagementController;
    private UserJobController userJobController;

    private UserPrincipal userPrincipalIndividualA;
    private UserPrincipal userPrincipalIndividualB;
    private UserPrincipal userPrincipalRecruiterA;
    private UserPrincipal userPrincipalRecruiterB;
    private UserPrincipal userPrincipalInterviewerA;
    private UserPrincipal userPrincipalHiringManagerA;
    private UserPrincipal userPrincipalOwnerA;
    private UserPrincipal userPrincipalAdmin;

    @BeforeEach
    void setUp() {
        lenient().when(auditLogServiceProvider.getIfAvailable()).thenReturn(superAdminAuditLogService);
        lenient().when(cacheInvalidationServiceProvider.getIfAvailable()).thenReturn(cacheInvalidationService);

        jobAuthorizationService = new JobAuthorizationServiceImpl(
                companyMemberRepository,
                companyAccessPolicyService,
                userRepository,
                auditLogServiceProvider
        );

        jobManagementService = new JobManagementServiceImpl(
                jobPostingRepository,
                companyRepository,
                null,
                companyAccessPolicyService,
                null,
                null,
                null, // outboxServiceProvider
                cacheInvalidationServiceProvider,
                auditLogServiceProvider,
                null // jobFormRepositoryProvider
        );
        jobManagementService.setUserRepository(userRepository);

        jobManagementController = new JobManagementController(jobManagementService);
        jobManagementController.setJobAuthorizationService(jobAuthorizationService);

        userJobController = new UserJobController(
                jobPostingRepository,
                null,
                null,
                null,
                null,
                jobAuthorizationService
        );

        // Actor Principals
        userPrincipalIndividualA = UserPrincipal.builder()
                .id(101L).email("individualA@example.com").role(Role.USER).enabled(true)
                .authorities(List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_USER")))
                .build();

        userPrincipalIndividualB = UserPrincipal.builder()
                .id(102L).email("individualB@example.com").role(Role.USER).enabled(true)
                .authorities(List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_USER")))
                .build();

        userPrincipalRecruiterA = UserPrincipal.builder()
                .id(201L).email("recruiterA@companyA.com").role(Role.RECRUITER).enabled(true)
                .authorities(List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_RECRUITER")))
                .build();

        userPrincipalRecruiterB = UserPrincipal.builder()
                .id(202L).email("recruiterB@companyB.com").role(Role.RECRUITER).enabled(true)
                .authorities(List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_RECRUITER")))
                .build();

        userPrincipalInterviewerA = UserPrincipal.builder()
                .id(203L).email("interviewerA@companyA.com").role(Role.INTERVIEWER).enabled(true)
                .authorities(List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_INTERVIEWER")))
                .build();

        userPrincipalHiringManagerA = UserPrincipal.builder()
                .id(204L).email("hiringManagerA@companyA.com").role(Role.HIRING_MANAGER).enabled(true)
                .authorities(List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_HIRING_MANAGER")))
                .build();

        userPrincipalOwnerA = UserPrincipal.builder()
                .id(205L).email("ownerA@companyA.com").role(Role.COMPANY_OWNER).enabled(true)
                .authorities(List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_COMPANY_OWNER")))
                .build();

        userPrincipalAdmin = UserPrincipal.builder()
                .id(999L).email("admin@hyrrapp.com").role(Role.ADMIN).enabled(true)
                .authorities(List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();
    }

    @Nested
    @DisplayName("1. Public User Discovery & Private Resource Concealment")
    class PublicUserDiscoveryTests {

        @Test
        @DisplayName("Public user can view ACTIVE unexpired job")
        void testPublicUser_CanViewActiveJob() {
            JobPosting activeJob = JobPosting.builder()
                    .id(1L)
                    .title("Senior Cloud Architect")
                    .status("ACTIVE")
                    .approvalStatus("APPROVED")
                    .expiresAt(LocalDateTime.now().plusDays(20))
                    .companyId(10L)
                    .build();

            when(jobPostingRepository.findPublicJobById(1L)).thenReturn(Optional.of(activeJob));

            ResponseEntity<ApiResponse<JobPosting>> response = userJobController.getJobById(1L, null);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData().getTitle()).isEqualTo("Senior Cloud Architect");
        }

        @Test
        @DisplayName("Public user cannot view DRAFT job (concealed with 404)")
        void testPublicUser_CannotViewDraftJob_Returns404() {
            when(jobPostingRepository.findPublicJobById(2L)).thenReturn(Optional.empty());

            ResponseEntity<ApiResponse<JobPosting>> response = userJobController.getJobById(2L, null);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        }

        @Test
        @DisplayName("Public user cannot view PENDING_APPROVAL job (concealed with 404)")
        void testPublicUser_CannotViewPendingApprovalJob_Returns404() {
            when(jobPostingRepository.findPublicJobById(3L)).thenReturn(Optional.empty());

            ResponseEntity<ApiResponse<JobPosting>> response = userJobController.getJobById(3L, null);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        }

        @Test
        @DisplayName("Public user cannot view EXPIRED job (concealed with 404)")
        void testPublicUser_CannotViewExpiredJob_Returns404() {
            when(jobPostingRepository.findPublicJobById(4L)).thenReturn(Optional.empty());

            ResponseEntity<ApiResponse<JobPosting>> response = userJobController.getJobById(4L, null);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        }
    }

    @Nested
    @DisplayName("2. Individual Job Poster Ownership & IDOR Protection")
    class IndividualPosterOwnershipTests {

        @Test
        @DisplayName("Individual poster can view and edit their own job")
        void testIndividualPoster_CanManageOwnJob() {
            JobPosting ownJob = JobPosting.builder()
                    .id(10L)
                    .title("Freelance Graphic Designer")
                    .status("DRAFT")
                    .userId(101L)
                    .version(1L)
                    .build();

            when(jobPostingRepository.findById(10L)).thenReturn(Optional.of(ownJob));
            when(jobPostingRepository.save(any(JobPosting.class))).thenReturn(ownJob);

            JobResponse response = jobManagementService.getJobById(10L, null, "individualA@example.com", 101L);
            assertThat(response.getId()).isEqualTo(10L);

            JobUpdateRequest updateReq = JobUpdateRequest.builder()
                    .title("Freelance Senior Graphic Designer")
                    .version(1L)
                    .build();

            JobResponse updated = jobManagementService.updateJob(10L, updateReq, "individualA@example.com", 101L);
            assertThat(updated).isNotNull();
        }

        @Test
        @DisplayName("Individual poster cannot view another poster's private job (throws UnauthorizedException)")
        void testIndividualPoster_CannotViewAnotherUsersJob() {
            JobPosting otherJob = JobPosting.builder()
                    .id(11L)
                    .title("Private Personal Job")
                    .status("DRAFT")
                    .userId(102L)
                    .build();

            when(jobPostingRepository.findById(11L)).thenReturn(Optional.of(otherJob));

            assertThatThrownBy(() ->
                    jobManagementService.getJobById(11L, null, "individualA@example.com", 101L))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("do not own job posting");
        }

        @Test
        @DisplayName("Individual poster cannot edit another poster's job (throws UnauthorizedException)")
        void testIndividualPoster_CannotEditAnotherUsersJob() {
            JobPosting otherJob = JobPosting.builder()
                    .id(12L)
                    .title("User B Job")
                    .status("DRAFT")
                    .userId(102L)
                    .version(1L)
                    .build();

            when(jobPostingRepository.findById(12L)).thenReturn(Optional.of(otherJob));

            JobUpdateRequest updateReq = JobUpdateRequest.builder().title("Hacked Title").version(1L).build();

            assertThatThrownBy(() ->
                    jobManagementService.updateJob(12L, updateReq, "individualA@example.com", 101L))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("do not own job posting");
        }

        @Test
        @DisplayName("Client-supplied ownerId tampering in createJob is ignored; server binds authenticated principal")
        void testCreateJob_IgnoresClientSuppliedOwnerId() {
            JobCreateRequest request = JobCreateRequest.builder()
                    .title("Software Engineer")
                    .userId(99999L) // malicious attempt to impersonate another user
                    .department("Engineering")
                    .location("Remote")
                    .employmentType("Full-time")
                    .description("Role description")
                    .build();

            JobPosting savedEntity = JobPosting.builder()
                    .id(50L)
                    .title("Software Engineer")
                    .userId(101L)
                    .status("ACTIVE")
                    .version(1L)
                    .build();

            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(invocation -> {
                JobPosting entity = invocation.getArgument(0);
                assertThat(entity.getUserId()).isEqualTo(101L); // Verified server-side binding!
                return savedEntity;
            });

            ResponseEntity<ApiResponse<JobResponse>> response = jobManagementController.createJob(request, userPrincipalIndividualA);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(response.getBody().getData().getUserId()).isEqualTo(101L);
        }

        @Test
        @DisplayName("Ownership reassignment in updateJob is strictly forbidden")
        void testUpdateJob_ReassignOwnerForbidden() {
            JobPosting existing = JobPosting.builder()
                    .id(15L)
                    .title("My Job")
                    .status("DRAFT")
                    .userId(101L)
                    .version(1L)
                    .build();

            when(jobPostingRepository.findById(15L)).thenReturn(Optional.of(existing));

            JobUpdateRequest updateReq = JobUpdateRequest.builder()
                    .userId(102L) // attempt reassignment
                    .version(1L)
                    .build();

            assertThatThrownBy(() ->
                    jobManagementService.updateJob(15L, updateReq, "individualA@example.com", 101L))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Cannot reassign job ownership userId");
        }
    }

    @Nested
    @DisplayName("3. Cross-Tenant Isolation (Company A vs Company B)")
    class CrossTenantIsolationTests {

        @Test
        @DisplayName("Company A user cannot view Company B's private job")
        void testCompanyAUser_CannotViewCompanyBJob() {
            JobPosting companyBJob = JobPosting.builder()
                    .id(20L)
                    .title("Company B Secret Requisition")
                    .companyId(200L) // Company B
                    .status("DRAFT")
                    .build();

            when(companyMemberRepository.findByCompanyIdAndUserId(200L, 201L)).thenReturn(Optional.empty());

            boolean canView = jobAuthorizationService.canViewJob(companyBJob, userPrincipalRecruiterA);
            assertThat(canView).isFalse();

            assertThatThrownBy(() ->
                    jobAuthorizationService.checkCanViewJob(companyBJob, userPrincipalRecruiterA))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Job posting not found");
        }

        @Test
        @DisplayName("Company A user cannot edit Company B's job")
        void testCompanyAUser_CannotEditCompanyBJob() {
            JobPosting companyBJob = JobPosting.builder()
                    .id(21L)
                    .title("Company B Job")
                    .companyId(200L)
                    .status("DRAFT")
                    .version(1L)
                    .build();

            when(jobPostingRepository.findById(21L)).thenReturn(Optional.of(companyBJob));
            doThrow(new UnauthorizedException("Access denied: you do not have recruitment access to company 200"))
                    .when(companyAccessPolicyService).enforceRecruitmentAccess(200L, "recruiterA@companyA.com", "UPDATE_JOB");

            JobUpdateRequest req = JobUpdateRequest.builder().title("Company B Hacked").version(1L).build();

            assertThatThrownBy(() ->
                    jobManagementService.updateJob(21L, req, "recruiterA@companyA.com", 201L))
                    .isInstanceOf(UnauthorizedException.class);
        }

        @Test
        @DisplayName("Company A user cannot list Company B's management jobs")
        void testCompanyAUser_CannotListCompanyBJobs() {
            when(companyMemberRepository.findByCompanyIdAndUserId(200L, 201L)).thenReturn(Optional.empty());

            assertThatThrownBy(() ->
                    jobManagementController.getCompanyJobs(200L, 0, 10, null, null, null, null, userPrincipalRecruiterA))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("Access denied: you do not have active membership");
        }

        @Test
        @DisplayName("getDrafts does not leak Company B's drafts to Company A")
        void testGetDrafts_EnforcesCompanyAccess() {
            when(companyMemberRepository.findByCompanyIdAndUserId(200L, 201L)).thenReturn(Optional.empty());

            assertThatThrownBy(() ->
                    jobManagementController.getDrafts(200L, 0, 10, userPrincipalRecruiterA))
                    .isInstanceOf(UnauthorizedException.class);
        }

        @Test
        @DisplayName("getDrafts without companyId returns only authenticated user's own drafts")
        void testGetDrafts_WithoutCompanyId_ReturnsUserDraftsOnly() {
            Pageable pageable = PageRequest.of(0, 10);
            when(jobPostingRepository.findByUserIdAndStatusIgnoreCase(eq(101L), eq("DRAFT"), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(JobPosting.builder().id(99L).userId(101L).status("DRAFT").build())));

            ResponseEntity<ApiResponse<PageResponse<JobResponse>>> response =
                    jobManagementController.getDrafts(null, 0, 10, userPrincipalIndividualA);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody().getData().getContent()).hasSize(1);
            assertThat(response.getBody().getData().getContent().get(0).getId()).isEqualTo(99L);
        }
    }

    @Nested
    @DisplayName("4. Role Boundaries & Least Privilege")
    class RoleBoundariesTests {

        @Test
        @DisplayName("INTERVIEWER cannot create a job requisition")
        void testInterviewer_CannotCreateJob() {
            CompanyMember member = CompanyMember.builder()
                    .role(CompanyRole.INTERVIEWER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();
            when(companyMemberRepository.findByCompanyIdAndUserId(100L, 203L)).thenReturn(Optional.of(member));

            assertThatThrownBy(() ->
                    jobAuthorizationService.checkCanCreateJob(100L, userPrincipalInterviewerA))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("interviewers cannot create job postings");
        }

        @Test
        @DisplayName("INTERVIEWER cannot approve or reject a requisition")
        void testInterviewer_CannotApproveJob() {
            JobPosting job = JobPosting.builder()
                    .id(30L)
                    .companyId(100L)
                    .status("PENDING_APPROVAL")
                    .approvalStatus("PENDING")
                    .build();

            CompanyMember member = CompanyMember.builder()
                    .role(CompanyRole.INTERVIEWER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();
            when(companyMemberRepository.findByCompanyIdAndUserId(100L, 203L)).thenReturn(Optional.of(member));

            assertThatThrownBy(() ->
                    jobAuthorizationService.checkCanApproveOrRejectJob(job, userPrincipalInterviewerA))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("Only Company Owner or Company Admin can approve or reject job requisitions");
        }

        @Test
        @DisplayName("HIRING_MANAGER cannot self-approve requisition")
        void testHiringManager_CannotApproveJob() {
            JobPosting job = JobPosting.builder()
                    .id(31L)
                    .companyId(100L)
                    .status("PENDING_APPROVAL")
                    .approvalStatus("PENDING")
                    .build();

            CompanyMember member = CompanyMember.builder()
                    .role(CompanyRole.HIRING_MANAGER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();
            when(companyMemberRepository.findByCompanyIdAndUserId(100L, 204L)).thenReturn(Optional.of(member));

            assertThatThrownBy(() ->
                    jobAuthorizationService.checkCanApproveOrRejectJob(job, userPrincipalHiringManagerA))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("Only Company Owner or Company Admin can approve or reject job requisitions");
        }

        @Test
        @DisplayName("COMPANY_OWNER or COMPANY_ADMIN can approve requisition")
        void testCompanyOwner_CanApproveJob() {
            JobPosting job = JobPosting.builder()
                    .id(32L)
                    .companyId(100L)
                    .status("PENDING_APPROVAL")
                    .approvalStatus("PENDING")
                    .build();

            CompanyMember member = CompanyMember.builder()
                    .role(CompanyRole.COMPANY_OWNER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();
            when(companyMemberRepository.findByCompanyIdAndUserId(100L, 205L)).thenReturn(Optional.of(member));

            // Should complete without exception
            jobAuthorizationService.checkCanApproveOrRejectJob(job, userPrincipalOwnerA);
        }

        @Test
        @DisplayName("RECRUITER cannot delete or archive company job posting")
        void testRecruiter_CannotDeleteOrArchiveCompanyJob() {
            JobPosting job = JobPosting.builder()
                    .id(34L)
                    .companyId(100L)
                    .status("ACTIVE")
                    .version(1L)
                    .build();

            when(jobPostingRepository.findById(34L)).thenReturn(Optional.of(job));
            when(companyAccessPolicyService.evaluateCompanyAccess(100L, "recruiterA@companyA.com"))
                    .thenReturn(CompanyAccessPolicyDto.builder().memberRole("RECRUITER").build());

            assertThatThrownBy(() ->
                    jobManagementService.deleteJob(34L, "recruiterA@companyA.com", 201L, 100L))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("Only Company Owner or Company Admin can delete company job postings");

            assertThatThrownBy(() ->
                    jobManagementService.archiveJob(34L, "recruiterA@companyA.com", 201L, 100L, 1L))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("Only Company Owner or Company Admin can archive company job postings");
        }

        @Test
        @DisplayName("COMPANY_OWNER can successfully archive company job posting")
        void testCompanyOwner_CanArchiveCompanyJob() {
            JobPosting job = JobPosting.builder()
                    .id(35L)
                    .companyId(100L)
                    .status("ACTIVE")
                    .version(1L)
                    .build();

            when(jobPostingRepository.findById(35L)).thenReturn(Optional.of(job));
            when(companyAccessPolicyService.evaluateCompanyAccess(100L, "ownerA@companyA.com"))
                    .thenReturn(CompanyAccessPolicyDto.builder().memberRole("COMPANY_OWNER").build());
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

            JobResponse response = jobManagementService.archiveJob(35L, "ownerA@companyA.com", 205L, 100L, 1L);
            assertThat(response).isNotNull();
            assertThat(response.getStatus()).isEqualTo("ARCHIVED");
        }

        @Test
        @DisplayName("Platform Super Admin can access across tenants")
        void testSuperAdmin_CanAccessAcrossTenants() {
            JobPosting job = JobPosting.builder()
                    .id(33L)
                    .companyId(100L)
                    .status("DRAFT")
                    .build();

            boolean canView = jobAuthorizationService.canViewJob(job, userPrincipalAdmin);
            assertThat(canView).isTrue();

            jobAuthorizationService.checkCanViewJob(job, userPrincipalAdmin);
            jobAuthorizationService.checkCanManageLifecycle(job, userPrincipalAdmin);
        }
    }

    @Nested
    @DisplayName("5. Security Denial Audit Observability")
    class AuditObservabilityTests {

        @Test
        @DisplayName("Security denial logs audit event with HIGH severity")
        void testSecurityDenial_LogsAuditEvent() {
            JobPosting companyBJob = JobPosting.builder()
                    .id(500L)
                    .companyId(200L)
                    .status("DRAFT")
                    .build();

            when(companyMemberRepository.findByCompanyIdAndUserId(200L, 201L)).thenReturn(Optional.empty());

            assertThatThrownBy(() ->
                    jobAuthorizationService.checkCanViewJob(companyBJob, userPrincipalRecruiterA))
                    .isInstanceOf(ResourceNotFoundException.class);

            verify(superAdminAuditLogService, atLeastOnce()).logAction(
                    eq(201L),
                    eq("recruiterA@companyA.com"),
                    eq(500L),
                    isNull(),
                    eq("SECURITY_DENIAL"),
                    contains("VIEW_JOB"),
                    eq("SECURITY"),
                    eq(AuditSeverity.HIGH),
                    eq("DENIED"),
                    eq(200L),
                    contains("500")
            );
        }
    }
}
