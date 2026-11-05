package com.hyrrapp.search.validation;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * Structured metrics collector for HUSP search data validation runs and findings.
 */
@Component
public class ValidationMetrics {

    private final MeterRegistry meterRegistry;

    public ValidationMetrics(ObjectProvider<MeterRegistry> meterRegistryProvider) {
        this.meterRegistry = meterRegistryProvider.getIfAvailable();
    }

    public void recordRunStarted(String domain) {
        increment("husp.search.validation.runs.started", "domain", domain != null ? domain : "all");
    }

    public void recordRunCompleted(String domain, String status) {
        increment("husp.search.validation.runs.completed", "domain", domain != null ? domain : "all", "status", status);
    }

    public void recordRecordEvaluated(String domain, String outcome) {
        increment("husp.search.validation.records.evaluated", "domain", domain, "outcome", outcome);
    }

    public void recordFinding(String domain, ValidationSeverity severity, ValidationCategory category) {
        increment("husp.search.validation.findings",
                "domain", domain,
                "severity", severity.name(),
                "category", category.name());
    }

    public void recordDuration(String domain, long durationNanos) {
        if (meterRegistry != null) {
            Timer.builder("husp.search.validation.duration")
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

