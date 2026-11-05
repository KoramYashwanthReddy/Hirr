package com.hyrrapp.notification.automation;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Module 33: Automation Rule Execution Record.
 * Durable log of workflow executions triggered by domain events or recurring schedules.
 */
@Entity
@Table(
        name = "notification_automation_executions",
        indexes = {
                @Index(name = "idx_notif_auto_exec_rule_status", columnList = "rule_id, status"),
                @Index(name = "idx_notif_auto_exec_tenant_status", columnList = "tenant_id, status"),
                @Index(name = "idx_notif_auto_exec_idempotency", columnList = "idempotency_key", unique = true),
                @Index(name = "idx_notif_auto_exec_created", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationAutomationExecution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "execution_id", nullable = false, unique = true, length = 80)
    private String executionId;

    @Column(name = "rule_id", nullable = false)
    private Long ruleId;

    @Column(name = "rule_key", nullable = false, length = 64)
    private String ruleKey;

    @Column(name = "rule_version", nullable = false)
    private Integer ruleVersion;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "trigger_event_id", length = 128)
    private String triggerEventId;

    @Column(name = "trigger_event_type", length = 100)
    private String triggerEventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private ExecutionStatus status = ExecutionStatus.PENDING;

    @Column(name = "scheduled_time")
    private LocalDateTime scheduledTime;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "attempt_count", nullable = false)
    @Builder.Default
    private int attemptCount = 1;

    @Column(name = "correlation_id", length = 120)
    private String correlationId;

    @Column(name = "idempotency_key", unique = true, length = 255)
    private String idempotencyKey;

    @Column(name = "failure_reason", length = 1000)
    private String failureReason;

    @Column(name = "actions_executed_count")
    @Builder.Default
    private int actionsExecutedCount = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.status == null) {
            this.status = ExecutionStatus.PENDING;
        }
    }
}

