package com.hyrrapp.common.observability;

import com.hyrrapp.common.inbox.ConsumerInboxMetrics;
import com.hyrrapp.common.observability.health.HyrrAppLivenessProbeIndicator;
import com.hyrrapp.common.observability.health.HyrrAppObservabilityHealthIndicator;
import com.hyrrapp.common.observability.metrics.DatabasePoolObservabilityMetrics;
import com.hyrrapp.common.observability.metrics.HttpRequestObservabilityMetrics;
import com.hyrrapp.common.observability.metrics.JvmProcessObservabilityMetrics;
import com.hyrrapp.common.observability.metrics.KafkaObservabilityMetrics;
import com.hyrrapp.common.observability.metrics.OutboxObservabilityMetrics;
import com.hyrrapp.common.observability.metrics.RedisObservabilityMetrics;
import com.hyrrapp.common.observability.metrics.SloEvaluator;
import com.hyrrapp.common.observability.metrics.UriTemplateNormalizer;
import com.hyrrapp.config.HyrrappObservabilityProperties;
import com.hyrrapp.config.redis.CacheService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Enterprise automated verification for Module 24: Metrics, Health & SLO Instrumentation.
 *
 * CRITICAL SAFETY INVARIANT:
 * All tests execute in-memory with isolated mocks and unit instrumentation.
 * PostgreSQL port 5432 is strictly protected and NEVER contacted.
 */
@DisplayName("Module 24 — Metrics, Health & SLO Instrumentation Test Suite")
class Module24MetricsHealthAndSloTest {

    private MeterRegistry meterRegistry;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
    }

    // =========================================================================
    // Test Group A: HTTP Request Metrics & Route Normalization
    // =========================================================================
    @Nested
    @DisplayName("Group A — HTTP Request Metrics & Normalization")
    class GroupA_HttpRequestMetrics {

        @Test
        @DisplayName("A1: HTTP requests increment counters and record durations with normalized tags")
        void testHttpRequestMetricsRecording() {
            HttpRequestObservabilityMetrics metrics = new HttpRequestObservabilityMetrics(meterRegistry);

            metrics.recordHttpRequest("GET", "/api/jobs", 200, Duration.ofMillis(45));
            metrics.recordHttpRequest("POST", "/api/auth/login", 200, Duration.ofMillis(120));

            Counter requestsCounter = meterRegistry.find(HttpRequestObservabilityMetrics.METRIC_HTTP_REQUESTS_TOTAL)
                    .tag("method", "GET")
                    .tag("uri", "/api/jobs")
                    .tag("status_class", "2xx")
                    .tag("outcome", "SUCCESS")
                    .counter();
            assertThat(requestsCounter).isNotNull();
            assertThat(requestsCounter.count()).isEqualTo(1.0);

            Timer durationTimer = meterRegistry.find(HttpRequestObservabilityMetrics.METRIC_HTTP_REQUEST_DURATION)
                    .tag("method", "GET")
                    .timer();
            assertThat(durationTimer).isNotNull();
            assertThat(durationTimer.count()).isEqualTo(1L);
        }

        @Test
        @DisplayName("A2: HTTP 4xx and 5xx errors increment error counter")
        void testHttpErrorMetricsRecording() {
            HttpRequestObservabilityMetrics metrics = new HttpRequestObservabilityMetrics(meterRegistry);

            metrics.recordHttpRequest("GET", "/api/jobs/not-found", 404, Duration.ofMillis(15));
            metrics.recordHttpRequest("POST", "/api/payments/charge", 500, Duration.ofMillis(250));

            Counter clientError = meterRegistry.find(HttpRequestObservabilityMetrics.METRIC_HTTP_ERRORS_TOTAL)
                    .tag("status_class", "4xx")
                    .tag("outcome", "CLIENT_ERROR")
                    .counter();
            assertThat(clientError).isNotNull();
            assertThat(clientError.count()).isEqualTo(1.0);

            Counter serverError = meterRegistry.find(HttpRequestObservabilityMetrics.METRIC_HTTP_ERRORS_TOTAL)
                    .tag("status_class", "5xx")
                    .tag("outcome", "SERVER_ERROR")
                    .counter();
            assertThat(serverError).isNotNull();
            assertThat(serverError.count()).isEqualTo(1.0);
        }

        @Test
        @DisplayName("A3: Dynamic IDs and static assets are normalized to prevent label cardinality explosion")
        void testUriTemplateNormalization() {
            assertThat(UriTemplateNormalizer.normalizeUri("/api/jobs/12345")).isEqualTo("/api/jobs/{id}");
            assertThat(UriTemplateNormalizer.normalizeUri("/api/v1/profile/987654/details")).isEqualTo("/api/v1/profile/{id}/details");
            assertThat(UriTemplateNormalizer.normalizeUri("/api/users/550e8400-e29b-41d4-a716-446655440000/skills"))
                    .isEqualTo("/api/users/{uuid}/skills");
            assertThat(UriTemplateNormalizer.normalizeUri("/static/css/app.css")).isEqualTo("/static/**");
            assertThat(UriTemplateNormalizer.normalizeUri("/assets/logo.png")).isEqualTo("/static/**");
            assertThat(UriTemplateNormalizer.normalizeUri("/api/jobs?filter=active&sort=desc")).isEqualTo("/api/jobs");
        }
    }

    // =========================================================================
    // Test Group B: JVM & Process Metrics
    // =========================================================================
    @Nested
    @DisplayName("Group B — JVM & Process Runtime Metrics")
    class GroupB_JvmProcessMetrics {

        @Test
        @DisplayName("B1: JVM metrics register memory, thread, CPU, and uptime gauges")
        void testJvmMetricsGauges() {
            JvmProcessObservabilityMetrics jvmMetrics = new JvmProcessObservabilityMetrics(meterRegistry);

            Gauge heapGauge = meterRegistry.find(JvmProcessObservabilityMetrics.METRIC_JVM_HEAP_USED_PERCENT).gauge();
            assertThat(heapGauge).isNotNull();
            assertThat(heapGauge.value()).isGreaterThanOrEqualTo(0.0).isLessThanOrEqualTo(100.0);

            Gauge threadsGauge = meterRegistry.find(JvmProcessObservabilityMetrics.METRIC_JVM_LIVE_THREADS).gauge();
            assertThat(threadsGauge).isNotNull();
            assertThat(threadsGauge.value()).isGreaterThan(0.0);

            assertThat(jvmMetrics.getUptimeSeconds()).isGreaterThanOrEqualTo(0L);
        }
    }

    // =========================================================================
    // Test Group C: Database Connection Pool Metrics (Zero SQL Safety)
    // =========================================================================
    @Nested
    @DisplayName("Group C — Database Connection Pool Metrics")
    class GroupC_DatabasePoolMetrics {

        @Test
        @DisplayName("C1: Connection pool metrics track active, idle, max, and utilization percent safely without SQL")
        void testDatabasePoolMetrics() {
            DatabasePoolObservabilityMetrics poolMetrics = new DatabasePoolObservabilityMetrics(null, meterRegistry);
            poolMetrics.setSimulatedMetrics(15, 5, 20, 2);

            Gauge activeGauge = meterRegistry.find(DatabasePoolObservabilityMetrics.METRIC_DB_POOL_ACTIVE).gauge();
            assertThat(activeGauge).isNotNull();
            assertThat(activeGauge.value()).isEqualTo(15.0);

            Gauge idleGauge = meterRegistry.find(DatabasePoolObservabilityMetrics.METRIC_DB_POOL_IDLE).gauge();
            assertThat(idleGauge).isNotNull();
            assertThat(idleGauge.value()).isEqualTo(5.0);

            Gauge maxGauge = meterRegistry.find(DatabasePoolObservabilityMetrics.METRIC_DB_POOL_MAX).gauge();
            assertThat(maxGauge).isNotNull();
            assertThat(maxGauge.value()).isEqualTo(20.0);

            Gauge pendingGauge = meterRegistry.find(DatabasePoolObservabilityMetrics.METRIC_DB_POOL_PENDING).gauge();
            assertThat(pendingGauge).isNotNull();
            assertThat(pendingGauge.value()).isEqualTo(2.0);

            Gauge utilGauge = meterRegistry.find(DatabasePoolObservabilityMetrics.METRIC_DB_POOL_UTILIZATION).gauge();
            assertThat(utilGauge).isNotNull();
            // 15 / 20 = 75.0%
            assertThat(utilGauge.value()).isEqualTo(75.0);
        }
    }

    // =========================================================================
    // Test Group D: Redis & Cache Metrics
    // =========================================================================
    @Nested
    @DisplayName("Group D — Redis & Cache Metrics")
    class GroupD_RedisMetrics {

        @Test
        @DisplayName("D1: Redis metrics record operations, latency, hits, misses, and memory fallback")
        void testRedisMetricsRecording() {
            RedisObservabilityMetrics redisMetrics = new RedisObservabilityMetrics(meterRegistry);

            redisMetrics.recordOperation("get", "success", Duration.ofMillis(2));
            redisMetrics.recordHit("hirr_jobs");
            redisMetrics.recordMiss("hirr_candidates");
            redisMetrics.recordFailure("set", "timeout");
            redisMetrics.recordMemoryFallback("get");

            Counter opCounter = meterRegistry.find(RedisObservabilityMetrics.METRIC_REDIS_OPERATIONS_TOTAL)
                    .tag("operation", "get")
                    .tag("status", "success")
                    .counter();
            assertThat(opCounter).isNotNull();
            assertThat(opCounter.count()).isEqualTo(1.0);

            Counter hitCounter = meterRegistry.find(RedisObservabilityMetrics.METRIC_REDIS_CACHE_HITS)
                    .tag("cache", "hirr_jobs")
                    .counter();
            assertThat(hitCounter).isNotNull();
            assertThat(hitCounter.count()).isEqualTo(1.0);

            Counter missCounter = meterRegistry.find(RedisObservabilityMetrics.METRIC_REDIS_CACHE_MISSES)
                    .tag("cache", "hirr_candidates")
                    .counter();
            assertThat(missCounter).isNotNull();
            assertThat(missCounter.count()).isEqualTo(1.0);

            Counter fallbackCounter = meterRegistry.find(RedisObservabilityMetrics.METRIC_REDIS_FALLBACK_MEMORY)
                    .tag("operation", "get")
                    .counter();
            assertThat(fallbackCounter).isNotNull();
            assertThat(fallbackCounter.count()).isEqualTo(1.0);
        }
    }

    // =========================================================================
    // Test Group E: Kafka, Outbox & Inbox Metrics
    // =========================================================================
    @Nested
    @DisplayName("Group E — Kafka, Outbox & Inbox Metrics")
    class GroupE_KafkaOutboxInboxMetrics {

        @Test
        @DisplayName("E1: Kafka metrics record producer publications, errors, and consumer processing")
        void testKafkaMetrics() {
            KafkaObservabilityMetrics kafkaMetrics = new KafkaObservabilityMetrics(meterRegistry);

            kafkaMetrics.recordProducerPublish("hyrrapp.jobs.lifecycle.v1", "success", Duration.ofMillis(12));
            kafkaMetrics.recordProducerError("hyrrapp.billing.invoices.v1", "broker_timeout");
            kafkaMetrics.recordConsumerProcessed("JobSearchConsumer", "hyrrapp.jobs.lifecycle.v1", "success", Duration.ofMillis(35));
            kafkaMetrics.recordConsumerError("JobSearchConsumer", "hyrrapp.jobs.lifecycle.v1", "handler_error");
            kafkaMetrics.recordConsumerDlq("JobSearchConsumer", "hyrrapp.jobs.lifecycle.v1");

            Counter pubCounter = meterRegistry.find(KafkaObservabilityMetrics.METRIC_KAFKA_PRODUCER_PUBLISHED)
                    .tag("topic", "hyrrapp.jobs.lifecycle.v1")
                    .tag("status", "success")
                    .counter();
            assertThat(pubCounter).isNotNull();
            assertThat(pubCounter.count()).isEqualTo(1.0);

            Counter consumerError = meterRegistry.find(KafkaObservabilityMetrics.METRIC_KAFKA_CONSUMER_ERRORS)
                    .tag("consumer", "jobsearchconsumer")
                    .counter();
            assertThat(consumerError).isNotNull();
            assertThat(consumerError.count()).isEqualTo(1.0);

            Counter dlqCounter = meterRegistry.find(KafkaObservabilityMetrics.METRIC_KAFKA_CONSUMER_DLQ)
                    .tag("consumer", "jobsearchconsumer")
                    .counter();
            assertThat(dlqCounter).isNotNull();
            assertThat(dlqCounter.count()).isEqualTo(1.0);
        }

        @Test
        @DisplayName("E2: Outbox metrics update backlog gauge, oldest event age, and dispatch counters")
        void testOutboxMetrics() {
            OutboxObservabilityMetrics outboxMetrics = new OutboxObservabilityMetrics(meterRegistry);

            outboxMetrics.updateBacklog(12, 45L);
            outboxMetrics.recordDispatch("job_created", "SUCCESS");
            outboxMetrics.recordRetry("job_created");
            outboxMetrics.recordQuarantine("job_created", "max_retries");

            Gauge backlogGauge = meterRegistry.find(OutboxObservabilityMetrics.METRIC_OUTBOX_BACKLOG).gauge();
            assertThat(backlogGauge).isNotNull();
            assertThat(backlogGauge.value()).isEqualTo(12.0);

            Gauge ageGauge = meterRegistry.find(OutboxObservabilityMetrics.METRIC_OUTBOX_OLDEST_AGE).gauge();
            assertThat(ageGauge).isNotNull();
            assertThat(ageGauge.value()).isEqualTo(45.0);

            Counter dispatchCounter = meterRegistry.find(OutboxObservabilityMetrics.METRIC_OUTBOX_DISPATCHED)
                    .tag("event_type", "job_created")
                    .counter();
            assertThat(dispatchCounter).isNotNull();
            assertThat(dispatchCounter.count()).isEqualTo(1.0);
        }

        @Test
        @DisplayName("E3: Consumer inbox metrics track received, processed, duplicates, ordering, and DLQ handoffs")
        void testConsumerInboxMetrics() {
            @SuppressWarnings("unchecked")
            ObjectProvider<MeterRegistry> provider = mock(ObjectProvider.class);
            when(provider.getIfAvailable()).thenReturn(meterRegistry);

            ConsumerInboxMetrics inboxMetrics = new ConsumerInboxMetrics(provider);

            inboxMetrics.recordReceived("JobSearchConsumer", "JobCreatedEvent");
            inboxMetrics.recordProcessed("JobSearchConsumer", "JobCreatedEvent");
            inboxMetrics.recordDuplicate("JobSearchConsumer", "ALREADY_PROCESSED");
            inboxMetrics.recordOrderingViolation("JobSearchConsumer", "sequence_gap");
            inboxMetrics.recordFailure("JobSearchConsumer", "db_deadlock");
            inboxMetrics.recordDlqHandoff("JobSearchConsumer", "hyrrapp.jobs.lifecycle.v1.dlq");

            Counter rcvCounter = meterRegistry.find("hyrrapp.inbox.received.total")
                    .tag("consumer", "JobSearchConsumer")
                    .counter();
            assertThat(rcvCounter).isNotNull();
            assertThat(rcvCounter.count()).isEqualTo(1.0);

            Counter dupCounter = meterRegistry.find("hyrrapp.inbox.duplicate.total")
                    .tag("outcome", "ALREADY_PROCESSED")
                    .counter();
            assertThat(dupCounter).isNotNull();
            assertThat(dupCounter.count()).isEqualTo(1.0);

            Counter dlqCounter = meterRegistry.find("hyrrapp.inbox.dlq.total")
                    .tag("topic", "hyrrapp.jobs.lifecycle.v1.dlq")
                    .counter();
            assertThat(dlqCounter).isNotNull();
            assertThat(dlqCounter.count()).isEqualTo(1.0);
        }
    }

    // =========================================================================
    // Test Group F: Health, Liveness & Readiness Probes
    // =========================================================================
    @Nested
    @DisplayName("Group F — Health, Liveness & Readiness Probes")
    class GroupF_HealthAndProbes {

        @Test
        @DisplayName("F1: Liveness probe reports UP and remains independent of external dependency outages")
        void testLivenessProbeDecoupled() {
            HyrrAppLivenessProbeIndicator livenessProbe = new HyrrAppLivenessProbeIndicator();

            Health health = livenessProbe.health();
            assertThat(health.getStatus().getCode()).isEqualTo("UP");
            assertThat(health.getDetails()).containsEntry("probe", "KUBERNETES_LIVENESS");
            assertThat(health.getDetails()).containsEntry("dependencyDecoupled", true);
            assertThat(health.getDetails()).containsKey("liveThreads");
        }

        @Test
        @DisplayName("F2: Observability health contributor reports subsystems and handles degraded cache gracefully")
        void testObservabilityHealthContributor() {
            @SuppressWarnings("unchecked")
            ObjectProvider<DataSource> dsProvider = mock(ObjectProvider.class);
            @SuppressWarnings("unchecked")
            ObjectProvider<CacheService> cacheProvider = mock(ObjectProvider.class);

            HyrrappObservabilityProperties props = new HyrrappObservabilityProperties();
            props.setRequestTrackingEnabled(true);
            props.setMetricsEnabled(true);
            props.setW3cTracingEnabled(true);

            HyrrAppObservabilityHealthIndicator indicator = new HyrrAppObservabilityHealthIndicator(
                    dsProvider, cacheProvider, props
            );

            Health health = indicator.health();
            assertThat(health.getStatus().getCode()).isEqualTo("UP");
            assertThat(health.getDetails()).containsEntry("requestCorrelation", "ENABLED");
            assertThat(health.getDetails()).containsEntry("metricsCollection", "ACTIVE");
            assertThat(health.getDetails()).containsEntry("w3cTracing", "READY");
            assertThat(health.getDetails()).containsEntry("databaseConnectivity", "UP");
        }
    }

    // =========================================================================
    // Test Group G: Service Level Objectives (SLO) & Error Budget Math
    // =========================================================================
    @Nested
    @DisplayName("Group G — SLO & Error Budget Math Evaluation")
    class GroupG_SloEvaluation {

        @Test
        @DisplayName("G1: SLO Evaluator calculates SLI %, remaining budget %, and 1x burn rate for normal traffic")
        void testSloNormalTraffic() {
            // Target: 99.9%. Allowable error = 0.1% (1 per 1000).
            // 999 good, 1 bad = exactly 99.9% SLI.
            SloEvaluator.SloEvaluationResult result = SloEvaluator.evaluate(
                    "User Authentication & Login", 99.9, 999, 1
            );

            assertThat(result.getCurrentSliPercent()).isEqualTo(99.9);
            assertThat(result.isInBreach()).isFalse();
            assertThat(result.getErrorBudgetBurnRate()).isCloseTo(1.0, org.assertj.core.data.Offset.offset(0.01));
            assertThat(result.getRemainingErrorBudgetPercent()).isCloseTo(0.0, org.assertj.core.data.Offset.offset(0.01));
        }

        @Test
        @DisplayName("G2: SLO Evaluator detects fast budget burn (burn rate > 14.4x)")
        void testSloFastBurnDetection() {
            // Target: 99.9% (allowable bad = 0.001)
            // If 20 out of 1000 events fail: bad fraction = 0.02 (2.0%)
            // Burn rate = 0.02 / 0.001 = 20.0x burn!
            SloEvaluator.SloEvaluationResult result = SloEvaluator.evaluate(
                    "Job Application Submission", 99.9, 980, 20
            );

            assertThat(result.getCurrentSliPercent()).isEqualTo(98.0);
            assertThat(result.isInBreach()).isTrue();
            assertThat(result.isBudgetExhausted()).isTrue();
            assertThat(result.getErrorBudgetBurnRate()).isCloseTo(20.0, org.assertj.core.data.Offset.offset(0.01));
        }

        @Test
        @DisplayName("G3: Canonical SLO catalog defines all 5 critical user journeys with provisional baselines")
        void testCanonicalSloCatalog() {
            Map<String, SloEvaluator.SloDefinition> catalog = SloEvaluator.getCanonicalSloCatalog();

            assertThat(catalog).containsKeys(
                    "AUTH_LOGIN",
                    "JOB_SEARCH",
                    "JOB_APPLICATION_SUBMIT",
                    "OUTBOX_RELAY",
                    "INBOX_IDEMPOTENCY"
            );

            SloEvaluator.SloDefinition auth = catalog.get("AUTH_LOGIN");
            assertThat(auth.getTargetAvailabilityPercent()).isEqualTo(99.9);
            assertThat(auth.getP95LatencyThreshold()).isEqualTo(Duration.ofMillis(300));
            assertThat(auth.isProvisional()).isTrue();

            SloEvaluator.SloDefinition outbox = catalog.get("OUTBOX_RELAY");
            assertThat(outbox.getTargetAvailabilityPercent()).isEqualTo(99.9);
            assertThat(outbox.getP95LatencyThreshold()).isEqualTo(Duration.ofSeconds(10));
        }
    }
}
