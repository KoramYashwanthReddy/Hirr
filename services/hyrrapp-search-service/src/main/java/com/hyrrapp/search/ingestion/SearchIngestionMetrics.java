package com.hyrrapp.search.ingestion;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * Structured metrics and telemetry collector for HUSP search ingestion workers.
 */
@Component
public class SearchIngestionMetrics {

    private final MeterRegistry meterRegistry;

    public SearchIngestionMetrics(ObjectProvider<MeterRegistry> meterRegistryProvider) {
        this.meterRegistry = meterRegistryProvider.getIfAvailable();
    }

    public void recordReceived(String domain) {
        increment("husp.search.ingestion.received", "domain", domain);
    }

    public void recordIndexed(String domain) {
        increment("husp.search.ingestion.indexed", "domain", domain);
    }

    public void recordDeleted(String domain) {
        increment("husp.search.ingestion.deleted", "domain", domain);
    }

    public void recordSkipped(String domain, String reason) {
        increment("husp.search.ingestion.skipped", "domain", domain, "reason", reason);
    }

    public void recordFailure(String domain, String category) {
        increment("husp.search.ingestion.failed", "domain", domain, "category", category);
    }

    public void recordDltQuarantine(String domain) {
        increment("husp.search.ingestion.dlt", "domain", domain);
    }

    public void recordDuration(String domain, long durationNanos) {
        if (meterRegistry != null) {
            Timer.builder("husp.search.ingestion.duration")
                    .tag("domain", domain != null ? domain : "unknown")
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

