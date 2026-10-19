package com.hyrrapp.modules.billing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.jobs.controller.SuperAdminJobController;
import com.hyrrapp.modules.jobs.entity.BackgroundJobDefinitionEntity;
import com.hyrrapp.modules.jobs.entity.BackgroundJobEntity;
import com.hyrrapp.modules.jobs.entity.BackgroundJobExecutionEntity;
import com.hyrrapp.modules.jobs.enums.ErrorCategory;
import com.hyrrapp.modules.jobs.enums.JobStatus;
import com.hyrrapp.modules.jobs.enums.JobType;
import com.hyrrapp.modules.jobs.handler.*;
import com.hyrrapp.modules.jobs.repository.BackgroundJobDefinitionRepository;
import com.hyrrapp.modules.jobs.repository.BackgroundJobExecutionRepository;
import com.hyrrapp.modules.jobs.repository.BackgroundJobRepository;
import com.hyrrapp.modules.jobs.service.BackgroundJobOrchestrationEngine;
import com.hyrrapp.modules.jobs.service.BackgroundJobSchedulerService;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 39: Background Job Scheduling & Retry Orchestration Engine Security Test")
public class BackgroundJobSchedulingAndRetryOrchestrationSecurityTest {

    @Mock
    private BackgroundJobRepository jobRepository;

    @Mock
    private BackgroundJobExecutionRepository executionRepository;

    @Mock
    private BackgroundJobDefinitionRepository definitionRepository;

    @Mock
    private Authentication mockAuth;

    private ObjectMapper objectMapper;
    private JobHandlerRegistry handlerRegistry;
    private BackgroundJobSchedulerService schedulerService;
    private BackgroundJobOrchestrationEngine orchestrationEngine;
    private SuperAdminJobController adminController;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        handlerRegistry = new JobHandlerRegistry(Collections.emptyList());
        schedulerService = new BackgroundJobSchedulerService(jobRepository, definitionRepository, objectMapper);
        orchestrationEngine = new BackgroundJobOrchestrationEngine(jobRepository, executionRepository, handlerRegistry);
        adminController = new SuperAdminJobController(jobRepository, executionRepository, schedulerService, orchestrationEngine);

        when(mockAuth.getName()).thenReturn("superadmin_job_tester");
    }

    @Nested
    @DisplayName("1. Scheduling Engine & Job Creation Tests")
    class SchedulingEngineTests {

        @Test
        @DisplayName("One-Time Job: Successfully schedules one-time job with durable parameters")
        void testScheduleOneTimeJob() {
            when(jobRepository.save(any(BackgroundJobEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

            BackgroundJobEntity job = schedulerService.scheduleOneTimeJob(
                    JobType.SUBSCRIPTION_RENEWAL_SCAN,
                    "Subscription Renewal Nightly Scan",
                    LocalDateTime.now(),
                    2,
                    "tenant_corp",
                    "Subscription",
                    101L,
                    "corr-job-1",
                    "idem-job-001",
                    Map.of("batchLimit", 50)
            );

            assertNotNull(job);
            assertNotNull(job.getJobId());
            assertEquals(JobType.SUBSCRIPTION_RENEWAL_SCAN, job.getJobType());
            assertEquals(JobStatus.PENDING, job.getStatus());
            assertEquals(2, job.getPriority());
            assertEquals("tenant_corp", job.getTenantId());
            assertEquals("idem-job-001", job.getIdempotencyKey());
            assertEquals(0, job.getAttemptCount());
            assertEquals(5, job.getMaxAttempts());
            assertTrue(job.getPayload().contains("batchLimit"));

            verify(jobRepository, times(1)).save(any(BackgroundJobEntity.class));
        }

        @Test
        @DisplayName("Delayed Job: Computes future nextAttemptAt timestamp accurately")
        void testScheduleDelayedJob() {
            when(jobRepository.save(any(BackgroundJobEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

            BackgroundJobEntity job = schedulerService.scheduleDelayedJob(
                    JobType.INVOICE_DELIVERY,
                    "Delayed Invoice Email",
                    120, // 2 minutes delay
                    "tenant_alpha",
                    "Invoice",
                    202L,
                    "idem-inv-120",
                    Map.of("recipient", "billing@alpha.com")
            );

            assertNotNull(job);
            assertEquals(JobStatus.SCHEDULED, job.getStatus());
            assertTrue(job.getNextAttemptAt().isAfter(LocalDateTime.now().plusSeconds(110)));
        }

        @Test
        @DisplayName("Idempotency: Re-submitting existing idempotencyKey returns existing job without duplicate row")
        void testIdempotentJobSubmission() {
            BackgroundJobEntity existingJob = BackgroundJobEntity.builder()
                    .jobId("job-existing-123")
                    .idempotencyKey("idem-duplicate-key")
                    .jobType(JobType.PAYMENT_RECOVERY)
                    .status(JobStatus.PENDING)
                    .build();

            when(jobRepository.findByIdempotencyKey("idem-duplicate-key")).thenReturn(Optional.of(existingJob));

            BackgroundJobEntity result = schedulerService.scheduleOneTimeJob(
                    JobType.PAYMENT_RECOVERY, "Retry Payment", LocalDateTime.now(), 5,
                    "tenant_1", "Payment", 55L, "corr", "idem-duplicate-key", Map.of()
            );

            assertSame(existingJob, result);
            assertEquals("job-existing-123", result.getJobId());
            verify(jobRepository, never()).save(any(BackgroundJobEntity.class));
        }

        @Test
        @DisplayName("Recurring Job: Registers recurring definition and occurrence")
        void testRecurringJobRegistration() {
            when(definitionRepository.findByJobType(JobType.USAGE_PERIOD_AGGREGATION)).thenReturn(Optional.empty());
            when(definitionRepository.save(any(BackgroundJobDefinitionEntity.class))).thenAnswer(inv -> inv.getArgument(0));
            when(jobRepository.findByJobId("rec_usage_period_aggregation")).thenReturn(Optional.empty());
            when(jobRepository.save(any(BackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            BackgroundJobEntity recurring = schedulerService.registerRecurringJob(
                    JobType.USAGE_PERIOD_AGGREGATION, "Usage Hourly Aggregation", "0 0 * * * ?", 3600L, "system"
            );

            assertNotNull(recurring);
            assertEquals("rec_usage_period_aggregation", recurring.getJobId());
            assertTrue(recurring.getRecurring());
            assertFalse(recurring.getPaused());
            assertEquals("0 0 * * * ?", recurring.getCronExpression());
        }
    }

    @Nested
    @DisplayName("2. Multi-Worker Concurrency & Lease Fencing Tests")
    class WorkerConcurrencyTests {

        @Test
        @DisplayName("Batch Claiming: Atomically claims eligible jobs and sets lease with incremented fencing token")
        void testBatchClaimingWithLeasesAndFencingToken() {
            BackgroundJobEntity candidate = BackgroundJobEntity.builder()
                    .id(1L)
                    .jobId("job-claim-1")
                    .jobType(JobType.RECONCILIATION_AUDIT)
                    .status(JobStatus.PENDING)
                    .priority(3)
                    .executionVersion(1L)
                    .attemptCount(0)
                    .nextAttemptAt(LocalDateTime.now().minusSeconds(5))
                    .build();

            when(jobRepository.findEligibleJobsForClaim(anyCollection(), any(LocalDateTime.class), any(PageRequest.class)))
                    .thenReturn(List.of(candidate));
            when(jobRepository.save(any(BackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            List<BackgroundJobOrchestrationEngine.ClaimedJob> claimed = orchestrationEngine.claimEligibleJobsBatch(10);

            assertEquals(1, claimed.size());
            assertEquals("job-claim-1", claimed.get(0).job().getJobId());
            assertEquals(JobStatus.RUNNING, claimed.get(0).job().getStatus());
            assertEquals(2L, claimed.get(0).fencingToken()); // Fencing token incremented 1 -> 2
            assertNotNull(claimed.get(0).claimToken());
            assertNotNull(claimed.get(0).job().getClaimUntil());
            assertTrue(claimed.get(0).job().getClaimUntil().isAfter(LocalDateTime.now()));
            assertEquals(1, claimed.get(0).job().getAttemptCount());
        }

        @Test
        @DisplayName("Fencing Protection: Stale worker with mismatched fencing token cannot commit outcome")
        void testStaleWorkerRejectionOnFencingMismatch() {
            BackgroundJobEntity currentInDb = BackgroundJobEntity.builder()
                    .jobId("job-fenced")
                    .executionVersion(5L) // Version bumped by another worker/recovery
                    .claimToken("token-new")
                    .status(JobStatus.RUNNING)
                    .build();

            when(jobRepository.findByJobId("job-fenced")).thenReturn(Optional.of(currentInDb));

            BackgroundJobOrchestrationEngine.ClaimedJob staleClaim = new BackgroundJobOrchestrationEngine.ClaimedJob(
                    currentInDb, "token-stale-worker", 4L // Stale fencing token 4 vs current 5
            );

            orchestrationEngine.recordExecutionOutcome(staleClaim, true, "Success from late worker", null, 100);

            // Stale worker write rejected: job status not modified
            verify(jobRepository, never()).save(any(BackgroundJobEntity.class));
            verify(executionRepository, never()).save(any(BackgroundJobExecutionEntity.class));
        }

        @Test
        @DisplayName("Lease Recovery: Abandoned job with expired claim is reclaimed safely")
        void testStaleLeaseRecovery() {
            BackgroundJobEntity abandoned = BackgroundJobEntity.builder()
                    .id(10L)
                    .jobId("job-abandoned-1")
                    .status(JobStatus.RUNNING)
                    .ownerWorkerId("worker-crashed")
                    .claimToken("token-abandoned")
                    .claimUntil(LocalDateTime.now().minusSeconds(10)) // Expired lease
                    .executionVersion(3L)
                    .attemptCount(1)
                    .maxAttempts(5)
                    .build();

            when(jobRepository.findByStatusAndClaimUntilBefore(eq(JobStatus.RUNNING), any(LocalDateTime.class)))
                    .thenReturn(List.of(abandoned));
            when(jobRepository.save(any(BackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            int recovered = orchestrationEngine.recoverStaleWorkerClaims();

            assertEquals(1, recovered);
            assertNull(abandoned.getClaimToken());
            assertNull(abandoned.getClaimUntil());
            assertNull(abandoned.getOwnerWorkerId());
            assertEquals(JobStatus.PENDING, abandoned.getStatus());
            assertEquals(4L, abandoned.getExecutionVersion()); // Fencing token incremented 3 -> 4
            assertEquals(1, orchestrationEngine.getStaleClaimsRecoveredCount().get());
        }
    }

    @Nested
    @DisplayName("3. Retry Policies, Exponential Backoff & Dead-Letter Routing Tests")
    class RetryAndBackoffTests {

        @Test
        @DisplayName("Transient Failure: Schedules retry with exponential backoff and jitter")
        void testTransientFailureTriggersExponentialBackoff() {
            BackgroundJobEntity job = BackgroundJobEntity.builder()
                    .jobId("job-transient-1")
                    .status(JobStatus.RUNNING)
                    .attemptCount(2)
                    .maxAttempts(5)
                    .initialDelaySeconds(5)
                    .backoffMultiplier(2.0)
                    .retryJitterSeconds(3)
                    .executionVersion(2L)
                    .claimToken("tok-2")
                    .build();

            when(jobRepository.findByJobId("job-transient-1")).thenReturn(Optional.of(job));
            when(jobRepository.save(any(BackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            BackgroundJobOrchestrationEngine.ClaimedJob claim = new BackgroundJobOrchestrationEngine.ClaimedJob(
                    job, "tok-2", 2L
            );

            orchestrationEngine.recordExecutionOutcome(claim, false, "Connection timeout to payment gateway",
                    ErrorCategory.TRANSIENT_TIMEOUT, 150);

            assertEquals(JobStatus.RETRY_WAIT, job.getStatus());
            assertEquals(ErrorCategory.TRANSIENT_TIMEOUT, job.getErrorCategory());
            assertTrue(job.getFailureReason().contains("Connection timeout"));
            assertTrue(job.getNextAttemptAt().isAfter(LocalDateTime.now().plusSeconds(8)));
            assertEquals(1, orchestrationEngine.getJobsRetriedCount().get());
        }

        @Test
        @DisplayName("Dead-Letter: Transition to DEAD_LETTER when maximum attempts are exhausted")
        void testMaxAttemptsExhaustionRoutesToDeadLetter() {
            BackgroundJobEntity job = BackgroundJobEntity.builder()
                    .jobId("job-exhausted")
                    .status(JobStatus.RUNNING)
                    .attemptCount(5) // Reached maxAttempts
                    .maxAttempts(5)
                    .executionVersion(3L)
                    .claimToken("tok-3")
                    .build();

            when(jobRepository.findByJobId("job-exhausted")).thenReturn(Optional.of(job));
            when(jobRepository.save(any(BackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            BackgroundJobOrchestrationEngine.ClaimedJob claim = new BackgroundJobOrchestrationEngine.ClaimedJob(
                    job, "tok-3", 3L
            );

            orchestrationEngine.recordExecutionOutcome(claim, false, "503 Gateway Unavailable",
                    ErrorCategory.DOWNSTREAM_SERVICE_UNAVAILABLE, 200);

            assertEquals(JobStatus.DEAD_LETTER, job.getStatus());
            assertEquals(1, orchestrationEngine.getJobsDeadLetterCount().get());
        }

        @Test
        @DisplayName("Permanent Error: Non-transient failure routes immediately to DEAD_LETTER")
        void testPermanentErrorDirectlyDeadLetters() {
            BackgroundJobEntity job = BackgroundJobEntity.builder()
                    .jobId("job-invalid")
                    .status(JobStatus.RUNNING)
                    .attemptCount(1) // First attempt
                    .maxAttempts(5)
                    .executionVersion(1L)
                    .claimToken("tok-1")
                    .build();

            when(jobRepository.findByJobId("job-invalid")).thenReturn(Optional.of(job));
            when(jobRepository.save(any(BackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            BackgroundJobOrchestrationEngine.ClaimedJob claim = new BackgroundJobOrchestrationEngine.ClaimedJob(
                    job, "tok-1", 1L
            );

            orchestrationEngine.recordExecutionOutcome(claim, false, "Invalid payload schema version",
                    ErrorCategory.PERMANENT_SCHEMA_MISMATCH, 50);

            assertEquals(JobStatus.DEAD_LETTER, job.getStatus());
            assertEquals(ErrorCategory.PERMANENT_SCHEMA_MISMATCH, job.getErrorCategory());
        }

        @Test
        @DisplayName("Backoff Calculation: Bounds delay properly with jitter")
        void testBackoffJitterBounds() {
            BackgroundJobEntity job = BackgroundJobEntity.builder()
                    .attemptCount(1)
                    .initialDelaySeconds(5)
                    .backoffMultiplier(2.0)
                    .maxDelaySeconds(300)
                    .retryJitterSeconds(2)
                    .build();

            long delay1 = orchestrationEngine.calculateBackoffSeconds(job); // 5 * 2^0 = 5 + [0..2]
            assertTrue(delay1 >= 5 && delay1 <= 7);

            job.setAttemptCount(3); // 5 * 2^2 = 20 + [0..2]
            long delay3 = orchestrationEngine.calculateBackoffSeconds(job);
            assertTrue(delay3 >= 20 && delay3 <= 22);
        }
    }

    @Nested
    @DisplayName("4. Job Cancellation & Lifecycle State Machine Tests")
    class JobCancellationTests {

        @Test
        @DisplayName("Cancel Pending: Successfully cancels pending job with recorded reason")
        void testCancelPendingJob() {
            BackgroundJobEntity pendingJob = BackgroundJobEntity.builder()
                    .jobId("job-cancel-me")
                    .status(JobStatus.PENDING)
                    .build();

            when(jobRepository.findByJobId("job-cancel-me")).thenReturn(Optional.of(pendingJob));
            when(jobRepository.save(any(BackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            BackgroundJobEntity cancelled = schedulerService.cancelJob("job-cancel-me", "Admin superseded", "admin@hyrrapp.com");

            assertEquals(JobStatus.CANCELLED, cancelled.getStatus());
            assertTrue(cancelled.getFailureReason().contains("Admin superseded"));
        }

        @Test
        @DisplayName("Cannot Cancel Completed: Throws IllegalStateException when cancelling SUCCEEDED job")
        void testCannotCancelCompletedJob() {
            BackgroundJobEntity completedJob = BackgroundJobEntity.builder()
                    .jobId("job-completed")
                    .status(JobStatus.SUCCEEDED)
                    .build();

            when(jobRepository.findByJobId("job-completed")).thenReturn(Optional.of(completedJob));

            assertThrows(IllegalStateException.class, () ->
                    schedulerService.cancelJob("job-completed", "Too late", "admin"));
        }
    }

    @Nested
    @DisplayName("5. Super Admin API, UI Metrics & Observability Tests")
    class SuperAdminControllerTests {

        @Test
        @DisplayName("Metrics: Accurately calculates queue depths, completed count, and oldest pending age")
        void testAdminMetricsCalculation() {
            when(jobRepository.countByStatus(JobStatus.PENDING)).thenReturn(15L);
            when(jobRepository.countByStatus(JobStatus.RUNNING)).thenReturn(4L);
            when(jobRepository.countByStatus(JobStatus.RETRY_WAIT)).thenReturn(3L);
            when(jobRepository.countByStatus(JobStatus.SUCCEEDED)).thenReturn(500L);
            when(jobRepository.countByStatus(JobStatus.FAILED)).thenReturn(2L);
            when(jobRepository.countByStatus(JobStatus.DEAD_LETTER)).thenReturn(1L);
            when(jobRepository.countByStatus(JobStatus.CANCELLED)).thenReturn(5L);

            BackgroundJobEntity oldest = BackgroundJobEntity.builder()
                    .createdAt(LocalDateTime.now().minusMinutes(10))
                    .build();
            when(jobRepository.findFirstByStatusOrderByCreatedAtAsc(JobStatus.PENDING)).thenReturn(Optional.of(oldest));

            ResponseEntity<ApiResponse<Map<String, Object>>> response = adminController.getJobMetrics();

            assertEquals(200, response.getStatusCode().value());
            Map<String, Object> metrics = response.getBody().getData();
            assertEquals(15L, metrics.get("pendingCount"));
            assertEquals(4L, metrics.get("runningCount"));
            assertEquals(500L, metrics.get("succeededCount"));
            assertEquals(1L, metrics.get("deadLetterCount"));
            assertTrue(((Long) metrics.get("oldestPendingAgeSeconds")) >= 590L);
        }

        @Test
        @DisplayName("Job List: Supports filtering by status and tenant with pagination")
        void testAdminJobSearchAndFiltering() {
            BackgroundJobEntity job = BackgroundJobEntity.builder()
                    .jobId("job-listed-1")
                    .tenantId("tenant_omega")
                    .status(JobStatus.DEAD_LETTER)
                    .build();

            Page<BackgroundJobEntity> page = new PageImpl<>(List.of(job));
            when(jobRepository.findByTenantIdAndStatusOrderByCreatedAtDesc(
                    eq("tenant_omega"), eq(JobStatus.DEAD_LETTER), any(PageRequest.class)
            )).thenReturn(page);

            ResponseEntity<ApiResponse<Page<BackgroundJobEntity>>> response = adminController.listJobs(
                    JobStatus.DEAD_LETTER, null, "tenant_omega", 0, 10
            );

            assertEquals(200, response.getStatusCode().value());
            assertEquals(1, response.getBody().getData().getContent().size());
            assertEquals("job-listed-1", response.getBody().getData().getContent().get(0).getJobId());
        }

        @Test
        @DisplayName("Manual Retry: Reschedules dead-letter job for immediate execution")
        void testAdminManualRetry() {
            BackgroundJobEntity deadJob = BackgroundJobEntity.builder()
                    .jobId("job-dead-retry")
                    .status(JobStatus.DEAD_LETTER)
                    .build();

            when(jobRepository.findByJobId("job-dead-retry")).thenReturn(Optional.of(deadJob));
            when(jobRepository.save(any(BackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            ResponseEntity<ApiResponse<BackgroundJobEntity>> response = adminController.retryJob("job-dead-retry", mockAuth);

            assertEquals(200, response.getStatusCode().value());
            assertEquals(JobStatus.PENDING, response.getBody().getData().getStatus());
            assertTrue(response.getBody().getData().getFailureReason().contains("Manual retry scheduled"));
        }

        @Test
        @DisplayName("Pause & Resume Recurring Schedule: Correctly toggles pause flag")
        void testAdminPauseAndResumeRecurringJob() {
            BackgroundJobEntity recurringJob = BackgroundJobEntity.builder()
                    .jobId("rec_subscription_renewal_scan")
                    .jobType(JobType.SUBSCRIPTION_RENEWAL_SCAN)
                    .paused(false)
                    .build();

            when(definitionRepository.findByJobType(JobType.SUBSCRIPTION_RENEWAL_SCAN)).thenReturn(Optional.empty());
            when(jobRepository.findByJobId("rec_subscription_renewal_scan")).thenReturn(Optional.of(recurringJob));
            when(jobRepository.save(any(BackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            ResponseEntity<ApiResponse<String>> pauseResponse = adminController.pauseRecurringJob(JobType.SUBSCRIPTION_RENEWAL_SCAN);
            assertEquals(200, pauseResponse.getStatusCode().value());
            assertTrue(recurringJob.getPaused());

            ResponseEntity<ApiResponse<String>> resumeResponse = adminController.resumeRecurringJob(JobType.SUBSCRIPTION_RENEWAL_SCAN);
            assertEquals(200, resumeResponse.getStatusCode().value());
            assertFalse(recurringJob.getPaused());
        }
    }

    @Nested
    @DisplayName("6. Business Workflow Handler Integration Tests")
    class BusinessHandlerIntegrationTests {

        @Test
        @DisplayName("Handler Execution: Invokes registered handler and records execution history")
        void testRegisteredHandlerExecution() throws Exception {
            JobHandler customHandler = mock(JobHandler.class);
            when(customHandler.getJobType()).thenReturn(JobType.CUSTOM_ASYNC_OPERATION);
            when(customHandler.execute(any(JobExecutionContext.class))).thenReturn(JobExecutionResult.success("Custom operation completed"));

            handlerRegistry.register(customHandler);

            BackgroundJobEntity job = BackgroundJobEntity.builder()
                    .jobId("job-custom-1")
                    .jobType(JobType.CUSTOM_ASYNC_OPERATION)
                    .status(JobStatus.RUNNING)
                    .attemptCount(1)
                    .executionVersion(2L)
                    .claimToken("token-custom")
                    .build();

            when(jobRepository.findByJobId("job-custom-1")).thenReturn(Optional.of(job));
            when(jobRepository.save(any(BackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            BackgroundJobOrchestrationEngine.ClaimedJob claim = new BackgroundJobOrchestrationEngine.ClaimedJob(
                    job, "token-custom", 2L
            );

            orchestrationEngine.executeJob(claim);

            verify(customHandler, times(1)).execute(any(JobExecutionContext.class));
            verify(executionRepository, times(1)).save(any(BackgroundJobExecutionEntity.class));
            assertEquals(JobStatus.SUCCEEDED, job.getStatus());
            assertEquals(1, orchestrationEngine.getJobsCompletedSuccessCount().get());
        }
    }
}
