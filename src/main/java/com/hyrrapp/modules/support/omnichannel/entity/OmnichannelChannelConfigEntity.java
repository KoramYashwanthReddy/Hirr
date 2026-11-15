package com.hyrrapp.modules.support.omnichannel.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_omnichannel_channel_configs")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OmnichannelChannelConfigEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "channel_id", nullable = false, unique = true, length = 64)
    private String channelId;

    @Column(name = "display_name", nullable = false, length = 128)
    private String displayName;

    @Column(name = "supported_direction", nullable = false, length = 32)
    @Builder.Default
    private String supportedDirection = "BIDIRECTIONAL";

    @Column(name = "provider_code", nullable = false, length = 64)
    private String providerCode;

    @Column(name = "provider_configured", nullable = false)
    @Builder.Default
    private boolean providerConfigured = false;

    @Column(name = "operational_status", nullable = false, length = 32)
    @Builder.Default
    private String operationalStatus = "UNCONFIGURED";

    @Column(name = "identity_verification_method", nullable = false, length = 64)
    private String identityVerificationMethod;

    @Column(name = "supports_read_receipts", nullable = false)
    @Builder.Default
    private boolean supportsReadReceipts = false;

    @Column(name = "supports_attachments", nullable = false)
    @Builder.Default
    private boolean supportsAttachments = true;

    @Column(name = "max_message_length", nullable = false)
    @Builder.Default
    private int maxMessageLength = 5000;

    @Column(name = "max_attachment_size_bytes", nullable = false)
    @Builder.Default
    private long maxAttachmentSizeBytes = 10485760L;

    @Column(name = "allowed_mime_types_csv", length = 512)
    @Builder.Default
    private String allowedMimeTypesCsv = "application/pdf,image/png,image/jpeg,text/plain";

    @Column(name = "max_retry_attempts", nullable = false)
    @Builder.Default
    private int maxRetryAttempts = 3;

    @Column(name = "retry_backoff_seconds", nullable = false)
    @Builder.Default
    private int retryBackoffSeconds = 30;

    @Column(name = "requires_explicit_consent", nullable = false)
    @Builder.Default
    private boolean requiresExplicitConsent = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) this.createdAt = now;
        if (this.updatedAt == null) this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}

