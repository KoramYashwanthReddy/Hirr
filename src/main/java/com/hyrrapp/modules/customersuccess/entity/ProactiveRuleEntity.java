package com.hyrrapp.modules.customersuccess.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "cs_proactive_rules")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProactiveRuleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_id", nullable = false, unique = true, length = 64)
    private String ruleId;

    @Column(name = "rule_key", nullable = false, unique = true, length = 64)
    private String ruleKey;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "signal_key", nullable = false, length = 64)
    private String signalKey;

    @Column(name = "operator", nullable = false, length = 32)
    private String operator; // GREATER_THAN, LESS_THAN, EQUALS, OVERDUE_DAYS, STALLED_DAYS

    @Column(name = "threshold_value", nullable = false)
    private Double thresholdValue;

    @Column(name = "evaluation_window_days", nullable = false)
    @Builder.Default
    private Integer evaluationWindowDays = 14;

    @Column(name = "applicable_segment", length = 32)
    @Builder.Default
    private String applicableSegment = "ALL";

    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private String severity = "MEDIUM"; // LOW, MEDIUM, HIGH, CRITICAL

    @Column(name = "recommendation_type", nullable = false, length = 64)
    private String recommendationType; // OUTREACH_FOLLOW_UP, ONBOARDING_UNBLOCK, TRAINING_SESSION, EXECUTIVE_ESCALATION, TECHNICAL_ASSISTANCE

    @Column(name = "cooldown_days", nullable = false)
    @Builder.Default
    private Integer cooldownDays = 7;

    @Column(name = "enabled", nullable = false)
    @Builder.Default
    private Boolean enabled = true;

    @Column(name = "rule_version", nullable = false)
    @Builder.Default
    private Integer ruleVersion = 1;

    @Column(name = "created_by_id", nullable = false)
    private Long createdById;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PreUpdate
    public void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

