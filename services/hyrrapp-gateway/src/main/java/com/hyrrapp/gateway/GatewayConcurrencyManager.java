package com.hyrrapp.gateway;

import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Manages bounded outbound concurrency across the gateway and per downstream target service.
 * Prevents slow downstream services from exhausting gateway threads and connection pools.
 */
@Slf4j
@Component
public class GatewayConcurrencyManager {

    private final GatewayProperties properties;
    private final MeterRegistry meterRegistry;

    private final Semaphore totalSemaphore;
    private final ConcurrentMap<String, Semaphore> targetSemaphores = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, AtomicInteger> activeCounts = new ConcurrentHashMap<>();

    @Autowired
    public GatewayConcurrencyManager(GatewayProperties properties, @Autowired(required = false) MeterRegistry meterRegistry) {
        this.properties = properties;
        this.meterRegistry = meterRegistry;
        int maxTotal = properties.getConcurrency().getMaxTotalConcurrentRequests();
        this.totalSemaphore = new Semaphore(maxTotal > 0 ? maxTotal : 200, true);
    }

    public Permit acquirePermit(String target) throws GatewayCapacityExhaustedException {
        String safeTarget = (target != null && !target.isBlank()) ? target.toLowerCase() : "default";
        int acquisitionTimeoutMs = properties.getConcurrency().getAcquisitionTimeoutMs();

        boolean totalAcquired = false;
        try {
            totalAcquired = totalSemaphore.tryAcquire(acquisitionTimeoutMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GatewayCapacityExhaustedException("Interrupted while waiting for gateway concurrency permit");
        }

        if (!totalAcquired) {
            if (meterRegistry != null) {
                meterRegistry.counter("hyrrapp.gateway.concurrency.exhausted.total", "scope", "total", "target", safeTarget).increment();
            }
            throw new GatewayCapacityExhaustedException("Total gateway concurrency limit reached (" + properties.getConcurrency().getMaxTotalConcurrentRequests() + ")");
        }

        Semaphore targetSemaphore = targetSemaphores.computeIfAbsent(
                safeTarget,
                t -> new Semaphore(properties.getConcurrency().getMaxConcurrentRequestsPerTarget(), true)
        );

        boolean targetAcquired = false;
        try {
            targetAcquired = targetSemaphore.tryAcquire(acquisitionTimeoutMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            totalSemaphore.release();
            Thread.currentThread().interrupt();
            throw new GatewayCapacityExhaustedException("Interrupted while waiting for target concurrency permit: " + safeTarget);
        }

        if (!targetAcquired) {
            totalSemaphore.release();
            if (meterRegistry != null) {
                meterRegistry.counter("hyrrapp.gateway.concurrency.exhausted.total", "scope", "target", "target", safeTarget).increment();
            }
            throw new GatewayCapacityExhaustedException("Downstream concurrency limit reached for target: " + safeTarget + " (" + properties.getConcurrency().getMaxConcurrentRequestsPerTarget() + ")");
        }

        activeCounts.computeIfAbsent(safeTarget, t -> new AtomicInteger(0)).incrementAndGet();

        return new Permit(safeTarget, totalSemaphore, targetSemaphore, activeCounts.get(safeTarget));
    }

    public int getActiveCount(String target) {
        AtomicInteger count = activeCounts.get(target != null ? target.toLowerCase() : "default");
        return count != null ? count.get() : 0;
    }

    public static class Permit implements AutoCloseable {
        private final String target;
        private final Semaphore totalSemaphore;
        private final Semaphore targetSemaphore;
        private final AtomicInteger activeCount;
        private boolean released = false;

        Permit(String target, Semaphore totalSemaphore, Semaphore targetSemaphore, AtomicInteger activeCount) {
            this.target = target;
            this.totalSemaphore = totalSemaphore;
            this.targetSemaphore = targetSemaphore;
            this.activeCount = activeCount;
        }

        @Override
        public void close() {
            if (!released) {
                released = true;
                if (activeCount != null) {
                    activeCount.decrementAndGet();
                }
                targetSemaphore.release();
                totalSemaphore.release();
            }
        }
    }
}
