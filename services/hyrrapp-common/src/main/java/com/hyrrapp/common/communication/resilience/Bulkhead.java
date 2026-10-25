package com.hyrrapp.common.communication.resilience;

import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * Semaphore-based concurrency bulkhead isolating downstream dependencies (Module 06).
 * Prevents a slow internal dependency from exhausting thread pools and gateway resources.
 */
@Slf4j
public class Bulkhead {

    public static final int DEFAULT_MAX_CONCURRENT_CALLS = 25;
    public static final Duration DEFAULT_MAX_WAIT_DURATION = Duration.ofMillis(250);

    private final String targetService;
    private final int maxConcurrentCalls;
    private final Duration maxWaitDuration;
    private final Semaphore semaphore;

    private final AtomicLong acceptedCalls = new AtomicLong(0L);
    private final AtomicLong rejectedCalls = new AtomicLong(0L);

    public Bulkhead(String targetService) {
        this(targetService, DEFAULT_MAX_CONCURRENT_CALLS, DEFAULT_MAX_WAIT_DURATION);
    }

    public Bulkhead(String targetService, int maxConcurrentCalls, Duration maxWaitDuration) {
        this.targetService = targetService != null ? targetService.trim().toLowerCase() : "unknown";
        this.maxConcurrentCalls = Math.max(1, maxConcurrentCalls);
        this.maxWaitDuration = maxWaitDuration != null ? maxWaitDuration : DEFAULT_MAX_WAIT_DURATION;
        this.semaphore = new Semaphore(this.maxConcurrentCalls, true);
    }

    public String getTargetService() {
        return targetService;
    }

    public int getMaxConcurrentCalls() {
        return maxConcurrentCalls;
    }

    public int getAvailablePermits() {
        return semaphore.availablePermits();
    }

    public void acquirePermission() {
        try {
            boolean acquired = semaphore.tryAcquire(maxWaitDuration.toMillis(), TimeUnit.MILLISECONDS);
            if (!acquired) {
                rejectedCalls.incrementAndGet();
                log.warn("Bulkhead permit acquisition timed out after {}ms for service '{}' (active={}/{})",
                        maxWaitDuration.toMillis(), targetService, maxConcurrentCalls - semaphore.availablePermits(), maxConcurrentCalls);
                throw new BulkheadFullException(targetService, maxConcurrentCalls);
            }
            acceptedCalls.incrementAndGet();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            rejectedCalls.incrementAndGet();
            throw new BulkheadFullException(targetService, maxConcurrentCalls);
        }
    }

    public void releasePermission() {
        semaphore.release();
    }

    public <T> T execute(Supplier<T> action) {
        acquirePermission();
        try {
            return action.get();
        } finally {
            releasePermission();
        }
    }

    public long getAcceptedCalls() { return acceptedCalls.get(); }
    public long getRejectedCalls() { return rejectedCalls.get(); }
}
