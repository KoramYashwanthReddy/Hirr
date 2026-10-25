package com.hyrrapp.common.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.config.CorrelationContext;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.boot.health.contributor.Health;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Enterprise Event Bus and Asynchronous Messaging Platform Verification Test Suite (Module 15).
 */
class EventBusAndMessagingPlatformTest {

    private HyrrAppEventProperties properties;
    private DefaultEventIdempotencyGuard idempotencyGuard;
    private DefaultEventQuarantineRegistry quarantineRegistry;
    private EventRetryPolicy retryPolicy;
    private SimpleMeterRegistry meterRegistry;
    private EventObservabilityMetrics observabilityMetrics;
    private EnterpriseEventBus eventBus;

    @BeforeEach
    void setUp() {
        properties = new HyrrAppEventProperties();
        properties.setEnabled(true);
        properties.setAsyncEnabled(true);
        properties.setMaxRetryAttempts(3);
        properties.setInitialRetryBackoffMs(10); // fast for tests
        properties.setBackoffMultiplier(1.5);
        properties.setMaxRetryBackoffMs(50);
        properties.setQuarantineCapacity(100);
        properties.setDeduplicationWindowSeconds(60);

        idempotencyGuard = new DefaultEventIdempotencyGuard((com.hyrrapp.config.redis.CacheService) null, properties);
        quarantineRegistry = new DefaultEventQuarantineRegistry(properties, new ObjectMapper());
        retryPolicy = new EventRetryPolicy(properties);
        meterRegistry = new SimpleMeterRegistry();
        observabilityMetrics = new EventObservabilityMetrics(meterRegistry);

        eventBus = new EnterpriseEventBus(
                properties,
                idempotencyGuard,
                quarantineRegistry,
                retryPolicy,
                observabilityMetrics,
                Collections.emptyList()
        );

        TenantContextHolder.clear();
        CorrelationContext.clear();
        MDC.clear();
    }

    @AfterEach
    void tearDown() {
        if (eventBus != null) {
            eventBus.shutdown();
        }
        TenantContextHolder.clear();
        CorrelationContext.clear();
        MDC.clear();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("1. Envelope Contract Validation: Reject invalid or malformed event envelopes")
    void testEnvelopeContractValidation() {
        // Null envelope
        assertThatThrownBy(() -> eventBus.publish(null))
                .isInstanceOf(IllegalArgumentException.class);

        // Missing eventId
        EventEnvelope<String> missingId = EventEnvelope.<String>builder()
                .eventId(null)
                .eventType("job.published")
                .occurredAt(Instant.now())
                .producer("job-service")
                .payload("test")
                .build();
        assertThatThrownBy(() -> eventBus.publish(missingId))
                .isInstanceOf(IllegalArgumentException.class);

        // Missing eventType
        EventEnvelope<String> missingType = EventEnvelope.<String>builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(null)
                .occurredAt(Instant.now())
                .producer("job-service")
                .payload("test")
                .build();
        assertThatThrownBy(() -> eventBus.publish(missingType))
                .isInstanceOf(IllegalArgumentException.class);

        // Missing occurredAt
        EventEnvelope<String> missingTimestamp = EventEnvelope.<String>builder()
                .eventId(UUID.randomUUID().toString())
                .eventType("job.published")
                .occurredAt(null)
                .producer("job-service")
                .payload("test")
                .build();
        assertThatThrownBy(() -> eventBus.publish(missingTimestamp))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("2. Synchronous Publishing & Consumer Routing: Dispatches to registered subscribers")
    void testSynchronousPublishingAndDelivery() {
        AtomicInteger callCount = new AtomicInteger(0);
        AtomicReference<String> receivedPayload = new AtomicReference<>();

        EventSubscriber testSubscriber = new EventSubscriber() {
            @Override
            public String getSubscriberName() {
                return "test-job-subscriber";
            }

            @Override
            public boolean supports(String eventType, int eventVersion) {
                return "job.published".equals(eventType);
            }

            @Override
            public void handle(EventEnvelope<?> envelope) {
                callCount.incrementAndGet();
                receivedPayload.set((String) envelope.getPayload());
            }
        };

        eventBus.registerSubscriber(testSubscriber);

        EventEnvelope<String> envelope = EventEnvelope.<String>builder()
                .eventId("evt-001")
                .eventType("job.published")
                .eventVersion(1)
                .occurredAt(Instant.now())
                .producer("job-service")
                .payload("Senior Backend Engineer")
                .build();

        eventBus.publish(envelope);

        assertThat(callCount.get()).isEqualTo(1);
        assertThat(receivedPayload.get()).isEqualTo("Senior Backend Engineer");
        assertThat(eventBus.getTotalPublishedCount()).isEqualTo(1);
        assertThat(eventBus.getTotalConsumedCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("3. Asynchronous Publishing: CompletableFuture executes asynchronously on worker pool")
    void testAsynchronousPublishing() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<String> workerThreadName = new AtomicReference<>();

        EventSubscriber asyncSubscriber = new EventSubscriber() {
            @Override
            public String getSubscriberName() {
                return "async-test-subscriber";
            }

            @Override
            public boolean supports(String eventType, int eventVersion) {
                return "company.registered".equals(eventType);
            }

            @Override
            public void handle(EventEnvelope<?> envelope) {
                workerThreadName.set(Thread.currentThread().getName());
                latch.countDown();
            }
        };

        eventBus.registerSubscriber(asyncSubscriber);

        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId("evt-async-100")
                .eventType("company.registered")
                .eventVersion(1)
                .occurredAt(Instant.now())
                .producer("company-service")
                .payload(Map.of("companyName", "TechCorp Global"))
                .build();

        CompletableFuture<Void> future = eventBus.publishAsync(envelope);
        future.get(5, TimeUnit.SECONDS);

        boolean completed = latch.await(5, TimeUnit.SECONDS);
        assertThat(completed).isTrue();
        assertThat(workerThreadName.get()).contains("hyrrapp-event-bus-worker");
    }

    @Test
    @DisplayName("4. Tenant and Correlation Propagation: Envelope stamps consumer execution context")
    void testTenantAndCorrelationContextPropagation() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Long> capturedTenantId = new AtomicReference<>();
        AtomicReference<String> capturedEventIdMdc = new AtomicReference<>();
        AtomicReference<String> capturedCorrelationIdMdc = new AtomicReference<>();

        EventSubscriber contextSubscriber = new EventSubscriber() {
            @Override
            public String getSubscriberName() {
                return "context-inspection-subscriber";
            }

            @Override
            public boolean supports(String eventType, int eventVersion) {
                return "candidate.applied".equals(eventType);
            }

            @Override
            public void handle(EventEnvelope<?> envelope) {
                capturedTenantId.set(TenantContextHolder.getTenantId());
                capturedEventIdMdc.set(MDC.get("eventId"));
                capturedCorrelationIdMdc.set(MDC.get("correlationId"));
                latch.countDown();
            }
        };

        eventBus.registerSubscriber(contextSubscriber);

        EventEnvelope<String> envelope = EventEnvelope.<String>builder()
                .eventId("evt-ctx-555")
                .eventType("candidate.applied")
                .eventVersion(1)
                .occurredAt(Instant.now())
                .tenantId(42L)
                .correlationId("corr-w3c-777")
                .producer("candidate-service")
                .payload("application-payload")
                .build();

        eventBus.publishAsync(envelope).get(5, TimeUnit.SECONDS);
        latch.await(5, TimeUnit.SECONDS);

        assertThat(capturedTenantId.get()).isEqualTo(42L);
        assertThat(capturedEventIdMdc.get()).isEqualTo("evt-ctx-555");
        assertThat(capturedCorrelationIdMdc.get()).isEqualTo("corr-w3c-777");
    }

    @Test
    @DisplayName("5. Tenant Boundary Isolation: Cleans up TenantContext and MDC in finally block")
    void testTenantContextCleanupGuaranteed() {
        AtomicBoolean handlerExecuted = new AtomicBoolean(false);

        EventSubscriber failingSubscriber = new EventSubscriber() {
            @Override
            public String getSubscriberName() {
                return "failing-boundary-subscriber";
            }

            @Override
            public boolean supports(String eventType, int eventVersion) {
                return "tenant.test.event".equals(eventType);
            }

            @Override
            public void handle(EventEnvelope<?> envelope) {
                handlerExecuted.set(true);
                assertThat(TenantContextHolder.getTenantId()).isEqualTo(99L);
                throw new RuntimeException("Simulated consumer failure inside tenant context");
            }
        };

        eventBus.registerSubscriber(failingSubscriber);

        EventEnvelope<String> envelope = EventEnvelope.<String>builder()
                .eventId("evt-boundary-01")
                .eventType("tenant.test.event")
                .eventVersion(1)
                .occurredAt(Instant.now())
                .tenantId(99L)
                .producer("test-domain")
                .payload("test")
                .build();

        eventBus.publish(envelope);

        assertThat(handlerExecuted.get()).isTrue();
        // Crucial: Caller thread must NOT have tenant 99 leaked
        assertThat(TenantContextHolder.getTenantId()).isNull();
        assertThat(MDC.get("eventId")).isNull();
    }

    @Test
    @DisplayName("6. Post-Commit Publishing: Defers dispatch until after transaction commits")
    void testPostCommitPublishingDeferred() {
        TransactionSynchronizationManager.initSynchronization();
        try {
            AtomicBoolean delivered = new AtomicBoolean(false);

            EventSubscriber subscriber = new EventSubscriber() {
                @Override
                public String getSubscriberName() {
                    return "post-commit-subscriber";
                }

                @Override
                public boolean supports(String eventType, int eventVersion) {
                    return "billing.payment.succeeded".equals(eventType);
                }

                @Override
                public void handle(EventEnvelope<?> envelope) {
                    delivered.set(true);
                }
            };

            eventBus.registerSubscriber(subscriber);

            EventEnvelope<String> envelope = EventEnvelope.<String>builder()
                    .eventId("evt-post-commit-01")
                    .eventType("billing.payment.succeeded")
                    .eventVersion(1)
                    .occurredAt(Instant.now())
                    .producer("billing-service")
                    .payload("Payment ₹15 Received")
                    .build();

            // Calling publishPostCommit inside active transaction synchronization
            eventBus.publishPostCommit(envelope);

            // Should NOT be delivered yet
            assertThat(delivered.get()).isFalse();

            // Simulate transaction commit
            for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
                sync.afterCommit();
            }

            // Now it must be delivered!
            assertThat(delivered.get()).isTrue();

        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("7. Rollback Safety: Rolled-back transactions do not trigger post-commit events")
    void testTransactionRollbackDoesNotPublish() {
        TransactionSynchronizationManager.initSynchronization();
        try {
            AtomicBoolean delivered = new AtomicBoolean(false);

            EventSubscriber subscriber = new EventSubscriber() {
                @Override
                public String getSubscriberName() {
                    return "rollback-guard-subscriber";
                }

                @Override
                public boolean supports(String eventType, int eventVersion) {
                    return "job.closed".equals(eventType);
                }

                @Override
                public void handle(EventEnvelope<?> envelope) {
                    delivered.set(true);
                }
            };

            eventBus.registerSubscriber(subscriber);

            EventEnvelope<String> envelope = EventEnvelope.<String>builder()
                    .eventId("evt-rollback-01")
                    .eventType("job.closed")
                    .eventVersion(1)
                    .occurredAt(Instant.now())
                    .producer("job-service")
                    .payload("Job Closed")
                    .build();

            eventBus.publishPostCommit(envelope);

            // Simulate rollback: afterCommit() is never invoked!
            for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
                sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
            }

            // Never dispatched
            assertThat(delivered.get()).isFalse();

        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("8. Idempotency Guard: Deduplication suppresses repeated event execution")
    void testIdempotencyGuardSuppressesDuplicates() {
        AtomicInteger executionCount = new AtomicInteger(0);

        EventSubscriber subscriber = new EventSubscriber() {
            @Override
            public String getSubscriberName() {
                return "idempotent-consumer";
            }

            @Override
            public boolean supports(String eventType, int eventVersion) {
                return "interview.scheduled".equals(eventType);
            }

            @Override
            public void handle(EventEnvelope<?> envelope) {
                executionCount.incrementAndGet();
            }
        };

        eventBus.registerSubscriber(subscriber);

        EventEnvelope<String> envelope = EventEnvelope.<String>builder()
                .eventId("evt-duplicate-test-01")
                .eventType("interview.scheduled")
                .eventVersion(1)
                .occurredAt(Instant.now())
                .producer("interview-service")
                .payload("Interview scheduled for candidate")
                .build();

        // First delivery
        eventBus.publish(envelope);
        assertThat(executionCount.get()).isEqualTo(1);

        // Duplicate delivery with identical eventId
        eventBus.publish(envelope);

        // Suppressed by Idempotency Guard
        assertThat(executionCount.get()).isEqualTo(1);
    }

    @Test
    @DisplayName("9. Transient Retries & Dead-Letter Quarantine: Exhausted retries route to quarantine buffer")
    void testTransientRetryAndQuarantineOnExhaustion() {
        AtomicInteger attempts = new AtomicInteger(0);

        EventSubscriber unreliableSubscriber = new EventSubscriber() {
            @Override
            public String getSubscriberName() {
                return "unreliable-service";
            }

            @Override
            public boolean supports(String eventType, int eventVersion) {
                return "notification.requested".equals(eventType);
            }

            @Override
            public void handle(EventEnvelope<?> envelope) {
                attempts.incrementAndGet();
                throw new IllegalStateException("Simulated transient connection timeout");
            }
        };

        eventBus.registerSubscriber(unreliableSubscriber);

        EventEnvelope<String> envelope = EventEnvelope.<String>builder()
                .eventId("evt-quarantine-test-01")
                .eventType("notification.requested")
                .eventVersion(1)
                .occurredAt(Instant.now())
                .producer("notification-service")
                .payload("Send SMS Alert")
                .build();

        eventBus.publish(envelope);

        // Verifies retry policy executed maximum configured attempts (3)
        assertThat(attempts.get()).isEqualTo(3);

        // Verifies poison message was routed to Quarantine
        assertThat(quarantineRegistry.getQuarantineCount()).isEqualTo(1);
        Optional<QuarantinedEventRecord> quarantined = quarantineRegistry.findById("evt-quarantine-test-01");
        assertThat(quarantined).isPresent();
        assertThat(quarantined.get().getConsumerName()).isEqualTo("unreliable-service");
        assertThat(quarantined.get().getAttemptCount()).isEqualTo(3);
        assertThat(quarantined.get().getFailureReason()).contains("Simulated transient connection timeout");
    }

    @Test
    @DisplayName("10. Observability Metrics & Health Indicator: Reports platform telemetry and UP health")
    void testObservabilityMetricsAndHealthIndicator() {
        EventSubscriber simpleSubscriber = new EventSubscriber() {
            @Override
            public String getSubscriberName() {
                return "telemetry-subscriber";
            }

            @Override
            public boolean supports(String eventType, int eventVersion) {
                return true;
            }

            @Override
            public void handle(EventEnvelope<?> envelope) {
                // success
            }
        };

        eventBus.registerSubscriber(simpleSubscriber);

        EventEnvelope<String> envelope = EventEnvelope.<String>builder()
                .eventId("evt-health-01")
                .eventType("telemetry.test")
                .eventVersion(1)
                .occurredAt(Instant.now())
                .producer("telemetry-domain")
                .payload("data")
                .build();

        eventBus.publish(envelope);

        EventBusHealthIndicator healthIndicator = new EventBusHealthIndicator(eventBus, quarantineRegistry);
        Health health = healthIndicator.health();

        assertThat(health.getStatus().getCode()).isEqualTo("UP");
        assertThat(health.getDetails().get("messagingPlatform")).isEqualTo("HirrApp Enterprise Event Bus (Module 15)");
        assertThat(health.getDetails().get("registeredSubscribers")).isEqualTo(1);
        assertThat(health.getDetails().get("totalPublished")).isEqualTo(1L);
        assertThat(health.getDetails().get("totalConsumed")).isEqualTo(1L);
        assertThat(health.getDetails().get("idempotencyGuard")).isEqualTo("ACTIVE");

        // Verify Micrometer metrics
        assertThat(meterRegistry.find(EventObservabilityMetrics.METRIC_EVENT_PUBLISHED).counter()).isNotNull();
        assertThat(meterRegistry.find(EventObservabilityMetrics.METRIC_EVENT_CONSUMED).counter()).isNotNull();
    }
}
