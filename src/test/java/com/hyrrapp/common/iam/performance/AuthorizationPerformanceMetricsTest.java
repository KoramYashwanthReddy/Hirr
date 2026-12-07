package com.hyrrapp.common.iam.performance;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthorizationPerformanceMetricsTest {
    @Test
    void recordsObservedEvaluationsAndClearsActiveGaugeAfterFailures() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        AuthorizationPerformanceMetrics metrics = new AuthorizationPerformanceMetrics(registry);
        assertEquals(0, metrics.snapshot().decisions());
        metrics.begin();
        assertEquals(1, metrics.snapshot().activeEvaluations());
        metrics.finish(System.nanoTime() - 1_000_000, null, true);
        var snapshot = metrics.snapshot();
        assertEquals(1, snapshot.decisions());
        assertEquals(1, snapshot.errors());
        assertEquals(0, snapshot.activeEvaluations());
        assertEquals("ERROR", snapshot.outcomes().getFirst().outcome());
        assertTrue(snapshot.meanMs() > 0);
    }
}
