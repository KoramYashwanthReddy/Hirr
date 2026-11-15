package com.hyrrapp.common.financial.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "app_financial_webhook_events")
public class FinancialWebhookEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 64)
    private String eventId;

    @Column(name = "provider", nullable = false, length = 64)
    @Builder.Default
    private String provider = "RAZORPAY";

    @Column(name = "provider_event_id", unique = true, length = 128)
    private String providerEventId;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "signature", length = 256)
    private String signature;

    @Column(name = "signature_status", nullable = false, length = 32)
    @Builder.Default
    private String signatureStatus = "VERIFIED";

    @Column(name = "payload_json", nullable = false, columnDefinition = "TEXT")
    private String payloadJson;

    @Column(name = "processing_status", nullable = false, length = 32)
    @Builder.Default
    private String processingStatus = "PROCESSED";

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "received_at", nullable = false)
    @Builder.Default
    private Instant receivedAt = Instant.now();

    @Column(name = "processed_at")
    private Instant processedAt;
}

