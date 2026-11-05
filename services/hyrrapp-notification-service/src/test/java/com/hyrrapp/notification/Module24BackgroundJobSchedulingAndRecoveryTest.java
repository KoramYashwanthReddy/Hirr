package com.hyrrapp.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.notification.delivery.EmailDeliveryErrorCode;
import com.hyrrapp.notification.dto.CancelJobRequest;
import com.hyrrapp.notification.dto.RescheduleJobRequest;
import com.hyrrapp.notification.dto.ScheduleJobRequest;
import com.hyrrapp.notification.dto.ScheduledJobResponse;
import com.hyrrapp.notification.entity.*;
import com.hyrrapp.notification.repository.*;
import com.hyrrapp.notification.service.BackgroundJobSchedulerService;
import com.hyrrapp.notification.service.QuietHoursEvaluationService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = NotificationServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 24: Background Job and Scheduling Service, Reminders, Cancellation, Escalations & Stale-Job Recovery Test Suite")
class Module24BackgroundJobSchedulingAndRecoveryTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private ScheduledJobRepository jobRepository;

    @Autowired
    private ScheduledJobExecutionRepository executionRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationPreferenceRepository preferenceRepository;

    @Autowired
    private EmailRecipientSuppressionRepository suppressionRepository;

    @Autowired
    private com.hyrrapp.notification.delivery.EmailSuppressionAndRecoveryService suppressionAndRecoveryService;

    @Autowired
    private BackgroundJobSchedulerService schedulerService;

    @Autowired
    private QuietHoursEvaluationService quietHoursService;

    @Autowired
    private ObjectMapper objectMapper;

    private static final String TEST_SECRET = "hyrrapp-super-secret-jwt-signing-key-32-bytes-minimum!";

    private final Long testUserId = 701L;
    private final Long adminUserId = 700L;
    private final Long tenantId = 50L;

    private String adminToken;

    private String generateToken(Long userId, String email, String role, Long companyId) {
        SecretKey key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        var builder = Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .claim("email", email)
                .claim("role", role)
                .issuer("hyrrapp-identity-service")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000));
        if (companyId != null) {
            builder.claim("companyId", companyId);
        }
        return "Bearer " + builder.signWith(key).compact();
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        executionRepository.deleteAll();
        jobRepository.deleteAll();
        notificationRepository.deleteAll();
        preferenceRepository.deleteAll();
        suppressionRepository.deleteAll();

        adminToken = generateToken(adminUserId, "admin@hyrrapp.com", "SUPERADMIN", tenantId);
    }

    @Test
    @DisplayName("1. Job Creation, Durable Persistence & Idempotency Key De-duplication")
    void testScheduleAndPersistJobAcrossRestart() {
        String idempKey = "idemp-job-" + UUID.randomUUID();
        LocalDateTime schedTime = LocalDateTime.now().plusHours(2);

        ScheduleJobRequest request = ScheduleJobRequest.builder()
                .jobType(ScheduledJobType.INTERVIEW_REMINDER)
                .recipientId(testUserId)
                .recipientEmail("candidate@test.com")
                .tenantId(tenantId)
                .businessEntityType("INTERVIEW")
                .businessEntityId("inv-5001")
                .scheduledTime(schedTime)
                .idempotencyKey(idempKey)
                .payload("{\"interviewId\":\"inv-5001\",\"stage\":\"Technical\"}")
                .build();

        ScheduledJobResponse resp1 = schedulerService.scheduleJob(request);
        assertThat(resp1).isNotNull();
        assertThat(resp1.getId()).isNotNull();
        assertThat(resp1.getStatus()).isEqualTo(ScheduledJobStatus.SCHEDULED);
        assertThat(resp1.getAttemptCount()).isEqualTo(0);
        assertThat(resp1.getFencingToken()).isEqualTo(0L);

        // Idempotency: second schedule call with identical key returns same job
        ScheduledJobResponse resp2 = schedulerService.scheduleJob(request);
        assertThat(resp2.getId()).isEqualTo(resp1.getId());
        assertThat(jobRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("2. Due Job Claiming and Execution vs Future Job Isolation")
    void testDueJobClaimAndExecution() {
        LocalDateTime now = LocalDateTime.now();

        // Job A: due in the past
        ScheduledJob dueJob = jobRepository.save(ScheduledJob.builder()
                .jobKey("due-job-1")
                .jobType(ScheduledJobType.INTERVIEW_REMINDER)
                .recipientId(testUserId)
                .recipientEmail("user-due@test.com")
                .tenantId(tenantId)
                .scheduledTime(now.minusMinutes(5))
                .status(ScheduledJobStatus.SCHEDULED)
                .idempotencyKey("due-idemp-1")
                .build());

        // Job B: due in the future
        ScheduledJob futureJob = jobRepository.save(ScheduledJob.builder()
                .jobKey("future-job-1")
                .jobType(ScheduledJobType.INTERVIEW_REMINDER)
                .recipientId(testUserId)
                .recipientEmail("user-future@test.com")
                .tenantId(tenantId)
                .scheduledTime(now.plusHours(3))
                .status(ScheduledJobStatus.SCHEDULED)
                .idempotencyKey("future-idemp-1")
                .build());

        int executed = schedulerService.sweepAndExecuteDueJobs(10);
        assertThat(executed).isEqualTo(1);

        ScheduledJob updatedDue = jobRepository.findById(dueJob.getId()).orElseThrow();
        assertThat(updatedDue.getStatus()).isEqualTo(ScheduledJobStatus.COMPLETED);
        assertThat(updatedDue.getCompletedAt()).isNotNull();
        assertThat(updatedDue.getAttemptCount()).isEqualTo(1);

        ScheduledJob updatedFuture = jobRepository.findById(futureJob.getId()).orElseThrow();
        assertThat(updatedFuture.getStatus()).isEqualTo(ScheduledJobStatus.SCHEDULED);
        assertThat(updatedFuture.getAttemptCount()).isEqualTo(0);
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    @DisplayName("3. Concurrency-Safe Atomic Claim and Fencing Token Stale Worker Protection")
    void testAtomicClaimAndFencingTokenProtection() {
        LocalDateTime now = LocalDateTime.now();
        ScheduledJob job = jobRepository.save(ScheduledJob.builder()
                .jobKey("fencing-test-job")
                .jobType(ScheduledJobType.INTERVIEW_REMINDER)
                .recipientId(testUserId)
                .scheduledTime(now.minusMinutes(1))
                .status(ScheduledJobStatus.SCHEDULED)
                .build());

        // Worker A claims job
        int claimedByA = jobRepository.claimJobAtomic(job.getId(), "worker-A", now.plusSeconds(30), now);
        assertThat(claimedByA).isEqualTo(1);

        ScheduledJob jobAfterA = jobRepository.findById(job.getId()).orElseThrow();
        Long tokenA = jobAfterA.getFencingToken();
        assertThat(tokenA).isEqualTo(1L);
        assertThat(jobAfterA.getStatus()).isEqualTo(ScheduledJobStatus.RUNNING);

        // Worker B attempts to claim the running job while lease is active -> rejected
        int claimedByB = jobRepository.claimJobAtomic(job.getId(), "worker-B", now.plusSeconds(30), now);
        assertThat(claimedByB).isEqualTo(0);

        // Simulate crash recovery: lease expires and recovery claims job, incrementing fencing token to 2
        LocalDateTime expiredLease = now.minusSeconds(10);
        jobAfterA.setLeaseExpiresAt(expiredLease);
        jobRepository.save(jobAfterA);

        int recovered = jobRepository.claimJobAtomic(job.getId(), "worker-Recovery", now.plusSeconds(30), now);
        assertThat(recovered).isEqualTo(1);

        ScheduledJob jobAfterRecovery = jobRepository.findById(job.getId()).orElseThrow();
        assertThat(jobAfterRecovery.getFencingToken()).isEqualTo(2L);

        // Worker A awakens and attempts to finalize with stale token (1)
        int finalizedByA = jobRepository.finalizeJobAtomic(
                job.getId(),
                tokenA,
                ScheduledJobStatus.COMPLETED,
                now,
                null,
                null,
                now
        );
        // Worker A must be fenced out!
        assertThat(finalizedByA).isEqualTo(0);

        // State remains RUNNING under recovery worker, not corrupted by worker A
        ScheduledJob finalJob = jobRepository.findById(job.getId()).orElseThrow();
        assertThat(finalJob.getFencingToken()).isEqualTo(2L);
        assertThat(finalJob.getLeaseOwner()).isEqualTo("worker-Recovery");
    }

    @Test
    @DisplayName("4. Stale-Job Recovery After Worker Crash Re-queues for Retry")
    void testStaleJobRecoveryAfterWorkerCrash() {
        LocalDateTime now = LocalDateTime.now();
        ScheduledJob stuckJob = jobRepository.save(ScheduledJob.builder()
                .jobKey("stuck-job-1")
                .jobType(ScheduledJobType.INTERVIEW_REMINDER)
                .recipientId(testUserId)
                .scheduledTime(now.minusMinutes(10))
                .status(ScheduledJobStatus.RUNNING)
                .attemptCount(1)
                .maxAttempts(3)
                .leaseOwner("dead-worker-1")
                .leaseExpiresAt(now.minusMinutes(2))
                .fencingToken(1L)
                .build());

        int recoveredCount = schedulerService.recoverStaleJobs(10);
        assertThat(recoveredCount).isEqualTo(1);

        ScheduledJob recoveredJob = jobRepository.findById(stuckJob.getId()).orElseThrow();
        assertThat(recoveredJob.getStatus()).isEqualTo(ScheduledJobStatus.RETRY_WAIT);
        assertThat(recoveredJob.getLeaseOwner()).isNull();
        assertThat(recoveredJob.getLeaseExpiresAt()).isNull();
        assertThat(recoveredJob.getNextAttemptTime()).isNotNull();
        assertThat(recoveredJob.getFencingToken()).isEqualTo(2L);
        assertThat(recoveredJob.getLastError()).contains("lease expired");
    }

    @Test
    @DisplayName("5. Stale-Job Recovery Transitions to FAILED When Max Attempts Reached")
    void testStaleJobExhaustingMaxAttempts() {
        LocalDateTime now = LocalDateTime.now();
        ScheduledJob exhaustedJob = jobRepository.save(ScheduledJob.builder()
                .jobKey("exhausted-job-1")
                .jobType(ScheduledJobType.INTERVIEW_REMINDER)
                .recipientId(testUserId)
                .scheduledTime(now.minusMinutes(10))
                .status(ScheduledJobStatus.RUNNING)
                .attemptCount(3)
                .maxAttempts(3)
                .leaseOwner("dead-worker-2")
                .leaseExpiresAt(now.minusMinutes(2))
                .fencingToken(3L)
                .build());

        int recoveredCount = schedulerService.recoverStaleJobs(10);
        assertThat(recoveredCount).isEqualTo(1);

        ScheduledJob failedJob = jobRepository.findById(exhaustedJob.getId()).orElseThrow();
        assertThat(failedJob.getStatus()).isEqualTo(ScheduledJobStatus.FAILED);
        assertThat(failedJob.getLastError()).contains("attempt limit reached");
    }

    @Test
    @DisplayName("6. Controlled Retries with Exponential Backoff Bounds")
    void testControlledRetriesWithExponentialBackoff() {
        long delay1 = schedulerService.calculateExponentialBackoff(1);
        long delay2 = schedulerService.calculateExponentialBackoff(2);
        long delay3 = schedulerService.calculateExponentialBackoff(3);
        long delay10 = schedulerService.calculateExponentialBackoff(10);

        assertThat(delay1).isGreaterThanOrEqualTo(10);
        assertThat(delay2).isGreaterThan(delay1);
        assertThat(delay3).isGreaterThan(delay2);
        assertThat(delay10).isLessThanOrEqualTo(3600); // capped at max backoff
    }

    @Test
    @DisplayName("7. Job Cancellation Idempotency and State Transition Enforcement")
    void testCancellationIdempotencyAndStateEnforcement() {
        ScheduledJob job = jobRepository.save(ScheduledJob.builder()
                .jobKey("cancel-test-job")
                .jobType(ScheduledJobType.INTERVIEW_REMINDER)
                .recipientId(testUserId)
                .scheduledTime(LocalDateTime.now().plusHours(1))
                .status(ScheduledJobStatus.SCHEDULED)
                .build());

        // Cancel job
        ScheduledJobResponse resp = schedulerService.cancelJob(job.getId(), "Candidate withdrew", "recruiter-1");
        assertThat(resp.getStatus()).isEqualTo(ScheduledJobStatus.CANCELLED);
        assertThat(resp.getCancelledBy()).isEqualTo("recruiter-1");

        // Repeat cancel is idempotent
        ScheduledJobResponse resp2 = schedulerService.cancelJob(job.getId(), "Candidate withdrew", "recruiter-1");
        assertThat(resp2.getStatus()).isEqualTo(ScheduledJobStatus.CANCELLED);

        // Attempting to reschedule cancelled job throws exception
        assertThatThrownBy(() -> schedulerService.rescheduleJob(job.getId(), LocalDateTime.now().plusHours(2), "admin"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Cannot reschedule a cancelled job");
    }

    @Test
    @DisplayName("8. Bulk Cancellation of Jobs by Business Entity")
    void testCancelJobsByBusinessEntity() {
        LocalDateTime now = LocalDateTime.now();
        jobRepository.save(ScheduledJob.builder()
                .jobKey("int-job-1")
                .jobType(ScheduledJobType.INTERVIEW_REMINDER)
                .businessEntityType("INTERVIEW")
                .businessEntityId("inv-999")
                .recipientId(testUserId)
                .scheduledTime(now.plusHours(1))
                .status(ScheduledJobStatus.SCHEDULED)
                .build());

        jobRepository.save(ScheduledJob.builder()
                .jobKey("int-job-2")
                .jobType(ScheduledJobType.INTERVIEW_REMINDER)
                .businessEntityType("INTERVIEW")
                .businessEntityId("inv-999")
                .recipientId(testUserId + 1)
                .scheduledTime(now.plusHours(2))
                .status(ScheduledJobStatus.SCHEDULED)
                .build());

        int cancelled = schedulerService.cancelJobsByBusinessEntity("INTERVIEW", "inv-999", "Interview cancelled by hiring manager", "hiring-mgr");
        assertThat(cancelled).isEqualTo(2);

        List<ScheduledJob> jobs = jobRepository.findByBusinessEntityTypeAndBusinessEntityId("INTERVIEW", "inv-999");
        assertThat(jobs).allMatch(j -> j.getStatus() == ScheduledJobStatus.CANCELLED);
    }

    @Test
    @DisplayName("9. Reschedule Job Validates and Updates Execution Instant")
    void testRescheduleJobValidation() {
        LocalDateTime initialTime = LocalDateTime.now().plusHours(1);
        LocalDateTime newTime = LocalDateTime.now().plusDays(2);

        ScheduledJob job = jobRepository.save(ScheduledJob.builder()
                .jobKey("resched-test-job")
                .jobType(ScheduledJobType.INTERVIEW_REMINDER)
                .recipientId(testUserId)
                .scheduledTime(initialTime)
                .status(ScheduledJobStatus.SCHEDULED)
                .build());

        ScheduledJobResponse reschedResp = schedulerService.rescheduleJob(job.getId(), newTime, "recruiter");
        assertThat(reschedResp.getScheduledTime()).isEqualTo(newTime);
        assertThat(reschedResp.getStatus()).isEqualTo(ScheduledJobStatus.SCHEDULED);
    }

    @Test
    @DisplayName("10. Pre-Dispatch Re-Evaluation: Suppressed Recipient Transitions Job to EXPIRED")
    void testReminderSuppressionReEvaluation() {
        String suppressedEmail = "bounced-candidate@test.com";

        // Register active suppression in Module 22
        suppressionAndRecoveryService.createOrActivateSuppression(
                suppressedEmail,
                EmailRecipientSuppression.SuppressionScope.GLOBAL,
                tenantId,
                null,
                EmailRecipientSuppression.SuppressionReason.HARD_BOUNCE,
                "HARD_BOUNCE",
                "JAKARTA_SMTP",
                "evt-supp-99",
                "test-runner",
                "corr-supp-99"
        );

        ScheduledJob job = jobRepository.save(ScheduledJob.builder()
                .jobKey("supp-reminder-job")
                .jobType(ScheduledJobType.INTERVIEW_REMINDER)
                .recipientId(testUserId)
                .recipientEmail(suppressedEmail)
                .tenantId(tenantId)
                .scheduledTime(LocalDateTime.now().minusMinutes(1))
                .status(ScheduledJobStatus.SCHEDULED)
                .build());

        schedulerService.sweepAndExecuteDueJobs(10);

        ScheduledJob updated = jobRepository.findById(job.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(ScheduledJobStatus.EXPIRED);
        assertThat(updated.getLastError()).contains("Recipient is suppressed");
        assertThat(updated.getLastErrorCategory()).isEqualTo(FailureClassification.SUPPRESSED_OR_UNCONSENTED);

        // Verify zero notifications were created for suppressed user
        assertThat(notificationRepository.count()).isEqualTo(0);
    }

    @Test
    @DisplayName("11. Pre-Dispatch Re-Evaluation: Recipient Consent Opt-Out Transitions Job to EXPIRED")
    void testReminderConsentReEvaluation() {
        // Configure opt-out in Module 15/23 preferences
        preferenceRepository.save(NotificationPreference.builder()
                .userId(testUserId)
                .userEmail("optout@test.com")
                .enabled(false) // Opted out globally
                .inAppNotificationsEnabled(false)
                .emailNotificationsEnabled(false)
                .build());

        ScheduledJob job = jobRepository.save(ScheduledJob.builder()
                .jobKey("optout-reminder-job")
                .jobType(ScheduledJobType.CANDIDATE_ACTION_REMINDER)
                .recipientId(testUserId)
                .recipientEmail("optout@test.com")
                .tenantId(tenantId)
                .scheduledTime(LocalDateTime.now().minusMinutes(1))
                .status(ScheduledJobStatus.SCHEDULED)
                .build());

        schedulerService.sweepAndExecuteDueJobs(10);

        ScheduledJob updated = jobRepository.findById(job.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(ScheduledJobStatus.EXPIRED);
        assertThat(updated.getLastErrorCategory()).isEqualTo(FailureClassification.SUPPRESSED_OR_UNCONSENTED);
        assertThat(notificationRepository.count()).isEqualTo(0);
    }

    @Test
    @DisplayName("12. Pre-Dispatch Re-Evaluation: Active Quiet Hours Defers Job to Window End")
    void testReminderQuietHoursDeferral() {
        // Configure quiet hours 00:00 to 23:59 (covering all day)
        preferenceRepository.save(NotificationPreference.builder()
                .userId(testUserId)
                .userEmail("candidate-quiet@test.com")
                .enabled(true)
                .quietHoursEnabled(true)
                .quietHoursStart("00:00")
                .quietHoursEnd("23:59")
                .timezone("UTC")
                .build());

        ScheduledJob job = jobRepository.save(ScheduledJob.builder()
                .jobKey("quiet-hours-job")
                .jobType(ScheduledJobType.INTERVIEW_REMINDER)
                .recipientId(testUserId)
                .recipientEmail("candidate-quiet@test.com")
                .tenantId(tenantId)
                .scheduledTime(LocalDateTime.now().minusMinutes(1))
                .status(ScheduledJobStatus.SCHEDULED)
                .build());

        schedulerService.sweepAndExecuteDueJobs(10);

        ScheduledJob updated = jobRepository.findById(job.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(ScheduledJobStatus.SCHEDULED);
        assertThat(updated.getLastError()).contains("Deferred by quiet hours");
        assertThat(updated.getScheduledTime()).isAfter(LocalDateTime.now());
    }

    @Test
    @DisplayName("13. Overdue and Failed Job Escalation Flagging")
    void testOverdueAndFailedJobEscalation() {
        LocalDateTime now = LocalDateTime.now();

        // Failed job past max attempts
        ScheduledJob failedJob = jobRepository.save(ScheduledJob.builder()
                .jobKey("failed-escalation-job")
                .jobType(ScheduledJobType.INTERVIEW_REMINDER)
                .recipientId(testUserId)
                .scheduledTime(now.minusHours(1))
                .status(ScheduledJobStatus.FAILED)
                .attemptCount(3)
                .maxAttempts(3)
                .escalated(false)
                .build());

        // Overdue scheduled job (overdue by 3 hours)
        ScheduledJob overdueJob = jobRepository.save(ScheduledJob.builder()
                .jobKey("overdue-escalation-job")
                .jobType(ScheduledJobType.INTERVIEW_REMINDER)
                .recipientId(testUserId)
                .scheduledTime(now.minusHours(3))
                .status(ScheduledJobStatus.SCHEDULED)
                .escalated(false)
                .build());

        int escalatedCount = schedulerService.escalateOverdueAndFailedJobs();
        assertThat(escalatedCount).isEqualTo(2);

        ScheduledJob updatedFailed = jobRepository.findById(failedJob.getId()).orElseThrow();
        assertThat(updatedFailed.isEscalated()).isTrue();
        assertThat(updatedFailed.getEscalationLevel()).isEqualTo(1);
        assertThat(updatedFailed.getEscalatedAt()).isNotNull();

        ScheduledJob updatedOverdue = jobRepository.findById(overdueJob.getId()).orElseThrow();
        assertThat(updatedOverdue.isEscalated()).isTrue();
        assertThat(updatedOverdue.getEscalationLevel()).isEqualTo(1);
    }

    @Test
    @DisplayName("14. Super Admin Operational Stats, Trigger Sweep & Recovery Endpoints")
    void testSuperAdminStatsAndTriggerEndpoints() throws Exception {
        jobRepository.save(ScheduledJob.builder()
                .jobKey("stat-job-1")
                .jobType(ScheduledJobType.INTERVIEW_REMINDER)
                .recipientId(testUserId)
                .scheduledTime(LocalDateTime.now().plusHours(1))
                .status(ScheduledJobStatus.SCHEDULED)
                .build());

        // GET /stats
        mockMvc.perform(get("/api/v1/admin/background-jobs/stats")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.scheduled").value(1));

        // POST /trigger-sweep
        mockMvc.perform(post("/api/v1/admin/background-jobs/trigger-sweep")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.executedCount").isNumber());

        // POST /trigger-recovery
        mockMvc.perform(post("/api/v1/admin/background-jobs/trigger-recovery")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.recoveredCount").isNumber());
    }

    @Test
    @DisplayName("15. Internal Microservice Scheduling and Entity Cancellation Endpoints")
    void testInternalSchedulingAndCancelEndpoints() throws Exception {
        ScheduleJobRequest request = ScheduleJobRequest.builder()
                .jobType(ScheduledJobType.INTERVIEW_REMINDER)
                .recipientId(testUserId)
                .businessEntityType("INTERVIEW")
                .businessEntityId("inv-internal-1")
                .scheduledTime(LocalDateTime.now().plusDays(1))
                .build();

        // POST /internal/v1/background-jobs/schedule
        mockMvc.perform(post("/internal/v1/background-jobs/schedule")
                        .header("X-Internal-Service-Key", "internal-service-secret-key-min-32-chars-long")
                        .header("X-Caller-Service", "interview-service")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.jobKey").isString());

        // POST /internal/v1/background-jobs/cancel-by-entity
        mockMvc.perform(post("/internal/v1/background-jobs/cancel-by-entity")
                        .header("X-Internal-Service-Key", "internal-service-secret-key-min-32-chars-long")
                        .header("X-Caller-Service", "interview-service")
                        .param("entityType", "INTERVIEW")
                        .param("entityId", "inv-internal-1")
                        .param("reason", "Cancelled by interview service"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.cancelledCount").value(1));
    }
}

