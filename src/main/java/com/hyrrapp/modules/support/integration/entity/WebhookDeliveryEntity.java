package com.hyrrapp.modules.support.integration.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "support_webhook_deliveries")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WebhookDeliveryEntity {

    @Id
    @Column(name = "delivery_id", length = 64)
    private String deliveryId;

    @Column(name = "subscription_id", length = 64, nullable = false)
    private String subscriptionId;

    @Column(name = "integration_id", length = 64, nullable = false)
    private String integrationId;

    @Column(name = "event_id", length = 64, nullable = false)
    private String eventId;

    @Column(name = "event_type", length = 64, nullable = false)
    private String eventType;

    @Column(name = "contract_version", length = 32, nullable = false)
    private String contractVersion;

    @Column(name = "destination_url", length = 1000, nullable = false)
    private String destinationUrl;

    @Column(name = "status", length = 32, nullable = false)
    private String status; // QUEUED, PROCESSING, SUCCEEDED, RETRY_WAIT, FAILED, CANCELLED

    @Column(name = "http_status_code")
    private Integer httpStatusCode;

    @Column(name = "response_duration_ms")
    private Long responseDurationMs;

    @Column(name = "attempt_count", nullable = false)
    private Integer attemptCount;

    @Column(name = "max_attempts", nullable = false)
    private Integer maxAttempts;

    @Column(name = "error_category", length = 64)
    private String errorCategory;

    @Column(name = "safe_error_summary", length = 500)
    private String safeErrorSummary;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "created_at")
    private Instant createdAt;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (status == null) status = "QUEUED";
        if (attemptCount == null) attemptCount = 0;
        if (maxAttempts == null) maxAttempts = 3;
    }
}

