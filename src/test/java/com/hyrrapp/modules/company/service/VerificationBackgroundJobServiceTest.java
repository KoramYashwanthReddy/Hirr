package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.VerificationAuditEventRepository;
import com.hyrrapp.modules.company.repository.VerificationBackgroundJobRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@DisplayName("Module 26: Verification Background Jobs, Event Processing & Retry Management Tests")
class VerificationBackgroundJobServiceTest {

    private VerificationBackgroundJobRepository jobRepository;
    private VerificationRetryPolicy retryPolicy;
    private VerificationAuditEventRepository auditEventRepository;
    private VerificationJobHandler mockHandler;
    private List<VerificationJobHandler> handlers;

    private VerificationJobService jobService;

    private final Instant fixedInstant = Instant.parse("2026-10-16T10:00:00Z");
    private final ZoneId zoneId = ZoneId.of("UTC");
    private final Clock fixedClock = Clock.fixed(fixedInstant, zoneId);

    @BeforeEach
    void setUp() {
        jobRepository = mock(VerificationBackgroundJobRepository.class);
        auditEventRepository = mock(VerificationAuditEventRepository.class);

        // 1s initial, 2.0x backoff, 60s max, 0.0 jitter for deterministic calculation in unit test
        retryPolicy = new VerificationRetryPolicy(1000L, 2.0, 60000L, 0.0, 3, fixedClock);

        mockHandler = mock(VerificationJobHandler.class);
        when(mockHandler.supports(VerificationJobType.STATUS_SYNCHRONIZATION)).thenReturn(true);
        when(mockHandler.supports(VerificationJobType.SLA_DEADLINE_EVALUATION)).thenReturn(false);

        handlers = List.of(mockHandler);

        jobService = new VerificationJobService(
                jobRepository,
                retryPolicy,
                handlers,
                auditEventRepository
        );
    }

    @Nested
    @DisplayName("Retry Policy, Exponential Backoff, and Failure Classification Tests")
    class RetryPolicyTests {

        @Test
        @DisplayName("Exponential backoff scales predictably without numeric overflow")
        void testExponentialBackoffCalculation() {
            assertEquals(1000L, retryPolicy.calculateNextDelayMs(0));
            assertEquals(2000L, retryPolicy.calculateNextDelayMs(1));
            assertEquals(4000L, retryPolicy.calculateNextDelayMs(2));
            assertEquals(8000L, retryPolicy.calculateNextDelayMs(3));

            // High attempt numbers are capped at maxDelayMs (60000)
            assertEquals(60000L, retryPolicy.calculateNextDelayMs(10));
            assertEquals(60000L, retryPolicy.calculateNextDelayMs(50));
        }

        @Test
        @DisplayName("Calculates next scheduled timestamp based on clock")
        void testCalculateNextScheduledAt() {
            LocalDateTime next = retryPolicy.calculateNextScheduledAt(1); // 2000ms
            LocalDateTime expected = LocalDateTime.ofInstant(fixedInstant, zoneId).plusSeconds(2);
            assertEquals(expected, next);
        }

        @Test
        @DisplayName("Correctly classifies transient vs permanent failures")
        void testFailureClassification() {
            // Transient exceptions are recoverable
            assertTrue(retryPolicy.isRecoverable(new SocketTimeoutException("Read timed out")));
            assertEquals(VerificationJobFailureCategory.TRANSIENT_TIMEOUT,
                    retryPolicy.classifyFailure(new SocketTimeoutException("timeout")));

            assertTrue(retryPolicy.isRecoverable(new ConnectException("Connection refused")));
            assertEquals(VerificationJobFailureCategory.TRANSIENT_NETWORK,
                    retryPolicy.classifyFailure(new ConnectException("Connection refused")));

            TransientDataAccessException dbEx = new TransientDataAccessException("Deadlock detected") {};
            assertTrue(retryPolicy.isRecoverable(dbEx));
            assertEquals(VerificationJobFailureCategory.TRANSIENT_DATABASE, retryPolicy.classifyFailure(dbEx));

            // Permanent exceptions are NOT recoverable
            assertFalse(retryPolicy.isRecoverable(new BadRequestException("Malformed payload")));
            assertEquals(VerificationJobFailureCategory.PERMANENT_VALIDATION,
                    retryPolicy.classifyFailure(new BadRequestException("Malformed payload")));

            assertFalse(retryPolicy.isRecoverable(new ResourceNotFoundException("Case not found")));
            assertEquals(VerificationJobFailureCategory.PERMANENT_VALIDATION,
                    retryPolicy.classifyFailure(new ResourceNotFoundException("Not found")));

            assertFalse(retryPolicy.isRecoverable(new AccessDeniedException("Unauthorized tenant")));
            assertEquals(VerificationJobFailureCategory.PERMANENT_AUTHORIZATION,
                    retryPolicy.classifyFailure(new AccessDeniedException("Forbidden")));

            assertFalse(retryPolicy.isRecoverable(new IllegalStateException("Invalid status transition")));
            assertEquals(VerificationJobFailureCategory.PERMANENT_BUSINESS_RULE,
                    retryPolicy.classifyFailure(new IllegalStateException("State error")));
        }
    }

    @Nested
    @DisplayName("Durable Background Job Enqueuing and Claiming Tests")
    class EnqueueAndClaimTests {

        @Test
        @DisplayName("Enqueuing a new job creates QUEUED job with idempotency key")
        void testEnqueueNewJob() {
            when(jobRepository.findByIdempotencyKey("KEY-123")).thenReturn(Optional.empty());
            when(jobRepository.save(any(VerificationBackgroundJob.class))).thenAnswer(inv -> inv.getArgument(0));

            EnqueueJobRequest req = EnqueueJobRequest.builder()
                    .jobType(VerificationJobType.STATUS_SYNCHRONIZATION)
                    .companyId(100L)
                    .referenceId("200")
                    .referenceType("COMPANY_VERIFICATION_CASE")
                    .idempotencyKey("KEY-123")
                    .priority(8)
                    .build();

            VerificationJobDto dto = jobService.enqueueJob(req, "test-actor@hyrrapp.com");

            assertNotNull(dto);
            assertNotNull(dto.getJobId());
            assertEquals(VerificationJobStatus.QUEUED, dto.getStatus());
            assertEquals(8, dto.getPriority());
            assertEquals(100L, dto.getCompanyId());
            assertEquals("KEY-123", dto.getIdempotencyKey());
            assertEquals(0, dto.getAttempts());
        }

        @Test
        @DisplayName("Enqueuing with existing idempotency key returns existing job without duplicates")
        void testEnqueueIdempotentDuplicate() {
            VerificationBackgroundJob existing = VerificationBackgroundJob.builder()
                    .id(1L)
                    .jobId("job_existing_001")
                    .jobType(VerificationJobType.STATUS_SYNCHRONIZATION)
                    .status(VerificationJobStatus.PROCESSING)
                    .idempotencyKey("KEY-123")
                    .build();

            when(jobRepository.findByIdempotencyKey("KEY-123")).thenReturn(Optional.of(existing));

            EnqueueJobRequest req = EnqueueJobRequest.builder()
                    .jobType(VerificationJobType.STATUS_SYNCHRONIZATION)
                    .idempotencyKey("KEY-123")
                    .build();

            VerificationJobDto dto = jobService.enqueueJob(req, "actor");

            assertEquals("job_existing_001", dto.getJobId());
            assertEquals(VerificationJobStatus.PROCESSING, dto.getStatus());
            verify(jobRepository, never()).save(any());
        }

        @Test
        @DisplayName("Claiming jobs updates status to PROCESSING with lease token and expiration")
        void testClaimNextJobs() {
            VerificationBackgroundJob job1 = VerificationBackgroundJob.builder()
                    .id(10L)
                    .jobId("job_claim_1")
                    .status(VerificationJobStatus.QUEUED)
                    .priority(5)
                    .scheduledAt(LocalDateTime.now().minusSeconds(10))
                    .build();

            when(jobRepository.findClaimableJobs(any(), any())).thenReturn(List.of(job1));
            when(jobRepository.save(any(VerificationBackgroundJob.class))).thenAnswer(inv -> inv.getArgument(0));

            List<VerificationBackgroundJob> claimed = jobService.claimNextJobs(5, "worker-node-1");

            assertEquals(1, claimed.size());
            VerificationBackgroundJob c = claimed.get(0);
            assertEquals(VerificationJobStatus.PROCESSING, c.getStatus());
            assertEquals("worker-node-1", c.getClaimedBy());
            assertNotNull(c.getLeaseToken());
            assertNotNull(c.getLeaseExpiresAt());
            assertTrue(c.getLeaseExpiresAt().isAfter(LocalDateTime.now()));
        }
    }

    @Nested
    @DisplayName("Execution, Error Handling, and Retry Transitions")
    class ExecutionAndRetryTests {

        @Test
        @DisplayName("Successful execution moves job to COMPLETED and clears lease")
        void testSuccessfulExecution() throws Exception {
            VerificationBackgroundJob job = VerificationBackgroundJob.builder()
                    .id(50L)
                    .jobId("job_exec_1")
                    .jobType(VerificationJobType.STATUS_SYNCHRONIZATION)
                    .status(VerificationJobStatus.PROCESSING)
                    .leaseToken("token-abc")
                    .leaseExpiresAt(LocalDateTime.now().plusMinutes(5))
                    .attempts(0)
                    .maxAttempts(3)
                    .build();

            when(jobRepository.findByJobId("job_exec_1")).thenReturn(Optional.of(job));
            when(jobRepository.save(any(VerificationBackgroundJob.class))).thenAnswer(inv -> inv.getArgument(0));

            jobService.executeClaimedJob("job_exec_1", "token-abc");

            verify(mockHandler).handle(job);
            assertEquals(VerificationJobStatus.COMPLETED, job.getStatus());
            assertNotNull(job.getCompletedAt());
            assertNull(job.getLeaseToken());
            assertNull(job.getLeaseExpiresAt());
        }

        @Test
        @DisplayName("Execution with invalid lease token is safely aborted")
        void testExecutionAbortsOnInvalidLeaseToken() throws Exception {
            VerificationBackgroundJob job = VerificationBackgroundJob.builder()
                    .id(50L)
                    .jobId("job_exec_2")
                    .jobType(VerificationJobType.STATUS_SYNCHRONIZATION)
                    .status(VerificationJobStatus.PROCESSING)
                    .leaseToken("token-real")
                    .leaseExpiresAt(LocalDateTime.now().plusMinutes(5))
                    .build();

            when(jobRepository.findByJobId("job_exec_2")).thenReturn(Optional.of(job));

            jobService.executeClaimedJob("job_exec_2", "token-stale-imposter");

            verify(mockHandler, never()).handle(any());
            assertEquals(VerificationJobStatus.PROCESSING, job.getStatus());
        }

        @Test
        @DisplayName("Transient error transitions job to RETRY_WAIT with exponential backoff")
        void testTransientFailureTriggersRetryWait() throws Exception {
            VerificationBackgroundJob job = VerificationBackgroundJob.builder()
                    .id(50L)
                    .jobId("job_retry_1")
                    .jobType(VerificationJobType.STATUS_SYNCHRONIZATION)
                    .status(VerificationJobStatus.PROCESSING)
                    .leaseToken("token-retry")
                    .leaseExpiresAt(LocalDateTime.now().plusMinutes(5))
                    .attempts(0)
                    .maxAttempts(3)
                    .build();

            when(jobRepository.findByJobId("job_retry_1")).thenReturn(Optional.of(job));
            when(jobRepository.save(any(VerificationBackgroundJob.class))).thenAnswer(inv -> inv.getArgument(0));

            doThrow(new SocketTimeoutException("Database connection timed out"))
                    .when(mockHandler).handle(any());

            jobService.executeClaimedJob("job_retry_1", "token-retry");

            assertEquals(1, job.getAttempts());
            assertEquals(VerificationJobStatus.RETRY_WAIT, job.getStatus());
            assertEquals(VerificationJobFailureCategory.TRANSIENT_TIMEOUT, job.getFailureCategory());
            assertNotNull(job.getFailureMessage());
            assertNull(job.getLeaseToken());
            assertNotNull(job.getScheduledAt());
        }

        @Test
        @DisplayName("Permanent error immediately transitions to DEAD_LETTERED")
        void testPermanentFailureTriggersDeadLetter() throws Exception {
            VerificationBackgroundJob job = VerificationBackgroundJob.builder()
                    .id(50L)
                    .jobId("job_perm_1")
                    .jobType(VerificationJobType.STATUS_SYNCHRONIZATION)
                    .status(VerificationJobStatus.PROCESSING)
                    .leaseToken("token-perm")
                    .leaseExpiresAt(LocalDateTime.now().plusMinutes(5))
                    .attempts(0)
                    .maxAttempts(3)
                    .build();

            when(jobRepository.findByJobId("job_perm_1")).thenReturn(Optional.of(job));
            when(jobRepository.save(any(VerificationBackgroundJob.class))).thenAnswer(inv -> inv.getArgument(0));

            doThrow(new BadRequestException("Case verification documents are corrupt and invalid"))
                    .when(mockHandler).handle(any());

            jobService.executeClaimedJob("job_perm_1", "token-perm");

            assertEquals(1, job.getAttempts());
            assertEquals(VerificationJobStatus.DEAD_LETTERED, job.getStatus());
            assertEquals(VerificationJobFailureCategory.PERMANENT_VALIDATION, job.getFailureCategory());
            assertNotNull(job.getCompletedAt());
        }

        @Test
        @DisplayName("Exhausting max attempts transitions transient failure to DEAD_LETTERED")
        void testMaxAttemptsExhaustedMovesToDeadLetter() throws Exception {
            VerificationBackgroundJob job = VerificationBackgroundJob.builder()
                    .id(50L)
                    .jobId("job_exhaust_1")
                    .jobType(VerificationJobType.STATUS_SYNCHRONIZATION)
                    .status(VerificationJobStatus.PROCESSING)
                    .leaseToken("token-ex")
                    .leaseExpiresAt(LocalDateTime.now().plusMinutes(5))
                    .attempts(2) // 3rd attempt
                    .maxAttempts(3)
                    .build();

            when(jobRepository.findByJobId("job_exhaust_1")).thenReturn(Optional.of(job));
            when(jobRepository.save(any(VerificationBackgroundJob.class))).thenAnswer(inv -> inv.getArgument(0));

            doThrow(new SocketTimeoutException("Still timing out"))
                    .when(mockHandler).handle(any());

            jobService.executeClaimedJob("job_exhaust_1", "token-ex");

            assertEquals(3, job.getAttempts());
            assertEquals(VerificationJobStatus.DEAD_LETTERED, job.getStatus());
            assertNotNull(job.getCompletedAt());
        }
    }

    @Nested
    @DisplayName("Stale Lease Recovery and Operator Recovery Tests")
    class LeaseRecoveryAndOperatorTests {

        @Test
        @DisplayName("Stale lease recovery detects expired lease and resets to RETRY_WAIT")
        void testRecoverStaleLease() {
            VerificationBackgroundJob staleJob = VerificationBackgroundJob.builder()
                    .id(70L)
                    .jobId("job_stale_1")
                    .status(VerificationJobStatus.PROCESSING)
                    .claimedBy("crashed-worker")
                    .leaseToken("old-token")
                    .leaseExpiresAt(LocalDateTime.now().minusMinutes(10))
                    .attempts(0)
                    .maxAttempts(3)
                    .build();

            when(jobRepository.findByStatusAndLeaseExpiresAtBefore(eq(VerificationJobStatus.PROCESSING), any()))
                    .thenReturn(List.of(staleJob));
            when(jobRepository.save(any(VerificationBackgroundJob.class))).thenAnswer(inv -> inv.getArgument(0));

            int count = jobService.recoverStaleLeases();

            assertEquals(1, count);
            assertEquals(VerificationJobStatus.RETRY_WAIT, staleJob.getStatus());
            assertEquals(1, staleJob.getAttempts());
            assertNull(staleJob.getLeaseToken());
            assertNull(staleJob.getLeaseExpiresAt());
        }

        @Test
        @DisplayName("Operator manual retry resets DEAD_LETTERED job to QUEUED")
        void testManualRetryDeadLetterJob() {
            VerificationBackgroundJob deadJob = VerificationBackgroundJob.builder()
                    .id(80L)
                    .jobId("job_dead_1")
                    .status(VerificationJobStatus.DEAD_LETTERED)
                    .failureMessage("Permanent failure")
                    .build();

            when(jobRepository.findByJobId("job_dead_1")).thenReturn(Optional.of(deadJob));
            when(jobRepository.save(any(VerificationBackgroundJob.class))).thenAnswer(inv -> inv.getArgument(0));

            VerificationJobDto retried = jobService.retryDeadLetterJob("job_dead_1", "admin@hyrrapp.com");

            assertEquals(VerificationJobStatus.QUEUED, retried.getStatus());
            assertEquals(VerificationJobStatus.QUEUED, deadJob.getStatus());
            assertNotNull(deadJob.getScheduledAt());
        }

        @Test
        @DisplayName("Operator manual retry throws BadRequestException if job is not dead-lettered")
        void testManualRetryThrowsIfJobNotDeadLettered() {
            VerificationBackgroundJob activeJob = VerificationBackgroundJob.builder()
                    .id(81L)
                    .jobId("job_active_1")
                    .status(VerificationJobStatus.COMPLETED)
                    .build();

            when(jobRepository.findByJobId("job_active_1")).thenReturn(Optional.of(activeJob));

            assertThrows(BadRequestException.class, () ->
                    jobService.retryDeadLetterJob("job_active_1", "admin@hyrrapp.com"));
        }

        @Test
        @DisplayName("Operator cancel marks pending job as CANCELLED")
        void testCancelJob() {
            VerificationBackgroundJob pendingJob = VerificationBackgroundJob.builder()
                    .id(82L)
                    .jobId("job_cancel_1")
                    .status(VerificationJobStatus.QUEUED)
                    .build();

            when(jobRepository.findByJobId("job_cancel_1")).thenReturn(Optional.of(pendingJob));
            when(jobRepository.save(any(VerificationBackgroundJob.class))).thenAnswer(inv -> inv.getArgument(0));

            VerificationJobDto cancelled = jobService.cancelJob("job_cancel_1", "No longer required", "admin@hyrrapp.com");

            assertEquals(VerificationJobStatus.CANCELLED, cancelled.getStatus());
            assertEquals(VerificationJobStatus.CANCELLED, pendingJob.getStatus());
            assertNotNull(pendingJob.getCompletedAt());
        }

        @Test
        @DisplayName("Metrics reports aggregate counts and system health")
        void testGetMetrics() {
            when(jobRepository.countByStatus(VerificationJobStatus.QUEUED)).thenReturn(5L);
            when(jobRepository.countByStatus(VerificationJobStatus.PROCESSING)).thenReturn(2L);
            when(jobRepository.countByStatus(VerificationJobStatus.RETRY_WAIT)).thenReturn(1L);
            when(jobRepository.countByStatus(VerificationJobStatus.COMPLETED)).thenReturn(100L);
            when(jobRepository.countByStatus(VerificationJobStatus.FAILED)).thenReturn(0L);
            when(jobRepository.countByStatus(VerificationJobStatus.DEAD_LETTERED)).thenReturn(1L);
            when(jobRepository.countByStatus(VerificationJobStatus.CANCELLED)).thenReturn(2L);
            when(jobRepository.findOldestPendingScheduledAt()).thenReturn(Optional.of(LocalDateTime.now().minusSeconds(120)));

            VerificationJobMetricsDto metrics = jobService.getMetrics();

            assertEquals(111L, metrics.getTotalJobs());
            assertEquals(5L, metrics.getQueuedCount());
            assertEquals(2L, metrics.getProcessingCount());
            assertEquals(1L, metrics.getRetryWaitCount());
            assertEquals(100L, metrics.getCompletedCount());
            assertEquals(1L, metrics.getDeadLetterCount());
            assertEquals("WARNING", metrics.getHealthStatus()); // 1 dead letter causes WARNING
        }
    }
}
