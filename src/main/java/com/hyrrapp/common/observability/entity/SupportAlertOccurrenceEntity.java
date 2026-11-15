package com.hyrrapp.common.observability.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

/**
 * Entity persisting active or historic deduplicated alert occurrences (Module 107).
 */
@Entity
@Table(name = "support_alert_occurrences")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportAlertOccurrenceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "alert_id", nullable = false, unique = true, length = 64)
    private String alertId;

    @Column(name = "rule_id", nullable = false, length = 64)
    private String ruleId;

    @Column(name = "fingerprint", nullable = false, unique = true, length = 128)
    private String fingerprint;

    @Column(name = "service_id", nullable = false, length = 64)
    private String serviceId;

    @Column(name = "metric_name", nullable = false, length = 128)
    private String metricName;

    @Column(name = "severity", nullable = false, length = 32)
    private String severity;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "FIRING";

    @Column(name = "current_value", nullable = false)
    private Double currentValue;

    @Column(name = "threshold_value", nullable = false)
    private Double thresholdValue;

    @Column(name = "summary", nullable = false, length = 500)
    private String summary;

    @Column(name = "occurrence_count", nullable = false)
    @Builder.Default
    private Integer occurrenceCount = 1;

    @Column(name = "first_triggered_at", nullable = false)
    private OffsetDateTime firstTriggeredAt;

    @Column(name = "last_triggered_at", nullable = false)
    private OffsetDateTime lastTriggeredAt;

    @Column(name = "acknowledged_at")
    private OffsetDateTime acknowledgedAt;

    @Column(name = "acknowledged_by", length = 128)
    private String acknowledgedBy;

    @Column(name = "acknowledgement_note", length = 1000)
    private String acknowledgementNote;

    @Column(name = "resolved_at")
    private OffsetDateTime resolvedAt;

    @Column(name = "resolved_by", length = 128)
    private String resolvedBy;

    @Column(name = "resolution_reason", length = 1000)
    private String resolutionReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = OffsetDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = OffsetDateTime.now();
        }
        if (firstTriggeredAt == null) {
            firstTriggeredAt = OffsetDateTime.now();
        }
        if (lastTriggeredAt == null) {
            lastTriggeredAt = OffsetDateTime.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = OffsetDateTime.now();
    }
}

