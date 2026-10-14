package com.hyrrapp.modules.integration.alerts.entity;

import com.hyrrapp.modules.integration.alerts.model.AlertConditionType;
import com.hyrrapp.modules.integration.health.model.AlertSeverity;
import com.hyrrapp.modules.integration.health.model.AlertStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "integration_alert_incidents",
        indexes = {
                @Index(name = "idx_integ_alert_inc_fingerprint_status", columnList = "fingerprint, status"),
                @Index(name = "idx_integ_alert_inc_user_status", columnList = "user_id, status"),
                @Index(name = "idx_integ_alert_inc_severity", columnList = "severity"),
                @Index(name = "idx_integ_alert_inc_last_detected", columnList = "last_detected_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrationAlertIncident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_id")
    private Long ruleId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "fingerprint", nullable = false, length = 255)
    private String fingerprint;

    @Column(name = "component_type", nullable = false, length = 50)
    private String componentType;

    @Column(name = "component_id")
    private Long componentId;

    @Column(name = "component_name", length = 200)
    private String componentName;

    @Enumerated(EnumType.STRING)
    @Column(name = "condition_type", nullable = false, length = 60)
    private AlertConditionType conditionType;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 30)
    private AlertSeverity severity;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private AlertStatus status;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "summary", length = 2000)
    private String summary;

    @Column(name = "current_value")
    private Double currentValue;

    @Column(name = "threshold_value")
    private Double thresholdValue;

    @Column(name = "occurrence_count", nullable = false)
    private Integer occurrenceCount;

    @Column(name = "first_detected_at", nullable = false)
    private LocalDateTime firstDetectedAt;

    @Column(name = "last_detected_at", nullable = false)
    private LocalDateTime lastDetectedAt;

    @Column(name = "acknowledged_at")
    private LocalDateTime acknowledgedAt;

    @Column(name = "acknowledged_by", length = 150)
    private String acknowledgedBy;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "resolved_by", length = 150)
    private String resolvedBy;

    @Column(name = "resolution_notes", length = 1000)
    private String resolutionNotes;

    @Column(name = "last_notified_at")
    private LocalDateTime lastNotifiedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
        if (firstDetectedAt == null) {
            firstDetectedAt = now;
        }
        if (lastDetectedAt == null) {
            lastDetectedAt = now;
        }
        if (occurrenceCount == null) {
            occurrenceCount = 1;
        }
        if (status == null) {
            status = AlertStatus.ACTIVE;
        }
        if (severity == null) {
            severity = AlertSeverity.WARNING;
        }
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
