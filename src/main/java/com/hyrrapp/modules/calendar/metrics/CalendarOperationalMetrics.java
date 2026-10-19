package com.hyrrapp.modules.calendar.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Component
@Slf4j
public class CalendarOperationalMetrics {

    private final MeterRegistry registry;

    private final Counter eventsCreatedCounter;
    private final Counter schedulingConflictsCounter;
    private final Counter remindersProcessedCounter;
    private final Counter remindersRecoveredCounter;
    private final Counter syncOperationsCounter;
    private final Timer schedulingTimer;

    private final AtomicInteger circuitBreakerGauge = new AtomicInteger(0); // 0 = CLOSED/HEALTHY, 1 = OPEN/DEGRADED
    private final AtomicInteger backupVerificationGauge = new AtomicInteger(1); // 1 = OK, 0 = FAILED

    private final Map<String, Counter> taggedCounters = new ConcurrentHashMap<>();

    public CalendarOperationalMetrics(@Autowired(required = false) MeterRegistry meterRegistry) {
        this.registry = meterRegistry != null ? meterRegistry : new SimpleMeterRegistry();

        this.eventsCreatedCounter = Counter.builder("calendar.events.created.total")
                .description("Total calendar events created")
                .register(this.registry);

        this.schedulingConflictsCounter = Counter.builder("calendar.scheduling.conflicts.total")
                .description("Total calendar scheduling conflicts detected")
                .register(this.registry);

        this.remindersProcessedCounter = Counter.builder("calendar.reminders.processed.total")
                .description("Total calendar reminders processed")
                .register(this.registry);

        this.remindersRecoveredCounter = Counter.builder("calendar.reminders.recovered.total")
                .description("Total stale calendar reminders recovered")
                .register(this.registry);

        this.syncOperationsCounter = Counter.builder("calendar.sync.operations.total")
                .description("Total external calendar synchronization operations")
                .register(this.registry);

        this.schedulingTimer = Timer.builder("calendar.scheduling.duration")
                .description("Duration of calendar scheduling transactions")
                .register(this.registry);

        this.registry.gauge("calendar.circuit_breaker.state", circuitBreakerGauge);
        this.registry.gauge("calendar.dr.backup.status", backupVerificationGauge);
    }

    public void recordEventCreated(String eventType) {
        eventsCreatedCounter.increment();
        String key = "events.created." + (eventType != null ? eventType : "DEFAULT");
        taggedCounters.computeIfAbsent(key, k ->
                Counter.builder("calendar.events.created")
                        .tag("type", eventType != null ? eventType : "DEFAULT")
                        .register(registry)
        ).increment();
    }

    public void recordSchedulingConflict(String conflictType) {
        schedulingConflictsCounter.increment();
        String key = "conflict." + (conflictType != null ? conflictType : "OVERLAP");
        taggedCounters.computeIfAbsent(key, k ->
                Counter.builder("calendar.scheduling.conflicts")
                        .tag("type", conflictType != null ? conflictType : "OVERLAP")
                        .register(registry)
        ).increment();
    }

    public void recordReminderProcessed(String status) {
        remindersProcessedCounter.increment();
    }

    public void recordReminderRecovered(int count) {
        remindersRecoveredCounter.increment(count);
    }

    public void recordSyncOperation(String provider, String outcome) {
        syncOperationsCounter.increment();
        String key = "sync." + provider + "." + outcome;
        taggedCounters.computeIfAbsent(key, k ->
                Counter.builder("calendar.sync.operations")
                        .tag("provider", provider != null ? provider : "UNKNOWN")
                        .tag("outcome", outcome != null ? outcome : "UNKNOWN")
                        .register(registry)
        ).increment();
    }

    public void recordSchedulingDuration(Duration duration) {
        if (duration != null) {
            schedulingTimer.record(duration);
        }
    }

    public void setCircuitBreakerState(boolean isOpen) {
        circuitBreakerGauge.set(isOpen ? 1 : 0);
    }

    public void setBackupVerificationStatus(boolean isSuccess) {
        backupVerificationGauge.set(isSuccess ? 1 : 0);
    }

    public int getCircuitBreakerState() {
        return circuitBreakerGauge.get();
    }

    public int getBackupVerificationStatus() {
        return backupVerificationGauge.get();
    }

    public MeterRegistry getRegistry() {
        return registry;
    }
}
