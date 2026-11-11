package com.hyrrapp.modules.anomaly.entity;

import com.hyrrapp.modules.anomaly.model.AnomalyCategory;
import com.hyrrapp.modules.anomaly.model.AnomalySeverity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_anomaly_rules",
        indexes = {
                @Index(name = "idx_ref_anom_rule_cat", columnList = "anomaly_category"),
                @Index(name = "idx_ref_anom_rule_enabled", columnList = "enabled"),
                @Index(name = "idx_ref_anom_rule_code", columnList = "rule_code", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralAnomalyRuleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_code", nullable = false, unique = true, length = 100)
    private String ruleCode;

    @Column(name = "rule_name", nullable = false)
    private String ruleName;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "anomaly_category", nullable = false, length = 64)
    private AnomalyCategory anomalyCategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private AnomalySeverity severity = AnomalySeverity.MEDIUM;

    @Column(name = "applicable_activity", length = 64)
    @Builder.Default
    private String applicableActivity = "ALL";

    @Column(name = "window_seconds", nullable = false)
    @Builder.Default
    private Integer windowSeconds = 3600;

    @Column(name = "threshold_value", nullable = false)
    @Builder.Default
    private Double thresholdValue = 1.0;

    @Column(name = "min_observation_count", nullable = false)
    @Builder.Default
    private Integer minObservationCount = 1;

    @Column(name = "rule_version", nullable = false)
    @Builder.Default
    private Integer ruleVersion = 1;

    @Column(name = "enabled", nullable = false)
    @Builder.Default
    private Boolean enabled = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = LocalDateTime.now();
        }
        if (enabled == null) {
            enabled = true;
        }
        if (ruleVersion == null) {
            ruleVersion = 1;
        }
        if (minObservationCount == null) {
            minObservationCount = 1;
        }
        if (thresholdValue == null) {
            thresholdValue = 1.0;
        }
        if (windowSeconds == null) {
            windowSeconds = 3600;
        }
        if (applicableActivity == null) {
            applicableActivity = "ALL";
        }
        if (severity == null) {
            severity = AnomalySeverity.MEDIUM;
        }
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

