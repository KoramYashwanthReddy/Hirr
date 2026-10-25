package com.hyrrapp.common.event;

import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.config.CorrelationContext;
import com.hyrrapp.modules.automation.event.DomainEvent;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Enterprise Event Bus and Asynchronous Messaging Platform (Module 15).
 *
 * Capabilities:
 * - Broker-neutral event publishing and routing.
 * - Automatic W3C / Request correlation and multi-tenant context propagation.
 * - Strict tenant boundary isolation with guaranteed post-consumer context cleanup.
 * - Transaction-aware post-commit publishing safety.
 * - Idempotency guard integration preventing duplicate business processing.
 * - Transient failure retry with exponential backoff and randomized jitter.
 * - Poison message quarantine (Dead-Letter) registry for exhausted attempts.
 * - Micrometer-grounded bounded-cardinality observability telemetry.
 */
@Slf4j
@Service
public class EnterpriseEventBus implements EventPublisher {

    private final HyrrAppEventProperties properties;
    private final EventIdempotencyGuard idempotencyGuard;
    private final EventQuarantineRegistry quarantineRegistry;
    private final EventRetryPolicy retryPolicy;
    private final EventObservabilityMetrics observabilityMetrics;
    private final List<EventSubscriber> subscribers = new CopyOnWriteArrayList<>();

    private final ExecutorService asyncWorkerPool;
    private final AtomicLong totalPublishedCount = new AtomicLong(0);
    private final AtomicLong totalConsumedCount = new AtomicLong(0);
    private final AtomicLong totalFailedCount = new AtomicLong(0);

    @org.springframework.beans.factory.annotation.Autowired
    public EnterpriseEventBus(HyrrAppEventProperties properties,
                              EventIdempotencyGuard idempotencyGuard,
                              EventQuarantineRegistry quarantineRegistry,
                              EventRetryPolicy retryPolicy,
                              ObjectProvider<EventObservabilityMetrics> metricsProvider,
                              ObjectProvider<List<EventSubscriber>> subscribersProvider,
                              ApplicationContext applicationContext) {
        this(properties,
                idempotencyGuard,
                quarantineRegistry,
                retryPolicy,
                metricsProvider != null ? metricsProvider.getIfAvailable() : null,
                subscribersProvider != null ? subscribersProvider.getIfAvailable() : null);
    }

    public EnterpriseEventBus(HyrrAppEventProperties properties,
                              EventIdempotencyGuard idempotencyGuard,
                              EventQuarantineRegistry quarantineRegistry,
                              EventRetryPolicy retryPolicy,
                              EventObservabilityMetrics observabilityMetrics,
                              List<EventSubscriber> initialSubscribers) {
        this.properties = properties;
        this.idempotencyGuard = idempotencyGuard;
        this.quarantineRegistry = quarantineRegistry;
        this.retryPolicy = retryPolicy;
        this.observabilityMetrics = observabilityMetrics;

        if (initialSubscribers != null) {
            this.subscribers.addAll(initialSubscribers);
        }

        int corePool = properties != null ? properties.getWorkerCorePoolSize() : 4;
        int maxPool = properties != null ? properties.getWorkerMaxPoolSize() : 16;
        int queueCap = properties != null ? properties.getWorkerQueueCapacity() : 1000;

        this.asyncWorkerPool = new ThreadPoolExecutor(
                corePool,
                maxPool,
                60L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(queueCap),
                r -> {
                    Thread t = new Thread(r, "hyrrapp-event-bus-worker-" + UUID.randomUUID().toString().substring(0, 6));
                    t.setDaemon(true);
                    return t;
                },
                new ThreadPoolExecutor.CallerRunsPolicy()
        );

        log.info("Initialized EnterpriseEventBus (Module 15) with {} registered subscribers and async pool capacity {}.",
                this.subscribers.size(), queueCap);
    }

    public void registerSubscriber(EventSubscriber subscriber) {
        if (subscriber != null && !subscribers.contains(subscriber)) {
            subscribers.add(subscriber);
            log.info("Registered event subscriber: {}", subscriber.getSubscriberName());
        }
    }

    public void unregisterSubscriber(EventSubscriber subscriber) {
        if (subscriber != null) {
            subscribers.remove(subscriber);
            log.info("Unregistered event subscriber: {}", subscriber.getSubscriberName());
        }
    }

    @Override
    public void publish(EventEnvelope<?> envelope) {
        EventEnvelope<?> prepared = prepareEnvelope(envelope);
        assertValidEnvelope(prepared);
        dispatchInternal(prepared);
    }

    @Override
    public CompletableFuture<Void> publishAsync(EventEnvelope<?> envelope) {
        EventEnvelope<?> prepared = prepareEnvelope(envelope);
        assertValidEnvelope(prepared);

        Map<String, String> mdcContext = MDC.getCopyOfContextMap();
        TenantContextDescriptor tenantContext = TenantContextHolder.getContext();

        return CompletableFuture.runAsync(() -> {
            try {
                if (mdcContext != null) {
                    MDC.setContextMap(mdcContext);
                }
                if (tenantContext != null) {
                    TenantContextHolder.setContext(tenantContext);
                }
                dispatchInternal(prepared);
            } finally {
                MDC.clear();
                TenantContextHolder.clear();
            }
        }, asyncWorkerPool);
    }

    @Override
    public void publishPostCommit(EventEnvelope<?> envelope) {
        EventEnvelope<?> prepared = prepareEnvelope(envelope);
        assertValidEnvelope(prepared);

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        dispatchInternal(prepared);
                    } catch (Exception ex) {
                        log.error("Post-commit event publishing failed for eventId={}: {}",
                                prepared.getEventId(), ex.getMessage(), ex);
                    }
                }
            });
            log.debug("Registered post-commit transaction synchronization for event [{}]", prepared.getEventType());
        } else {
            // Not in an active transaction; dispatch immediately
            dispatchInternal(prepared);
        }
    }

    /**
     * Backwards-compatible publishing bridge for legacy DomainEvent.
     */
    public void publishDomainEvent(DomainEvent domainEvent) {
        if (domainEvent == null) return;
        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.fromDomainEvent(domainEvent);
        publish(envelope);
    }

    private void dispatchInternal(EventEnvelope<?> envelope) {
        totalPublishedCount.incrementAndGet();
        if (observabilityMetrics != null) {
            observabilityMetrics.recordPublish(envelope.getEventType(), envelope.getProducer(), "success");
        }

        log.info("EVENT PUBLISHED: ID={}, Type={}, Producer={}, TenantId={}, CorrelationId={}",
                envelope.getEventId(), envelope.getEventType(), envelope.getProducer(),
                envelope.getTenantId(), envelope.getCorrelationId());

        boolean matchedAny = false;
        for (EventSubscriber subscriber : subscribers) {
            if (subscriber.supports(envelope.getEventType(), envelope.getEventVersion())) {
                matchedAny = true;
                deliverToSubscriber(envelope, subscriber);
            }
        }

        if (!matchedAny) {
            log.debug("No active subscribers for event [{}] (v{})", envelope.getEventType(), envelope.getEventVersion());
        }
    }

    private void deliverToSubscriber(EventEnvelope<?> envelope, EventSubscriber subscriber) {
        String consumerName = subscriber.getSubscriberName();

        // 1. Idempotency Check
        if (idempotencyGuard != null && idempotencyGuard.isDuplicate(envelope.getEventId(), consumerName)) {
            log.warn("IDEMPOTENCY SKIP: Event [{}] already processed by consumer [{}]",
                    envelope.getEventId(), consumerName);
            if (observabilityMetrics != null) {
                observabilityMetrics.recordDuplicate(envelope.getEventType(), consumerName);
            }
            return;
        }

        // 2. Establish Isolated Context for Consumer Execution
        TenantContextDescriptor previousTenant = TenantContextHolder.getContext();
        Map<String, String> previousMdc = MDC.getCopyOfContextMap();

        Instant start = Instant.now();
        int attempt = 0;
        int maxAttempts = retryPolicy != null ? retryPolicy.getMaxAttempts() : 3;
        boolean success = false;

        try {
            // Set consumer MDC
            MDC.put("eventId", envelope.getEventId());
            MDC.put("eventType", envelope.getEventType());
            if (envelope.getCorrelationId() != null) {
                MDC.put("correlationId", envelope.getCorrelationId());
            }

            // Set consumer TenantContext
            if (envelope.getTenantId() != null) {
                TenantContextDescriptor eventTenantContext = TenantContextDescriptor.builder()
                        .tenantId(envelope.getTenantId())
                        .tenantName("Tenant-" + envelope.getTenantId())
                        .userEmail("event-bus@system")
                        .explicitTenantRequest(true)
                        .build();
                TenantContextHolder.setContext(eventTenantContext);
            }

            // 3. Resilient Execution with Retry and Backoff
            while (attempt < maxAttempts && !success) {
                attempt++;
                try {
                    subscriber.handle(envelope);
                    success = true;
                    totalConsumedCount.incrementAndGet();

                    if (idempotencyGuard != null) {
                        idempotencyGuard.markProcessed(envelope.getEventId(), consumerName);
                    }
                    if (observabilityMetrics != null) {
                        observabilityMetrics.recordConsume(envelope.getEventType(), consumerName, "success");
                        observabilityMetrics.recordDuration(envelope.getEventType(), consumerName,
                                Duration.between(start, Instant.now()));
                    }

                    log.debug("EVENT CONSUMED: ID={}, Type={}, Consumer={}, Attempt={}",
                            envelope.getEventId(), envelope.getEventType(), consumerName, attempt);

                } catch (Throwable ex) {
                    log.warn("Consumer [{}] failed processing event [{}] (attempt {}/{}): {}",
                            consumerName, envelope.getEventId(), attempt, maxAttempts, ex.getMessage());

                    boolean canRetry = retryPolicy != null && retryPolicy.isRetryable(ex) && attempt < maxAttempts;
                    if (canRetry) {
                        Duration backoff = retryPolicy.calculateBackoff(attempt);
                        try {
                            Thread.sleep(backoff.toMillis());
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                            break;
                        }
                    } else {
                        // Max retries exhausted or non-retryable fatal error -> Quarantine
                        totalFailedCount.incrementAndGet();
                        if (quarantineRegistry != null) {
                            quarantineRegistry.recordQuarantine(envelope, consumerName, ex.getMessage(), ex, attempt);
                        }
                        if (observabilityMetrics != null) {
                            observabilityMetrics.recordConsume(envelope.getEventType(), consumerName, "failure");
                            observabilityMetrics.recordQuarantine(envelope.getEventType(), ex.getClass().getSimpleName());
                        }
                        break;
                    }
                }
            }

        } finally {
            // 4. Guaranteed Boundary Cleanup: Zero Tenant / MDC Leakage Across Threads
            if (previousMdc != null) {
                MDC.setContextMap(previousMdc);
            } else {
                MDC.clear();
            }

            if (previousTenant != null) {
                TenantContextHolder.setContext(previousTenant);
            } else {
                TenantContextHolder.clear();
            }
        }
    }

    private EventEnvelope<?> prepareEnvelope(EventEnvelope<?> envelope) {
        if (envelope == null) return null;

        String correlationId = envelope.getCorrelationId();
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = CorrelationContext.getCorrelationId();
            if (correlationId == null || correlationId.isBlank()) {
                correlationId = UUID.randomUUID().toString();
            }
        }

        Long tenantId = envelope.getTenantId();
        if (tenantId == null) {
            tenantId = TenantContextHolder.getTenantId();
        }

        String producer = envelope.getProducer();
        if (producer == null || producer.isBlank()) {
            producer = "hyrrapp-core";
        }

        return envelope.toBuilder()
                .correlationId(correlationId)
                .tenantId(tenantId)
                .producer(producer)
                .build();
    }

    private void assertValidEnvelope(EventEnvelope<?> envelope) {
        if (envelope == null) {
            throw new IllegalArgumentException("Event envelope cannot be null");
        }
        if (envelope.getEventId() == null || envelope.getEventId().isBlank()) {
            throw new IllegalArgumentException("Event envelope eventId is required");
        }
        if (envelope.getEventType() == null || envelope.getEventType().isBlank()) {
            throw new IllegalArgumentException("Event envelope eventType is required");
        }
        if (envelope.getOccurredAt() == null) {
            throw new IllegalArgumentException("Event envelope occurredAt timestamp is required");
        }
        if (envelope.getProducer() == null || envelope.getProducer().isBlank()) {
            throw new IllegalArgumentException("Event envelope producer is required");
        }
    }

    public long getTotalPublishedCount() {
        return totalPublishedCount.get();
    }

    public long getTotalConsumedCount() {
        return totalConsumedCount.get();
    }

    public long getTotalFailedCount() {
        return totalFailedCount.get();
    }

    public int getSubscriberCount() {
        return subscribers.size();
    }

    @PreDestroy
    public void shutdown() {
        asyncWorkerPool.shutdown();
        try {
            if (!asyncWorkerPool.awaitTermination(5, TimeUnit.SECONDS)) {
                asyncWorkerPool.shutdownNow();
            }
        } catch (InterruptedException e) {
            asyncWorkerPool.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
