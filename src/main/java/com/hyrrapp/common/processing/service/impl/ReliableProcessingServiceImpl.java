package com.hyrrapp.common.processing.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.processing.dto.*;
import com.hyrrapp.common.processing.entity.*;
import com.hyrrapp.common.processing.repository.*;
import com.hyrrapp.common.processing.service.ReliableProcessingService;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReliableProcessingServiceImpl implements ReliableProcessingService {

    private final ProcessingOutboxEventRepository outboxEventRepository;
    private final ProcessingConsumerInboxRepository consumerInboxRepository;
    private final ProcessingBackgroundJobRepository backgroundJobRepository;
    private final ProcessingJobAttemptRepository jobAttemptRepository;
    private final ProcessingScheduledLockRepository scheduledLockRepository;
    private final ProcessingDeadLetterRepository deadLetterRepository;
    private final ProcessingAuditLedgerRepository auditLedgerRepository;
    private final ObjectMapper objectMapper;

    private static final String CATALOG_RESOURCE = "architecture/reliable-event-processing-background-job-recovery-catalog.json";

    private static final Set<String> PERMANENT_FAILURE_CATEGORIES = Set.of(
            "SCHEMA_VALIDATION_FAILURE",
            "INVALID_EVENT",
            "AUTHORIZATION_FAILURE",
            "BUSINESS_RULE_VIOLATION"
    );

    private static final Map<String, Set<String>> VALID_JOB_TRANSITIONS = Map.ofEntries(
            Map.entry("QUEUED", Set.of("CLAIMED", "CANCELLED")),
            Map.entry("CLAIMED", Set.of("RUNNING", "QUEUED", "FAILED_PERMANENTLY")),
            Map.entry("RUNNING", Set.of("SUCCEEDED", "RETRY_WAIT", "FAILED_PERMANENTLY", "DEAD_LETTERED", "QUEUED")),
            Map.entry("RETRY_WAIT", Set.of("QUEUED", "CANCELLED")),
            Map.entry("DEAD_LETTERED", Set.of("QUEUED", "CANCELLED")),
            Map.entry("SUCCEEDED", Set.of()),
            Map.entry("FAILED_PERMANENTLY", Set.of()),
            Map.entry("CANCELLED", Set.of())
    );

    @Override
    public ProcessingCatalogDto getCatalog() {
        try {
            ClassPathResource resource = new ClassPathResource(CATALOG_RESOURCE);
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    return objectMapper.readValue(is, ProcessingCatalogDto.class);
                }
            }
        } catch (Exception ex) {
            log.warn("Failed to load processing catalog from classpath, falling back: {}", ex.getMessage());
        }
        return buildFallbackCatalog();
    }

    @Override
    public ProcessingSummaryDto getSummary(UserPrincipal principal) {
        requireGlobalProcessingRead(principal, "view processing summary");
        List<ProcessingBackgroundJobEntity> allJobs = backgroundJobRepository.findAllByOrderByCreatedAtDesc();
        if (isCompanyScoped(principal)) {
            Long tid = getPrincipalCompanyId(principal);
            allJobs = allJobs.stream().filter(j -> Objects.equals(j.getTenantId(), tid)).collect(Collectors.toList());
        }

        long queued = 0, claimed = 0, running = 0, retryWait = 0, succeeded = 0, failedPerm = 0, deadLettered = 0, cancelled = 0;
        Map<String, Long> statusBreakdown = new HashMap<>();
        Map<String, Long> failureBreakdown = new HashMap<>();

        for (ProcessingBackgroundJobEntity job : allJobs) {
            statusBreakdown.put(job.getStatus(), statusBreakdown.getOrDefault(job.getStatus(), 0L) + 1);
            if (job.getLastErrorCategory() != null) {
                failureBreakdown.put(job.getLastErrorCategory(), failureBreakdown.getOrDefault(job.getLastErrorCategory(), 0L) + 1);
            }

            switch (job.getStatus()) {
                case "QUEUED" -> queued++;
                case "CLAIMED" -> claimed++;
                case "RUNNING" -> running++;
                case "RETRY_WAIT" -> retryWait++;
                case "SUCCEEDED" -> succeeded++;
                case "FAILED_PERMANENTLY" -> failedPerm++;
                case "DEAD_LETTERED" -> deadLettered++;
                case "CANCELLED" -> cancelled++;
            }
        }

        long pendingOutbox = outboxEventRepository.countByStatus("PENDING");
        long publishedOutbox = outboxEventRepository.countByStatus("PUBLISHED");
        long activeLocks = scheduledLockRepository.count();

        return ProcessingSummaryDto.builder()
                .totalJobs(allJobs.size())
                .queuedJobs(queued)
                .claimedJobs(claimed)
                .runningJobs(running)
                .retryWaitJobs(retryWait)
                .succeededJobs(succeeded)
                .failedPermanentlyJobs(failedPerm)
                .deadLetteredJobs(deadLettered)
                .cancelledJobs(cancelled)
                .pendingOutboxEvents(pendingOutbox)
                .publishedOutboxEvents(publishedOutbox)
                .activeScheduledLocks(activeLocks)
                .statusBreakdown(statusBreakdown)
                .failureBreakdown(failureBreakdown)
                .build();
    }

    @Override
    public List<ProcessingBackgroundJobDto> listJobs(String status, Long tenantId, UserPrincipal principal) {
        List<ProcessingBackgroundJobEntity> list = backgroundJobRepository.findAllByOrderByCreatedAtDesc();

        if (isCompanyScoped(principal)) {
            Long tid = getPrincipalCompanyId(principal);
            list = list.stream().filter(j -> Objects.equals(j.getTenantId(), tid)).collect(Collectors.toList());
        } else if (tenantId != null) {
            list = list.stream().filter(j -> Objects.equals(j.getTenantId(), tenantId)).collect(Collectors.toList());
        }

        if (status != null && !status.isBlank()) {
            list = list.stream().filter(j -> status.equalsIgnoreCase(j.getStatus())).collect(Collectors.toList());
        }

        // Claim tokens are never exposed in ordinary list responses. They are
        // returned only by the explicit claim workflow after authorization.
        return list.stream()
                .map(job -> mapToJobDto(job, false))
                .collect(Collectors.toList());
    }

    @Override
    public ProcessingBackgroundJobDto getJob(String jobId, UserPrincipal principal) {
        ProcessingBackgroundJobEntity entity = backgroundJobRepository.findByJobId(jobId)
                .orElseThrow(() -> new NoSuchElementException("Background job not found: " + jobId));

        validateTenantAccess(entity.getTenantId(), principal);
        return mapToJobDto(entity, false);
    }

    @Override
    @Transactional
    public ProcessingBackgroundJobDto enqueueJob(EnqueueJobRequest request, UserPrincipal principal) {
        checkAuditorMutationGuard(principal, "enqueue background job");

        // Idempotency check
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<ProcessingBackgroundJobEntity> existing = backgroundJobRepository.findByIdempotencyKey(request.getIdempotencyKey());
            if (existing.isPresent()) {
                log.info("Idempotent background job hit for key [{}], returning existing job [{}]",
                        request.getIdempotencyKey(), existing.get().getJobId());
                return mapToJobDto(existing.get(), false);
            }
        }

        Long effectiveTenantId = request.getTenantId();
        if (effectiveTenantId == null) {
            effectiveTenantId = getPrincipalCompanyId(principal);
        }

        String jobId = "JOB-" + Instant.now().toEpochMilli() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        Map<String, Object> sanitizedPayload = sanitizePayload(request.getPayload());
        String payloadJson = serializePayload(sanitizedPayload);
        String checksum = calculateSha256(payloadJson);

        ProcessingBackgroundJobEntity entity = ProcessingBackgroundJobEntity.builder()
                .jobId(jobId)
                .jobType(request.getJobType().toUpperCase())
                .businessOperationId(request.getBusinessOperationId())
                .tenantId(effectiveTenantId)
                .priority(request.getPriority() != null ? request.getPriority() : 5)
                .status("QUEUED")
                .attemptCount(0)
                .maxAttempts(request.getMaxAttempts() != null ? request.getMaxAttempts() : 5)
                .payloadJson(payloadJson)
                .payloadChecksum(checksum)
                .idempotencyKey(request.getIdempotencyKey())
                .correlationId(request.getCorrelationId() != null ? request.getCorrelationId() : "CORR-" + UUID.randomUUID().toString().substring(0, 8))
                .createdAt(Instant.now())
                .build();

        ProcessingBackgroundJobEntity saved = backgroundJobRepository.save(entity);

        recordAuditEntry(saved.getJobId(), "JOB_ENQUEUED", null, "QUEUED",
                getActorUsername(principal), getActorRole(principal),
                Map.of("jobType", saved.getJobType(), "priority", saved.getPriority()));

        return mapToJobDto(saved, false);
    }

    @Override
    @Transactional
    public ProcessingBackgroundJobDto claimNextJob(ClaimJobRequest request, UserPrincipal principal) {
        checkAuditorMutationGuard(principal, "claim background job");

        Instant now = Instant.now();
        // Look for QUEUED jobs, or RETRY_WAIT whose backoff expired, or stale CLAIMED/RUNNING with expired lease
        List<ProcessingBackgroundJobEntity> candidates = backgroundJobRepository.findAllByOrderByCreatedAtDesc();

        ProcessingBackgroundJobEntity selected = null;
        for (ProcessingBackgroundJobEntity job : candidates) {
            if ("QUEUED".equalsIgnoreCase(job.getStatus())) {
                selected = job;
                break;
            } else if ("RETRY_WAIT".equalsIgnoreCase(job.getStatus()) && job.getNextAttemptAt() != null && job.getNextAttemptAt().isBefore(now)) {
                selected = job;
                break;
            } else if (("CLAIMED".equalsIgnoreCase(job.getStatus()) || "RUNNING".equalsIgnoreCase(job.getStatus()))
                    && job.getLeaseExpiresAt() != null && job.getLeaseExpiresAt().isBefore(now)) {
                // Stale lease recovery (INV-REL-PROC-04)
                log.warn("Recovering stale job [{}] from worker [{}] whose lease expired at [{}]",
                        job.getJobId(), job.getClaimedBy(), job.getLeaseExpiresAt());
                selected = job;
                break;
            }
        }

        if (selected == null) {
            return null;
        }

        String previousState = selected.getStatus();
        String claimToken = UUID.randomUUID().toString().replace("-", "");
        int leaseSec = request.getLeaseDurationSeconds() != null ? request.getLeaseDurationSeconds() : 60;

        selected.setStatus("CLAIMED");
        selected.setClaimedBy(request.getWorkerId());
        selected.setClaimToken(claimToken);
        selected.setLeaseExpiresAt(now.plusSeconds(leaseSec));
        selected.setAttemptCount(selected.getAttemptCount() + 1);
        selected.setStartedAt(now);

        ProcessingBackgroundJobEntity claimed = backgroundJobRepository.save(selected);

        // Record execution attempt history
        ProcessingJobAttemptEntity attempt = ProcessingJobAttemptEntity.builder()
                .attemptId("ATT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .jobId(claimed.getJobId())
                .attemptNumber(claimed.getAttemptCount())
                .workerId(request.getWorkerId())
                .startedAt(now)
                .outcome("CLAIMED")
                .build();
        jobAttemptRepository.save(attempt);

        recordAuditEntry(claimed.getJobId(), "JOB_CLAIMED", previousState, "CLAIMED",
                getActorUsername(principal), getActorRole(principal),
                Map.of("workerId", request.getWorkerId(), "claimToken", claimToken, "attemptNumber", claimed.getAttemptCount()));

        // The fencing token is returned only to the worker that just claimed
        // the job. Normal read endpoints must never expose it.
        return mapToJobDto(claimed, true);
    }

    @Override
    @Transactional
    public ProcessingBackgroundJobDto completeJob(String jobId, CompleteJobRequest request, UserPrincipal principal) {
        checkAuditorMutationGuard(principal, "complete background job");

        ProcessingBackgroundJobEntity job = backgroundJobRepository.findByJobId(jobId)
                .orElseThrow(() -> new NoSuchElementException("Job not found: " + jobId));

        // Fencing Protection (INV-REL-PROC-04)
        if (!Objects.equals(job.getClaimToken(), request.getClaimToken()) || !Objects.equals(job.getClaimedBy(), request.getWorkerId())) {
            throw new IllegalStateException("Fencing violation: worker [" + request.getWorkerId() +
                    "] with token [" + request.getClaimToken() + "] does not own active lease on job [" + jobId + "]");
        }

        String prevState = job.getStatus();
        job.setStatus("SUCCEEDED");
        job.setCompletedAt(Instant.now());
        job.setClaimToken(null);
        job.setLeaseExpiresAt(null);

        ProcessingBackgroundJobEntity saved = backgroundJobRepository.save(job);

        // Update latest attempt record
        List<ProcessingJobAttemptEntity> attempts = jobAttemptRepository.findByJobIdOrderByAttemptNumberAsc(jobId);
        if (!attempts.isEmpty()) {
            ProcessingJobAttemptEntity latest = attempts.get(attempts.size() - 1);
            latest.setCompletedAt(Instant.now());
            latest.setOutcome("SUCCESS");
            if (latest.getStartedAt() != null) {
                latest.setDurationMs(Duration.between(latest.getStartedAt(), latest.getCompletedAt()).toMillis());
            }
            jobAttemptRepository.save(latest);
        }

        recordAuditEntry(jobId, "JOB_COMPLETED", prevState, "SUCCEEDED",
                getActorUsername(principal), getActorRole(principal),
                request.getResultSummary() != null ? request.getResultSummary() : Map.of());

        return mapToJobDto(saved, false);
    }

    @Override
    @Transactional
    public ProcessingBackgroundJobDto failJob(String jobId, FailJobRequest request, UserPrincipal principal) {
        checkAuditorMutationGuard(principal, "fail background job");

        ProcessingBackgroundJobEntity job = backgroundJobRepository.findByJobId(jobId)
                .orElseThrow(() -> new NoSuchElementException("Job not found: " + jobId));

        // Fencing Protection (INV-REL-PROC-04)
        if (!Objects.equals(job.getClaimToken(), request.getClaimToken()) || !Objects.equals(job.getClaimedBy(), request.getWorkerId())) {
            throw new IllegalStateException("Fencing violation: worker [" + request.getWorkerId() +
                    "] with token [" + request.getClaimToken() + "] does not own active lease on job [" + jobId + "]");
        }

        String prevState = job.getStatus();
        String errorCat = request.getErrorCategory().toUpperCase();
        job.setLastErrorCategory(errorCat);
        job.setSafeErrorSummary(request.getErrorMessage().length() > 490 ? request.getErrorMessage().substring(0, 490) : request.getErrorMessage());

        boolean isPermanent = PERMANENT_FAILURE_CATEGORIES.contains(errorCat);
        boolean attemptsExhausted = job.getAttemptCount() >= job.getMaxAttempts();

        String targetState;
        if (isPermanent) {
            targetState = "DEAD_LETTERED";
            job.setStatus(targetState);
            job.setCompletedAt(Instant.now());
            moveToDeadLetter(job, errorCat, request.getErrorMessage());
        } else if (attemptsExhausted) {
            targetState = "DEAD_LETTERED";
            job.setStatus(targetState);
            job.setCompletedAt(Instant.now());
            moveToDeadLetter(job, errorCat, "Attempts exhausted (" + job.getAttemptCount() + "/" + job.getMaxAttempts() + "): " + request.getErrorMessage());
        } else {
            // Transient failure: Exponential backoff with jitter (INV-REL-PROC-05)
            targetState = "RETRY_WAIT";
            job.setStatus(targetState);
            long delaySec = calculateBackoffSeconds(job.getAttemptCount());
            job.setNextAttemptAt(Instant.now().plusSeconds(delaySec));
        }

        job.setClaimToken(null);
        job.setLeaseExpiresAt(null);

        ProcessingBackgroundJobEntity saved = backgroundJobRepository.save(job);

        // Update attempt record
        List<ProcessingJobAttemptEntity> attempts = jobAttemptRepository.findByJobIdOrderByAttemptNumberAsc(jobId);
        if (!attempts.isEmpty()) {
            ProcessingJobAttemptEntity latest = attempts.get(attempts.size() - 1);
            latest.setCompletedAt(Instant.now());
            latest.setOutcome("FAILURE");
            latest.setErrorCategory(errorCat);
            latest.setErrorMessage(request.getErrorMessage());
            if (latest.getStartedAt() != null) {
                latest.setDurationMs(Duration.between(latest.getStartedAt(), latest.getCompletedAt()).toMillis());
            }
            jobAttemptRepository.save(latest);
        }

        recordAuditEntry(jobId, "JOB_FAILED", prevState, targetState,
                getActorUsername(principal), getActorRole(principal),
                Map.of("errorCategory", errorCat, "attempts", job.getAttemptCount(), "targetState", targetState));

        return mapToJobDto(saved, false);
    }

    @Override
    @Transactional
    public ProcessingBackgroundJobDto cancelJob(String jobId, String reason, UserPrincipal principal) {
        checkAuditorMutationGuard(principal, "cancel background job");

        ProcessingBackgroundJobEntity job = backgroundJobRepository.findByJobId(jobId)
                .orElseThrow(() -> new NoSuchElementException("Job not found: " + jobId));

        validateTenantAccess(job.getTenantId(), principal);

        if (!"QUEUED".equalsIgnoreCase(job.getStatus()) && !"RETRY_WAIT".equalsIgnoreCase(job.getStatus())) {
            throw new IllegalStateException("Only QUEUED or RETRY_WAIT jobs can be cancelled. Current state: " + job.getStatus());
        }

        String prevState = job.getStatus();
        job.setStatus("CANCELLED");
        job.setCompletedAt(Instant.now());
        job.setSafeErrorSummary("Cancelled by operator: " + reason);

        ProcessingBackgroundJobEntity saved = backgroundJobRepository.save(job);

        recordAuditEntry(jobId, "JOB_CANCELLED", prevState, "CANCELLED",
                getActorUsername(principal), getActorRole(principal), Map.of("reason", reason != null ? reason : ""));

        return mapToJobDto(saved, false);
    }

    @Override
    public List<ProcessingJobAttemptDto> getJobAttempts(String jobId, UserPrincipal principal) {
        ProcessingBackgroundJobEntity job = backgroundJobRepository.findByJobId(jobId)
                .orElseThrow(() -> new NoSuchElementException("Job not found: " + jobId));

        validateTenantAccess(job.getTenantId(), principal);

        return jobAttemptRepository.findByJobIdOrderByAttemptNumberAsc(jobId)
                .stream().map(this::mapToAttemptDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ProcessingOutboxEventDto publishOutboxEvent(PublishOutboxEventRequest request, UserPrincipal principal) {
        checkAuditorMutationGuard(principal, "publish outbox event");

        String eventId = "EVT-" + Instant.now().toEpochMilli() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        String payloadJson = serializePayload(sanitizePayload(request.getPayload()));

        ProcessingOutboxEventEntity entity = ProcessingOutboxEventEntity.builder()
                .eventId(eventId)
                .eventType(request.getEventType())
                .aggregateType(request.getAggregateType())
                .aggregateId(request.getAggregateId())
                .schemaVersion(request.getSchemaVersion() != null ? request.getSchemaVersion() : 1)
                .payloadJson(payloadJson)
                .status("PENDING")
                .attemptCount(0)
                .maxAttempts(5)
                .nextAttemptAt(Instant.now())
                .createdAt(Instant.now())
                .build();

        ProcessingOutboxEventEntity saved = outboxEventRepository.save(entity);

        recordAuditEntry(eventId, "OUTBOX_EVENT_COMMITTED", null, "PENDING",
                getActorUsername(principal), getActorRole(principal),
                Map.of("eventType", request.getEventType(), "aggregateId", request.getAggregateId()));

        return mapToOutboxDto(saved);
    }

    @Override
    public List<ProcessingOutboxEventDto> listOutboxEvents(String status, UserPrincipal principal) {
        requireGlobalProcessingRead(principal, "view outbox events");
        List<ProcessingOutboxEventEntity> list = outboxEventRepository.findAllByOrderByCreatedAtDesc();
        if (status != null && !status.isBlank()) {
            list = list.stream().filter(e -> status.equalsIgnoreCase(e.getStatus())).collect(Collectors.toList());
        }
        return list.stream().map(this::mapToOutboxDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public boolean recordEventProcessed(String consumerId, String eventId, String handlerName, Long tenantId, String responsePayload) {
        Optional<ProcessingConsumerInboxEntity> existing = consumerInboxRepository
                .findByConsumerIdAndEventIdAndHandlerName(consumerId, eventId, handlerName);

        if (existing.isPresent()) {
            return false; // Duplicate detected
        }

        ProcessingConsumerInboxEntity inbox = ProcessingConsumerInboxEntity.builder()
                .consumerId(consumerId)
                .eventId(eventId)
                .handlerName(handlerName)
                .status("COMPLETED")
                .responseHash(responsePayload != null ? calculateSha256(responsePayload) : null)
                .tenantId(tenantId)
                .createdAt(Instant.now())
                .processedAt(Instant.now())
                .build();

        consumerInboxRepository.save(inbox);
        return true;
    }

    @Override
    public boolean isEventAlreadyProcessed(String consumerId, String eventId, String handlerName) {
        return consumerInboxRepository
                .findByConsumerIdAndEventIdAndHandlerName(consumerId, eventId, handlerName)
                .isPresent();
    }

    @Override
    @Transactional
    public boolean acquireScheduleLock(AcquireScheduleLockRequest request, UserPrincipal principal) {
        checkAuditorMutationGuard(principal, "acquire scheduled task lock");

        Instant now = Instant.now();
        int durationSec = request.getLockDurationSeconds() != null ? request.getLockDurationSeconds() : 120;
        Instant expiry = now.plusSeconds(durationSec);

        Optional<ProcessingScheduledLockEntity> lockOpt = scheduledLockRepository.findByLockKey(request.getLockKey());

        if (lockOpt.isPresent()) {
            ProcessingScheduledLockEntity lock = lockOpt.get();
            // Check if active lock held by another worker
            if ("RUNNING".equalsIgnoreCase(lock.getLastExecutionStatus())
                    && lock.getLockExpiresAt() != null && lock.getLockExpiresAt().isAfter(now)) {
                log.info("Schedule lock [{}] is currently active until [{}] held by [{}]. Overlap prevented.",
                        lock.getLockKey(), lock.getLockExpiresAt(), lock.getLockedBy());
                return false; // Lock busy, prevented overlap (INV-REL-PROC-06)
            }

            lock.setTaskName(request.getTaskName());
            lock.setLastExecutionStart(now);
            lock.setLastExecutionStatus("RUNNING");
            lock.setLockedBy(request.getWorkerId());
            lock.setLockExpiresAt(expiry);
            lock.setLogicalPeriodKey(request.getLogicalPeriodKey());
            lock.setUpdatedAt(now);
            scheduledLockRepository.save(lock);
            return true;
        } else {
            ProcessingScheduledLockEntity newLock = ProcessingScheduledLockEntity.builder()
                    .lockKey(request.getLockKey())
                    .taskName(request.getTaskName())
                    .lastExecutionStart(now)
                    .lastExecutionStatus("RUNNING")
                    .lockedBy(request.getWorkerId())
                    .lockExpiresAt(expiry)
                    .logicalPeriodKey(request.getLogicalPeriodKey())
                    .missedExecutionsCount(0)
                    .updatedAt(now)
                    .build();
            scheduledLockRepository.save(newLock);
            return true;
        }
    }

    @Override
    @Transactional
    public void releaseScheduleLock(String lockKey, String workerId, boolean success, UserPrincipal principal) {
        checkAuditorMutationGuard(principal, "release scheduled task lock");

        Optional<ProcessingScheduledLockEntity> lockOpt = scheduledLockRepository.findByLockKey(lockKey);
        if (lockOpt.isPresent()) {
            ProcessingScheduledLockEntity lock = lockOpt.get();
            if (Objects.equals(lock.getLockedBy(), workerId)) {
                lock.setLastExecutionEnd(Instant.now());
                lock.setLastExecutionStatus(success ? "COMPLETED" : "FAILED");
                lock.setLockedBy(null);
                lock.setLockExpiresAt(null);
                lock.setUpdatedAt(Instant.now());
                scheduledLockRepository.save(lock);
            }
        }
    }

    @Override
    public List<ProcessingScheduledLockDto> listScheduledLocks(UserPrincipal principal) {
        requireGlobalProcessingRead(principal, "view scheduled locks");
        return scheduledLockRepository.findAllByOrderByTaskNameAsc()
                .stream().map(this::mapToLockDto).collect(Collectors.toList());
    }

    @Override
    public List<ProcessingDeadLetterDto> listDeadLetters(String replayStatus, UserPrincipal principal) {
        requireGlobalProcessingRead(principal, "view dead-letter records");
        List<ProcessingDeadLetterEntity> list = deadLetterRepository.findAllByOrderByCreatedAtDesc();
        if (replayStatus != null && !replayStatus.isBlank()) {
            list = list.stream().filter(d -> replayStatus.equalsIgnoreCase(d.getReplayStatus())).collect(Collectors.toList());
        }
        return list.stream().map(this::mapToDlqDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ProcessingDeadLetterDto replayDeadLetter(String dlqId, ReplayDeadLetterRequest request, UserPrincipal principal) {
        checkAuditorMutationGuard(principal, "replay dead letter");

        ProcessingDeadLetterEntity dlq = deadLetterRepository.findByDlqId(dlqId)
                .orElseThrow(() -> new NoSuchElementException("Dead letter entry not found: " + dlqId));

        if ("REPLAYED".equalsIgnoreCase(dlq.getReplayStatus()) && !Boolean.TRUE.equals(request.getForceReplay())) {
            throw new IllegalStateException("Dead letter item has already been replayed");
        }

        dlq.setReplayStatus("REPLAYED");
        dlq.setReplayedBy(getActorUsername(principal));
        dlq.setReplayedAt(Instant.now());
        ProcessingDeadLetterEntity saved = deadLetterRepository.save(dlq);

        // If it's a background job, reset job to QUEUED state for safe reprocessing
        if ("JOB".equalsIgnoreCase(dlq.getEntityType())) {
            backgroundJobRepository.findByJobId(dlq.getEntityId()).ifPresent(job -> {
                job.setStatus("QUEUED");
                job.setAttemptCount(0);
                job.setNextAttemptAt(Instant.now());
                job.setLastErrorCategory(null);
                job.setSafeErrorSummary("Replayed by operator: " + request.getReason());
                backgroundJobRepository.save(job);

                recordAuditEntry(job.getJobId(), "DEAD_LETTER_REPLAYED", "DEAD_LETTERED", "QUEUED",
                        getActorUsername(principal), getActorRole(principal),
                        Map.of("dlqId", dlqId, "reason", request.getReason()));
            });
        }

        return mapToDlqDto(saved);
    }

    @Override
    public List<ProcessingAuditLedgerDto> getAuditLedger(String entityId, UserPrincipal principal) {
        requireGlobalProcessingRead(principal, "view processing audit ledger");
        return auditLedgerRepository.findByEntityIdOrderByCreatedAtDesc(entityId)
                .stream().map(this::mapToAuditDto).collect(Collectors.toList());
    }

    // Helper Methods

    private void moveToDeadLetter(ProcessingBackgroundJobEntity job, String errorCat, String reason) {
        String dlqId = "DLQ-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        ProcessingDeadLetterEntity dlq = ProcessingDeadLetterEntity.builder()
                .dlqId(dlqId)
                .entityType("JOB")
                .entityId(job.getJobId())
                .failureCategory(errorCat)
                .failureReason(reason)
                .sanitizedStackSummary(job.getSafeErrorSummary())
                .originalPayloadJson(job.getPayloadJson())
                .replayStatus("PENDING")
                .createdAt(Instant.now())
                .build();
        deadLetterRepository.save(dlq);
    }

    private long calculateBackoffSeconds(int attemptCount) {
        long backoff = (long) Math.pow(2, attemptCount) * 2;
        if (backoff > 300) backoff = 300;
        long jitter = (long) (Math.random() * 4);
        return backoff + jitter;
    }

    private void recordAuditEntry(String entityId, String action, String prevState, String newState,
                                  String actor, String role, Map<String, Object> metadata) {
        String eventId = "AUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String metaJson = serializePayload(metadata);
        String raw = eventId + ":" + entityId + ":" + action + ":" + prevState + ":" + newState + ":" + actor + ":" + Instant.now().toEpochMilli();
        String checksum = calculateSha256(raw);

        ProcessingAuditLedgerEntity ledger = ProcessingAuditLedgerEntity.builder()
                .eventId(eventId)
                .entityId(entityId)
                .action(action)
                .previousState(prevState)
                .newState(newState)
                .actor(actor)
                .actorRole(role)
                .sha256Checksum(checksum)
                .metadataJson(metaJson)
                .createdAt(Instant.now())
                .build();

        auditLedgerRepository.save(ledger);
    }

    private Map<String, Object> sanitizePayload(Map<String, Object> payload) {
        if (payload == null) return new HashMap<>();
        Map<String, Object> sanitized = new HashMap<>(payload);
        for (String key : new ArrayList<>(sanitized.keySet())) {
            String lower = key.toLowerCase();
            if (lower.contains("password") || lower.contains("secret") || lower.contains("token") || lower.contains("key") || lower.contains("auth")) {
                sanitized.put(key, "********");
            }
        }
        return sanitized;
    }

    private void checkAuditorMutationGuard(UserPrincipal principal, String operation) {
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied processing operation [{}]",
                    getActorUsername(principal), operation);
            throw new AccessDeniedException("Auditor Zero-Mutation Guard: Read-only access enforced for auditors");
        }
    }

    private boolean isAuditorPrincipal(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return false;
        boolean hasAuditor = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPPORT_AUDITOR") || a.getAuthority().equals("ROLE_SUPPORT_QUALITY_AUDITOR"));
        if (!hasAuditor) return false;
        boolean hasAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN") || a.getAuthority().equals("ROLE_ADMIN"));
        return !hasAdmin;
    }

    private boolean isCompanyScoped(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return false;
        boolean isGlobal = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN") || a.getAuthority().equals("ROLE_ADMIN")
                        || a.getAuthority().equals("ROLE_SUPPORT_ADMIN") || a.getAuthority().equals("ROLE_SUPPORT_AUDITOR"));
        return !isGlobal;
    }

    private Long getPrincipalCompanyId(UserPrincipal principal) {
        return TenantContextHolder.getRequiredTenantId();
    }

    private void requireGlobalProcessingRead(UserPrincipal principal, String operation) {
        if (principal == null || principal.getAuthorities() == null || principal.getAuthorities().stream()
                .noneMatch(a -> Set.of("ROLE_ADMIN", "ROLE_SUPER_ADMIN", "ROLE_SUPPORT_ADMIN", "ROLE_SUPPORT_AUDITOR")
                        .contains(a.getAuthority()))) {
            throw new AccessDeniedException("Global processing permission is required to " + operation);
        }
    }

    private void validateTenantAccess(Long tenantId, UserPrincipal principal) {
        if (isCompanyScoped(principal)) {
            Long userTid = getPrincipalCompanyId(principal);
            if (tenantId != null && !Objects.equals(tenantId, userTid)) {
                throw new AccessDeniedException("Tenant isolation violation: cannot access background job belonging to another tenant");
            }
        }
    }

    private String getActorUsername(UserPrincipal principal) {
        return principal != null ? (principal.getEmail() != null ? principal.getEmail() : principal.getUsername()) : "SYSTEM";
    }

    private String getActorRole(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null || principal.getAuthorities().isEmpty()) {
            return "ROLE_SYSTEM";
        }
        return principal.getAuthorities().iterator().next().getAuthority();
    }

    private String serializePayload(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "{}";
        }
    }

    private String calculateSha256(String data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            return "sha256_fallback_" + System.currentTimeMillis();
        }
    }

    private ProcessingBackgroundJobDto mapToJobDto(ProcessingBackgroundJobEntity e, boolean includeClaimToken) {
        return ProcessingBackgroundJobDto.builder()
                .id(e.getId())
                .jobId(e.getJobId())
                .jobType(e.getJobType())
                .businessOperationId(e.getBusinessOperationId())
                .tenantId(e.getTenantId())
                .priority(e.getPriority())
                .status(e.getStatus())
                .attemptCount(e.getAttemptCount())
                .maxAttempts(e.getMaxAttempts())
                .nextAttemptAt(e.getNextAttemptAt())
                .claimedBy(e.getClaimedBy())
                .claimToken(includeClaimToken ? e.getClaimToken() : null)
                .leaseExpiresAt(e.getLeaseExpiresAt())
                .payloadJson(e.getPayloadJson())
                .payloadChecksum(e.getPayloadChecksum())
                .idempotencyKey(e.getIdempotencyKey())
                .correlationId(e.getCorrelationId())
                .lastErrorCategory(e.getLastErrorCategory())
                .safeErrorSummary(e.getSafeErrorSummary())
                .createdAt(e.getCreatedAt())
                .startedAt(e.getStartedAt())
                .completedAt(e.getCompletedAt())
                .build();
    }

    private ProcessingJobAttemptDto mapToAttemptDto(ProcessingJobAttemptEntity e) {
        return ProcessingJobAttemptDto.builder()
                .id(e.getId())
                .attemptId(e.getAttemptId())
                .jobId(e.getJobId())
                .attemptNumber(e.getAttemptNumber())
                .workerId(e.getWorkerId())
                .startedAt(e.getStartedAt())
                .completedAt(e.getCompletedAt())
                .outcome(e.getOutcome())
                .errorCategory(e.getErrorCategory())
                .errorMessage(e.getErrorMessage())
                .durationMs(e.getDurationMs())
                .build();
    }

    private ProcessingOutboxEventDto mapToOutboxDto(ProcessingOutboxEventEntity e) {
        return ProcessingOutboxEventDto.builder()
                .id(e.getId())
                .eventId(e.getEventId())
                .eventType(e.getEventType())
                .aggregateType(e.getAggregateType())
                .aggregateId(e.getAggregateId())
                .schemaVersion(e.getSchemaVersion())
                .payloadJson(e.getPayloadJson())
                .status(e.getStatus())
                .attemptCount(e.getAttemptCount())
                .maxAttempts(e.getMaxAttempts())
                .nextAttemptAt(e.getNextAttemptAt())
                .lastErrorCategory(e.getLastErrorCategory())
                .lastErrorMessage(e.getLastErrorMessage())
                .claimedBy(e.getClaimedBy())
                .leaseExpiresAt(e.getLeaseExpiresAt())
                .createdAt(e.getCreatedAt())
                .publishedAt(e.getPublishedAt())
                .build();
    }

    private ProcessingScheduledLockDto mapToLockDto(ProcessingScheduledLockEntity e) {
        return ProcessingScheduledLockDto.builder()
                .id(e.getId())
                .lockKey(e.getLockKey())
                .taskName(e.getTaskName())
                .lastExecutionStart(e.getLastExecutionStart())
                .lastExecutionEnd(e.getLastExecutionEnd())
                .lastExecutionStatus(e.getLastExecutionStatus())
                .lockedBy(e.getLockedBy())
                .lockExpiresAt(e.getLockExpiresAt())
                .logicalPeriodKey(e.getLogicalPeriodKey())
                .missedExecutionsCount(e.getMissedExecutionsCount())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private ProcessingDeadLetterDto mapToDlqDto(ProcessingDeadLetterEntity e) {
        return ProcessingDeadLetterDto.builder()
                .id(e.getId())
                .dlqId(e.getDlqId())
                .entityType(e.getEntityType())
                .entityId(e.getEntityId())
                .failureCategory(e.getFailureCategory())
                .failureReason(e.getFailureReason())
                .sanitizedStackSummary(e.getSanitizedStackSummary())
                .originalPayloadJson(e.getOriginalPayloadJson())
                .replayStatus(e.getReplayStatus())
                .replayedBy(e.getReplayedBy())
                .replayedAt(e.getReplayedAt())
                .createdAt(e.getCreatedAt())
                .build();
    }

    private ProcessingAuditLedgerDto mapToAuditDto(ProcessingAuditLedgerEntity e) {
        return ProcessingAuditLedgerDto.builder()
                .id(e.getId())
                .eventId(e.getEventId())
                .entityId(e.getEntityId())
                .action(e.getAction())
                .previousState(e.getPreviousState())
                .newState(e.getNewState())
                .actor(e.getActor())
                .actorRole(e.getActorRole())
                .sha256Checksum(e.getSha256Checksum())
                .metadataJson(e.getMetadataJson())
                .createdAt(e.getCreatedAt())
                .build();
    }

    private ProcessingCatalogDto buildFallbackCatalog() {
        return ProcessingCatalogDto.builder()
                .system("HirrApp Ultimate Enterprise Support Platform")
                .phase(26)
                .module(ProcessingCatalogDto.ModuleMeta.builder()
                        .id(129)
                        .code("MODULE-129")
                        .name("Reliable Event Processing, Background Job Recovery & Duplicate Prevention")
                        .canonicalTitle("Reliable Event Processing, Background Job Recovery & Duplicate Prevention")
                        .phase(26)
                        .phaseName("Continuous Compliance, Automated Auditing & Enterprise Governance")
                        .status("ACTIVE")
                        .version("1.0.0")
                        .build())
                .governance(ProcessingCatalogDto.GovernanceMeta.builder()
                        .architecturePattern("MODULAR_MONOLITH")
                        .runtime("Java 21 LTS / Spring Boot 3.x")
                        .persistence("PostgreSQL 16 with Flyway migrations")
                        .processingEngine("Transactional Outbox, Idempotent Consumer Ledger, Lease-Based Job Claiming & Dead-Letter Replay Engine")
                        .jobLifecycleStates(List.of("QUEUED", "CLAIMED", "RUNNING", "RETRY_WAIT", "SUCCEEDED", "FAILED_PERMANENTLY", "DEAD_LETTERED", "CANCELLED"))
                        .outboxStates(List.of("PENDING", "CLAIMED", "PUBLISHED", "FAILED", "DEAD_LETTER"))
                        .failureCategories(List.of("TRANSIENT_NETWORK_FAILURE", "EXTERNAL_SERVICE_UNAVAILABLE", "RATE_LIMITED", "TEMPORARY_DATABASE_FAILURE", "INVALID_EVENT", "SCHEMA_VALIDATION_FAILURE", "AUTHORIZATION_FAILURE", "BUSINESS_RULE_VIOLATION", "UNKNOWN_FAILURE"))
                        .build())
                .build();
    }
}

