package com.hyrrapp.notification.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "notification_delivery_records",
        indexes = {
                @Index(name = "idx_deliv_rec_user_id", columnList = "user_id"),
                @Index(name = "idx_deliv_rec_status", columnList = "status"),
                @Index(name = "idx_deliv_rec_channel", columnList = "channel"),
                @Index(name = "idx_deliv_rec_created", columnList = "created_at"),
                @Index(name = "idx_deliv_rec_idempotency", columnList = "idempotency_key"),
                @Index(name = "idx_deliv_rec_notification_id", columnList = "notification_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationDeliveryRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "notification_id")
    private Long notificationId;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "recipient_email")
    private String recipientEmail;

    @Column(name = "sender_identity", length = 255)
    private String senderIdentity;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 30)
    private NotificationChannel channel;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private DeliveryStatus status;

    @Column(name = "submission_state", length = 40)
    private String submissionState;

    @Column(name = "provider_id", length = 60)
    private String providerId;

    @Column(name = "error_code", length = 60)
    private String errorCode;

    @Column(name = "template_id", length = 100)
    private String templateId;

    @Column(name = "template_version", length = 30)
    private String templateVersion;

    @Column(name = "correlation_id", length = 120)
    private String correlationId;

    @Column(name = "payload_sha256", length = 64)
    private String payloadSha256;

    @Column(name = "subject", length = 300)
    private String subject;

    @Column(name = "email_type", length = 60)
    private String emailType;

    @Column(name = "provider_message_id", length = 100)
    private String providerMessageId;

    @Column(name = "attempt_count", nullable = false)
    @Builder.Default
    private int attemptCount = 1;

    @Column(name = "failure_reason", length = 1000)
    private String failureReason;

    @Column(name = "idempotency_key", length = 255)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "last_attempt_at")
    private LocalDateTime lastAttemptAt;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "delivered_at")
    private LocalDateTime deliveredAt;

    @Column(name = "failed_at")
    private LocalDateTime failedAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.status == null) {
            this.status = DeliveryStatus.QUEUED;
        }
    }

    public enum DeliveryStatus {
        QUEUED,
        SENT,
        DELIVERED,
        FAILED,
        SUPPRESSED
    }
}
