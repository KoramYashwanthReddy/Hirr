package com.hyrrapp.modules.support.omnichannel.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_omnichannel_webhook_events")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OmnichannelWebhookEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "webhook_event_id", nullable = false, length = 128)
    private String webhookEventId;

    @Column(name = "provider_code", nullable = false, length = 64)
    private String providerCode;

    @Column(name = "channel_id", nullable = false, length = 64)
    private String channelId;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "external_message_id", length = 192)
    private String externalMessageId;

    @Column(name = "signature_verified", nullable = false)
    @Builder.Default
    private boolean signatureVerified = true;

    @Column(name = "processing_outcome", nullable = false, length = 64)
    private String processingOutcome;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    @PrePersist
    protected void onCreate() {
        if (this.receivedAt == null) {
            this.receivedAt = Instant.now();
        }
    }
}

