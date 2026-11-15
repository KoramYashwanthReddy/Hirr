package com.hyrrapp.modules.support.omnichannel.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_omnichannel_messages")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OmnichannelMessageEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "message_id", nullable = false, unique = true, length = 64)
    private String messageId;

    @Column(name = "conversation_id", nullable = false, length = 64)
    private String conversationId;

    @Column(name = "ticket_reference", nullable = false, length = 64)
    private String ticketReference;

    @Column(name = "company_id", nullable = false, length = 128)
    @Builder.Default
    private String companyId = "GLOBAL";

    @Column(name = "channel_id", nullable = false, length = 64)
    private String channelId;

    @Column(name = "direction", nullable = false, length = 16)
    private String direction;

    @Column(name = "visibility", nullable = false, length = 32)
    @Builder.Default
    private String visibility = "PUBLIC";

    @Column(name = "sender_user_id")
    private Long senderUserId;

    @Column(name = "sender_identity", nullable = false, length = 256)
    private String senderIdentity;

    @Column(name = "sender_name", length = 128)
    private String senderName;

    @Column(name = "sender_role", nullable = false, length = 64)
    private String senderRole;

    @Column(name = "recipient_identity", nullable = false, length = 256)
    private String recipientIdentity;

    @Column(name = "sanitized_content", nullable = false, columnDefinition = "TEXT")
    private String sanitizedContent;

    @Column(name = "content_type", nullable = false, length = 64)
    @Builder.Default
    private String contentType = "TEXT_PLAIN";

    @Column(name = "external_message_id", length = 192)
    private String externalMessageId;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 128)
    private String idempotencyKey;

    @Column(name = "reply_to_message_id", length = 192)
    private String replyToMessageId;

    @Column(name = "correlation_id", nullable = false, length = 128)
    private String correlationId;

    @Column(name = "attachment_refs_csv", length = 512)
    private String attachmentRefsCsv;

    @Column(name = "delivery_status", nullable = false, length = 32)
    private String deliveryStatus;

    @Column(name = "failure_category", length = 64)
    private String failureCategory;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "attempt_count", nullable = false)
    @Builder.Default
    private int attemptCount = 1;

    @Column(name = "max_attempts", nullable = false)
    @Builder.Default
    private int maxAttempts = 3;

    @Column(name = "retry_eligible", nullable = false)
    @Builder.Default
    private boolean retryEligible = false;

    @Column(name = "reconciliation_required", nullable = false)
    @Builder.Default
    private boolean reconciliationRequired = false;

    @Column(name = "received_at")
    private Instant receivedAt;

    @Column(name = "queued_at")
    private Instant queuedAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "read_at")
    private Instant readAt;

    @Column(name = "failed_at")
    private Instant failedAt;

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

