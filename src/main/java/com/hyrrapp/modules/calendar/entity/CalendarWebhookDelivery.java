package com.hyrrapp.modules.calendar.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "calendar_webhook_deliveries",
        indexes = {
                @Index(name = "idx_cal_webhook_provider_delivery", columnList = "provider, delivery_id", unique = true),
                @Index(name = "idx_cal_webhook_status", columnList = "status"),
                @Index(name = "idx_cal_webhook_received_at", columnList = "received_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CalendarWebhookDelivery {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", nullable = false, length = 30)
    private CalendarProvider provider;

    @Column(name = "delivery_id", nullable = false, length = 255)
    private String deliveryId;

    @Column(name = "event_type", length = 100)
    private String eventType;

    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private String status = "PROCESSED";

    @Column(name = "signature_verified", nullable = false)
    @Builder.Default
    private boolean signatureVerified = false;

    @Column(name = "payload_summary", length = 1000)
    private String payloadSummary;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "received_at", nullable = false, updatable = false)
    private LocalDateTime receivedAt;

    @Column(name = "processed_at")
    private LocalDateTime processedAt;

    @PrePersist
    protected void onCreate() {
        if (this.receivedAt == null) {
            this.receivedAt = LocalDateTime.now();
        }
        if (this.processedAt == null) {
            this.processedAt = LocalDateTime.now();
        }
        if (this.status == null) {
            this.status = "PROCESSED";
        }
    }
}

