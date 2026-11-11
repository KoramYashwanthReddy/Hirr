package com.hyrrapp.modules.referral.notification.entity;

import com.hyrrapp.modules.notification.entity.NotificationType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Audit log recording the discrete delivery lifecycle of referral domain notifications.
 * Preserves the distinction between logical notification creation, email submission,
 * and channel delivery.
 */
@Entity
@Table(
        name = "referral_notification_logs",
        indexes = {
                @Index(name = "idx_ref_notif_log_user_created", columnList = "recipient_user_id, created_at DESC"),
                @Index(name = "idx_ref_notif_log_event_id", columnList = "event_id"),
                @Index(name = "idx_ref_notif_log_tenant_type", columnList = "tenant_id, notification_type"),
                @Index(name = "idx_ref_notif_log_idempotency", columnList = "idempotency_key", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralNotificationLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, length = 128)
    private String eventId;

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_type", nullable = false, length = 64)
    private NotificationType notificationType;

    @Column(name = "recipient_user_id", nullable = false)
    private Long recipientUserId;

    @Column(name = "recipient_email", length = 255)
    private String recipientEmail;

    @Column(name = "tenant_id", nullable = false, length = 64)
    @Builder.Default
    private String tenantId = "default";

    @Column(name = "in_app_notification_id")
    private Long inAppNotificationId;

    @Column(name = "in_app_delivered", nullable = false)
    @Builder.Default
    private boolean inAppDelivered = false;

    @Column(name = "email_message_id")
    private Long emailMessageId;

    @Column(name = "email_status", length = 32)
    @Builder.Default
    private String emailStatus = "NOT_REQUESTED";

    @Column(name = "attempt_count", nullable = false)
    @Builder.Default
    private int attemptCount = 1;

    @Column(name = "last_error", columnDefinition = "TEXT")
    private String lastError;

    @Column(name = "idempotency_key", nullable = false, length = 160, unique = true)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        this.updatedAt = LocalDateTime.now();
        if (this.tenantId == null || this.tenantId.isBlank()) {
            this.tenantId = "default";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

