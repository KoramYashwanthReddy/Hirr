package com.hyrrapp.modules.support.job;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.job.dto.*;
import com.hyrrapp.modules.support.job.entity.*;
import com.hyrrapp.modules.support.job.registry.*;
import com.hyrrapp.modules.support.job.repository.*;
import com.hyrrapp.modules.support.job.service.*;
import com.hyrrapp.modules.support.job.service.impl.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BackgroundJobProcessingServiceTest {

    @Mock
    private BackgroundJobRepository jobRepository;

    @Mock
    private JobExecutionHistoryRepository historyRepository;

    @Mock
    private JobDeadLetterRepository deadLetterRepository;

    @Mock
    private JobRetryPolicyRepository retryPolicyRepository;

    @Mock
    private JobAuditEventRepository auditRepository;

    @Mock
    private SupportAuthorizationService authorizationService;

    private ObjectMapper objectMapper;
    private JobTypeRegistry jobTypeRegistry;
    private RetryPolicyEngine retryPolicyEngine;

    private BackgroundJobEnqueueServiceImpl enqueueService;
    private BackgroundJobWorkerServiceImpl workerService;
    private BackgroundJobRecoveryServiceImpl recoveryService;
    private SupportSecurityEvaluator securityEvaluator;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        retryPolicyEngine = new RetryPolicyEngine();

        // Register real handlers or dummy handlers for test
        JobHandler dummyNotifHandler = new JobHandler() {
            @Override
            public String getSupportedJobType() {
                return "NOTIFICATION_DELIVERY_DISPATCH";
            }

            @Override
            public JobExecutionResult execute(BackgroundJobEntity job) {
                return JobExecutionResult.success("Delivered");
            }
        };

        jobTypeRegistry = new JobTypeRegistry(List.of(dummyNotifHandler));

        enqueueService = new BackgroundJobEnqueueServiceImpl(
                jobRepository,
                historyRepository,
                auditRepository,
                jobTypeRegistry,
                objectMapper
        );

        workerService = new BackgroundJobWorkerServiceImpl(
                jobRepository,
                historyRepository,
                deadLetterRepository,
                retryPolicyRepository,
                jobTypeRegistry,
                retryPolicyEngine,
                objectMapper
        );

        recoveryService = new BackgroundJobRecoveryServiceImpl(
                jobRepository,
                deadLetterRepository,
                retryPolicyRepository,
                auditRepository,
                jobTypeRegistry,
                objectMapper
        );

        securityEvaluator = new SupportSecurityEvaluator(authorizationService);
    }

    @Test
    @DisplayName("Enqueue: Valid job is queued with payload checksum and priority")
    void testEnqueueJob_Success() {
        EnqueueJobRequest req = EnqueueJobRequest.builder()
                .jobType("NOTIFICATION_DELIVERY_DISPATCH")
                .priority(80)
                .tenantId(1L)
                .payload(Map.of("recipientId", 123, "category", "TICKET_LIFECYCLE"))
                .build();

        when(jobRepository.save(any(BackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        BackgroundJobDto dto = enqueueService.enqueueJob(req, "test-user@example.com");

        assertNotNull(dto.getJobId());
        assertEquals("NOTIFICATION_DELIVERY_DISPATCH", dto.getJobType());
        assertEquals("QUEUED", dto.getStatus());
        assertEquals(80, dto.getPriority());
        assertNotNull(dto.getPayloadChecksum());
        verify(jobRepository, times(1)).save(any(BackgroundJobEntity.class));
    }

    @Test
    @DisplayName("Enqueue: Idempotent deduplication returns existing job when payload matches")
    void testEnqueueJob_IdempotentDeduplication() {
        String key = "IDEMP-KEY-001";
        Map<String, Object> payload = Map.of("recipientId", 123, "category", "TICKET_LIFECYCLE");

        EnqueueJobRequest req = EnqueueJobRequest.builder()
                .jobType("NOTIFICATION_DELIVERY_DISPATCH")
                .idempotencyKey(key)
                .tenantId(1L)
                .payload(payload)
                .build();

        BackgroundJobEntity existing = BackgroundJobEntity.builder()
                .jobId("SBJ-EXISTING-1")
                .jobType("NOTIFICATION_DELIVERY_DISPATCH")
                .tenantId(1L)
                .idempotencyKey(key)
                .payloadJson("{\"recipientId\":123,\"category\":\"TICKET_LIFECYCLE\"}")
                .payloadChecksum("d380962b8fc574176742517ebfa374fa0e3c509b2e0436d4df3563914a1a5b81")
                .status("QUEUED")
                .priority(50)
                .attemptCount(0)
                .maxAttempts(3)
                .build();

        // Calculate expected checksum
        when(jobRepository.findByIdempotencyScope("NOTIFICATION_DELIVERY_DISPATCH", 1L, key))
                .thenReturn(Optional.of(existing));
        when(historyRepository.findByJobIdOrderByAttemptNumberAsc("SBJ-EXISTING-1"))
                .thenReturn(Collections.emptyList());

        // Update checksum on mock to match
        try {
            String json = objectMapper.writeValueAsString(payload);
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) hex.append(String.format("%02x", b));
            existing.setPayloadChecksum(hex.toString());
        } catch (Exception e) {}

        BackgroundJobDto dto = enqueueService.enqueueJob(req, "test-user");

        assertEquals("SBJ-EXISTING-1", dto.getJobId());
        verify(jobRepository, never()).save(any(BackgroundJobEntity.class));
    }

    @Test
    @DisplayName("Enqueue: Conflicting payload with existing idempotency key throws exception")
    void testEnqueueJob_ConflictingPayloadRejected() {
        String key = "IDEMP-KEY-002";
        EnqueueJobRequest req = EnqueueJobRequest.builder()
                .jobType("NOTIFICATION_DELIVERY_DISPATCH")
                .idempotencyKey(key)
                .tenantId(1L)
                .payload(Map.of("recipientId", 999, "category", "SECURITY_COMPLIANCE"))
                .build();

        BackgroundJobEntity existing = BackgroundJobEntity.builder()
                .jobId("SBJ-EXISTING-2")
                .jobType("NOTIFICATION_DELIVERY_DISPATCH")
                .tenantId(1L)
                .idempotencyKey(key)
                .payloadChecksum("DIFFERENT_CHECKSUM")
                .build();

        when(jobRepository.findByIdempotencyScope("NOTIFICATION_DELIVERY_DISPATCH", 1L, key))
                .thenReturn(Optional.of(existing));

        assertThrows(IllegalArgumentException.class, () ->
                enqueueService.enqueueJob(req, "test-user"));
    }

    @Test
    @DisplayName("Enqueue: Unknown or unregistered job type is rejected")
    void testEnqueueJob_UnknownJobTypeRejected() {
        EnqueueJobRequest req = EnqueueJobRequest.builder()
                .jobType("MALICIOUS_SHELL_COMMAND")
                .payload(Collections.emptyMap())
                .build();

        assertThrows(IllegalArgumentException.class, () ->
                enqueueService.enqueueJob(req, "hacker"));
    }

    @Test
    @DisplayName("Worker: Claims eligible job with active execution lease")
    void testWorker_ClaimNextJob() {
        BackgroundJobEntity eligible = BackgroundJobEntity.builder()
                .jobId("SBJ-JOB-1")
                .jobType("NOTIFICATION_DELIVERY_DISPATCH")
                .status("QUEUED")
                .priority(50)
                .attemptCount(0)
                .maxAttempts(3)
                .build();

        when(jobRepository.findEligibleJobsForClaim(any(Instant.class), any()))
                .thenReturn(List.of(eligible));
        when(jobRepository.save(any(BackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        Optional<BackgroundJobDto> claimed = workerService.claimNextJob("worker-node-1", Duration.ofSeconds(60));

        assertTrue(claimed.isPresent());
        assertEquals("PROCESSING", claimed.get().getStatus());
        assertEquals("worker-node-1", claimed.get().getWorkerId());
        assertEquals(1, claimed.get().getAttemptCount());
        assertNotNull(claimed.get().getLeaseExpiry());
    }

    @Test
    @DisplayName("Worker: Successful execution records SUCCEEDED and clears lease")
    void testWorker_SuccessfulExecution() {
        BackgroundJobEntity job = BackgroundJobEntity.builder()
                .jobId("SBJ-JOB-2")
                .jobType("NOTIFICATION_DELIVERY_DISPATCH")
                .status("PROCESSING")
                .workerId("worker-1")
                .leaseExpiry(Instant.now().plusSeconds(60))
                .attemptCount(1)
                .maxAttempts(3)
                .payloadJson("{\"recipientId\":1,\"category\":\"TICKET_LIFECYCLE\"}")
                .build();

        when(jobRepository.findById("SBJ-JOB-2")).thenReturn(Optional.of(job));
        when(jobRepository.save(any(BackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(historyRepository.findByJobIdOrderByAttemptNumberAsc("SBJ-JOB-2")).thenReturn(Collections.emptyList());

        BackgroundJobDto result = workerService.executeJob("SBJ-JOB-2", "worker-1");

        assertEquals("SUCCEEDED", result.getStatus());
        assertNotNull(result.getCompletedAt());
        assertNull(result.getLeaseExpiry());
        verify(historyRepository, times(1)).save(any(JobExecutionHistoryEntity.class));
    }

    @Test
    @DisplayName("Worker: Stale worker without active lease cannot overwrite state")
    void testWorker_StaleWorkerCannotUpdateLease() {
        BackgroundJobEntity job = BackgroundJobEntity.builder()
                .jobId("SBJ-JOB-3")
                .jobType("NOTIFICATION_DELIVERY_DISPATCH")
                .status("PROCESSING")
                .workerId("worker-NEW")
                .leaseExpiry(Instant.now().plusSeconds(60))
                .build();

        when(jobRepository.findById("SBJ-JOB-3")).thenReturn(Optional.of(job));

        assertThrows(IllegalStateException.class, () ->
                workerService.executeJob("SBJ-JOB-3", "worker-OLD"));
    }

    @Test
    @DisplayName("Recovery: Reclaims stale leases and resets to QUEUED if attempts remain")
    void testRecovery_StaleLeaseRecovery() {
        BackgroundJobEntity staleJob = BackgroundJobEntity.builder()
                .jobId("SBJ-STALE-1")
                .jobType("NOTIFICATION_DELIVERY_DISPATCH")
                .status("PROCESSING")
                .workerId("worker-dead")
                .leaseExpiry(Instant.now().minusSeconds(10))
                .attemptCount(1)
                .maxAttempts(3)
                .build();

        when(jobRepository.findStaleLeasedJobs(any(Instant.class), any()))
                .thenReturn(List.of(staleJob));
        when(jobRepository.save(any(BackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        int recovered = recoveryService.recoverStaleLeases();

        assertEquals(1, recovered);
        assertEquals("QUEUED", staleJob.getStatus());
        assertNull(staleJob.getWorkerId());
        assertNull(staleJob.getLeaseExpiry());
    }

    @Test
    @DisplayName("Recovery: Requeue dead-letter job revalidates payload and resets attempts")
    void testRecovery_RequeueDeadLetterJob() {
        String jobId = "SBJ-DL-1";
        BackgroundJobEntity dlJob = BackgroundJobEntity.builder()
                .jobId(jobId)
                .jobType("NOTIFICATION_DELIVERY_DISPATCH")
                .status("DEAD_LETTERED")
                .attemptCount(3)
                .maxAttempts(3)
                .payloadJson("{\"recipientId\":1,\"category\":\"TICKET_LIFECYCLE\"}")
                .build();

        when(jobRepository.findById(jobId)).thenReturn(Optional.of(dlJob));
        when(jobRepository.save(any(BackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(deadLetterRepository.findByJobId(jobId)).thenReturn(Optional.empty());

        BackgroundJobDto requeued = recoveryService.requeueDeadLetterJob(jobId,
                new RequeueJobRequest("Root cause resolved"), "admin@example.com");

        assertEquals("QUEUED", requeued.getStatus());
        assertEquals(0, requeued.getAttemptCount());
        verify(jobRepository, times(1)).save(any(BackgroundJobEntity.class));
    }

    @Test
    @DisplayName("Recovery: Cancellation is permitted for QUEUED jobs but rejected for PROCESSING")
    void testRecovery_CancelJob() {
        BackgroundJobEntity queuedJob = BackgroundJobEntity.builder()
                .jobId("SBJ-CANCEL-1")
                .status("QUEUED")
                .build();

        when(jobRepository.findById("SBJ-CANCEL-1")).thenReturn(Optional.of(queuedJob));
        when(jobRepository.save(any(BackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        BackgroundJobDto cancelled = recoveryService.cancelJob("SBJ-CANCEL-1",
                new CancelJobRequest("User requested cancellation"), "admin@example.com");

        assertEquals("CANCELLED", cancelled.getStatus());
        assertNotNull(cancelled.getCancelledAt());

        // Processing job cannot be cancelled
        BackgroundJobEntity processingJob = BackgroundJobEntity.builder()
                .jobId("SBJ-CANCEL-2")
                .status("PROCESSING")
                .build();
        when(jobRepository.findById("SBJ-CANCEL-2")).thenReturn(Optional.of(processingJob));

        assertThrows(IllegalStateException.class, () ->
                recoveryService.cancelJob("SBJ-CANCEL-2", new CancelJobRequest("Test"), "admin"));
    }

    @Test
    @DisplayName("Security: Auditor Zero-Mutation Guard blocks mutations")
    void testAuditorZeroMutationGuard_BlocksMutations() {
        UserPrincipal auditorPrincipal = UserPrincipal.builder()
                .id(999L)
                .email("auditor@example.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        assertFalse(securityEvaluator.canEnqueueBackgroundJob(auditorPrincipal),
                "Auditor must not be able to enqueue jobs");
        assertFalse(securityEvaluator.canCancelBackgroundJob(auditorPrincipal),
                "Auditor must not be able to cancel jobs");
        assertFalse(securityEvaluator.canRequeueDeadLetterJob(auditorPrincipal),
                "Auditor must not be able to requeue dead-letter jobs");
        assertFalse(securityEvaluator.canManageRetryPolicies(auditorPrincipal),
                "Auditor must not be able to manage retry policies");

        // Auditor CAN view job operations
        assertTrue(securityEvaluator.canViewJobOperations(auditorPrincipal),
                "Auditor must be able to view job operations");
    }

    @Test
    @DisplayName("Security: Admin role permits operational job management")
    void testSecurityEvaluator_AdminPermitted() {
        UserPrincipal adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@example.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_ADMIN")))
                .build();

        assertTrue(securityEvaluator.canEnqueueBackgroundJob(adminPrincipal));
        assertTrue(securityEvaluator.canCancelBackgroundJob(adminPrincipal));
        assertTrue(securityEvaluator.canRequeueDeadLetterJob(adminPrincipal));
        assertTrue(securityEvaluator.canManageRetryPolicies(adminPrincipal));
        assertTrue(securityEvaluator.canViewJobOperations(adminPrincipal));
    }
}

