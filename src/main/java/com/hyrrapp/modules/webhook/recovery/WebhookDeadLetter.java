package com.hyrrapp.modules.webhook.recovery;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "webhook_dead_letters", uniqueConstraints = @UniqueConstraint(name = "uk_webhook_dead_letter_delivery", columnNames = "delivery_id"), indexes = @Index(name = "idx_webhook_dead_letter_owner_created", columnList = "owner_user_id,dead_lettered_at"))
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class WebhookDeadLetter {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name="delivery_id", nullable=false, length=64) private String deliveryId;
    @Column(name="endpoint_id", nullable=false) private Long endpointId;
    @Column(name="owner_user_id", nullable=false) private Long ownerUserId;
    @Column(name="event_id", nullable=false, length=255) private String eventId;
    @Column(name="event_type", nullable=false, length=80) private String eventType;
    @Column(name="failure_code", length=60) private String failureCode;
    @Column(name="failure_message", length=500) private String failureMessage;
    @Column(name="last_http_status") private Integer lastHttpStatus;
    @Column(name="attempt_count", nullable=false) private Integer attemptCount;
    @Column(name="first_failed_at") private LocalDateTime firstFailedAt;
    @Column(name="dead_lettered_at", nullable=false) private LocalDateTime deadLetteredAt;
    @Column(name="last_replayed_at") private LocalDateTime lastReplayedAt;
    @Column(name="replay_count", nullable=false) private Integer replayCount;
    @PrePersist void onCreate() { if (deadLetteredAt == null) deadLetteredAt = LocalDateTime.now(); if (replayCount == null) replayCount = 0; }
}
