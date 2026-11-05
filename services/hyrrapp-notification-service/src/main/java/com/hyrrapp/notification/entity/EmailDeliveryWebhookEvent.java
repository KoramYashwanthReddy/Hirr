package com.hyrrapp.notification.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Module 22: Idempotent, Authenticated Provider Webhook & Delivery-Event Ledger.
 */
@Entity
@Table(
        name = "email_delivery_webhook_events",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_deliv_webhook_prov_evt", columnNames = {"provider_id", "provider_event_id"})
        },
        indexes = {
                @Index(name = "idx_deliv_webhook_msg_id", columnList = "provider_message_id"),
                @Index(name = "idx_deliv_webhook_rec_id", columnList = "delivery_record_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmailDeliveryWebhookEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "provider_id", nullable = false, length = 60)
    private String providerId;

    @Column(name = "provider_event_id", nullable = false, length = 150)
    private String providerEventId;

    @Column(name = "provider_message_id", length = 150)
    private String providerMessageId;

    @Column(name = "delivery_record_id")
    private Long deliveryRecordId;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 40)
    private CanonicalDeliveryEventType eventType;

    @Column(name = "bounce_classification", length = 60)
    private String bounceClassification;

    @Enumerated(EnumType.STRING)
    @Column(name = "processing_outcome", nullable = false, length = 40)
    private WebhookProcessingOutcome processingOutcome;

    @Column(name = "diagnostic_summary", length = 500)
    private String diagnosticSummary;

    @Column(name = "payload_sha256", length = 64)
    private String payloadSha256;

    @Column(name = "provider_timestamp")
    private Long providerTimestamp;

    @Column(name = "processed_at", nullable = false)
    private LocalDateTime processedAt;

    @Column(name = "correlation_id", length = 120)
    private String correlationId;

    @PrePersist
    protected void onCreate() {
        if (this.processedAt == null) {
            this.processedAt = LocalDateTime.now();
        }
    }

    public enum CanonicalDeliveryEventType {
        ACCEPTED,
        DELIVERED,
        DEFERRED,
        SOFT_BOUNCE,
        HARD_BOUNCE,
        COMPLAINT,
        REJECTED
    }

    public enum WebhookProcessingOutcome {
        PROCESSED,
        DEDUPLICATED,
        IGNORED_OUT_OF_ORDER,
        UNMATCHED_MESSAGE_ID
    }
}

