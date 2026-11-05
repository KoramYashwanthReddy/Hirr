package com.hyrrapp.notification.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Module 13: Service-Owned Consumer Inbox Entity for hyrrapp-notification-service.
 *
 * Maps to table notification_consumer_inbox with unique constraint
 * uk_notif_inbox_event_consumer (event_id, consumer_name).
 */
@Entity
@Table(
        name = "notification_consumer_inbox",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_notif_inbox_event_consumer", columnNames = {"event_id", "consumer_name"})
        },
        indexes = {
                @Index(name = "idx_notif_inbox_event", columnList = "event_id"),
                @Index(name = "idx_notif_inbox_consumer_status", columnList = "consumer_name, status"),
                @Index(name = "idx_notif_inbox_agg_seq", columnList = "consumer_name, aggregate_id, aggregate_version")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationConsumerInbox {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, length = 255)
    private String eventId;

    @Column(name = "consumer_name", nullable = false, length = 150)
    private String consumerName;

    @Column(name = "tenant_id", length = 128)
    private String tenantId;

    @Column(name = "event_type", length = 100)
    private String eventType;

    @Column(name = "event_version")
    @Builder.Default
    private Integer eventVersion = 1;

    @Column(name = "topic", length = 200)
    private String topic;

    @Column(name = "partition_id")
    private Integer partitionId;

    @Column(name = "kafka_offset")
    private Long kafkaOffset;

    @Column(name = "message_key", length = 255)
    private String messageKey;

    @Column(name = "aggregate_id", length = 255)
    private String aggregateId;

    @Column(name = "aggregate_version")
    private Long aggregateVersion;

    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private String status = "PROCESSING";

    @Column(name = "attempt_count")
    @Builder.Default
    private Integer attemptCount = 1;

    @Column(name = "processing_started_at")
    private LocalDateTime processingStartedAt;

    @Column(name = "processed_at")
    private LocalDateTime processedAt;

    @Column(name = "lease_until")
    private LocalDateTime leaseUntil;

    @Column(name = "last_error", columnDefinition = "TEXT")
    private String lastError;

    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadata;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.status == null) {
            this.status = "PROCESSING";
        }
        if (this.attemptCount == null) {
            this.attemptCount = 1;
        }
    }
}

