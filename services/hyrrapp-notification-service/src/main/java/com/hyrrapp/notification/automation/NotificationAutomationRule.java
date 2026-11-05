package com.hyrrapp.notification.automation;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Module 33: Automation Rule Entity.
 * Represents a configurable, tenant-scoped or platform-wide notification automation rule.
 */
@Entity
@Table(
        name = "notification_automation_rules",
        indexes = {
                @Index(name = "idx_notif_auto_rule_tenant_trigger", columnList = "tenant_id, trigger_event_type, status"),
                @Index(name = "idx_notif_auto_rule_key", columnList = "rule_key", unique = true),
                @Index(name = "idx_notif_auto_rule_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationAutomationRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_key", nullable = false, unique = true, length = 64)
    private String ruleKey;

    @Column(name = "rule_name", nullable = false, length = 150)
    private String ruleName;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", nullable = false, length = 80)
    private RuleTriggerType triggerType;

    @Column(name = "trigger_event_type", length = 100)
    private String triggerEventType;

    @Column(name = "conditions_json", nullable = false, columnDefinition = "TEXT")
    private String conditionsJson;

    @Column(name = "actions_json", nullable = false, columnDefinition = "TEXT")
    private String actionsJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "execution_mode", nullable = false, length = 40)
    @Builder.Default
    private RuleExecutionMode executionMode = RuleExecutionMode.SYNCHRONOUS;

    @Column(name = "cron_expression", length = 100)
    private String cronExpression;

    @Column(name = "schedule_delay_seconds")
    @Builder.Default
    private Integer scheduleDelaySeconds = 0;

    @Column(name = "version", nullable = false)
    @Builder.Default
    private Integer version = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private RuleStatus status = RuleStatus.ACTIVE;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) this.createdAt = now;
        if (this.updatedAt == null) this.updatedAt = now;
        if (this.version == null) this.version = 1;
        if (this.status == null) this.status = RuleStatus.ACTIVE;
        if (this.executionMode == null) this.executionMode = RuleExecutionMode.SYNCHRONOUS;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

