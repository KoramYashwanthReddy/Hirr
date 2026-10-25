package com.hyrrapp.common.observability;

import com.hyrrapp.common.observability.async.MdcTaskDecorator;
import com.hyrrapp.common.observability.correlation.W3CTraceContext;
import com.hyrrapp.common.observability.logging.SensitiveDataRedactor;
import com.hyrrapp.common.observability.metrics.InternalCommunicationMetrics;
import com.hyrrapp.common.observability.metrics.OutboxObservabilityMetrics;
import com.hyrrapp.config.CorrelationContext;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Module 05: Distributed Observability, Tracing, Metrics and Health Invariant Tests")
class Module05ObservabilityAndTracingGuardrailTest {

    private MeterRegistry meterRegistry;
    private InternalCommunicationMetrics internalMetrics;
    private OutboxObservabilityMetrics outboxMetrics;

    @BeforeEach
    void setUp() {
        CorrelationContext.clear();
        MDC.clear();
        meterRegistry = new SimpleMeterRegistry();
        internalMetrics = new InternalCommunicationMetrics(meterRegistry);
        outboxMetrics = new OutboxObservabilityMetrics(meterRegistry);
    }

    @AfterEach
    void tearDown() {
        CorrelationContext.clear();
        MDC.clear();
    }

    @Test
    @DisplayName("05.1: InternalCommunicationMetrics records latency and success with bounded tag cardinality")
    void testInternalCommunicationMetricsLatencyAndTags() {
        internalMetrics.recordRequest("hyrrapp-gateway", "hyrrapp-billing", 200, Duration.ofMillis(45));

        Counter counter = meterRegistry.find(InternalCommunicationMetrics.METRIC_INTERNAL_REQUESTS_TOTAL)
                .tag("caller", "hyrrapp-gateway")
                .tag("target_service", "hyrrapp-billing")
                .tag("status_class", "2xx")
                .tag("outcome", "SUCCESS")
                .counter();
        assertThat(counter).isNotNull();
        assertThat(counter.count()).isEqualTo(1.0);

        Timer timer = meterRegistry.find(InternalCommunicationMetrics.METRIC_INTERNAL_REQUEST_DURATION)
                .tag("caller", "hyrrapp-gateway")
                .tag("target_service", "hyrrapp-billing")
                .tag("status_class", "2xx")
                .timer();
        assertThat(timer).isNotNull();
        assertThat(timer.count()).isEqualTo(1L);
    }

    @Test
    @DisplayName("05.2: InternalCommunicationMetrics tracks timeouts, retries, and failures")
    void testInternalCommunicationMetricsTimeoutsAndFailures() {
        internalMetrics.recordTimeout("hyrrapp-notification", "hyrrapp-mailgun");
        internalMetrics.recordRetry("hyrrapp-notification", "hyrrapp-mailgun");
        internalMetrics.recordFailure("hyrrapp-notification", "hyrrapp-mailgun", "ConnectTimeoutException");

        Counter timeoutCounter = meterRegistry.find(InternalCommunicationMetrics.METRIC_INTERNAL_TIMEOUTS)
                .tag("caller", "hyrrapp-notification")
                .tag("target_service", "hyrrapp-mailgun")
                .counter();
        assertThat(timeoutCounter).isNotNull();
        assertThat(timeoutCounter.count()).isEqualTo(1.0);

        Counter retryCounter = meterRegistry.find(InternalCommunicationMetrics.METRIC_INTERNAL_RETRIES)
                .tag("caller", "hyrrapp-notification")
                .tag("target_service", "hyrrapp-mailgun")
                .counter();
        assertThat(retryCounter).isNotNull();
        assertThat(retryCounter.count()).isEqualTo(1.0);

        Counter failureCounter = meterRegistry.find(InternalCommunicationMetrics.METRIC_INTERNAL_FAILURES)
                .tag("caller", "hyrrapp-notification")
                .tag("target_service", "hyrrapp-mailgun")
                .counter();
        assertThat(failureCounter).isNotNull();
        assertThat(failureCounter.count()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("05.3: OutboxObservabilityMetrics correctly exposes backlog gauges and dispatch counts")
    void testOutboxObservabilityMetricsBacklogAndDispatches() {
        outboxMetrics.updateBacklog(15, 120L);
        outboxMetrics.recordDispatch("candidate.registered", "success");
        outboxMetrics.recordQuarantine("payment.completed", "max_retries");

        Gauge backlogGauge = meterRegistry.find(OutboxObservabilityMetrics.METRIC_OUTBOX_BACKLOG).gauge();
        assertThat(backlogGauge).isNotNull();
        assertThat(backlogGauge.value()).isEqualTo(15.0);

        Gauge ageGauge = meterRegistry.find(OutboxObservabilityMetrics.METRIC_OUTBOX_OLDEST_AGE).gauge();
        assertThat(ageGauge).isNotNull();
        assertThat(ageGauge.value()).isEqualTo(120.0);

        Counter dispatchCounter = meterRegistry.find(OutboxObservabilityMetrics.METRIC_OUTBOX_DISPATCHED)
                .tag("event_type", "candidate.registered")
                .counter();
        assertThat(dispatchCounter).isNotNull();
        assertThat(dispatchCounter.count()).isEqualTo(1.0);

        Counter quarantineCounter = meterRegistry.find(OutboxObservabilityMetrics.METRIC_OUTBOX_QUARANTINE)
                .tag("event_type", "payment.completed")
                .counter();
        assertThat(quarantineCounter).isNotNull();
        assertThat(quarantineCounter.count()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("05.4: W3CTraceContext correctly preserves traceId across span creation")
    void testW3CTraceContextHierarchy() {
        String parentTraceparent = "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01";
        W3CTraceContext parentContext = W3CTraceContext.parseOrGenerate(parentTraceparent);

        assertThat(parentContext.getTraceId()).isEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");
        assertThat(parentContext.getParentSpanId()).isEqualTo("00f067aa0ba902b7");
        assertThat(parentContext.getSpanId()).isNotBlank().hasSize(16);

        W3CTraceContext childContext = parentContext.createChildSpan();
        assertThat(childContext.getTraceId()).isEqualTo(parentContext.getTraceId());
        assertThat(childContext.getParentSpanId()).isEqualTo(parentContext.getSpanId());
        assertThat(childContext.getSpanId()).isNotEqualTo(parentContext.getSpanId()).hasSize(16);
        assertThat(childContext.toTraceparentHeader()).startsWith("00-4bf92f3577b34da6a3ce929d0e0e4736-");
    }

    @Test
    @DisplayName("05.5: MdcTaskDecorator guarantees async worker thread isolation and cleanup")
    void testMdcTaskDecoratorAsyncIsolation() throws Exception {
        MDC.put(CorrelationContext.MDC_KEY_REQUEST_ID, "req-async-parent");
        MDC.put(CorrelationContext.MDC_KEY_CORRELATION_ID, "corr-async-parent");
        MDC.put(CorrelationContext.MDC_KEY_TRACE_ID, "4bf92f3577b34da6a3ce929d0e0e4736");

        MdcTaskDecorator decorator = new MdcTaskDecorator();
        AtomicReference<String> workerTraceId = new AtomicReference<>();
        AtomicReference<String> workerRequestId = new AtomicReference<>();

        Runnable task = decorator.decorate(() -> {
            workerTraceId.set(MDC.get(CorrelationContext.MDC_KEY_TRACE_ID));
            workerRequestId.set(MDC.get(CorrelationContext.MDC_KEY_REQUEST_ID));
        });

        CompletableFuture.runAsync(task).get();

        assertThat(workerTraceId.get()).isEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");
        assertThat(workerRequestId.get()).isEqualTo("req-async-parent");

        // Main thread MDC remains intact
        assertThat(MDC.get(CorrelationContext.MDC_KEY_TRACE_ID)).isEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");
    }

    @Test
    @DisplayName("05.6: SensitiveDataRedactor scrubs credentials, card numbers, and database secrets")
    void testSensitiveDataRedaction() {
        String logMessage = "Payment card=4111222233334444 cvv=999 password=TopSecret! token=bearer_ey1234567890";
        String sanitized = SensitiveDataRedactor.redact(logMessage);

        assertThat(sanitized).doesNotContain("4111222233334444");
        assertThat(sanitized).doesNotContain("TopSecret!");
        assertThat(sanitized).doesNotContain("999");
        assertThat(sanitized).contains("[REDACTED]");

        String sqlError = "Connection refused to jdbc:postgresql://prod-db:5432/hyrrapp?user=admin&password=mySuperSecretPassword";
        String sanitizedError = SensitiveDataRedactor.sanitizeExceptionMessage(sqlError);
        assertThat(sanitizedError).doesNotContain("mySuperSecretPassword");
        assertThat(sanitizedError).doesNotContain("5432");
    }
}
