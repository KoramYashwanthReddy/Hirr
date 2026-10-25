package com.hyrrapp.modules.integration.webhook.inbound.entity;

import com.hyrrapp.modules.integration.webhook.inbound.model.InboundWebhookStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "inbound_webhook_events",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_inbound_webhook_provider_event", columnNames = {"provider", "event_id"})
        },
        indexes = {
                @Index(name = "idx_inbound_webhook_tenant", columnList = "tenant_id"),
                @Index(name = "idx_inbound_webhook_status", columnList = "status"),
                @Index(name = "idx_inbound_webhook_received_at", columnList = "received_at DESC"),
                @Index(name = "idx_inbound_webhook_provider", columnList = "provider")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InboundWebhookEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, length = 128)
    private String eventId;

    @Column(name = "provider", nullable = false, length = 64)
    private String provider;

    @Column(name = "tenant_id", length = 64)
    private String tenantId;

    @Column(name = "instance_id")
    private Long instanceId;

    @Column(name = "event_type", length = 128)
    private String eventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private InboundWebhookStatus status = InboundWebhookStatus.RECEIVED;

    @Column(name = "signature_verified", nullable = false)
    @Builder.Default
    private boolean signatureVerified = false;

    @Column(name = "payload_summary", length = 2000)
    private String payloadSummary;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(name = "received_at", nullable = false)
    @Builder.Default
    private LocalDateTime receivedAt = LocalDateTime.now();

    @Column(name = "processed_at")
    private LocalDateTime processedAt;
}
