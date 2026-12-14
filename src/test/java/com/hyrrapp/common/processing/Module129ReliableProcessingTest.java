package com.hyrrapp.common.processing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.processing.dto.*;
import com.hyrrapp.common.processing.entity.*;
import com.hyrrapp.common.processing.repository.*;
import com.hyrrapp.common.processing.service.impl.ReliableProcessingServiceImpl;
import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module129ReliableProcessingTest {

    @Mock
    private ProcessingOutboxEventRepository outboxEventRepository;

    @Mock
    private ProcessingConsumerInboxRepository consumerInboxRepository;

    @Mock
    private ProcessingBackgroundJobRepository backgroundJobRepository;

    @Mock
    private ProcessingJobAttemptRepository jobAttemptRepository;

    @Mock
    private ProcessingScheduledLockRepository scheduledLockRepository;

    @Mock
    private ProcessingDeadLetterRepository deadLetterRepository;

    @Mock
    private ProcessingAuditLedgerRepository auditLedgerRepository;

    private ReliableProcessingServiceImpl processingService;
    private ObjectMapper objectMapper;

    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;

    @BeforeEach
    void setUp() {
        TenantContextHolder.setContext(TenantContextDescriptor.builder()
                .tenantId(1L).userId(1L).globalAdmin(true).build());
        objectMapper = new ObjectMapper();
        processingService = new ReliableProcessingServiceImpl(
                outboxEventRepository,
                consumerInboxRepository,
                backgroundJobRepository,
                jobAttemptRepository,
                scheduledLockRepository,
                deadLetterRepository,
                auditLedgerRepository,
                objectMapper
        );

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("proc_admin@hyrrapp.io")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("support_auditor@hyrrapp.io")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();
    }

    @AfterEach
    void clearTenantContext() {
        TenantContextHolder.clear();
    }

    @Test
    @DisplayName("Scenario 01: getCatalog returns Module 129 metadata and 8 governance invariants")
    void test01_getCatalog_returnsModule129MetadataAndInvariants() {
        ProcessingCatalogDto catalog = processingService.getCatalog();
        assertNotNull(catalog);
        assertEquals(26, catalog.getPhase());
        assertEquals("MODULE-129", catalog.getModule().getCode());
        assertEquals("ACTIVE", catalog.getModule().getStatus());
        assertNotNull(catalog.getGovernance().getInvariants());
        assertEquals(8, catalog.getGovernance().getInvariants().size());
        assertEquals(8, catalog.getGovernance().getJobLifecycleStates().size());
        assertEquals(5, catalog.getGovernance().getOutboxStates().size());
    }

    @Test
    @DisplayName("Scenario 02: getSummary aggregates queued, claimed, running, retry_wait, succeeded, and dead-lettered jobs")
    void test02_getSummary_aggregatesJobStatesAndFailures() {
        ProcessingBackgroundJobEntity job1 = ProcessingBackgroundJobEntity.builder()
                .jobId("JOB-01")
                .status("QUEUED")
                .tenantId(1L)
                .build();

        ProcessingBackgroundJobEntity job2 = ProcessingBackgroundJobEntity.builder()
                .jobId("JOB-02")
                .status("SUCCEEDED")
                .tenantId(1L)
                .build();

        ProcessingBackgroundJobEntity job3 = ProcessingBackgroundJobEntity.builder()
                .jobId("JOB-03")
                .status("DEAD_LETTERED")
                .lastErrorCategory("INVALID_EVENT")
                .tenantId(1L)
                .build();

        when(backgroundJobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(job1, job2, job3));
        when(outboxEventRepository.findAllByOrderByCreatedAtDesc()).thenReturn(Collections.emptyList());
        when(deadLetterRepository.findAllByOrderByCreatedAtDesc()).thenReturn(Collections.emptyList());

        ProcessingSummaryDto summary = processingService.getSummary(adminPrincipal);
        assertNotNull(summary);
        assertEquals(3, summary.getTotalJobs());
        assertEquals(1, summary.getQueuedJobs());
        assertEquals(1, summary.getSucceededJobs());
        assertEquals(1, summary.getDeadLetteredJobs());
        assertEquals(1, summary.getFailureBreakdown().get("INVALID_EVENT"));
    }

    @Test
    @DisplayName("Scenario 03: enqueueJob with new idempotency key creates a new background job")
    void test03_enqueueJob_createsNewJob() {
        EnqueueJobRequest req = EnqueueJobRequest.builder()
                .jobType("SUBSCRIPTION_BILLING")
                .priority(3)
                .idempotencyKey("idem_key_001")
                .payload(Map.of("subscriptionId", "SUB-101"))
                .build();

        when(backgroundJobRepository.findByIdempotencyKey("idem_key_001")).thenReturn(Optional.empty());
        when(backgroundJobRepository.save(any(ProcessingBackgroundJobEntity.class))).thenAnswer(inv -> {
            ProcessingBackgroundJobEntity entity = inv.getArgument(0);
            entity.setId(10L);
            return entity;
        });

        ProcessingBackgroundJobDto created = processingService.enqueueJob(req, adminPrincipal);
        assertNotNull(created);
        assertEquals("SUBSCRIPTION_BILLING", created.getJobType());
        assertEquals("QUEUED", created.getStatus());
        assertEquals(3, created.getPriority());
        assertEquals("idem_key_001", created.getIdempotencyKey());
        verify(backgroundJobRepository, times(1)).save(any(ProcessingBackgroundJobEntity.class));
        verify(auditLedgerRepository, times(1)).save(any(ProcessingAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 04: enqueueJob with existing idempotency key returns existing job (idempotent deduplication)")
    void test04_enqueueJob_returnsExistingJobOnDuplicateKey() {
        ProcessingBackgroundJobEntity existing = ProcessingBackgroundJobEntity.builder()
                .id(5L)
                .jobId("JOB-EXISTING-01")
                .jobType("SUBSCRIPTION_BILLING")
                .status("QUEUED")
                .idempotencyKey("idem_key_001")
                .attemptCount(0)
                .maxAttempts(5)
                .build();

        EnqueueJobRequest req = EnqueueJobRequest.builder()
                .jobType("SUBSCRIPTION_BILLING")
                .idempotencyKey("idem_key_001")
                .build();

        when(backgroundJobRepository.findByIdempotencyKey("idem_key_001")).thenReturn(Optional.of(existing));

        ProcessingBackgroundJobDto result = processingService.enqueueJob(req, adminPrincipal);
        assertNotNull(result);
        assertEquals("JOB-EXISTING-01", result.getJobId());
        verify(backgroundJobRepository, never()).save(any(ProcessingBackgroundJobEntity.class));
    }

    @Test
    @DisplayName("Scenario 05: Sensitive payload sanitization masks passwords, tokens, secrets, and auth keys")
    void test05_enqueueJob_sanitizesSensitivePayloadFields() {
        EnqueueJobRequest req = EnqueueJobRequest.builder()
                .jobType("AUTH_SYNC")
                .payload(Map.of(
                        "username", "user@test.io",
                        "password", "p@ssword123",
                        "apiToken", "tok_secret_abc123",
                        "webhookSecret", "whsec_supersecret"
                ))
                .build();

        when(backgroundJobRepository.save(any(ProcessingBackgroundJobEntity.class))).thenAnswer(inv -> {
            ProcessingBackgroundJobEntity entity = inv.getArgument(0);
            entity.setId(11L);
            return entity;
        });

        ProcessingBackgroundJobDto created = processingService.enqueueJob(req, adminPrincipal);
        assertNotNull(created);

        verify(backgroundJobRepository).save(argThat(entity -> {
            String json = entity.getPayloadJson();
            assertFalse(json.contains("p@ssword123"));
            assertFalse(json.contains("tok_secret_abc123"));
            assertFalse(json.contains("whsec_supersecret"));
            assertTrue(json.contains("********"));
            return true;
        }));
    }

    @Test
    @DisplayName("Scenario 06: publishOutboxEvent publishes event in PENDING state and records audit log")
    void test06_publishOutboxEvent_createsOutboxRecord() {
        PublishOutboxEventRequest req = PublishOutboxEventRequest.builder()
                .eventType("ORDER_CREATED")
                .aggregateType("ORDER")
                .aggregateId("ORD-999")
                .payload(Map.of("total", "499.00"))
                .build();

        when(outboxEventRepository.save(any(ProcessingOutboxEventEntity.class))).thenAnswer(inv -> {
            ProcessingOutboxEventEntity entity = inv.getArgument(0);
            entity.setId(100L);
            return entity;
        });

        ProcessingOutboxEventDto dto = processingService.publishOutboxEvent(req, adminPrincipal);
        assertNotNull(dto);
        assertEquals("ORDER_CREATED", dto.getEventType());
        assertEquals("ORDER", dto.getAggregateType());
        assertEquals("ORD-999", dto.getAggregateId());
        assertEquals("PENDING", dto.getStatus());
        verify(outboxEventRepository, times(1)).save(any(ProcessingOutboxEventEntity.class));
        verify(auditLedgerRepository, times(1)).save(any(ProcessingAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 07: claimNextJob claims QUEUED job with worker ID, lease, and claim token")
    void test07_claimNextJob_claimsQueuedJobWithFencingToken() {
        ProcessingBackgroundJobEntity job = ProcessingBackgroundJobEntity.builder()
                .id(20L)
                .jobId("JOB-CLAIM-01")
                .jobType("EMAIL_DISPATCH")
                .status("QUEUED")
                .attemptCount(0)
                .maxAttempts(5)
                .createdAt(Instant.now().minusSeconds(10))
                .build();

        when(backgroundJobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(job));
        when(backgroundJobRepository.save(any(ProcessingBackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ClaimJobRequest req = ClaimJobRequest.builder()
                .workerId("worker-node-1")
                .leaseDurationSeconds(120)
                .build();

        ProcessingBackgroundJobDto claimed = processingService.claimNextJob(req, adminPrincipal);
        assertNotNull(claimed);
        assertEquals("JOB-CLAIM-01", claimed.getJobId());
        assertEquals("CLAIMED", claimed.getStatus());
        assertEquals("worker-node-1", claimed.getClaimedBy());
        assertNotNull(claimed.getClaimToken());
        assertEquals(1, claimed.getAttemptCount());
        verify(jobAttemptRepository, times(1)).save(any(ProcessingJobAttemptEntity.class));
        verify(auditLedgerRepository, times(1)).save(any(ProcessingAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 08: claimNextJob recovers stale leased job whose lease has expired")
    void test08_claimNextJob_recoversStaleLease() {
        ProcessingBackgroundJobEntity staleJob = ProcessingBackgroundJobEntity.builder()
                .id(21L)
                .jobId("JOB-STALE-01")
                .jobType("DATA_SYNC")
                .status("CLAIMED")
                .claimedBy("crashed-worker-old")
                .claimToken("old-token-xyz")
                .leaseExpiresAt(Instant.now().minusSeconds(30)) // Lease expired
                .attemptCount(1)
                .maxAttempts(5)
                .createdAt(Instant.now().minusSeconds(300))
                .build();

        when(backgroundJobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(staleJob));
        when(backgroundJobRepository.save(any(ProcessingBackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ClaimJobRequest req = ClaimJobRequest.builder()
                .workerId("healthy-worker-node-2")
                .leaseDurationSeconds(60)
                .build();

        ProcessingBackgroundJobDto recovered = processingService.claimNextJob(req, adminPrincipal);
        assertNotNull(recovered);
        assertEquals("JOB-STALE-01", recovered.getJobId());
        assertEquals("CLAIMED", recovered.getStatus());
        assertEquals("healthy-worker-node-2", recovered.getClaimedBy());
        assertNotEquals("old-token-xyz", recovered.getClaimToken());
        assertEquals(2, recovered.getAttemptCount());
    }

    @Test
    @DisplayName("Scenario 09: completeJob with valid workerId and claimToken transitions job to SUCCEEDED")
    void test09_completeJob_succeedsWithValidFencingToken() {
        ProcessingBackgroundJobEntity job = ProcessingBackgroundJobEntity.builder()
                .id(30L)
                .jobId("JOB-COMP-01")
                .status("CLAIMED")
                .claimedBy("worker-node-1")
                .claimToken("valid-token-123")
                .attemptCount(1)
                .maxAttempts(5)
                .build();

        when(backgroundJobRepository.findByJobId("JOB-COMP-01")).thenReturn(Optional.of(job));
        when(backgroundJobRepository.save(any(ProcessingBackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        CompleteJobRequest req = CompleteJobRequest.builder()
                .workerId("worker-node-1")
                .claimToken("valid-token-123")
                .resultSummary(Map.of("processedRecords", 150))
                .build();

        ProcessingBackgroundJobDto completed = processingService.completeJob("JOB-COMP-01", req, adminPrincipal);
        assertNotNull(completed);
        assertEquals("SUCCEEDED", completed.getStatus());
        assertNull(completed.getClaimToken());
        verify(auditLedgerRepository, times(1)).save(any(ProcessingAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 10: completeJob with mismatched workerId or claimToken throws IllegalStateException (fencing violation)")
    void test10_completeJob_rejectsFencingMismatch() {
        ProcessingBackgroundJobEntity job = ProcessingBackgroundJobEntity.builder()
                .id(31L)
                .jobId("JOB-COMP-02")
                .status("CLAIMED")
                .claimedBy("worker-node-1")
                .claimToken("actual-token-456")
                .build();

        when(backgroundJobRepository.findByJobId("JOB-COMP-02")).thenReturn(Optional.of(job));

        CompleteJobRequest req = CompleteJobRequest.builder()
                .workerId("worker-node-2") // Wrong worker
                .claimToken("stale-token-123") // Wrong token
                .build();

        assertThrows(IllegalStateException.class, () ->
                processingService.completeJob("JOB-COMP-02", req, adminPrincipal));
        verify(backgroundJobRepository, never()).save(any(ProcessingBackgroundJobEntity.class));
    }

    @Test
    @DisplayName("Scenario 11: failJob with transient failure moves job to RETRY_WAIT with exponential backoff")
    void test11_failJob_transientErrorMovesToRetryWait() {
        ProcessingBackgroundJobEntity job = ProcessingBackgroundJobEntity.builder()
                .id(40L)
                .jobId("JOB-FAIL-01")
                .status("CLAIMED")
                .claimedBy("worker-node-1")
                .claimToken("token-transient-1")
                .attemptCount(1)
                .maxAttempts(5)
                .build();

        when(backgroundJobRepository.findByJobId("JOB-FAIL-01")).thenReturn(Optional.of(job));
        when(backgroundJobRepository.save(any(ProcessingBackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        FailJobRequest req = FailJobRequest.builder()
                .workerId("worker-node-1")
                .claimToken("token-transient-1")
                .errorCategory("TRANSIENT_NETWORK_FAILURE")
                .errorMessage("Connection reset by peer timeout")
                .build();

        ProcessingBackgroundJobDto failed = processingService.failJob("JOB-FAIL-01", req, adminPrincipal);
        assertNotNull(failed);
        assertEquals("RETRY_WAIT", failed.getStatus());
        assertEquals("TRANSIENT_NETWORK_FAILURE", failed.getLastErrorCategory());
        assertNotNull(failed.getNextAttemptAt());
        verify(deadLetterRepository, never()).save(any(ProcessingDeadLetterEntity.class));
    }

    @Test
    @DisplayName("Scenario 12: failJob with permanent failure moves job immediately to DEAD_LETTERED and records DLQ item")
    void test12_failJob_permanentErrorRoutesToDeadLetter() {
        ProcessingBackgroundJobEntity job = ProcessingBackgroundJobEntity.builder()
                .id(41L)
                .jobId("JOB-FAIL-02")
                .status("CLAIMED")
                .claimedBy("worker-node-1")
                .claimToken("token-perm-1")
                .payloadJson("{\"input\":\"malformed\"}")
                .attemptCount(1)
                .maxAttempts(5)
                .build();

        when(backgroundJobRepository.findByJobId("JOB-FAIL-02")).thenReturn(Optional.of(job));
        when(backgroundJobRepository.save(any(ProcessingBackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        FailJobRequest req = FailJobRequest.builder()
                .workerId("worker-node-1")
                .claimToken("token-perm-1")
                .errorCategory("SCHEMA_VALIDATION_FAILURE")
                .errorMessage("Required property 'orderId' is missing from schema")
                .build();

        ProcessingBackgroundJobDto failed = processingService.failJob("JOB-FAIL-02", req, adminPrincipal);
        assertNotNull(failed);
        assertEquals("DEAD_LETTERED", failed.getStatus());
        assertEquals("SCHEMA_VALIDATION_FAILURE", failed.getLastErrorCategory());
        verify(deadLetterRepository, times(1)).save(any(ProcessingDeadLetterEntity.class));
    }

    @Test
    @DisplayName("Scenario 13: failJob with attempts exhausted moves job to DEAD_LETTERED")
    void test13_failJob_maxRetriesExhaustedMovesToDeadLetter() {
        ProcessingBackgroundJobEntity job = ProcessingBackgroundJobEntity.builder()
                .id(42L)
                .jobId("JOB-FAIL-03")
                .status("CLAIMED")
                .claimedBy("worker-node-1")
                .claimToken("token-exhaust-1")
                .payloadJson("{\"event\":\"test\"}")
                .attemptCount(5) // Max attempts reached
                .maxAttempts(5)
                .build();

        when(backgroundJobRepository.findByJobId("JOB-FAIL-03")).thenReturn(Optional.of(job));
        when(backgroundJobRepository.save(any(ProcessingBackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        FailJobRequest req = FailJobRequest.builder()
                .workerId("worker-node-1")
                .claimToken("token-exhaust-1")
                .errorCategory("RATE_LIMITED")
                .errorMessage("HTTP 429 Too Many Requests")
                .build();

        ProcessingBackgroundJobDto failed = processingService.failJob("JOB-FAIL-03", req, adminPrincipal);
        assertNotNull(failed);
        assertEquals("DEAD_LETTERED", failed.getStatus());
        verify(deadLetterRepository, times(1)).save(any(ProcessingDeadLetterEntity.class));
    }

    @Test
    @DisplayName("Scenario 14: cancelJob allows cancelling QUEUED or RETRY_WAIT jobs and rejects RUNNING jobs")
    void test14_cancelJob_cancelsQueuedJobAndRejectsRunning() {
        ProcessingBackgroundJobEntity queuedJob = ProcessingBackgroundJobEntity.builder()
                .id(50L)
                .jobId("JOB-CANCEL-01")
                .status("QUEUED")
                .build();

        when(backgroundJobRepository.findByJobId("JOB-CANCEL-01")).thenReturn(Optional.of(queuedJob));
        when(backgroundJobRepository.save(any(ProcessingBackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ProcessingBackgroundJobDto cancelled = processingService.cancelJob("JOB-CANCEL-01", "Aborted by admin", adminPrincipal);
        assertNotNull(cancelled);
        assertEquals("CANCELLED", cancelled.getStatus());

        ProcessingBackgroundJobEntity runningJob = ProcessingBackgroundJobEntity.builder()
                .id(51L)
                .jobId("JOB-CANCEL-02")
                .status("RUNNING")
                .build();
        when(backgroundJobRepository.findByJobId("JOB-CANCEL-02")).thenReturn(Optional.of(runningJob));

        assertThrows(IllegalStateException.class, () ->
                processingService.cancelJob("JOB-CANCEL-02", "Cannot cancel running", adminPrincipal));
    }

    @Test
    @DisplayName("Scenario 15: acquireScheduleLock prevents overlap when active lock is already held")
    void test15_acquireScheduleLock_preventsOverlap() {
        ProcessingScheduledLockEntity activeLock = ProcessingScheduledLockEntity.builder()
                .lockKey("LOCK_HOURLY_SYNC")
                .taskName("HourlySyncTask")
                .lastExecutionStatus("RUNNING")
                .lockedBy("worker-A")
                .lockExpiresAt(Instant.now().plusSeconds(60)) // Currently active
                .build();

        when(scheduledLockRepository.findByLockKey("LOCK_HOURLY_SYNC")).thenReturn(Optional.of(activeLock));

        AcquireScheduleLockRequest req = AcquireScheduleLockRequest.builder()
                .lockKey("LOCK_HOURLY_SYNC")
                .taskName("HourlySyncTask")
                .workerId("worker-B")
                .lockDurationSeconds(120)
                .build();

        boolean acquired = processingService.acquireScheduleLock(req, adminPrincipal);
        assertFalse(acquired, "Lock should not be acquired while active lock is held by worker-A");
    }

    @Test
    @DisplayName("Scenario 16: replayDeadLetter resets dead-lettered job to QUEUED state for safe reprocessing")
    void test16_replayDeadLetter_requeuesDeadLetteredJob() {
        ProcessingDeadLetterEntity dlq = ProcessingDeadLetterEntity.builder()
                .dlqId("DLQ-001")
                .entityType("JOB")
                .entityId("JOB-REPLAY-01")
                .replayStatus("PENDING")
                .build();

        ProcessingBackgroundJobEntity deadJob = ProcessingBackgroundJobEntity.builder()
                .jobId("JOB-REPLAY-01")
                .status("DEAD_LETTERED")
                .attemptCount(5)
                .build();

        when(deadLetterRepository.findByDlqId("DLQ-001")).thenReturn(Optional.of(dlq));
        when(backgroundJobRepository.findByJobId("JOB-REPLAY-01")).thenReturn(Optional.of(deadJob));
        when(deadLetterRepository.save(any(ProcessingDeadLetterEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ReplayDeadLetterRequest req = ReplayDeadLetterRequest.builder()
                .reason("Underlying downstream service bug resolved in production")
                .build();

        ProcessingDeadLetterDto replayed = processingService.replayDeadLetter("DLQ-001", req, adminPrincipal);
        assertNotNull(replayed);
        assertEquals("REPLAYED", replayed.getReplayStatus());
        assertEquals("QUEUED", deadJob.getStatus());
        assertEquals(0, deadJob.getAttemptCount());
        verify(backgroundJobRepository, times(1)).save(deadJob);
    }

    @Test
    @DisplayName("Scenario 17: Auditor Zero-Mutation Guard blocks ROLE_SUPPORT_AUDITOR from mutating jobs or dead letters")
    void test17_auditorZeroMutationGuard_deniesAuditorMutations() {
        EnqueueJobRequest enqueueReq = EnqueueJobRequest.builder().jobType("TEST").build();
        assertThrows(AccessDeniedException.class, () ->
                processingService.enqueueJob(enqueueReq, auditorPrincipal));

        ClaimJobRequest claimReq = ClaimJobRequest.builder().workerId("worker-1").build();
        assertThrows(AccessDeniedException.class, () ->
                processingService.claimNextJob(claimReq, auditorPrincipal));

        ReplayDeadLetterRequest replayReq = ReplayDeadLetterRequest.builder().reason("Audit test").build();
        assertThrows(AccessDeniedException.class, () ->
                processingService.replayDeadLetter("DLQ-001", replayReq, auditorPrincipal));

        PublishOutboxEventRequest outboxReq = PublishOutboxEventRequest.builder()
                .eventType("TEST")
                .aggregateType("AGG")
                .aggregateId("1")
                .build();
        assertThrows(AccessDeniedException.class, () ->
                processingService.publishOutboxEvent(outboxReq, auditorPrincipal));
    }
}

