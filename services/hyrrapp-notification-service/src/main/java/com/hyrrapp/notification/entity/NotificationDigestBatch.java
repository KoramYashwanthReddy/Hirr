package com.hyrrapp.notification.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Module 23: Notification Digest Batch Entity.
 * Represents a consolidated summary batch for a recipient within a specific scheduling window.
 */
@Entity
@Table(
        name = "notification_digest_batches",
        indexes = {
                @Index(name = "idx_digest_batch_user_created", columnList = "user_id, created_at"),
                @Index(name = "idx_digest_batch_status", columnList = "status"),
                @Index(name = "uk_digest_batch_key", columnList = "batch_key", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationDigestBatch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "recipient_email", nullable = false)
    private String recipientEmail;

    @Column(name = "batch_key", nullable = false, length = 150, unique = true)
    private String batchKey;

    @Column(name = "frequency", nullable = false, length = 30)
    @Builder.Default
    private String frequency = "DAILY";

    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private String status = "PENDING"; // PENDING, PROCESSING, DELIVERED, SUPPRESSED, FAILED, EMPTY

    @Column(name = "item_count", nullable = false)
    @Builder.Default
    private int itemCount = 0;

    @Column(name = "window_start", nullable = false)
    private LocalDateTime windowStart;

    @Column(name = "window_end", nullable = false)
    private LocalDateTime windowEnd;

    @Column(name = "delivery_record_id")
    private Long deliveryRecordId;

    @Column(name = "error_reason", length = 500)
    private String errorReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "processed_at")
    private LocalDateTime processedAt;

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
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

