package com.hyrrapp.modules.integration.resilience;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.Semaphore;
import java.util.function.Supplier;

/**
 * Bulkhead service providing concurrency isolation across external providers.
 * Bounds concurrent threads executing outbound calls to prevent slow upstream systems
 * from exhausting application thread pools.
 */
@Slf4j
@Component
public class IntegrationBulkheadService {

    private final ConcurrentMap<String, Semaphore> semaphores = new ConcurrentHashMap<>();
    private final int defaultMaxConcurrentCalls;

    public IntegrationBulkheadService(
            @Value("${hyrrapp.integration.bulkhead.max-concurrent-calls:10}") int defaultMaxConcurrentCalls) {
        this.defaultMaxConcurrentCalls = defaultMaxConcurrentCalls;
    }

    /**
     * Executes an action within a concurrency-isolated bulkhead.
     */
    public <T> T execute(String key, Supplier<T> action) {
        Semaphore semaphore = getSemaphore(key);
        boolean acquired = semaphore.tryAcquire();
        if (!acquired) {
            log.warn("Bulkhead rejected request for '{}': concurrency limit of {} reached.", key, defaultMaxConcurrentCalls);
            throw new BulkheadFullException(key, defaultMaxConcurrentCalls);
        }

        try {
            return action.get();
        } finally {
            semaphore.release();
        }
    }

    /**
     * Tries to acquire a permit for the specified key.
     */
    public boolean tryAcquire(String key) {
        return getSemaphore(key).tryAcquire();
    }

    /**
     * Releases a permit for the specified key.
     */
    public void release(String key) {
        getSemaphore(key).release();
    }

    /**
     * Returns currently available permits for a key.
     */
    public int getAvailablePermits(String key) {
        return getSemaphore(key).availablePermits();
    }

    public int getMaxConcurrency() {
        return defaultMaxConcurrentCalls;
    }

    private Semaphore getSemaphore(String key) {
        return semaphores.computeIfAbsent(key, k -> new Semaphore(defaultMaxConcurrentCalls, true));
    }
}
