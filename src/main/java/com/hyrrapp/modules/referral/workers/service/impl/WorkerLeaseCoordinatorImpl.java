package com.hyrrapp.modules.referral.workers.service.impl;

import com.hyrrapp.modules.referral.workers.config.WorkerCoordinationProperties;
import com.hyrrapp.modules.referral.workers.entity.WorkerTaskLeaseEntity;
import com.hyrrapp.modules.referral.workers.enums.WorkerTaskStatus;
import com.hyrrapp.modules.referral.workers.enums.WorkerType;
import com.hyrrapp.modules.referral.workers.exception.StaleWorkerClaimException;
import com.hyrrapp.modules.referral.workers.model.WorkerClaim;
import com.hyrrapp.modules.referral.workers.model.WorkerLeaseMetricsDto;
import com.hyrrapp.modules.referral.workers.repository.WorkerTaskLeaseRepository;
import com.hyrrapp.modules.referral.workers.service.WorkerLeaseCoordinator;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

@Service
@RequiredArgsConstructor
@Slf4j
public class WorkerLeaseCoordinatorImpl implements WorkerLeaseCoordinator {

    private final WorkerTaskLeaseRepository leaseRepository;
    private final WorkerCoordinationProperties properties;

    private final AtomicBoolean shuttingDown = new AtomicBoolean(false);
    private final AtomicLong totalRecoveredLeases = new AtomicLong(0);

    @PreDestroy
    public void onShutdown() {
        log.info("WorkerLeaseCoordinator shutting down on instance [{}]. Rejecting new task acquisitions.",
                properties.getInstanceId());
        shuttingDown.set(true);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Optional<WorkerClaim> acquireJobLeaderLease(String jobKey, WorkerType workerType, Duration leaseDuration) {
        if (!properties.isEnabled() || shuttingDown.get()) {
            return Optional.empty();
        }

        LocalDateTime now = LocalDateTime.now();
        Duration effectiveLease = leaseDuration != null ? leaseDuration : Duration.ofSeconds(properties.getLeaderLeaseSeconds());
        LocalDateTime expiresAt = now.plus(effectiveLease);

        Optional<WorkerTaskLeaseEntity> existingOpt = leaseRepository.findWithLockByTaskKey(jobKey);

        WorkerTaskLeaseEntity entity;
        if (existingOpt.isEmpty()) {
            String claimToken = UUID.randomUUID().toString();
            entity = WorkerTaskLeaseEntity.builder()
                    .taskKey(jobKey)
                    .workerType(workerType)
                    .status(WorkerTaskStatus.CLAIMED)
                    .ownerInstanceId(properties.getInstanceId())
                    .claimToken(claimToken)
                    .fencingToken(1L)
                    .claimedAt(now)
                    .leaseExpiresAt(expiresAt)
                    .attemptCount(1)
                    .maxAttempts(properties.getMaxRetryAttempts())
                    .build();
            entity = leaseRepository.saveAndFlush(entity);

            log.debug("Created and acquired new leader lease for job [{}] with fencingToken=1", jobKey);
            return Optional.of(toClaim(entity));
        }

        entity = existingOpt.get();

        // If currently claimed and lease has not yet expired, leader lock is held by another worker
        if (entity.getStatus() == WorkerTaskStatus.CLAIMED
                && entity.getLeaseExpiresAt() != null
                && entity.getLeaseExpiresAt().isAfter(now)) {
            log.debug("Leader lease [{}] is actively held by instance [{}] until {}",
                    jobKey, entity.getOwnerInstanceId(), entity.getLeaseExpiresAt());
            return Optional.empty();
        }

        // Leader lease is available (SUCCEEDED, READY, RETRY_WAIT, or previous lease expired)
        String newClaimToken = UUID.randomUUID().toString();
        long nextFencingToken = entity.getFencingToken() != null ? entity.getFencingToken() + 1 : 1L;

        entity.setStatus(WorkerTaskStatus.CLAIMED);
        entity.setOwnerInstanceId(properties.getInstanceId());
        entity.setClaimToken(newClaimToken);
        entity.setFencingToken(nextFencingToken);
        entity.setClaimedAt(now);
        entity.setLeaseExpiresAt(expiresAt);
        entity.setAttemptCount(entity.getAttemptCount() + 1);

        entity = leaseRepository.saveAndFlush(entity);
        log.debug("Acquired existing leader lease [{}] with fencingToken={}", jobKey, nextFencingToken);

        return Optional.of(toClaim(entity));
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Optional<WorkerClaim> acquireTaskClaim(
            String taskKey,
            WorkerType workerType,
            String aggregateType,
            Long aggregateId,
            String tenantId,
            Duration leaseDuration
    ) {
        if (!properties.isEnabled() || shuttingDown.get()) {
            return Optional.empty();
        }

        LocalDateTime now = LocalDateTime.now();
        Duration effectiveLease = leaseDuration != null ? leaseDuration : Duration.ofSeconds(properties.getDefaultLeaseSeconds());
        LocalDateTime expiresAt = now.plus(effectiveLease);

        Optional<WorkerTaskLeaseEntity> existingOpt = leaseRepository.findWithLockByTaskKey(taskKey);

        WorkerTaskLeaseEntity entity;
        if (existingOpt.isEmpty()) {
            String claimToken = UUID.randomUUID().toString();
            entity = WorkerTaskLeaseEntity.builder()
                    .taskKey(taskKey)
                    .workerType(workerType)
                    .aggregateType(aggregateType)
                    .aggregateId(aggregateId)
                    .tenantId(tenantId)
                    .status(WorkerTaskStatus.CLAIMED)
                    .ownerInstanceId(properties.getInstanceId())
                    .claimToken(claimToken)
                    .fencingToken(1L)
                    .claimedAt(now)
                    .leaseExpiresAt(expiresAt)
                    .attemptCount(1)
                    .maxAttempts(properties.getMaxRetryAttempts())
                    .build();
            entity = leaseRepository.saveAndFlush(entity);
            return Optional.of(toClaim(entity));
        }

        entity = existingOpt.get();

        // Terminal states cannot be re-acquired
        if (entity.getStatus() == WorkerTaskStatus.DEAD_LETTER || entity.getStatus() == WorkerTaskStatus.SUSPENDED) {
            return Optional.empty();
        }

        // Active unexpired claim held by another worker
        if (entity.getStatus() == WorkerTaskStatus.CLAIMED
                && entity.getLeaseExpiresAt() != null
                && entity.getLeaseExpiresAt().isAfter(now)) {
            return Optional.empty();
        }

        // Backoff delay has not elapsed
        if (entity.getStatus() == WorkerTaskStatus.RETRY_WAIT
                && entity.getNextRetryAt() != null
                && entity.getNextRetryAt().isAfter(now)) {
            return Optional.empty();
        }

        String newClaimToken = UUID.randomUUID().toString();
        long nextFencingToken = entity.getFencingToken() != null ? entity.getFencingToken() + 1 : 1L;

        entity.setStatus(WorkerTaskStatus.CLAIMED);
        entity.setOwnerInstanceId(properties.getInstanceId());
        entity.setClaimToken(newClaimToken);
        entity.setFencingToken(nextFencingToken);
        entity.setClaimedAt(now);
        entity.setLeaseExpiresAt(expiresAt);
        entity.setAttemptCount(entity.getAttemptCount() + 1);

        entity = leaseRepository.saveAndFlush(entity);
        return Optional.of(toClaim(entity));
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void completeClaim(WorkerClaim claim) {
        if (claim == null || claim.getTaskKey() == null) {
            return;
        }

        Optional<WorkerTaskLeaseEntity> entityOpt = leaseRepository.findWithLockByTaskKey(claim.getTaskKey());
        if (entityOpt.isEmpty()) {
            log.warn("Cannot complete claim: lease record not found for task [{}]", claim.getTaskKey());
            return;
        }

        WorkerTaskLeaseEntity entity = entityOpt.get();

        // FENCING TOKEN CHECK: Reject stale workers
        if (!claim.getFencingToken().equals(entity.getFencingToken())
                || !claim.getClaimToken().equals(entity.getClaimToken())) {
            throw new StaleWorkerClaimException(
                    claim.getTaskKey(),
                    claim.getFencingToken(),
                    entity.getFencingToken()
            );
        }

        entity.setStatus(WorkerTaskStatus.SUCCEEDED);
        entity.setCompletedAt(LocalDateTime.now());
        entity.setClaimToken(null);
        entity.setOwnerInstanceId(null);
        entity.setLastErrorCategory(null);
        entity.setLastErrorMessage(null);

        leaseRepository.saveAndFlush(entity);
        log.debug("Successfully completed worker claim for task [{}]", claim.getTaskKey());
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void failClaim(WorkerClaim claim, Throwable error, boolean isTransient) {
        if (claim == null || claim.getTaskKey() == null) {
            return;
        }

        Optional<WorkerTaskLeaseEntity> entityOpt = leaseRepository.findWithLockByTaskKey(claim.getTaskKey());
        if (entityOpt.isEmpty()) {
            return;
        }

        WorkerTaskLeaseEntity entity = entityOpt.get();

        // Ignore failure update if worker has already been superseded by a higher fencing token
        if (!claim.getFencingToken().equals(entity.getFencingToken())) {
            log.warn("Ignoring failure report from stale worker on task [{}]: attempted token {} != current {}",
                    claim.getTaskKey(), claim.getFencingToken(), entity.getFencingToken());
            return;
        }

        String errorMsg = error != null ? error.getMessage() : "Unknown execution failure";
        if (errorMsg != null && errorMsg.length() > 950) {
            errorMsg = errorMsg.substring(0, 950) + "...";
        }

        int attempts = entity.getAttemptCount() != null ? entity.getAttemptCount() : 1;
        int max = entity.getMaxAttempts() != null ? entity.getMaxAttempts() : properties.getMaxRetryAttempts();

        if (isTransient && attempts < max) {
            long baseDelay = properties.getInitialBackoffSeconds() * (1L << Math.min(attempts - 1, 6));
            long jitter = ThreadLocalRandom.current().nextLong(1, 4);
            long delay = Math.min(properties.getMaxBackoffSeconds(), baseDelay + jitter);

            entity.setStatus(WorkerTaskStatus.RETRY_WAIT);
            entity.setNextRetryAt(LocalDateTime.now().plusSeconds(delay));
            entity.setLastErrorCategory("TRANSIENT_FAILURE");
            entity.setLastErrorMessage(errorMsg);
            entity.setClaimToken(null);
            entity.setOwnerInstanceId(null);

            log.info("Task [{}] marked for retry in {} seconds (attempt {}/{})",
                    claim.getTaskKey(), delay, attempts, max);
        } else {
            entity.setStatus(WorkerTaskStatus.DEAD_LETTER);
            entity.setLastErrorCategory(isTransient ? "MAX_ATTEMPTS_EXCEEDED" : "PERMANENT_BUSINESS_ERROR");
            entity.setLastErrorMessage(errorMsg);
            entity.setClaimToken(null);
            entity.setOwnerInstanceId(null);

            log.error("Task [{}] moved to DEAD_LETTER: {}", claim.getTaskKey(), errorMsg);
        }

        leaseRepository.saveAndFlush(entity);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void releaseClaim(WorkerClaim claim) {
        if (claim == null || claim.getTaskKey() == null) {
            return;
        }

        Optional<WorkerTaskLeaseEntity> entityOpt = leaseRepository.findWithLockByTaskKey(claim.getTaskKey());
        if (entityOpt.isEmpty()) {
            return;
        }

        WorkerTaskLeaseEntity entity = entityOpt.get();
        if (claim.getFencingToken().equals(entity.getFencingToken())) {
            entity.setStatus(WorkerTaskStatus.READY);
            entity.setClaimToken(null);
            entity.setOwnerInstanceId(null);
            leaseRepository.saveAndFlush(entity);
            log.debug("Released task claim [{}] back to READY", claim.getTaskKey());
        }
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int recoverExpiredLeases() {
        LocalDateTime now = LocalDateTime.now();
        List<WorkerTaskLeaseEntity> expired = leaseRepository.findByStatusAndLeaseExpiresAtBefore(
                WorkerTaskStatus.CLAIMED, now
        );

        int count = 0;
        for (WorkerTaskLeaseEntity entity : expired) {
            long newFencingToken = (entity.getFencingToken() != null ? entity.getFencingToken() : 1L) + 1;
            entity.setFencingToken(newFencingToken);
            entity.setClaimToken(null);
            entity.setOwnerInstanceId(null);

            int attempts = entity.getAttemptCount() != null ? entity.getAttemptCount() : 1;
            int max = entity.getMaxAttempts() != null ? entity.getMaxAttempts() : properties.getMaxRetryAttempts();

            if (attempts >= max) {
                entity.setStatus(WorkerTaskStatus.DEAD_LETTER);
                entity.setLastErrorCategory("LEASE_EXPIRED_MAX_ATTEMPTS");
                entity.setLastErrorMessage("Worker lease expired and retry limits exhausted");
            } else {
                entity.setStatus(WorkerTaskStatus.RETRY_WAIT);
                entity.setNextRetryAt(now.plusSeconds(properties.getInitialBackoffSeconds()));
                entity.setLastErrorCategory("ABANDONED_LEASE_RECOVERED");
                entity.setLastErrorMessage("Worker lease expired; reclaimed by coordinator");
            }

            leaseRepository.saveAndFlush(entity);
            count++;
            totalRecoveredLeases.incrementAndGet();
        }

        if (count > 0) {
            log.info("WorkerLeaseCoordinator: recovered {} expired worker leases", count);
        }
        return count;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isClaimValid(WorkerClaim claim) {
        if (claim == null || claim.getTaskKey() == null) {
            return false;
        }
        Optional<WorkerTaskLeaseEntity> entityOpt = leaseRepository.findByTaskKey(claim.getTaskKey());
        if (entityOpt.isEmpty()) {
            return false;
        }
        WorkerTaskLeaseEntity entity = entityOpt.get();
        return entity.getStatus() == WorkerTaskStatus.CLAIMED
                && claim.getFencingToken().equals(entity.getFencingToken())
                && claim.getClaimToken().equals(entity.getClaimToken())
                && entity.getLeaseExpiresAt() != null
                && entity.getLeaseExpiresAt().isAfter(LocalDateTime.now());
    }

    @Override
    @Transactional(readOnly = true)
    public WorkerLeaseMetricsDto getMetrics() {
        long ready = leaseRepository.countByStatus(WorkerTaskStatus.READY);
        long claimed = leaseRepository.countByStatus(WorkerTaskStatus.CLAIMED);
        long succeeded = leaseRepository.countByStatus(WorkerTaskStatus.SUCCEEDED);
        long retryWait = leaseRepository.countByStatus(WorkerTaskStatus.RETRY_WAIT);
        long deadLetter = leaseRepository.countByStatus(WorkerTaskStatus.DEAD_LETTER);
        long suspended = leaseRepository.countByStatus(WorkerTaskStatus.SUSPENDED);

        return WorkerLeaseMetricsDto.builder()
                .readyCount(ready)
                .claimedCount(claimed)
                .succeededCount(succeeded)
                .retryWaitCount(retryWait)
                .deadLetterCount(deadLetter)
                .suspendedCount(suspended)
                .totalRecoveredLeases(totalRecoveredLeases.get())
                .activeInstanceId(properties.getInstanceId())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<WorkerTaskLeaseEntity> getLeases(WorkerTaskStatus status, WorkerType workerType, Pageable pageable) {
        if (status != null) {
            return leaseRepository.findByStatusOrderByUpdatedAtDesc(status, pageable);
        }
        if (workerType != null) {
            return leaseRepository.findByWorkerTypeOrderByUpdatedAtDesc(workerType, pageable);
        }
        return leaseRepository.findAll(pageable);
    }

    private WorkerClaim toClaim(WorkerTaskLeaseEntity entity) {
        return WorkerClaim.builder()
                .leaseId(entity.getId())
                .taskKey(entity.getTaskKey())
                .claimToken(entity.getClaimToken())
                .fencingToken(entity.getFencingToken())
                .ownerInstanceId(entity.getOwnerInstanceId())
                .leaseExpiresAt(entity.getLeaseExpiresAt())
                .build();
    }
}

