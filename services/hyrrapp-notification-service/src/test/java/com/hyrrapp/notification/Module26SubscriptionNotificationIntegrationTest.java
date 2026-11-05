package com.hyrrapp.notification;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.entity.NotificationConsumerInbox;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.entity.RelatedResourceType;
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

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = NotificationServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 26: Subscription Integration, Lifecycle Events & Notification Contracts Test Suite")
class Module26SubscriptionNotificationIntegrationTest {

    @Autowired
    private NotificationDomainEventConsumer domainEventConsumer;

    @Autowired
    private NotificationConsumerInboxCoordinator inboxCoordinator;

    @Autowired
    private NotificationConsumerInboxRepository inboxRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @BeforeEach
    void setUp() {
        inboxRepository.deleteAll();
        notificationRepository.deleteAll();
    }

    @Test
    @DisplayName("1. Subscription Activated Event: Ingests canonical event and creates SUBSCRIPTION_ACTIVATED notification")
    void testSubscriptionActivatedEventCreatesNotification() {
        String eventId = "evt-sub-act-" + UUID.randomUUID();
        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId(eventId)
                .eventType("subscription.activated")
                .eventVersion(1)
                .producer("hyrrapp-billing-service")
                .occurredAt(Instant.now())
                .correlationId("corr-sub-001")
                .tenantId(2001L)
                .aggregateType("CompanySubscription")
                .aggregateId("5001")
                .payload(Map.of(
                        "subscriptionId", 5001L,
                        "companyId", 2001L,
                        "planCode", "ENTERPRISE_PRO",
                        "planVersion", 1,
                        "billingEmail", "billing@enterprise2001.com"
                ))
                .build();

        domainEventConsumer.handleCanonicalEventEnvelope(envelope);

        // Verify notification created
        List<Notification> notifications = notificationRepository.findAll();
        assertThat(notifications).hasSize(1);
        Notification notif = notifications.get(0);
        assertThat(notif.getType()).isEqualTo(NotificationType.SUBSCRIPTION_ACTIVATED);
        assertThat(notif.getRelatedResourceType()).isEqualTo(RelatedResourceType.SUBSCRIPTION);
        assertThat(notif.getRelatedResourceId()).isEqualTo(5001L);
        assertThat(notif.getTenantId()).isEqualTo(2001L);
        assertThat(notif.getTitle()).isEqualTo("Workspace Subscription Activated");
        assertThat(notif.getMessage()).contains("ENTERPRISE_PRO");
        assertThat(notif.getUserEmail()).isEqualTo("billing@enterprise2001.com");

        // Verify consumer inbox entry marked PROCESSED
        Optional<NotificationConsumerInbox> inboxOpt = inboxRepository.findByEventIdAndConsumerName(
                eventId, NotificationDomainEventConsumer.CONSUMER_NAME);
        assertThat(inboxOpt).isPresent();
        assertThat(inboxOpt.get().getStatus()).isEqualTo(NotificationConsumerInboxCoordinator.STATUS_PROCESSED);
    }

    @Test
    @DisplayName("2. Subscription Plan Changed Event: Ingests event and creates SUBSCRIPTION_UPDATED notification")
    void testSubscriptionPlanChangedEventCreatesNotification() {
        String eventId = "evt-sub-upd-" + UUID.randomUUID();
        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId(eventId)
                .eventType("subscription.plan-changed")
                .eventVersion(1)
                .producer("hyrrapp-billing-service")
                .occurredAt(Instant.now())
                .correlationId("corr-sub-002")
                .tenantId(2002L)
                .aggregateType("CompanySubscription")
                .aggregateId("5002")
                .payload(Map.of(
                        "subscriptionId", 5002L,
                        "companyId", 2002L,
                        "planCode", "PRO_SCALE",
                        "planVersion", 2,
                        "previousStatus", "ACTIVE",
                        "newStatus", "ACTIVE",
                        "transitionReason", "Upgraded from STARTER to PRO_SCALE"
                ))
                .build();

        domainEventConsumer.handleCanonicalEventEnvelope(envelope);

        List<Notification> notifications = notificationRepository.findAll();
        assertThat(notifications).hasSize(1);
        Notification notif = notifications.get(0);
        assertThat(notif.getType()).isEqualTo(NotificationType.SUBSCRIPTION_UPDATED);
        assertThat(notif.getRelatedResourceType()).isEqualTo(RelatedResourceType.SUBSCRIPTION);
        assertThat(notif.getTitle()).isEqualTo("Subscription Plan Updated");
        assertThat(notif.getMessage()).contains("PRO_SCALE");
    }

    @Test
    @DisplayName("3. Subscription Cancelled Event: Ingests cancellation and creates SUBSCRIPTION_CANCELLED notification")
    void testSubscriptionCancelledEventCreatesNotification() {
        String eventId = "evt-sub-can-" + UUID.randomUUID();
        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId(eventId)
                .eventType("subscription.cancelled")
                .eventVersion(1)
                .producer("hyrrapp-billing-service")
                .occurredAt(Instant.now())
                .correlationId("corr-sub-003")
                .tenantId(2003L)
                .aggregateType("CompanySubscription")
                .aggregateId("5003")
                .payload(Map.of(
                        "subscriptionId", 5003L,
                        "companyId", 2003L,
                        "planCode", "PRO",
                        "planVersion", 1,
                        "previousStatus", "ACTIVE",
                        "newStatus", "CANCELLED",
                        "transitionReason", "Consolidating corporate accounts"
                ))
                .build();

        domainEventConsumer.handleCanonicalEventEnvelope(envelope);

        List<Notification> notifications = notificationRepository.findAll();
        assertThat(notifications).hasSize(1);
        Notification notif = notifications.get(0);
        assertThat(notif.getType()).isEqualTo(NotificationType.SUBSCRIPTION_CANCELLED);
        assertThat(notif.getTitle()).isEqualTo("Subscription Cancellation Notice");
        assertThat(notif.getMessage()).contains("Consolidating corporate accounts");
    }

    @Test
    @DisplayName("4. Subscription Expired Event: Ingests expiration and creates SUBSCRIPTION_EXPIRED notification")
    void testSubscriptionExpiredEventCreatesNotification() {
        String eventId = "evt-sub-exp-" + UUID.randomUUID();
        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId(eventId)
                .eventType("subscription.expired")
                .eventVersion(1)
                .producer("hyrrapp-billing-service")
                .occurredAt(Instant.now())
                .correlationId("corr-sub-004")
                .tenantId(2004L)
                .aggregateType("CompanySubscription")
                .aggregateId("5004")
                .payload(Map.of(
                        "subscriptionId", 5004L,
                        "companyId", 2004L,
                        "planCode", "STARTER",
                        "planVersion", 1,
                        "previousStatus", "ACTIVE",
                        "newStatus", "EXPIRED",
                        "transitionReason", "Period lapsed without renewal"
                ))
                .build();

        domainEventConsumer.handleCanonicalEventEnvelope(envelope);

        List<Notification> notifications = notificationRepository.findAll();
        assertThat(notifications).hasSize(1);
        Notification notif = notifications.get(0);
        assertThat(notif.getType()).isEqualTo(NotificationType.SUBSCRIPTION_EXPIRED);
        assertThat(notif.getTitle()).isEqualTo("Subscription Period Expired");
        assertThat(notif.getMessage()).contains("expired");
    }

    @Test
    @DisplayName("5. Cross-Tenant Payload Forgery: Rejects event where payload companyId differs from envelope tenantId")
    void testCrossTenantPayloadMismatchRejected() {
        String eventId = "evt-sub-forge-" + UUID.randomUUID();
        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId(eventId)
                .eventType("subscription.activated")
                .eventVersion(1)
                .producer("hyrrapp-billing-service")
                .occurredAt(Instant.now())
                .correlationId("corr-sub-forged")
                .tenantId(2005L) // Authenticated tenant in envelope
                .aggregateType("CompanySubscription")
                .aggregateId("5005")
                .payload(Map.of(
                        "subscriptionId", 5005L,
                        "companyId", 9999L, // Forged different tenant in payload!
                        "planCode", "ENTERPRISE"
                ))
                .build();

        domainEventConsumer.handleCanonicalEventEnvelope(envelope);

        // Verification: Zero notifications created, attack safely dropped
        assertThat(notificationRepository.findAll()).isEmpty();
        assertThat(inboxRepository.findAll()).isEmpty();
    }

    @Test
    @DisplayName("6. Producer Authorization: Rejects event from unauthorized producer")
    void testUnauthorizedProducerRejected() {
        String eventId = "evt-sub-unauth-" + UUID.randomUUID();
        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId(eventId)
                .eventType("subscription.activated")
                .eventVersion(1)
                .producer("rogue-external-system") // Unauthorized producer
                .occurredAt(Instant.now())
                .correlationId("corr-sub-unauth")
                .tenantId(2006L)
                .aggregateType("CompanySubscription")
                .aggregateId("5006")
                .payload(Map.of(
                        "subscriptionId", 5006L,
                        "companyId", 2006L,
                        "planCode", "FREE"
                ))
                .build();

        domainEventConsumer.handleCanonicalEventEnvelope(envelope);

        assertThat(notificationRepository.findAll()).isEmpty();
        assertThat(inboxRepository.findAll()).isEmpty();
    }

    @Test
    @DisplayName("7. Unsupported Schema Version: Rejects event with schema version > 2")
    void testUnsupportedEventSchemaVersionRejected() {
        String eventId = "evt-sub-ver-" + UUID.randomUUID();
        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId(eventId)
                .eventType("subscription.activated")
                .eventVersion(99) // Unsupported future version
                .producer("hyrrapp-billing-service")
                .occurredAt(Instant.now())
                .correlationId("corr-sub-ver")
                .tenantId(2007L)
                .aggregateType("CompanySubscription")
                .aggregateId("5007")
                .payload(Map.of(
                        "subscriptionId", 5007L,
                        "companyId", 2007L,
                        "planCode", "PRO"
                ))
                .build();

        domainEventConsumer.handleCanonicalEventEnvelope(envelope);

        assertThat(notificationRepository.findAll()).isEmpty();
        assertThat(inboxRepository.findAll()).isEmpty();
    }

    @Test
    @DisplayName("8. Duplicate Delivery Deduplication: Second identical event delivery is suppressed by consumer inbox")
    void testDuplicateSubscriptionEventDeduplicated() {
        String eventId = "evt-sub-dup-" + UUID.randomUUID();
        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId(eventId)
                .eventType("subscription.activated")
                .eventVersion(1)
                .producer("hyrrapp-billing-service")
                .occurredAt(Instant.now())
                .correlationId("corr-sub-dup")
                .tenantId(2008L)
                .aggregateType("CompanySubscription")
                .aggregateId("5008")
                .payload(Map.of(
                        "subscriptionId", 5008L,
                        "companyId", 2008L,
                        "planCode", "PRO",
                        "planVersion", 1
                ))
                .build();

        // First delivery
        domainEventConsumer.handleCanonicalEventEnvelope(envelope);
        assertThat(notificationRepository.findAll()).hasSize(1);

        // Second duplicate delivery
        domainEventConsumer.handleCanonicalEventEnvelope(envelope);
        // Notification count remains exactly 1!
        assertThat(notificationRepository.findAll()).hasSize(1);
    }

    @Test
    @DisplayName("9. Out-of-Order Aggregate Suppression: Older planVersion arriving after newer planVersion is suppressed")
    void testStaleOrOutOfOrderSubscriptionEventSuppressed() {
        String aggId = "5009";

        // Newer event (version 3) arrives first
        String eventIdNewer = "evt-sub-v3-" + UUID.randomUUID();
        EventEnvelope<Map<String, Object>> newerEnvelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId(eventIdNewer)
                .eventType("subscription.plan-changed")
                .eventVersion(1)
                .producer("hyrrapp-billing-service")
                .occurredAt(Instant.now())
                .correlationId("corr-sub-seq-1")
                .tenantId(2009L)
                .aggregateType("CompanySubscription")
                .aggregateId(aggId)
                .payload(Map.of(
                        "subscriptionId", 5009L,
                        "companyId", 2009L,
                        "planCode", "ENTERPRISE_TIER_3",
                        "planVersion", 3
                ))
                .build();

        domainEventConsumer.handleCanonicalEventEnvelope(newerEnvelope);
        assertThat(notificationRepository.findAll()).hasSize(1);

        // Stale older event (version 2) arrives out of order afterwards
        String eventIdStale = "evt-sub-v2-" + UUID.randomUUID();
        EventEnvelope<Map<String, Object>> staleEnvelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId(eventIdStale)
                .eventType("subscription.plan-changed")
                .eventVersion(1)
                .producer("hyrrapp-billing-service")
                .occurredAt(Instant.now().minusSeconds(60))
                .correlationId("corr-sub-seq-2")
                .tenantId(2009L)
                .aggregateType("CompanySubscription")
                .aggregateId(aggId)
                .payload(Map.of(
                        "subscriptionId", 5009L,
                        "companyId", 2009L,
                        "planCode", "TIER_2",
                        "planVersion", 2
                ))
                .build();

        domainEventConsumer.handleCanonicalEventEnvelope(staleEnvelope);

        // Stale event suppressed: notification count still exactly 1
        assertThat(notificationRepository.findAll()).hasSize(1);
        Notification notif = notificationRepository.findAll().get(0);
        assertThat(notif.getMessage()).contains("ENTERPRISE_TIER_3");
    }

    @Test
    @DisplayName("10. Sensitive Security Field Stripping: Strips privilege and secret fields from event payloads")
    void testSensitiveDataStrippingFromPayload() {
        String eventId = "evt-sub-sec-" + UUID.randomUUID();
        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId(eventId)
                .eventType("subscription.activated")
                .eventVersion(1)
                .producer("hyrrapp-billing-service")
                .occurredAt(Instant.now())
                .correlationId("corr-sub-sec")
                .tenantId(2010L)
                .aggregateType("CompanySubscription")
                .aggregateId("5010")
                .payload(Map.of(
                        "subscriptionId", 5010L,
                        "companyId", 2010L,
                        "planCode", "PREMIUM",
                        "password", "secret123",
                        "rawToken", "eyJhbGciOi...",
                        "role", "SUPER_ADMIN"
                ))
                .build();

        domainEventConsumer.handleCanonicalEventEnvelope(envelope);

        List<Notification> notifications = notificationRepository.findAll();
        assertThat(notifications).hasSize(1);
        Notification notif = notifications.get(0);
        assertThat(notif.getMessage()).doesNotContain("secret123");
        assertThat(notif.getMessage()).doesNotContain("eyJhbGci");
        assertThat(notif.getMessage()).doesNotContain("SUPER_ADMIN");
    }
}
