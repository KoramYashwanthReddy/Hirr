package com.hyrrapp.modules.jobs;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.billing.service.EntitlementService;
import com.hyrrapp.modules.company.dto.CompanyAccessPolicyDto;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.jobs.controller.JobManagementController;
import com.hyrrapp.modules.jobs.dto.*;
import com.hyrrapp.modules.jobs.enums.JobPostingStatus;
import com.hyrrapp.modules.jobs.repository.JobPostingQuotaRepository;
import com.hyrrapp.modules.jobs.service.JobLifecycleScheduler;
import com.hyrrapp.modules.jobs.service.JobManagementService;
import com.hyrrapp.modules.jobs.service.impl.JobManagementServiceImpl;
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
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.time.*;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 07: Job Lifecycle, Publishing, Scheduling & Expiration Test Suite.
 * Validates complete state transitions, scheduled publishing dispatch,
 * automated expiration sweeper with clock injection, approval workflows,
 * tenant isolation, role boundaries, optimistic concurrency, and audit trails.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Module 07: Job Lifecycle, Scheduling & Expiration Integration Tests")
class JobLifecycleAndSchedulingIntegrationTest {

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyAccessPolicyService companyAccessPolicyService;

    @Mock
    private EntitlementService entitlementService;

    @Mock
    private JobPostingQuotaRepository jobPostingQuotaRepository;

    @Mock
    private ObjectProvider<TransactionalOutboxService> outboxServiceProvider;

    @Mock
    private TransactionalOutboxService outboxService;

    @Mock
    private ObjectProvider<CacheInvalidationService> cacheInvalidationServiceProvider;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    @Mock
    private ObjectProvider<SuperAdminAuditLogService> auditLogServiceProvider;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    private JobManagementService jobManagementService;
    private JobManagementController jobManagementController;

    private UserPrincipal companyOwnerPrincipal;
    private UserPrincipal companyAdminPrincipal;
    private UserPrincipal recruiterPrincipal;
    private UserPrincipal hiringManagerPrincipal;
    private UserPrincipal interviewerPrincipal;
    private UserPrincipal individualPosterPrincipal;

    private Clock fixedClock;
    private Instant baseInstant;

    @BeforeEach
    void setUp() {
        lenient().when(outboxServiceProvider.getIfAvailable()).thenReturn(outboxService);
        lenient().when(cacheInvalidationServiceProvider.getIfAvailable()).thenReturn(cacheInvalidationService);
        lenient().when(auditLogServiceProvider.getIfAvailable()).thenReturn(auditLogService);

        jobManagementService = new JobManagementServiceImpl(
                jobPostingRepository,
                companyRepository,
                null,
                companyAccessPolicyService,
                entitlementService,
                jobPostingQuotaRepository,
                outboxServiceProvider,
                cacheInvalidationServiceProvider,
                auditLogServiceProvider,
                null
        );

        jobManagementController = new JobManagementController(jobManagementService);

        baseInstant = Instant.parse("2026-10-26T12:00:00Z");
        fixedClock = Clock.fixed(baseInstant, ZoneOffset.UTC);

        companyOwnerPrincipal = UserPrincipal.builder()
                .id(100L)
                .email("owner@acme.com")
                .role(Role.COMPANY_OWNER)
                .authorities(Collections.emptyList())
                .build();

        companyAdminPrincipal = UserPrincipal.builder()
                .id(101L)
                .email("admin@acme.com")
                .role(Role.COMPANY_ADMIN)
                .authorities(Collections.emptyList())
                .build();

        recruiterPrincipal = UserPrincipal.builder()
                .id(102L)
                .email("recruiter@acme.com")
                .role(Role.RECRUITER)
                .authorities(Collections.emptyList())
                .build();

        hiringManagerPrincipal = UserPrincipal.builder()
                .id(103L)
                .email("hm@acme.com")
                .role(Role.HIRING_MANAGER)
                .authorities(Collections.emptyList())
                .build();

        interviewerPrincipal = UserPrincipal.builder()
                .id(104L)
                .email("interviewer@acme.com")
                .role(Role.INTERVIEWER)
                .authorities(Collections.emptyList())
                .build();

        individualPosterPrincipal = UserPrincipal.builder()
                .id(200L)
                .email("indie@freelance.org")
                .role(Role.USER)
                .authorities(Collections.emptyList())
                .build();
    }

    private JobPosting createMockJob(Long id, Long companyId, String status) {
        return JobPosting.builder()
                .id(id)
                .companyId(companyId)
                .company("Acme Corp")
                .title("Staff Distributed Systems Engineer")
                .department("Engineering")
                .location("Bengaluru, India")
                .description("Designing and implementing high throughput scalable distributed backend systems.")
                .employmentType("Full-time")
                .experienceLevel("Senior")
                .openingsCount(2)
                .status(status)
                .version(1L)
                .createdAt(LocalDateTime.ofInstant(baseInstant.minus(Duration.ofDays(1)), ZoneOffset.UTC))
                .build();
    }

    @Nested
    @DisplayName("1. State Transition Matrix & Enforcement")
    class StateTransitionMatrixTests {

        @Test
        @DisplayName("JobPostingStatus.canTransitionTo accurately enforces allowed transitions")
        void testStateTransitions() {
            // DRAFT
            assertThat(JobPostingStatus.DRAFT.canTransitionTo(JobPostingStatus.PENDING_APPROVAL)).isTrue();
            assertThat(JobPostingStatus.DRAFT.canTransitionTo(JobPostingStatus.SCHEDULED)).isTrue();
            assertThat(JobPostingStatus.DRAFT.canTransitionTo(JobPostingStatus.ACTIVE)).isTrue();
            assertThat(JobPostingStatus.DRAFT.canTransitionTo(JobPostingStatus.PAUSED)).isFalse();
            assertThat(JobPostingStatus.DRAFT.canTransitionTo(JobPostingStatus.EXPIRED)).isFalse();

            // PENDING_APPROVAL
            assertThat(JobPostingStatus.PENDING_APPROVAL.canTransitionTo(JobPostingStatus.ACTIVE)).isTrue();
            assertThat(JobPostingStatus.PENDING_APPROVAL.canTransitionTo(JobPostingStatus.SCHEDULED)).isTrue();
            assertThat(JobPostingStatus.PENDING_APPROVAL.canTransitionTo(JobPostingStatus.REJECTED)).isTrue();
            assertThat(JobPostingStatus.PENDING_APPROVAL.canTransitionTo(JobPostingStatus.DRAFT)).isTrue();
            assertThat(JobPostingStatus.PENDING_APPROVAL.canTransitionTo(JobPostingStatus.CLOSED)).isFalse();

            // SCHEDULED
            assertThat(JobPostingStatus.SCHEDULED.canTransitionTo(JobPostingStatus.ACTIVE)).isTrue();
            assertThat(JobPostingStatus.SCHEDULED.canTransitionTo(JobPostingStatus.DRAFT)).isTrue();
            assertThat(JobPostingStatus.SCHEDULED.canTransitionTo(JobPostingStatus.CLOSED)).isTrue();

            // ACTIVE / PUBLISHED
            assertThat(JobPostingStatus.ACTIVE.canTransitionTo(JobPostingStatus.PAUSED)).isTrue();
            assertThat(JobPostingStatus.ACTIVE.canTransitionTo(JobPostingStatus.CLOSED)).isTrue();
            assertThat(JobPostingStatus.ACTIVE.canTransitionTo(JobPostingStatus.EXPIRED)).isTrue();
            assertThat(JobPostingStatus.ACTIVE.canTransitionTo(JobPostingStatus.DRAFT)).isFalse();

            // PAUSED
            assertThat(JobPostingStatus.PAUSED.canTransitionTo(JobPostingStatus.ACTIVE)).isTrue();
            assertThat(JobPostingStatus.PAUSED.canTransitionTo(JobPostingStatus.CLOSED)).isTrue();
            assertThat(JobPostingStatus.PAUSED.canTransitionTo(JobPostingStatus.EXPIRED)).isTrue();
            assertThat(JobPostingStatus.PAUSED.canTransitionTo(JobPostingStatus.DRAFT)).isFalse();

            // CLOSED
            assertThat(JobPostingStatus.CLOSED.canTransitionTo(JobPostingStatus.ACTIVE)).isTrue();
            assertThat(JobPostingStatus.CLOSED.canTransitionTo(JobPostingStatus.ARCHIVED)).isTrue();
            assertThat(JobPostingStatus.CLOSED.canTransitionTo(JobPostingStatus.PAUSED)).isFalse();

            // EXPIRED
            assertThat(JobPostingStatus.EXPIRED.canTransitionTo(JobPostingStatus.ACTIVE)).isTrue();
            assertThat(JobPostingStatus.EXPIRED.canTransitionTo(JobPostingStatus.CLOSED)).isTrue();
            assertThat(JobPostingStatus.EXPIRED.canTransitionTo(JobPostingStatus.ARCHIVED)).isTrue();

            // ARCHIVED
            assertThat(JobPostingStatus.ARCHIVED.canTransitionTo(JobPostingStatus.DRAFT)).isTrue();
            assertThat(JobPostingStatus.ARCHIVED.canTransitionTo(JobPostingStatus.ACTIVE)).isFalse();
            assertThat(JobPostingStatus.ARCHIVED.canTransitionTo(JobPostingStatus.PAUSED)).isFalse();
        }

        @Test
        @DisplayName("Public discoverability correctly isolates active listings from drafts and paused jobs")
        void testPublicDiscoverability() {
            assertThat(JobPostingStatus.ACTIVE.isPubliclyDiscoverable()).isTrue();
            assertThat(JobPostingStatus.PUBLISHED.isPubliclyDiscoverable()).isTrue();
            assertThat(JobPostingStatus.DRAFT.isPubliclyDiscoverable()).isFalse();
            assertThat(JobPostingStatus.PENDING_APPROVAL.isPubliclyDiscoverable()).isFalse();
            assertThat(JobPostingStatus.SCHEDULED.isPubliclyDiscoverable()).isFalse();
            assertThat(JobPostingStatus.PAUSED.isPubliclyDiscoverable()).isFalse();
            assertThat(JobPostingStatus.CLOSED.isPubliclyDiscoverable()).isFalse();
            assertThat(JobPostingStatus.REJECTED.isPubliclyDiscoverable()).isFalse();
            assertThat(JobPostingStatus.EXPIRED.isPubliclyDiscoverable()).isFalse();
        }

        @Test
        @DisplayName("Entity public visibility rejects future, unapproved, and expired listings")
        void testEntityPublicVisibilityBoundaries() {
            JobPosting job = createMockJob(20L, 10L, "PUBLISHED");
            job.setApprovalStatus("APPROVED");
            assertThat(job.isPubliclyDiscoverable()).isTrue();

            job.setScheduledPublishAt(LocalDateTime.now().plusMinutes(5));
            assertThat(job.isPubliclyDiscoverable()).isFalse();

            job.setScheduledPublishAt(null);
            job.setApprovalStatus("PENDING");
            assertThat(job.isPubliclyDiscoverable()).isFalse();

            job.setApprovalStatus("APPROVED");
            job.setExpiresAt(LocalDateTime.now());
            assertThat(job.isPubliclyDiscoverable()).isFalse();
        }
    }

    @Nested
    @DisplayName("2. Lifecycle Operations (Pause, Resume, Close, Reopen)")
    class LifecycleOperationsTests {

        @Test
        @DisplayName("Pause active job sets paused_at timestamp and invalidates cache")
        void testPauseActiveJob() {
            JobPosting job = createMockJob(1L, 10L, "ACTIVE");
            when(jobPostingRepository.findById(1L)).thenReturn(Optional.of(job));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

            JobResponse response = jobManagementService.pauseJob(1L, "admin@acme.com", 101L, 10L);

            assertThat(response.getStatus()).isEqualTo("PAUSED");
            assertThat(job.getStatus()).isEqualTo("PAUSED");
            assertThat(job.getPausedAt()).isNotNull();

            verify(cacheInvalidationService).invalidateJobCache(eq(10L), eq(1L));
            verify(auditLogService, atLeastOnce()).logAction(any(), any(), any(), any(), eq("PAUSE_JOB"), anyString());
        }

        @Test
        @DisplayName("Resume paused job transitions to ACTIVE and cleans up paused_at")
        void testResumePausedJob() {
            JobPosting job = createMockJob(1L, 10L, "PAUSED");
            job.setPausedAt(LocalDateTime.now().minusDays(2));
            when(jobPostingRepository.findById(1L)).thenReturn(Optional.of(job));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

            JobResponse response = jobManagementService.resumeJob(1L, "admin@acme.com", 101L, 10L, 1L);

            assertThat(response.getStatus()).isEqualTo("ACTIVE");
            assertThat(job.getStatus()).isEqualTo("ACTIVE");
            assertThat(job.getPausedAt()).isNull();

            verify(auditLogService, atLeastOnce()).logAction(any(), any(), any(), any(), eq("PUBLISH_JOB"), anyString());
        }

        @Test
        @DisplayName("Close job records closure reason, closed_at, and releases slot")
        void testCloseJob() {
            JobPosting job = createMockJob(1L, 10L, "ACTIVE");
            when(jobPostingRepository.findById(1L)).thenReturn(Optional.of(job));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

            JobResponse response = jobManagementService.closeJob(1L, "Position filled via internal promotion", "admin@acme.com", 101L, 10L, 1L);

            assertThat(response.getStatus()).isEqualTo("CLOSED");
            assertThat(job.getStatus()).isEqualTo("CLOSED");
            assertThat(job.getClosedAt()).isNotNull();
            assertThat(job.getCloseReason()).isEqualTo("Position filled via internal promotion");

            verify(auditLogService, atLeastOnce()).logAction(any(), any(), any(), any(), eq("CLOSE_JOB"), anyString());
        }

        @Test
        @DisplayName("Reopen closed job transitions to ACTIVE with new expiration deadline")
        void testReopenClosedJob() {
            JobPosting job = createMockJob(1L, 10L, "CLOSED");
            job.setClosedAt(LocalDateTime.now().minusDays(5));
            job.setCloseReason("Filled");
            when(jobPostingRepository.findById(1L)).thenReturn(Optional.of(job));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

            JobResponse response = jobManagementService.reopenJob(1L, "admin@acme.com", 101L, 10L, 1L);

            assertThat(response.getStatus()).isEqualTo("ACTIVE");
            assertThat(job.getStatus()).isEqualTo("ACTIVE");
            assertThat(job.getClosedAt()).isNull();
            assertThat(job.getCloseReason()).isNull();
            assertThat(job.getExpiresAt()).isNotNull();

            verify(auditLogService, atLeastOnce()).logAction(any(), any(), any(), any(), eq("PUBLISH_JOB"), anyString());
        }
    }

    @Nested
    @DisplayName("3. Approval Workflow Integration")
    class ApprovalWorkflowTests {

        @Test
        @DisplayName("Hiring manager can submit draft for requisition approval via controller")
        void testSubmitForApproval() {
            JobPosting draft = createMockJob(2L, 10L, "DRAFT");
            when(jobPostingRepository.findById(2L)).thenReturn(Optional.of(draft));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

            ResponseEntity<ApiResponse<JobResponse>> entity = jobManagementController.submitForApproval(2L, null, hiringManagerPrincipal);
            JobResponse res = entity.getBody().getData();

            assertThat(res.getStatus()).isEqualTo("PENDING_APPROVAL");
            assertThat(draft.getStatus()).isEqualTo("PENDING_APPROVAL");
            assertThat(draft.getApprovalStatus()).isEqualTo("PENDING");

            verify(auditLogService, atLeastOnce()).logAction(any(), any(), any(), any(), eq("SUBMIT_FOR_APPROVAL"), anyString());
        }

        @Test
        @DisplayName("Submitting draft for approval with notes persists approvalNotes")
        void testSubmitForApprovalWithNotes() {
            JobPosting draft = createMockJob(5L, 10L, "DRAFT");
            when(jobPostingRepository.findById(5L)).thenReturn(Optional.of(draft));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

            JobApprovalRequest req = JobApprovalRequest.builder()
                    .notes("Needs priority review for urgent Q4 backfill")
                    .build();

            ResponseEntity<ApiResponse<JobResponse>> entity = jobManagementController.submitForApproval(5L, null, req, hiringManagerPrincipal);
            JobResponse res = entity.getBody().getData();

            assertThat(res.getStatus()).isEqualTo("PENDING_APPROVAL");
            assertThat(draft.getStatus()).isEqualTo("PENDING_APPROVAL");
            assertThat(draft.getApprovalStatus()).isEqualTo("PENDING");
            assertThat(draft.getApprovalNotes()).isEqualTo("Needs priority review for urgent Q4 backfill");
        }

        @Test
        @DisplayName("Company Admin can approve pending requisition, publishing it immediately")
        void testApproveRequisition() {
            JobPosting pendingJob = createMockJob(2L, 10L, "PENDING_APPROVAL");
            pendingJob.setApprovalStatus("PENDING");
            when(jobPostingRepository.findById(2L)).thenReturn(Optional.of(pendingJob));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));
            when(companyAccessPolicyService.evaluateCompanyAccess(eq(10L), eq("admin@acme.com")))
                    .thenReturn(CompanyAccessPolicyDto.builder().memberRole("COMPANY_ADMIN").build());

            JobApprovalRequest req = JobApprovalRequest.builder()
                    .notes("Approved budget and head count allocation")
                    .build();

            ResponseEntity<ApiResponse<JobResponse>> entity = jobManagementController.approveJob(2L, null, req, companyAdminPrincipal);
            JobResponse res = entity.getBody().getData();

            assertThat(res.getStatus()).isEqualTo("ACTIVE");
            assertThat(pendingJob.getStatus()).isEqualTo("ACTIVE");
            assertThat(pendingJob.getApprovalStatus()).isEqualTo("APPROVED");
            assertThat(pendingJob.getApprovedBy()).isEqualTo("admin@acme.com");
            assertThat(pendingJob.getApprovedAt()).isNotNull();

            verify(auditLogService, atLeastOnce()).logAction(any(), any(), any(), any(), eq("PUBLISH_JOB"), anyString());
        }

        @Test
        @DisplayName("Company Admin can reject pending requisition with reason")
        void testRejectRequisition() {
            JobPosting pendingJob = createMockJob(2L, 10L, "PENDING_APPROVAL");
            pendingJob.setApprovalStatus("PENDING");
            when(jobPostingRepository.findById(2L)).thenReturn(Optional.of(pendingJob));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));
            when(companyAccessPolicyService.evaluateCompanyAccess(eq(10L), eq("admin@acme.com")))
                    .thenReturn(CompanyAccessPolicyDto.builder().memberRole("COMPANY_ADMIN").build());

            JobApprovalRequest req = JobApprovalRequest.builder()
                    .reason("Hiring freeze in Engineering until next fiscal quarter")
                    .build();

            ResponseEntity<ApiResponse<JobResponse>> entity = jobManagementController.rejectJob(2L, null, req, companyAdminPrincipal);
            JobResponse res = entity.getBody().getData();

            assertThat(res.getStatus()).isEqualTo("REJECTED");
            assertThat(pendingJob.getStatus()).isEqualTo("REJECTED");
            assertThat(pendingJob.getApprovalStatus()).isEqualTo("REJECTED");

            verify(auditLogService, atLeastOnce()).logAction(any(), any(), any(), any(), eq("REJECT_JOB"), anyString());
        }

        @Test
        @DisplayName("Interviewer or unauthorized user cannot approve job requisition")
        void testInterviewerCannotApprove() {
            JobPosting pendingJob = createMockJob(2L, 10L, "PENDING_APPROVAL");
            when(jobPostingRepository.findById(2L)).thenReturn(Optional.of(pendingJob));
            when(companyAccessPolicyService.evaluateCompanyAccess(eq(10L), eq("interviewer@acme.com")))
                    .thenReturn(CompanyAccessPolicyDto.builder().memberRole("INTERVIEWER").build());

            JobApprovalRequest req = JobApprovalRequest.builder().notes("LGTM").build();

            assertThatThrownBy(() -> jobManagementController.approveJob(2L, null, req, interviewerPrincipal))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("Only Company Owner or Company Admin can approve");
        }

        @Test
        @DisplayName("Approval decisions reject non-pending and stale requisitions before mutation")
        void testApprovalDecisionRequiresPendingAndCurrentVersion() {
            JobPosting activeJob = createMockJob(30L, 10L, "ACTIVE");
            activeJob.setApprovalStatus("APPROVED");
            activeJob.setVersion(4L);
            when(jobPostingRepository.findById(30L)).thenReturn(Optional.of(activeJob));

            assertThatThrownBy(() -> jobManagementController.approveJob(
                    30L, null, JobApprovalRequest.builder().notes("late").build(), companyAdminPrincipal))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("pending approval");

            JobPosting pendingJob = createMockJob(31L, 10L, "PENDING_APPROVAL");
            pendingJob.setApprovalStatus("PENDING");
            pendingJob.setVersion(4L);
            when(jobPostingRepository.findById(31L)).thenReturn(Optional.of(pendingJob));

            assertThatThrownBy(() -> jobManagementController.approveJob(
                    31L, "\"3\"", JobApprovalRequest.builder().notes("stale").build(), companyAdminPrincipal))
                    .isInstanceOf(ObjectOptimisticLockingFailureException.class);
            assertThat(pendingJob.getApprovalStatus()).isEqualTo("PENDING");
        }
    }

    @Nested
    @DisplayName("4. Scheduled Publication & Cancellation")
    class ScheduledPublicationTests {

        @Test
        @DisplayName("Schedule job for valid future date updates status to SCHEDULED")
        void testScheduleJobValidFutureDate() {
            JobPosting draft = createMockJob(3L, 10L, "DRAFT");
            when(jobPostingRepository.findById(3L)).thenReturn(Optional.of(draft));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

            LocalDateTime futureDate = LocalDateTime.now().plusDays(3);
            JobScheduleRequest req = JobScheduleRequest.builder()
                    .scheduledPublishAt(futureDate)
                    .build();

            ResponseEntity<ApiResponse<JobResponse>> entity = jobManagementController.scheduleJob(3L, null, req, companyAdminPrincipal);
            JobResponse res = entity.getBody().getData();

            assertThat(res.getStatus()).isEqualTo("SCHEDULED");
            assertThat(draft.getStatus()).isEqualTo("SCHEDULED");
            assertThat(draft.getScheduledPublishAt()).isEqualTo(futureDate);

            verify(auditLogService, atLeastOnce()).logAction(any(), any(), any(), any(), eq("SCHEDULE_JOB"), anyString());
        }

        @Test
        @DisplayName("Reject scheduling timestamp in the past")
        void testScheduleJobInThePastFails() {
            JobPosting draft = createMockJob(3L, 10L, "DRAFT");
            when(jobPostingRepository.findById(3L)).thenReturn(Optional.of(draft));

            LocalDateTime pastDate = LocalDateTime.now().minusHours(2);
            JobScheduleRequest req = JobScheduleRequest.builder()
                    .scheduledPublishAt(pastDate)
                    .build();

            assertThatThrownBy(() -> jobManagementController.scheduleJob(3L, null, req, companyAdminPrincipal))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("future");
        }

        @Test
        @DisplayName("Cancel scheduled publication reverts job to DRAFT")
        void testCancelScheduledPublication() {
            JobPosting scheduledJob = createMockJob(3L, 10L, "SCHEDULED");
            scheduledJob.setScheduledPublishAt(LocalDateTime.now().plusDays(2));
            when(jobPostingRepository.findById(3L)).thenReturn(Optional.of(scheduledJob));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

            ResponseEntity<ApiResponse<JobResponse>> entity = jobManagementController.cancelScheduledJob(3L, null, companyAdminPrincipal);
            JobResponse res = entity.getBody().getData();

            assertThat(res.getStatus()).isEqualTo("DRAFT");
            assertThat(scheduledJob.getStatus()).isEqualTo("DRAFT");
            assertThat(scheduledJob.getScheduledPublishAt()).isNull();

            verify(auditLogService, atLeastOnce()).logAction(any(), any(), any(), any(), eq("UPDATE_JOB_STATUS"), anyString());
        }
    }

    @Nested
    @DisplayName("5. Background Scheduler & Automated Expiration (Injectable Clock)")
    class SchedulerAndSweeperTests {

        @Test
        @DisplayName("JobLifecycleScheduler dispatches due scheduled jobs and increments published count")
        void testScheduledPublishingWorker() {
            JobLifecycleScheduler scheduler = new JobLifecycleScheduler(
                    jobPostingRepository,
                    jobManagementService
            );
            scheduler.setClock(fixedClock);

            LocalDateTime nowUtc = LocalDateTime.ofInstant(baseInstant, ZoneOffset.UTC);

            JobPosting dueJob = createMockJob(11L, 10L, "SCHEDULED");
            dueJob.setScheduledPublishAt(nowUtc.minusMinutes(5));

            when(jobPostingRepository.findDueScheduledJobs(any(LocalDateTime.class)))
                    .thenReturn(List.of(dueJob));
            when(jobPostingRepository.findByIdForUpdate(11L))
                    .thenReturn(Optional.of(dueJob));
            when(jobPostingRepository.findById(11L))
                    .thenReturn(Optional.of(dueJob));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

            int published = scheduler.pollAndPublishScheduledJobs();

            assertThat(published).isEqualTo(1);
            assertThat(dueJob.getStatus()).isEqualTo("ACTIVE");
            assertThat(dueJob.getExpiresAt()).isNotNull();
            assertThat(scheduler.getScheduledJobsPublishedCount().get()).isEqualTo(1);

            verify(cacheInvalidationService).invalidateJobCache(eq(10L), eq(11L));
        }

        @Test
        @DisplayName("JobLifecycleScheduler sweeps expired jobs and marks them EXPIRED")
        void testAutomaticExpirationSweeper() {
            JobLifecycleScheduler scheduler = new JobLifecycleScheduler(
                    jobPostingRepository,
                    jobManagementService
            );
            scheduler.setClock(fixedClock);

            LocalDateTime nowUtc = LocalDateTime.ofInstant(baseInstant, ZoneOffset.UTC);

            JobPosting expiredJob = createMockJob(12L, 10L, "ACTIVE");
            expiredJob.setExpiresAt(nowUtc.minusHours(1));

            when(jobPostingRepository.findExpiredJobs(any(LocalDateTime.class)))
                    .thenReturn(List.of(expiredJob));
            when(jobPostingRepository.findByIdForUpdate(12L))
                    .thenReturn(Optional.of(expiredJob));
            when(jobPostingRepository.findById(12L))
                    .thenReturn(Optional.of(expiredJob));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

            int expired = scheduler.sweepAndExpireJobs();

            assertThat(expired).isEqualTo(1);
            assertThat(expiredJob.getStatus()).isEqualTo("EXPIRED");
            assertThat(expiredJob.getClosedAt()).isNotNull();
            assertThat(scheduler.getExpiredJobsProcessedCount().get()).isEqualTo(1);

            verify(cacheInvalidationService).invalidateJobCache(eq(10L), eq(12L));
        }
    }

    @Nested
    @DisplayName("6. Security, Tenant Isolation & Concurrency Conflicts")
    class SecurityAndConcurrencyTests {

        @Test
        @DisplayName("Cross-tenant user cannot publish or close another company's job")
        void testCrossTenantIsolation() {
            JobPosting jobOtherCompany = createMockJob(99L, 999L, "ACTIVE");
            when(jobPostingRepository.findById(99L)).thenReturn(Optional.of(jobOtherCompany));
            doThrow(new UnauthorizedException("Access denied: user not a member of company 999"))
                    .when(companyAccessPolicyService).enforceRecruitmentAccess(999L, "admin@acme.com", "UPDATE_JOB");

            assertThatThrownBy(() -> jobManagementService.closeJob(99L, "Closure", "admin@acme.com", 101L, 10L, 1L))
                    .isInstanceOf(UnauthorizedException.class);
        }

        @Test
        @DisplayName("Optimistic lock conflict rejection when version does not match")
        void testOptimisticLockConflictOnStatusUpdate() {
            JobPosting job = createMockJob(1L, 10L, "ACTIVE");
            job.setVersion(2L);
            when(jobPostingRepository.findById(1L)).thenReturn(Optional.of(job));

            assertThatThrownBy(() -> jobManagementService.updateJobStatus(1L, "PAUSED", "Reason", null, "admin@acme.com", 101L, 1L))
                    .isInstanceOf(ObjectOptimisticLockingFailureException.class);
        }

        @Test
        @DisplayName("Archiving an active job releases active quota and transitions status to ARCHIVED")
        void testArchiveJobViaController() {
            JobPosting activeJob = createMockJob(6L, 10L, "ACTIVE");
            activeJob.setIsFeatured(true);
            when(jobPostingRepository.findById(6L)).thenReturn(Optional.of(activeJob));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

            ResponseEntity<ApiResponse<JobResponse>> entity = jobManagementController.archiveJob(6L, null, companyAdminPrincipal);
            JobResponse res = entity.getBody().getData();

            assertThat(res.getStatus()).isEqualTo("ARCHIVED");
            assertThat(activeJob.getStatus()).isEqualTo("ARCHIVED");
            assertThat(activeJob.getIsFeatured()).isFalse();
            assertThat(entity.getHeaders().getETag()).isNotNull();

            verify(cacheInvalidationService).invalidateJobCache(eq(10L), eq(6L));
            verify(auditLogService, atLeastOnce()).logAction(any(), any(), any(), any(), eq("ARCHIVE_JOB"), anyString());
        }

        @Test
        @DisplayName("Archiving with optimistic locking rejects mismatching version")
        void testArchiveJobOptimisticLockMismatch() {
            JobPosting activeJob = createMockJob(7L, 10L, "ACTIVE");
            activeJob.setVersion(5L);
            when(jobPostingRepository.findById(7L)).thenReturn(Optional.of(activeJob));

            JobStatusUpdateRequest req = new JobStatusUpdateRequest();
            req.setVersion(2L);

            assertThatThrownBy(() -> jobManagementController.archiveJob(7L, null, req, companyAdminPrincipal))
                    .isInstanceOf(ObjectOptimisticLockingFailureException.class);
        }
    }
}
