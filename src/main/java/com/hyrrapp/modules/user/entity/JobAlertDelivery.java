package com.hyrrapp.modules.user.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Audit ledger record for delivered job alert notifications (Module 23).
 * Ensures idempotent, deduplicated alert dispatch per job and alert configuration.
 */
@Entity
@Table(
        name = "job_alert_deliveries",
        indexes = {
                @Index(name = "idx_job_alert_deliveries_alert", columnList = "alert_id"),
                @Index(name = "idx_job_alert_deliveries_job", columnList = "job_id"),
                @Index(name = "idx_job_alert_deliveries_user", columnList = "user_id"),
                @Index(name = "idx_job_alert_deliveries_idempotency", columnList = "idempotency_key", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobAlertDelivery {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "alert_id", nullable = false)
    private Long alertId;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 255)
    private String idempotencyKey;

    @Column(name = "delivered_at", nullable = false, updatable = false)
    private LocalDateTime deliveredAt;

    @PrePersist
    protected void onCreate() {
        if (this.deliveredAt == null) {
            this.deliveredAt = LocalDateTime.now();
        }
    }
}
