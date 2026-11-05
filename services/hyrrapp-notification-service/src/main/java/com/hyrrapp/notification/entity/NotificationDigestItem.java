package com.hyrrapp.notification.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Module 23: Association entity linking a notification to a digest batch.
 * Guarantees that a notification is uniquely included in at most one digest batch.
 */
@Entity
@Table(
        name = "notification_digest_items",
        indexes = {
                @Index(name = "idx_digest_items_batch", columnList = "batch_id"),
                @Index(name = "uk_digest_items_notif", columnList = "notification_id", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationDigestItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "batch_id", nullable = false)
    private Long batchId;

    @Column(name = "notification_id", nullable = false, unique = true)
    private Long notificationId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}

