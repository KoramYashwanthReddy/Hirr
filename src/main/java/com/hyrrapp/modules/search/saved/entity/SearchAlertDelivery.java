package com.hyrrapp.modules.search.saved.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Deduplication ledger tracking previously notified search results per saved search (Module 72).
 * Ensures users are only notified about newly matching items and never receive duplicate alerts.
 */
@Entity
@Table(
        name = "search_alert_deliveries",
        indexes = {
                @Index(name = "idx_alert_deliveries_search_result", columnList = "saved_search_id, result_id"),
                @Index(name = "idx_alert_deliveries_user", columnList = "user_id"),
                @Index(name = "idx_alert_deliveries_search_delivered", columnList = "saved_search_id, delivered_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SearchAlertDelivery {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "saved_search_id", nullable = false)
    private Long savedSearchId;

    @Column(name = "result_id", nullable = false, length = 128)
    private String resultId;

    @Column(name = "result_type", nullable = false, length = 50)
    private String resultType;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 255)
    private String idempotencyKey;

    @Column(name = "delivered_at", nullable = false, updatable = false)
    private LocalDateTime deliveredAt;

    @Column(name = "notification_id")
    private Long notificationId;

    @PrePersist
    protected void onCreate() {
        if (this.deliveredAt == null) {
            this.deliveredAt = LocalDateTime.now();
        }
    }
}

