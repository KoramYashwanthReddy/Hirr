package com.hyrrapp.notification.feedback;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Module 32: Service-owned entity storing recipient feedback on notifications.
 * Enforces recipient authorization, tenant isolation, and single-feedback idempotency.
 */
@Entity
@Table(
        name = "notification_feedbacks",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_notif_feedback_notif_user", columnNames = {"notification_id", "user_id"})
        },
        indexes = {
                @Index(name = "idx_notif_feedback_tenant_type", columnList = "tenant_id, feedback_type"),
                @Index(name = "idx_notif_feedback_user", columnList = "user_id"),
                @Index(name = "idx_notif_feedback_notification", columnList = "notification_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationFeedback {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "notification_id", nullable = false)
    private Long notificationId;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "feedback_type", nullable = false, length = 40)
    private FeedbackType feedbackType;

    @Column(name = "comment", length = 500)
    private String comment;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 40)
    @Builder.Default
    private FeedbackStatus status = FeedbackStatus.SUBMITTED;

    @Column(name = "correlation_id", length = 120)
    private String correlationId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
        if (this.status == null) {
            this.status = FeedbackStatus.SUBMITTED;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

