package com.hyrrapp.modules.support.integration.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "support_inbound_webhook_records")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InboundWebhookRecordEntity {

    @Id
    @Column(name = "record_id", length = 64)
    private String recordId;

    @Column(name = "integration_id", length = 64, nullable = false)
    private String integrationId;

    @Column(name = "event_id", length = 64, nullable = false)
    private String eventId;

    @Column(name = "event_type", length = 64, nullable = false)
    private String eventType;

    @Column(name = "contract_version", length = 32, nullable = false)
    private String contractVersion;

    @Column(name = "idempotency_key", length = 255, nullable = false)
    private String idempotencyKey;

    @Column(name = "status", length = 32, nullable = false)
    private String status; // RECEIVED, PROCESSED, DUPLICATE, REJECTED

    @Column(name = "rejection_reason", length = 255)
    private String rejectionReason;

    @Column(name = "payload_json", columnDefinition = "TEXT")
    private String payloadJson;

    @Column(name = "created_at")
    private Instant createdAt;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (status == null) status = "PROCESSED";
    }
}

