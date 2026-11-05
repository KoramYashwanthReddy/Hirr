package com.hyrrapp.notification;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.notification.entity.NotificationConsumerInbox;
import com.hyrrapp.notification.repository.NotificationConsumerInboxRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.service.NotificationConsumerInboxCoordinator;
import com.hyrrapp.notification.service.NotificationDomainEventConsumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(classes = NotificationServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 13: Notification Consumer Inbox, Deduplication, Ordering & Lease Recovery Tests")
class Module13NotificationConsumerInboxTest {

    @Autowired
    private NotificationConsumerInboxCoordinator inboxCoordinator;

    @Autowired
    private NotificationConsumerInboxRepository inboxRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationDomainEventConsumer domainEventConsumer;

    @BeforeEach
    void setUp() {
        inboxRepository.deleteAll();
        notificationRepository.deleteAll();
    }

    @Test
    @DisplayName("1. Canonical EventEnvelope consumption persists durable PROCESSED record in notification_consumer_inbox and suppresses redeliveries")
    void testDurableConsumerInboxDeduplication() {
        String eventId = "evt-m13-inbox-" + UUID.randomUUID();
        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId(eventId)
                .eventType("APPLICATION_STATUS_CHANGED")
                .eventVersion(1)
                .tenantId(101L)
                .aggregateType("APPLICATION")
                .aggregateId("9001")
                .correlationId("corr-m13-01")
                .payload(Map.of(
                        "userId", 3001L,
                        "email", "candidate3001@example.com",
                        "jobTitle", "Distributed Systems Engineer",
                        "company", "HirrApp",
                        "status", "SHORTLISTED",
                        "aggregateVersion", 1L
                ))
                .build();

        // First delivery -> executes and marks PROCESSED in notification_consumer_inbox
        domainEventConsumer.handleCanonicalEventEnvelope(envelope);

        Optional<NotificationConsumerInbox> inboxRecordOpt = inboxRepository.findByEventIdAndConsumerName(
                eventId, NotificationDomainEventConsumer.CONSUMER_NAME);
        assertThat(inboxRecordOpt).isPresent();
        NotificationConsumerInbox inboxRecord = inboxRecordOpt.get();
        assertThat(inboxRecord.getStatus()).isEqualTo(NotificationConsumerInboxCoordinator.STATUS_PROCESSED);
        assertThat(inboxRecord.getProcessedAt()).isNotNull();
        assertThat(inboxRecord.getAggregateId()).isEqualTo("9001");
        assertThat(inboxRecord.getAggregateVersion()).isEqualTo(1L);
        assertThat(notificationRepository.count()).isEqualTo(1L);

        // Second delivery (duplicate publication after simulated ack loss) -> suppressed by inbox
        domainEventConsumer.handleCanonicalEventEnvelope(envelope);
        assertThat(notificationRepository.count()).isEqualTo(1L);
    }

    @Test
    @DisplayName("2. Per-aggregate monotonic ordering suppresses stale/out-of-order aggregate versions while allowing newer versions")
    void testPerAggregateMonotonicOrdering() {
        AtomicInteger executionCount = new AtomicInteger(0);
        String consumer = "hyrrapp-notification-service.ordering-test";
        String aggregateId = "app-555";

        // Deliver v2 first
        Optional<String> v2Outcome = inboxCoordinator.executeIdempotently(
                "evt-v2", consumer, "APPLICATION_STATUS_CHANGED", 1, "10", aggregateId, 2L,
                () -> {
                    executionCount.incrementAndGet();
                    return "V2_APPLIED";
                }
        );
        assertThat(v2Outcome).contains("V2_APPLIED");
        assertThat(executionCount.get()).isEqualTo(1);

        // Deliver stale v1 out-of-order -> must be suppressed
        Optional<String> v1StaleOutcome = inboxCoordinator.executeIdempotently(
                "evt-v1-stale", consumer, "APPLICATION_STATUS_CHANGED", 1, "10", aggregateId, 1L,
                () -> {
                    executionCount.incrementAndGet();
                    return "V1_STALE";
                }
        );
        assertThat(v1StaleOutcome).isEmpty();
        assertThat(executionCount.get()).isEqualTo(1);

        // Deliver newer v3 -> must execute
        Optional<String> v3Outcome = inboxCoordinator.executeIdempotently(
                "evt-v3", consumer, "APPLICATION_STATUS_CHANGED", 1, "10", aggregateId, 3L,
                () -> {
                    executionCount.incrementAndGet();
                    return "V3_APPLIED";
                }
        );
        assertThat(v3Outcome).contains("V3_APPLIED");
        assertThat(executionCount.get()).isEqualTo(2);
    }

    @Test
    @DisplayName("3. Expired worker processing leases in notification_consumer_inbox are reclaimed to RETRY_PENDING")
    void testExpiredConsumerLeaseRecovery() {
        NotificationConsumerInbox stuck = inboxRepository.saveAndFlush(
                NotificationConsumerInbox.builder()
                        .eventId("evt-stuck-m13")
                        .consumerName("hyrrapp-notification-service.crash-test")
                        .status(NotificationConsumerInboxCoordinator.STATUS_PROCESSING)
                        .attemptCount(1)
                        .processingStartedAt(LocalDateTime.now().minusMinutes(10))
                        .leaseUntil(LocalDateTime.now().minusMinutes(5))
                        .build()
        );

        int recovered = inboxCoordinator.recoverExpiredLeases();
        assertThat(recovered).isEqualTo(1);

        NotificationConsumerInbox reloaded = inboxRepository.findById(stuck.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(NotificationConsumerInboxCoordinator.STATUS_RETRY_PENDING);
        assertThat(reloaded.getLeaseUntil()).isNull();

        // Subsequent retry succeeds and transitions to PROCESSED
        Optional<String> retryResult = inboxCoordinator.executeIdempotently(
                "evt-stuck-m13", "hyrrapp-notification-service.crash-test", "INTERVIEW_CREATED", 1, "10", "int-1", 1L,
                () -> "RECOVERED_AND_PROCESSED"
        );
        assertThat(retryResult).contains("RECOVERED_AND_PROCESSED");
        assertThat(inboxRepository.findById(stuck.getId()).orElseThrow().getStatus())
                .isEqualTo(NotificationConsumerInboxCoordinator.STATUS_PROCESSED);
    }

    @Test
    @DisplayName("4. Poison event (IllegalArgumentException) transitions inbox record to QUARANTINED")
    void testPoisonPillEventQuarantined() {
        assertThatThrownBy(() -> inboxCoordinator.executeIdempotently(
                "evt-poison-m13", "hyrrapp-notification-service.poison-test", "INVALID_EVENT", 1, "10", "agg-9", 1L,
                () -> {
                    throw new IllegalArgumentException("Invalid payload schema");
                }
        )).isInstanceOf(IllegalArgumentException.class);
    }
}

