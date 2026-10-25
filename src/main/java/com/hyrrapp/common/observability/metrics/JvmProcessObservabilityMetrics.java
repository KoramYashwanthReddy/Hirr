package com.hyrrapp.common.observability.metrics;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.jvm.JvmGcMetrics;
import io.micrometer.core.instrument.binder.jvm.JvmMemoryMetrics;
import io.micrometer.core.instrument.binder.jvm.JvmThreadMetrics;
import io.micrometer.core.instrument.binder.system.ProcessorMetrics;
import io.micrometer.core.instrument.binder.system.UptimeMetrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.OperatingSystemMXBean;
import java.lang.management.ThreadMXBean;

/**
 * Enterprise JVM and Process Observability Metrics (Module 24).
 * Ensures memory, garbage collection, thread pools, and CPU saturation
 * are observable without high overhead or diagnostic bottlenecks.
 */
@Component
@Slf4j
public class JvmProcessObservabilityMetrics {

    public static final String METRIC_JVM_HEAP_USED_PERCENT = "hyrrapp.jvm.heap.used.percent";
    public static final String METRIC_JVM_LIVE_THREADS = "hyrrapp.jvm.threads.live.count";
    public static final String METRIC_SYSTEM_LOAD_AVERAGE = "hyrrapp.system.load.average";

    private final MeterRegistry meterRegistry;
    private final MemoryMXBean memoryMXBean = ManagementFactory.getMemoryMXBean();
    private final ThreadMXBean threadMXBean = ManagementFactory.getThreadMXBean();
    private final OperatingSystemMXBean osMXBean = ManagementFactory.getOperatingSystemMXBean();

    public JvmProcessObservabilityMetrics() {
        this(new SimpleMeterRegistry());
    }

    public JvmProcessObservabilityMetrics(@Autowired(required = false) MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry != null ? meterRegistry : new SimpleMeterRegistry();
        registerStandardBinders();
        registerOperationalGauges();
    }

    public MeterRegistry getMeterRegistry() {
        return this.meterRegistry;
    }

    private void registerStandardBinders() {
        try {
            new JvmMemoryMetrics().bindTo(this.meterRegistry);
            new JvmGcMetrics().bindTo(this.meterRegistry);
            new JvmThreadMetrics().bindTo(this.meterRegistry);
            new ProcessorMetrics().bindTo(this.meterRegistry);
            new UptimeMetrics().bindTo(this.meterRegistry);
        } catch (Exception ex) {
            log.debug("Standard Micrometer JVM binders already initialized or skipped: {}", ex.getMessage());
        }
    }

    private void registerOperationalGauges() {
        try {
            Gauge.builder(METRIC_JVM_HEAP_USED_PERCENT, this, JvmProcessObservabilityMetrics::getHeapUsedPercent)
                    .description("Percentage of maximum JVM heap memory currently allocated")
                    .baseUnit("percent")
                    .register(this.meterRegistry);

            Gauge.builder(METRIC_JVM_LIVE_THREADS, this, JvmProcessObservabilityMetrics::getLiveThreadCount)
                    .description("Current number of active live threads in the JVM")
                    .register(this.meterRegistry);

            Gauge.builder(METRIC_SYSTEM_LOAD_AVERAGE, this, JvmProcessObservabilityMetrics::getSystemLoadAverage)
                    .description("System load average for the last minute (-1 if unavailable)")
                    .register(this.meterRegistry);
        } catch (Exception ex) {
            log.debug("Failed to register operational JVM gauges: {}", ex.getMessage());
        }
    }

    public double getHeapUsedPercent() {
        try {
            long used = memoryMXBean.getHeapMemoryUsage().getUsed();
            long max = memoryMXBean.getHeapMemoryUsage().getMax();
            if (max <= 0) {
                max = memoryMXBean.getHeapMemoryUsage().getCommitted();
            }
            if (max > 0) {
                return ((double) used / (double) max) * 100.0;
            }
        } catch (Exception ignored) {
        }
        return 0.0;
    }

    public double getLiveThreadCount() {
        try {
            return threadMXBean.getThreadCount();
        } catch (Exception ignored) {
            return 0.0;
        }
    }

    public double getSystemLoadAverage() {
        try {
            return osMXBean.getSystemLoadAverage();
        } catch (Exception ignored) {
            return -1.0;
        }
    }

    public long getUptimeSeconds() {
        try {
            return ManagementFactory.getRuntimeMXBean().getUptime() / 1000L;
        } catch (Exception ignored) {
            return 0L;
        }
    }
}
