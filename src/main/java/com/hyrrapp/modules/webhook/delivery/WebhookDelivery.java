package com.hyrrapp.modules.webhook.delivery;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "webhook_deliveries", uniqueConstraints = {
        @UniqueConstraint(name = "uk_webhook_delivery_event_endpoint", columnNames = {"event_id", "endpoint_id"})
}, indexes = {
        @Index(name = "idx_webhook_delivery_claim", columnList = "status,next_attempt_at,claim_until"),
        @Index(name = "idx_webhook_delivery_endpoint_created", columnList = "endpoint_id,created_at")
})
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class WebhookDelivery {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name="delivery_id", nullable=false, unique=true, length=64) private String deliveryId;
    @Column(name="event_id", nullable=false, length=255) private String eventId;
    @Column(name="endpoint_id", nullable=false) private Long endpointId;
    @Column(name="event_type", nullable=false, length=80) private String eventType;
    @Column(name="payload", nullable=false, columnDefinition="TEXT") private String payload;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=30) private WebhookDeliveryStatus status;
    @Column(name="attempt_count", nullable=false) private Integer attemptCount;
    @Column(name="max_attempts", nullable=false) private Integer maxAttempts;
    @Column(name="next_attempt_at", nullable=false) private LocalDateTime nextAttemptAt;
    @Column(name="claimed_at") private LocalDateTime claimedAt;
    @Column(name="claim_until") private LocalDateTime claimUntil;
    @Column(name="claim_token", length=64) private String claimToken;
    @Column(name="last_http_status") private Integer lastHttpStatus;
    @Column(name="failure_code", length=60) private String failureCode;
    @Column(name="failure_message", length=500) private String failureMessage;
    @Column(name="created_at", nullable=false, updatable=false) private LocalDateTime createdAt;
    @Column(name="completed_at") private LocalDateTime completedAt;
    @Column(name="last_failure_at") private LocalDateTime lastFailureAt;
    @Column(name="replay_count", nullable=false) private Integer replayCount;
    @Column(name="endpoint_config_version", nullable=false) private Integer endpointConfigVersion;
    @Version private Long version;

    @PrePersist void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (nextAttemptAt == null) nextAttemptAt = createdAt;
        if (status == null) status = WebhookDeliveryStatus.PENDING;
        if (attemptCount == null) attemptCount = 0;
        if (maxAttempts == null) maxAttempts = 5;
        if (replayCount == null) replayCount = 0;
        if (endpointConfigVersion == null) endpointConfigVersion = 0;
    }
}
