package com.hyrrapp.common.observability.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

/**
 * Entity persisting configurable alert rules and threshold policies (Module 107).
 */
@Entity
@Table(name = "support_alert_rules")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportAlertRuleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_id", nullable = false, unique = true, length = 64)
    private String ruleId;

    @Column(name = "rule_name", nullable = false, length = 128)
    private String ruleName;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "service_id", nullable = false, length = 64)
    private String serviceId;

    @Column(name = "metric_name", nullable = false, length = 128)
    private String metricName;

    @Column(name = "operator", nullable = false, length = 8)
    @Builder.Default
    private String operator = ">";

    @Column(name = "threshold", nullable = false)
    private Double threshold;

    @Column(name = "evaluation_window_seconds", nullable = false)
    @Builder.Default
    private Integer evaluationWindowSeconds = 120;

    @Column(name = "consecutive_failures_required", nullable = false)
    @Builder.Default
    private Integer consecutiveFailuresRequired = 1;

    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private String severity = "SEV_2_MAJOR";

    @Column(name = "enabled", nullable = false)
    @Builder.Default
    private Boolean enabled = true;

    @Column(name = "runbook_url", length = 255)
    private String runbookUrl;

    @Column(name = "created_by", nullable = false, length = 128)
    @Builder.Default
    private String createdBy = "system";

    @Column(name = "updated_by", nullable = false, length = 128)
    @Builder.Default
    private String updatedBy = "system";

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
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = OffsetDateTime.now();
    }
}

