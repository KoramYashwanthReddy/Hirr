package com.hyrrapp.modules.billing.scheduler;

import com.hyrrapp.config.redis.LockService;
import com.hyrrapp.config.redis.RedisLockService;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * Distributed Background Job Coordinator for HirrApp Billing subsystem.
 *
 * Guarantees:
 * - Multi-instance safe execution preventing concurrent duplicate job runs across cluster nodes.
 * - Leverages RedisLockService when Redis is enabled, with automatic lease expiry (TTL) for crash recovery.
 * - Enforces node-level reentrancy fencing via JVM atomic state to avoid overlapping executions on the same instance.
 * - Transparent operational metrics: track execution counts, duration, last run timestamps, and failure summaries.
 */
@Component
@Slf4j
public class BillingDistributedJobCoordinator {

    private final ObjectProvider<LockService> lockServiceProvider;
    private final ConcurrentHashMap<String, AtomicBoolean> localExecutingJobs = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, JobExecutionTelemetry> jobTelemetry = new ConcurrentHashMap<>();

    private static final String LOCK_DOMAIN = "billing_job";

    public BillingDistributedJobCoordinator(ObjectProvider<LockService> lockServiceProvider) {
        this.lockServiceProvider = lockServiceProvider;
    }

    /**
     * Executes a runnable task under distributed lock protection.
     *
     * @param jobName Human-readable identifier for the job (e.g. "subscription-renewal-job")
     * @param ttlSeconds Lock expiry in seconds
     * @param task Job logic to execute
     * @return true if job executed; false if skipped due to concurrency lock
     */
    public boolean executeWithLock(String jobName, long ttlSeconds, Runnable task) {
        return executeWithLock(jobName, ttlSeconds, () -> {
            task.run();
            return Boolean.TRUE;
        }).orElse(false);
    }

    /**
     * Executes a supplier task under distributed lock protection, returning the result if executed.
     */
    public <T> Optional<T> executeWithLock(String jobName, long ttlSeconds, Supplier<T> task) {
        if (jobName == null || jobName.isBlank()) {
            throw new IllegalArgumentException("jobName cannot be null or blank");
        }

        AtomicBoolean isRunningLocally = localExecutingJobs.computeIfAbsent(jobName, k -> new AtomicBoolean(false));
        if (!isRunningLocally.compareAndSet(false, true)) {
            log.info("Job [{}] is already executing on this instance. Suppressing concurrent run.", jobName);
            return Optional.empty();
        }

        JobExecutionTelemetry telemetry = jobTelemetry.computeIfAbsent(jobName, JobExecutionTelemetry::new);
        LockService lockService = lockServiceProvider.getIfAvailable();
        RedisLockService.LockHandle lockHandle = null;

        try {
            if (lockService != null) {
                lockHandle = lockService.acquireLock(LOCK_DOMAIN, jobName, ttlSeconds);
                if (lockHandle == null) {
                    log.info("Job [{}] could not acquire distributed lock (already held by another instance). Skipping execution.", jobName);
                    return Optional.empty();
                }
            }

            long startTime = System.currentTimeMillis();
            telemetry.recordStart();

            try {
                T result = task.get();
                long duration = System.currentTimeMillis() - startTime;
                telemetry.recordSuccess(duration);
                log.info("Job [{}] completed successfully in {} ms", jobName, duration);
                return Optional.ofNullable(result);
            } catch (Exception ex) {
                long duration = System.currentTimeMillis() - startTime;
                telemetry.recordFailure(duration, ex.getMessage());
                log.error("Job [{}] failed after {} ms: {}", jobName, duration, ex.getMessage(), ex);
                throw ex;
            }
        } finally {
            if (lockHandle != null) {
                try {
                    lockHandle.close();
                } catch (Exception ex) {
                    log.warn("Failed to release lock for job [{}]: {}", jobName, ex.getMessage());
                }
            }
            isRunningLocally.set(false);
        }
    }

    /**
     * Returns a snapshot of execution telemetry for all coordinated billing background jobs.
     */
    public Map<String, Map<String, Object>> getJobExecutionStats() {
        Map<String, Map<String, Object>> stats = new LinkedHashMap<>();
        jobTelemetry.forEach((jobName, telem) -> {
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("jobName", jobName);
            details.put("totalRuns", telem.totalRuns.get());
            details.put("successRuns", telem.successRuns.get());
            details.put("failedRuns", telem.failedRuns.get());
            details.put("lastRunAt", telem.lastRunAt != null ? telem.lastRunAt.toString() : null);
            details.put("lastDurationMs", telem.lastDurationMs.get());
            details.put("lastError", telem.lastError);
            stats.put(jobName, details);
        });
        return stats;
    }

    @Getter
    public static class JobExecutionTelemetry {
        private final String jobName;
        private final AtomicLong totalRuns = new AtomicLong(0);
        private final AtomicLong successRuns = new AtomicLong(0);
        private final AtomicLong failedRuns = new AtomicLong(0);
        private final AtomicLong lastDurationMs = new AtomicLong(0);
        private volatile LocalDateTime lastRunAt;
        private volatile String lastError;

        public JobExecutionTelemetry(String jobName) {
            this.jobName = jobName;
        }

        public void recordStart() {
            totalRuns.incrementAndGet();
            lastRunAt = LocalDateTime.now();
        }

        public void recordSuccess(long duration) {
            successRuns.incrementAndGet();
            lastDurationMs.set(duration);
            lastError = null;
        }

        public void recordFailure(long duration, String error) {
            failedRuns.incrementAndGet();
            lastDurationMs.set(duration);
            lastError = error;
        }
    }
}

