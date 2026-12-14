package com.hyrrapp.modules.jobs;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.billing.service.EntitlementService;
import com.hyrrapp.modules.company.dto.CompanyJobDto;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.company.service.impl.CompanyJobServiceImpl;
import com.hyrrapp.modules.jobs.controller.JobManagementController;
import com.hyrrapp.modules.jobs.dto.JobCreateRequest;
import com.hyrrapp.modules.jobs.dto.JobResponse;
import com.hyrrapp.modules.jobs.dto.JobUpdateRequest;
import com.hyrrapp.modules.jobs.entity.JobPostingQuota;
import com.hyrrapp.modules.jobs.enums.JobPostingStatus;
import com.hyrrapp.modules.jobs.exception.InvalidJobStatusTransitionException;
import com.hyrrapp.modules.jobs.repository.JobPostingQuotaRepository;
import com.hyrrapp.modules.jobs.service.JobManagementService;
import com.hyrrapp.modules.jobs.service.impl.JobManagementServiceImpl;
import com.hyrrapp.modules.superadmin.dto.SuperAdminJobResponse;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 04: Centralized Job Management Service & Shared Business Logic Test Suite")
public class JobManagementServiceIntegrationTest {

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private JobPostingQuotaRepository jobPostingQuotaRepository;

    @Mock
    private EntitlementService entitlementService;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    @Mock
    private TransactionalOutboxService transactionalOutboxService;

    @Mock
    private SuperAdminAuditLogService superAdminAuditLogService;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private CompanyAccessPolicyService companyAccessPolicyService;

    private ObjectMapper objectMapper;
    private JobManagementServiceImpl jobManagementService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();

        ObjectProvider<TransactionalOutboxService> outboxServiceProvider = mock(ObjectProvider.class);
        when(outboxServiceProvider.getIfAvailable()).thenReturn(transactionalOutboxService);

        ObjectProvider<CacheInvalidationService> cacheInvalidationServiceProvider = mock(ObjectProvider.class);
        when(cacheInvalidationServiceProvider.getIfAvailable()).thenReturn(cacheInvalidationService);

        ObjectProvider<SuperAdminAuditLogService> auditLogServiceProvider = mock(ObjectProvider.class);
        when(auditLogServiceProvider.getIfAvailable()).thenReturn(superAdminAuditLogService);

        jobManagementService = new JobManagementServiceImpl(
                jobPostingRepository,
                companyRepository,
                jobApplicationRepository,
                companyAccessPolicyService,
                entitlementService,
                jobPostingQuotaRepository,
                outboxServiceProvider,
                cacheInvalidationServiceProvider,
                auditLogServiceProvider,
                null
        );

        // Clear security context
        SecurityContextHolder.clearContext();
    }

    private void authenticateUser(String email, Long userId, Role role) {
        User user = User.builder()
                .id(userId)
                .email(email)
                .role(role)
                .build();

        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                email, null, Collections.emptyList()
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
    }

    @Nested
    @DisplayName("1. Company Job Creation via Shared Service")
    class CompanyJobCreationTests {

        @Test
        @DisplayName("WS4.01: Creates company job, enforces entitlement, emits outbox event and invalidates cache")
        void testCreateCompanyJobSuccessfully() {
            authenticateUser("employer@acme.com", 101L, Role.COMPANY_ADMIN);

            Company company = Company.builder()
                    .id(50L)
                    .name("Acme Corporation")
                    .build();
            when(companyRepository.findById(50L)).thenReturn(Optional.of(company));

            JobCreateRequest request = JobCreateRequest.builder()
                    .title("Staff Cloud Architect")
                    .description("Lead AWS and multi-cloud infrastructure.")
                    .companyId(50L)
                    .employmentType("FULL_TIME")
                    .location("Bengaluru, India")
                    .department("Infrastructure")
                    .status("PUBLISHED")
                    .build();

            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> {
                JobPosting jp = inv.getArgument(0);
                jp.setId(1001L);
                return jp;
            });

            JobResponse response = jobManagementService.createJob(request, "employer@acme.com", 101L);

            assertThat(response).isNotNull();
            assertThat(response.getId()).isEqualTo(1001L);
            assertThat(response.getTitle()).isEqualTo("Staff Cloud Architect");
            assertThat(response.getCompanyId()).isEqualTo(50L);
            assertThat(response.getCompany()).isEqualTo("Acme Corporation");
            assertThat(response.getStatus()).isEqualTo("PUBLISHED");

            // Verify company entitlement enforced
            verify(entitlementService, times(1)).enforceTotalPostingAllowance(eq(50L), anyInt());
            verify(entitlementService, times(1)).enforceJobPostingQuota(eq(50L), anyInt());

            // Verify Transactional Outbox domain event emitted
            verify(transactionalOutboxService, times(1)).recordEnvelope(any(), any(), any());

            // Verify cache invalidation
            verify(cacheInvalidationService, times(1)).invalidateJobCache(eq(50L), eq(1001L));
        }

        @Test
        @DisplayName("WS4.02: Rejects job creation if company does not exist")
        void testCreateCompanyJobFailsWhenCompanyNotFound() {
            authenticateUser("employer@acme.com", 101L, Role.COMPANY_ADMIN);
            when(companyRepository.findById(999L)).thenReturn(Optional.empty());

            JobCreateRequest request = JobCreateRequest.builder()
                    .title("Engineer")
                    .companyId(999L)
                    .build();

            assertThatThrownBy(() -> jobManagementService.createJob(request))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Target company not found with id: 999");
        }
    }

    @Nested
    @DisplayName("2. Individual Job Poster Quota Enforcement")
    class IndividualPosterQuotaTests {

        @Test
        @DisplayName("WS4.03: First post consumes individual Free plan quota (1 lifetime post)")
        void testIndividualPosterConsumesQuota() {
            authenticateUser("freelance@coder.com", 501L, Role.USER);

            JobCreateRequest request = JobCreateRequest.builder()
                    .title("Freelance Full Stack Developer")
                    .description("Build MVP for web application.")
                    .employmentType("CONTRACT")
                    .location("Remote")
                    .status("PUBLISHED")
                    .build();

            when(jobPostingQuotaRepository.findActiveQuotaByUserId(eq(501L), any(LocalDateTime.class))).thenReturn(Optional.empty());
            when(jobPostingRepository.countByUserId(501L)).thenReturn(0L);
            when(jobPostingQuotaRepository.save(any(JobPostingQuota.class))).thenAnswer(inv -> inv.getArgument(0));

            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> {
                JobPosting jp = inv.getArgument(0);
                jp.setId(2001L);
                return jp;
            });

            JobResponse response = jobManagementService.createJob(request, "freelance@coder.com", 501L);

            assertThat(response).isNotNull();
            assertThat(response.getId()).isEqualTo(2001L);
            assertThat(response.getUserId()).isEqualTo(501L);
            assertThat(response.getCompanyId()).isNull();

            // Verify individual quota ledger was created & updated
            ArgumentCaptor<JobPostingQuota> quotaCaptor = ArgumentCaptor.forClass(JobPostingQuota.class);
            verify(jobPostingQuotaRepository, atLeastOnce()).save(quotaCaptor.capture());
            JobPostingQuota savedQuota = quotaCaptor.getValue();
            assertThat(savedQuota.getUserId()).isEqualTo(501L);
            assertThat(savedQuota.getPlanTier()).isEqualTo("FREE");
            assertThat(savedQuota.getPostsConsumed()).isEqualTo(1);
            assertThat(savedQuota.getActiveJobsCount()).isEqualTo(1);
        }

        @Test
        @DisplayName("WS4.04: Rejects 2nd post for individual Free plan (exceeds lifetime quota limit of 1)")
        void testIndividualPosterExceedsLifetimeQuota() {
            authenticateUser("freelance@coder.com", 501L, Role.USER);

            JobPostingQuota existingQuota = JobPostingQuota.builder()
                    .id(1L)
                    .userId(501L)
                    .planTier("FREE")
                    .totalPostsAllocated(1)
                    .postsConsumed(1) // Already consumed 1
                    .maxActiveJobs(1)
                    .activeJobsCount(1)
                    .build();

            when(jobPostingQuotaRepository.findActiveQuotaByUserId(eq(501L), any(LocalDateTime.class))).thenReturn(Optional.of(existingQuota));

            JobCreateRequest request = JobCreateRequest.builder()
                    .title("Second Job Attempt")
                    .description("Should fail entitlement.")
                    .build();

            assertThatThrownBy(() -> jobManagementService.createJob(request, "freelance@coder.com", 501L))
                    .isInstanceOf(com.hyrrapp.modules.billing.exception.UsageLimitExceededException.class)
                    .hasMessageContaining("Individual job posting quota exceeded");
        }
    }

    @Nested
    @DisplayName("3. Job Status Lifecycle State Machine")
    class LifecycleStateMachineTests {

        @Test
        @DisplayName("WS4.05: Allows valid state transition from DRAFT to PUBLISHED and updates publishedAt")
        void testValidStatusTransition() {
            authenticateUser("admin@acme.com", 101L, Role.SUPER_ADMIN);

            JobPosting existing = JobPosting.builder()
                    .id(301L)
                    .title("Lead QA Engineer")
                    .status("DRAFT")
                    .companyId(10L)
                    .version(1L)
                    .build();

            when(jobPostingRepository.findById(301L)).thenReturn(Optional.of(existing));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

            JobResponse response = jobManagementService.updateJobStatus(301L, "PUBLISHED", "admin@acme.com", 101L);

            assertThat(response.getStatus()).isEqualTo("PUBLISHED");
            assertThat(existing.getStatus()).isEqualTo("PUBLISHED");
            assertThat(existing.getPublishedAt()).isNotNull();

            // Verify status change outbox event
            verify(transactionalOutboxService, times(1)).recordEnvelope(any(), any(), any());
        }

        @Test
        @DisplayName("WS4.06: Rejects illegal state transition from ARCHIVED to PUBLISHED")
        void testIllegalStatusTransition() {
            authenticateUser("admin@acme.com", 101L, Role.SUPER_ADMIN);

            JobPosting existing = JobPosting.builder()
                    .id(302L)
                    .title("Old Archived Job")
                    .status("ARCHIVED")
                    .version(1L)
                    .build();

            when(jobPostingRepository.findById(302L)).thenReturn(Optional.of(existing));

            assertThatThrownBy(() -> jobManagementService.updateJobStatus(302L, "PUBLISHED"))
                    .isInstanceOf(InvalidJobStatusTransitionException.class)
                    .hasMessageContaining("Illegal job lifecycle transition from ARCHIVED to PUBLISHED");
        }
    }

    @Nested
    @DisplayName("4. Application History Retention Guardrail on Deletion")
    class RetentionGuardrailTests {

        @Test
        @DisplayName("WS4.07: Soft-archives requisition instead of deleting when active applications exist")
        void testDeleteSoftArchivesWhenApplicationsExist() {
            authenticateUser("admin@acme.com", 101L, Role.SUPER_ADMIN);

            JobPosting existing = JobPosting.builder()
                    .id(401L)
                    .title("Popular Job")
                    .status("PUBLISHED")
                    .applicationsCount(5) // Has applications
                    .companyId(20L)
                    .build();

            when(jobPostingRepository.findById(401L)).thenReturn(Optional.of(existing));
            when(jobApplicationRepository.countByJobId(401L)).thenReturn(5L);
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

            jobManagementService.deleteJob(401L, "admin@acme.com", 101L, 20L);

            // Must NOT call physical delete
            verify(jobPostingRepository, never()).delete(any(JobPosting.class));
            // Must set status to ARCHIVED
            assertThat(existing.getStatus()).isEqualTo("ARCHIVED");
            verify(jobPostingRepository, times(1)).save(existing);
        }

        @Test
        @DisplayName("WS4.08: Physically deletes job when no applications exist")
        void testDeletePhysicallyWhenNoApplications() {
            authenticateUser("admin@acme.com", 101L, Role.SUPER_ADMIN);

            JobPosting existing = JobPosting.builder()
                    .id(402L)
                    .title("Empty Job")
                    .status("DRAFT")
                    .applicationsCount(0)
                    .companyId(20L)
                    .build();

            when(jobPostingRepository.findById(402L)).thenReturn(Optional.of(existing));
            when(jobApplicationRepository.countByJobId(402L)).thenReturn(0L);

            jobManagementService.deleteJob(402L, "admin@acme.com", 101L, 20L);

            verify(jobPostingRepository, times(1)).delete(existing);
        }
    }

    @Nested
    @DisplayName("5. Controller & Subsystem Delegation")
    class ControllerDelegationTests {

        @Test
        @DisplayName("WS4.09: CompanyJobServiceImpl delegates job creation to JobManagementService")
        void testCompanyJobServiceImplDelegation() {
            JobManagementService mockSharedService = mock(JobManagementService.class);
            ObjectProvider<TransactionalOutboxService> outboxProvider = mock(ObjectProvider.class);
            ObjectProvider<CacheInvalidationService> cacheProvider = mock(ObjectProvider.class);

            CompanyJobServiceImpl companyJobService = new CompanyJobServiceImpl(
                    jobPostingRepository,
                    companyRepository,
                    jobApplicationRepository,
                    companyAccessPolicyService,
                    entitlementService,
                    outboxProvider,
                    cacheProvider
            );
            companyJobService.setJobManagementService(mockSharedService);

            CompanyJobDto dto = new CompanyJobDto();
            dto.setTitle("Lead Backend Engineer");
            dto.setDescription("High-throughput distributed systems.");
            dto.setEmploymentType("FULL_TIME");
            dto.setLocation("Hyderabad");

            JobResponse expectedResponse = JobResponse.builder()
                    .id(5001L)
                    .title("Lead Backend Engineer")
                    .companyId(77L)
                    .status("PUBLISHED")
                    .build();

            when(mockSharedService.createJob(any(JobCreateRequest.class), anyString(), any())).thenReturn(expectedResponse);

            JobPosting createdEntity = JobPosting.builder()
                    .id(5001L)
                    .title("Lead Backend Engineer")
                    .companyId(77L)
                    .status("PUBLISHED")
                    .build();
            when(jobPostingRepository.findById(5001L)).thenReturn(Optional.of(createdEntity));

            CompanyJobDto result = companyJobService.createJob(77L, dto, "recruiter@acme.com");

            assertThat(result).isNotNull();
            assertThat(result.getTitle()).isEqualTo("Lead Backend Engineer");
            verify(mockSharedService, times(1)).createJob(argThat(req ->
                    "Lead Backend Engineer".equals(req.getTitle()) &&
                    Long.valueOf(77L).equals(req.getCompanyId())
            ), eq("recruiter@acme.com"), any());
        }

        @Test
        @DisplayName("WS4.10: SuperAdminJobServiceImpl delegates CRUD operations to JobManagementService")
        void testSuperAdminJobServiceDelegation() {
            JobManagementService mockSharedService = mock(JobManagementService.class);
            SuperAdminJobServiceImpl superAdminService = new SuperAdminJobServiceImpl(
                    jobPostingRepository,
                    superAdminAuditLogService,
                    jobApplicationRepository,
                    companyRepository,
                    mockSharedService
            );

            JobPosting sampleJob = JobPosting.builder()
                    .id(6001L)
                    .title("Principal Architect")
                    .status("ACTIVE")
                    .company("Global Corp")
                    .companyId(88L)
                    .build();

            when(mockSharedService.getJobEntityById(6001L, null, null)).thenReturn(sampleJob);

            SuperAdminJobResponse response = superAdminService.getJobById(6001L);

            assertThat(response).isNotNull();
            assertThat(response.getId()).isEqualTo(6001L);
            assertThat(response.getTitle()).isEqualTo("Principal Architect");
            verify(mockSharedService, times(1)).getJobEntityById(6001L, null, null);
        }

        @Test
        @DisplayName("WS4.11: JobManagementController delegates endpoints to JobManagementService")
        void testJobManagementControllerEndpoints() {
            JobManagementService mockSharedService = mock(JobManagementService.class);
            JobManagementController controller = new JobManagementController(mockSharedService);

            com.hyrrapp.modules.auth.security.UserPrincipal principal = com.hyrrapp.modules.auth.security.UserPrincipal.builder()
                    .id(88L)
                    .email("devops@acme.com")
                    .build();

            JobCreateRequest createReq = JobCreateRequest.builder().title("DevOps Lead").build();
            JobResponse createdResp = JobResponse.builder().id(7001L).title("DevOps Lead").build();
            when(mockSharedService.createJob(any(JobCreateRequest.class), anyString(), anyLong())).thenReturn(createdResp);

            var postResult = controller.createJob(createReq, principal);
            assertThat(postResult.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(postResult.getBody().getData().getId()).isEqualTo(7001L);

            when(mockSharedService.getJobById(7001L, null, "devops@acme.com")).thenReturn(createdResp);
            var getResult = controller.getJobById(7001L, null, principal);
            assertThat(getResult.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(getResult.getBody().getData().getTitle()).isEqualTo("DevOps Lead");

            var deleteResult = controller.deleteJob(7001L, null, principal);
            assertThat(deleteResult.getStatusCode()).isEqualTo(HttpStatus.OK);
            verify(mockSharedService, times(1)).deleteJob(eq(7001L), eq("devops@acme.com"), eq(88L), isNull());
        }
    }
}
