package com.hyrrapp.search.reconciliation;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * Structured metrics collector for HUSP reconciliation and recovery runs.
 */
@Component
public class ReconciliationMetrics {

    private final MeterRegistry meterRegistry;

    public ReconciliationMetrics(ObjectProvider<MeterRegistry> meterRegistryProvider) {
        this.meterRegistry = meterRegistryProvider.getIfAvailable();
    }

    public void recordRunStarted(String domain, boolean dryRun) {
        increment("husp.search.reconciliation.runs.started", "domain", domain, "dryRun", String.valueOf(dryRun));
    }

    public void recordRunCompleted(String domain, String status) {
        increment("husp.search.reconciliation.runs.completed", "domain", domain, "status", status);
    }

    public void recordDiscrepancy(String domain, DiscrepancyType type) {
        increment("husp.search.reconciliation.discrepancies", "domain", domain, "type", type.name());
    }

    public void recordRepair(String domain, ReconciliationAction action) {
        increment("husp.search.reconciliation.repairs", "domain", domain, "action", action.name());
    }

    public void recordDuration(String domain, long durationNanos) {
        if (meterRegistry != null) {
            Timer.builder("husp.search.reconciliation.duration")
                    .tag("domain", domain != null ? domain : "all")
                    .register(meterRegistry)
                    .record(durationNanos, TimeUnit.NANOSECONDS);
        }
    }

    private void increment(String name, String... tags) {
        if (meterRegistry != null) {
            Counter.builder(name)
                    .tags(tags)
                    .register(meterRegistry)
                    .increment();
        }
    }
}

