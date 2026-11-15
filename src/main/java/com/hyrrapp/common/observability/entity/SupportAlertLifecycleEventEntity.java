package com.hyrrapp.common.observability.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

/**
 * Entity persisting immutable audit trail of alert lifecycle transitions (Module 107).
 */
@Entity
@Table(name = "support_alert_lifecycle_events")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportAlertLifecycleEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "alert_id", nullable = false, length = 64)
    private String alertId;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "previous_status", length = 32)
    private String previousStatus;

    @Column(name = "new_status", nullable = false, length = 32)
    private String newStatus;

    @Column(name = "actor", nullable = false, length = 128)
    private String actor;

    @Column(name = "note", length = 1000)
    private String note;

    @Column(name = "metric_value")
    private Double metricValue;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = OffsetDateTime.now();
        }
    }
}

