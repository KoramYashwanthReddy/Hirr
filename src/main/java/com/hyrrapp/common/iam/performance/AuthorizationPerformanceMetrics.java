package com.hyrrapp.common.iam.performance;

import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementDecision;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class AuthorizationPerformanceMetrics {
    private static final String TIMER = "hirrapp.authz.decision.duration";
    private final MeterRegistry registry;
    private final AtomicInteger active = new AtomicInteger();

    public AuthorizationPerformanceMetrics(MeterRegistry registry) {
        this.registry = registry;
        Gauge.builder("hirrapp.authz.decision.active", active, AtomicInteger::get)
                .description("Authorization evaluations currently executing on this instance")
                .register(registry);
    }

    public void begin() {
        active.incrementAndGet();
    }

    public void finish(long startedNanos, EnforcementDecision decision, boolean failed) {
        try {
            String outcome = failed ? "ERROR" : decision == null ? "UNKNOWN" : decision.outcome().name();
            Timer.builder(TIMER)
                    .description("Canonical policy decision latency on this instance")
                    .tag("outcome", outcome)
                    .publishPercentiles(0.5, 0.95, 0.99)
                    .register(registry)
                    .record(Duration.ofNanos(Math.max(0, System.nanoTime() - startedNanos)));
        } finally {
            active.decrementAndGet();
        }
    }

    public Snapshot snapshot() {
        long count = 0;
        long errors = 0;
        double totalNanos = 0;
        for (Timer timer : registry.find(TIMER).timers()) {
            count += timer.count();
            totalNanos += timer.totalTime(TimeUnit.NANOSECONDS);
            if ("ERROR".equals(timer.getId().getTag("outcome"))) errors += timer.count();
        }
        // Percentile values are per outcome series. A combined percentile cannot be reconstructed
        // from separate Micrometer summaries, so expose each outcome separately.
        var outcomes = registry.find(TIMER).timers().stream().map(timer -> {
            var values = timer.takeSnapshot().percentileValues();
            double p50 = 0, p95 = 0, p99 = 0;
            for (var value : values) {
                if (value.percentile() == 0.5) p50 = value.value(TimeUnit.MILLISECONDS);
                if (value.percentile() == 0.95) p95 = value.value(TimeUnit.MILLISECONDS);
                if (value.percentile() == 0.99) p99 = value.value(TimeUnit.MILLISECONDS);
            }
            return new OutcomeLatency(timer.getId().getTag("outcome"), timer.count(),
                    timer.mean(TimeUnit.MILLISECONDS), p50, p95, p99);
        }).toList();
        return new Snapshot(Instant.now(), "CURRENT_INSTANCE_SINCE_START", count, errors,
                active.get(), count == 0 ? 0 : totalNanos / count / 1_000_000.0, outcomes);
    }

    public record OutcomeLatency(String outcome, long count, double meanMs,
                                 double p50Ms, double p95Ms, double p99Ms) {}
    public record Snapshot(Instant capturedAt, String scope, long decisions, long errors,
                           int activeEvaluations, double meanMs, java.util.List<OutcomeLatency> outcomes) {}
}
