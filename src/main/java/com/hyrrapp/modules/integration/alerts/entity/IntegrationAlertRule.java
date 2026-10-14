package com.hyrrapp.modules.integration.alerts.entity;

import com.hyrrapp.modules.integration.alerts.model.AlertConditionType;
import com.hyrrapp.modules.integration.alerts.model.NotificationChannel;
import com.hyrrapp.modules.integration.health.model.AlertSeverity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "integration_alert_rules",
        indexes = {
                @Index(name = "idx_integ_alert_rules_user", columnList = "user_id"),
                @Index(name = "idx_integ_alert_rules_cond_enabled", columnList = "condition_type, enabled")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrationAlertRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "rule_name", nullable = false, length = 150)
    private String ruleName;

    @Enumerated(EnumType.STRING)
    @Column(name = "condition_type", nullable = false, length = 60)
    private AlertConditionType conditionType;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 30)
    private AlertSeverity severity;

    @Column(name = "threshold_value", nullable = false)
    private Double thresholdValue;

    @Column(name = "window_minutes", nullable = false)
    private Integer windowMinutes;

    @Column(name = "cooldown_minutes", nullable = false)
    private Integer cooldownMinutes;

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_channel", nullable = false, length = 30)
    private NotificationChannel notificationChannel;

    @Column(name = "enabled", nullable = false)
    private Boolean enabled;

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
        if (enabled == null) {
            enabled = true;
        }
        if (windowMinutes == null) {
            windowMinutes = 60;
        }
        if (cooldownMinutes == null) {
            cooldownMinutes = 15;
        }
        if (notificationChannel == null) {
            notificationChannel = NotificationChannel.IN_APP;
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
