package com.hyrrapp.notification.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Canonical Notification Domain Entity (Module 11).
 * Represents a notification request, its recipient, category, channel intent,
 * multi-tenant boundary, and lifecycle state.
 */
@Entity
@Table(
        name = "notifications",
        indexes = {
                @Index(name = "idx_notifications_user_id", columnList = "user_id"),
                @Index(name = "idx_notifications_user_lifecycle", columnList = "user_id, lifecycle_status"),
                @Index(name = "idx_notifications_tenant_id", columnList = "tenant_id"),
                @Index(name = "idx_notifications_user_created", columnList = "user_id, created_at"),
                @Index(name = "idx_notifications_user_status_created", columnList = "user_id, status, created_at"),
                @Index(name = "idx_notifications_lifecycle", columnList = "lifecycle_status"),
                @Index(name = "idx_notifications_tenant_user_created", columnList = "tenant_id, user_id, created_at"),
                @Index(name = "idx_notifications_lifecycle_expires", columnList = "lifecycle_status, expires_at"),
                @Index(name = "idx_notifications_retention_cleanup", columnList = "lifecycle_status, updated_at"),
                @Index(name = "uk_notifications_idempotency", columnList = "idempotency_key", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "user_email")
    private String userEmail;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 50)
    private NotificationType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 50)
    @Builder.Default
    private NotificationChannel channel = NotificationChannel.IN_APP;

    @Enumerated(EnumType.STRING)
    @Column(name = "lifecycle_status", nullable = false, length = 30)
    @Builder.Default
    private NotificationLifecycleStatus lifecycleStatus = NotificationLifecycleStatus.ACCEPTED;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 20)
    @Builder.Default
    private NotificationPriority priority = NotificationPriority.NORMAL;

    @Column(name = "policy_key", length = 100)
    private String policyKey;

    @Column(name = "policy_version")
    private Integer policyVersion;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "message", nullable = false, length = 2000)
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private NotificationStatus status = NotificationStatus.UNREAD;

    @Enumerated(EnumType.STRING)
    @Column(name = "related_resource_type", length = 50)
    private RelatedResourceType relatedResourceType;

    @Column(name = "related_resource_id")
    private Long relatedResourceId;

    @Column(name = "idempotency_key", length = 255, unique = true)
    private String idempotencyKey;

    @Column(name = "source_event_id", length = 128)
    private String sourceEventId;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "read_at")
    private LocalDateTime readAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = this.createdAt;
        }
        if (this.status == null) {
            this.status = NotificationStatus.UNREAD;
        }
        if (this.channel == null) {
            this.channel = NotificationChannel.IN_APP;
        }
        if (this.lifecycleStatus == null) {
            this.lifecycleStatus = NotificationLifecycleStatus.ACCEPTED;
        }
        if (this.priority == null) {
            this.priority = NotificationPriority.NORMAL;
        }
        if (this.version == null) {
            this.version = 0L;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
