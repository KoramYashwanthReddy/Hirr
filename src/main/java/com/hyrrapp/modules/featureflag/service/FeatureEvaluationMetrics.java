package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.modules.featureflag.dto.EvaluationOutcome;
import com.hyrrapp.modules.featureflag.dto.EvaluationReasonCode;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Component
public class FeatureEvaluationMetrics {

    private final Optional<MeterRegistry> meterRegistry;

    private final AtomicLong totalEvaluations = new AtomicLong(0);
    private final AtomicLong totalErrors = new AtomicLong(0);
    private final AtomicLong totalDependencyFailures = new AtomicLong(0);
    private final AtomicLong totalDroppedEvents = new AtomicLong(0);
    private final AtomicLong totalLatencyAccumulatedMs = new AtomicLong(0);

    public FeatureEvaluationMetrics(@Autowired(required = false) MeterRegistry meterRegistry) {
        this.meterRegistry = Optional.ofNullable(meterRegistry);
    }

    public void recordEvaluation(String featureKey, String envKey, EvaluationOutcome outcome, EvaluationReasonCode reasonCode, long latencyMs) {
        totalEvaluations.incrementAndGet();
        totalLatencyAccumulatedMs.addAndGet(latencyMs);

        String safeFeature = sanitizeTag(featureKey, "UNKNOWN_FEATURE");
        String safeEnv = sanitizeTag(envKey, "UNKNOWN_ENV");
        String safeOutcome = outcome != null ? outcome.name() : "UNKNOWN";
        String safeReason = reasonCode != null ? reasonCode.name() : "UNKNOWN";

        meterRegistry.ifPresent(registry -> {
            try {
                Counter.builder("feature.evaluations.total")
                        .description("Total number of feature evaluations")
                        .tag("feature", safeFeature)
                        .tag("environment", safeEnv)
                        .tag("outcome", safeOutcome)
                        .tag("reason", safeReason)
                        .register(registry)
                        .increment();

                Timer.builder("feature.evaluation.latency")
                        .description("Feature evaluation execution latency")
                        .tag("feature", safeFeature)
                        .tag("environment", safeEnv)
                        .register(registry)
                        .record(Duration.ofMillis(Math.max(0, latencyMs)));
            } catch (Exception ex) {
                log.trace("Failed to record micrometer evaluation metric: {}", ex.getMessage());
            }
        });
    }

    public void recordError(String featureKey, String envKey, EvaluationReasonCode reasonCode) {
        totalErrors.incrementAndGet();
        String safeFeature = sanitizeTag(featureKey, "UNKNOWN_FEATURE");
        String safeReason = reasonCode != null ? reasonCode.name() : "UNKNOWN";

        meterRegistry.ifPresent(registry -> {
            try {
                Counter.builder("feature.evaluation.errors")
                        .description("Total feature evaluation errors")
                        .tag("feature", safeFeature)
                        .tag("reason", safeReason)
                        .register(registry)
                        .increment();
            } catch (Exception ex) {
                log.trace("Failed to record micrometer error metric: {}", ex.getMessage());
            }
        });
    }

    public void recordDependencyFailure(String featureKey, EvaluationReasonCode reasonCode) {
        totalDependencyFailures.incrementAndGet();
        String safeFeature = sanitizeTag(featureKey, "UNKNOWN_FEATURE");
        String safeReason = reasonCode != null ? reasonCode.name() : "UNKNOWN";

        meterRegistry.ifPresent(registry -> {
            try {
                Counter.builder("feature.dependency.failures")
                        .description("Total evaluations blocked by dependencies")
                        .tag("feature", safeFeature)
                        .tag("reason", safeReason)
                        .register(registry)
                        .increment();
            } catch (Exception ex) {
                log.trace("Failed to record micrometer dependency failure metric: {}", ex.getMessage());
            }
        });
    }

    public void recordQueueDrop() {
        totalDroppedEvents.incrementAndGet();
        meterRegistry.ifPresent(registry -> {
            try {
                Counter.builder("feature.analytics.queue.dropped")
                        .description("Analytics events dropped due to bounded buffer saturation")
                        .register(registry)
                        .increment();
            } catch (Exception ex) {
                log.trace("Failed to record queue drop metric: {}", ex.getMessage());
            }
        });
    }

    public long getTotalEvaluations() {
        return totalEvaluations.get();
    }

    public long getTotalErrors() {
        return totalErrors.get();
    }

    public long getTotalDependencyFailures() {
        return totalDependencyFailures.get();
    }

    public long getTotalDroppedEvents() {
        return totalDroppedEvents.get();
    }

    public double getAverageLatencyMs() {
        long count = totalEvaluations.get();
        return count > 0 ? (double) totalLatencyAccumulatedMs.get() / count : 0.0;
    }

    public boolean isMeterRegistryAvailable() {
        return meterRegistry.isPresent();
    }

    private String sanitizeTag(String value, String fallback) {
        if (value == null || value.isBlank()) return fallback;
        // Bounded length and alphanumeric characters with underscores to prevent metric label cardinality explosion
        String trimmed = value.trim().toUpperCase();
        if (trimmed.length() > 64) {
            trimmed = trimmed.substring(0, 64);
        }
        return trimmed.replaceAll("[^A-Z0-9_-]", "_");
    }
}
