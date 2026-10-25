package com.hyrrapp.common.observability.health;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.ThreadMXBean;

/**
 * Enterprise Process Liveness Probe (Module 24).
 *
 * CRITICAL ARCHITECTURAL GUARANTEE:
 * Determines solely if the JVM process itself is healthy and progressing.
 * MUST NEVER FAIL due to transient external dependency outages (PostgreSQL, Kafka,
 * Redis, SMTP, or downstream microservices). Failing this probe triggers an orchestrator
 * container restart, which worsens cascading failures if dependencies are down.
 */
@Component("livenessProbe")
@Slf4j
public class HyrrAppLivenessProbeIndicator implements HealthIndicator {

    private final MemoryMXBean memoryMXBean = ManagementFactory.getMemoryMXBean();
    private final ThreadMXBean threadMXBean = ManagementFactory.getThreadMXBean();

    // Thresholds: Only report DOWN if JVM has genuinely exhausted resources or deadlocked
    private static final double CRITICAL_HEAP_EXHAUSTION_THRESHOLD = 98.0;

    @Override
    public Health health() {
        Health.Builder builder = Health.up()
                .withDetail("probe", "KUBERNETES_LIVENESS")
                .withDetail("dependencyDecoupled", true);

        try {
            // 1. Check for JVM thread deadlocks
            long[] deadlockedThreads = threadMXBean.findDeadlockedThreads();
            if (deadlockedThreads != null && deadlockedThreads.length > 0) {
                log.error("CRITICAL: JVM Thread deadlock detected! Deadlocked threads: {}", deadlockedThreads.length);
                return Health.down()
                        .withDetail("error", "JVM_THREAD_DEADLOCK_DETECTED")
                        .withDetail("deadlockedThreadCount", deadlockedThreads.length)
                        .build();
            }

            // 2. Check for catastrophic heap exhaustion (>98% persistently used)
            long used = memoryMXBean.getHeapMemoryUsage().getUsed();
            long max = memoryMXBean.getHeapMemoryUsage().getMax();
            if (max > 0) {
                double usedPercent = ((double) used / (double) max) * 100.0;
                builder.withDetail("heapUsedPercent", Math.round(usedPercent * 10.0) / 10.0);
                if (usedPercent >= CRITICAL_HEAP_EXHAUSTION_THRESHOLD) {
                    log.error("CRITICAL: Catastrophic JVM Heap exhaustion: {}% used", usedPercent);
                    return Health.down()
                            .withDetail("error", "JVM_HEAP_EXHAUSTION")
                            .withDetail("heapUsedPercent", usedPercent)
                            .build();
                }
            }

            builder.withDetail("liveThreads", threadMXBean.getThreadCount());
            builder.withDetail("processUptimeSeconds", ManagementFactory.getRuntimeMXBean().getUptime() / 1000L);
            return builder.build();
        } catch (Exception ex) {
            log.warn("Liveness probe health calculation encountered unexpected error: {}", ex.getMessage());
            // Fail-safe: A probe monitoring error should not kill the running process
            return Health.up().withDetail("warning", ex.getMessage()).build();
        }
    }
}
