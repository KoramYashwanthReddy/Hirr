package com.hyrrapp.modules.automation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "outbox_consumer_inbox",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_consumer_inbox_event_consumer", columnNames = {"event_id", "consumer_name"})
        },
        indexes = {
                @Index(name = "idx_consumer_inbox_event", columnList = "event_id"),
                @Index(name = "idx_consumer_inbox_consumer_time", columnList = "consumer_name, processed_at"),
                @Index(name = "idx_consumer_inbox_tenant", columnList = "tenant_id, processed_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConsumerInboxEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, length = 255)
    private String eventId;

    @Column(name = "consumer_name", nullable = false, length = 150)
    private String consumerName;

    @Column(name = "tenant_id", length = 128)
    private String tenantId;

    @Column(name = "processed_at", nullable = false)
    private LocalDateTime processedAt;

    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private String status = "PROCESSED";

    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadata;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.processedAt == null) {
            this.processedAt = LocalDateTime.now();
        }
        if (this.status == null) {
            this.status = "PROCESSED";
        }
    }
}
