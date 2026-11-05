package com.hyrrapp.modules.automation.entity;

import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EventType;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "automation_rules",
        indexes = {
                @Index(name = "idx_auto_rules_event_enabled", columnList = "event_type, enabled")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AutomationRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "description", length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 50)
    private EventType eventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", nullable = false, length = 50)
    private ActionType actionType;

    @Column(name = "enabled")
    @Builder.Default
    private Boolean enabled = true;

    @Column(name = "priority")
    @Builder.Default
    private Integer priority = 10;

    @Column(name = "conditions", columnDefinition = "TEXT")
    private String conditions;

    @Column(name = "action_config", columnDefinition = "TEXT")
    private String actionConfig;

    @Column(name = "module", length = 100)
    private String module;

    @Column(name = "rule_type", length = 100)
    private String ruleType;

    @Column(name = "priority_str", length = 50)
    private String priorityStr;

    @Column(name = "trigger_event", length = 100)
    private String triggerEvent;

    @Column(name = "trigger_mode", length = 50)
    private String triggerMode;

    @Column(name = "scope", length = 100)
    private String scope;

    @Column(name = "delay_minutes")
    private Integer delayMinutes;

    @Column(name = "condition_strategy", length = 10)
    private String conditionStrategy;

    @Column(name = "recipients", length = 255)
    private String recipients;

    @Column(name = "email_template", length = 150)
    private String emailTemplate;

    @Column(name = "calendar_integration", length = 150)
    private String calendarIntegration;

    @Column(name = "tags", length = 255)
    private String tags;

    @Column(name = "applies_to", length = 150)
    private String appliesTo;

    @Column(name = "created_by", length = 150)
    private String createdBy;

    /** Owner is always taken from the authenticated principal; never from the request body. */
    @Column(name = "owner_user_id")
    private Long ownerUserId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "workflow_version", nullable = false)
    @Builder.Default
    private Integer workflowVersion = 1;

    @Column(name = "status", length = 50)
    @Builder.Default
    private String status = "Active";

    @Enumerated(EnumType.STRING)
    @Column(name = "lifecycle_status", length = 50)
    @Builder.Default
    private com.hyrrapp.modules.automation.enums.WorkflowLifecycleStatus lifecycleStatus = com.hyrrapp.modules.automation.enums.WorkflowLifecycleStatus.DRAFT;

    @Column(name = "approved_by", length = 100)
    private String approvedBy;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "approval_notes", length = 1000)
    private String approvalNotes;

    @Column(name = "executions")
    @Builder.Default
    private Integer executions = 0;

    @Column(name = "last_run")
    private LocalDateTime lastRun;

    @Column(name = "success_rate", length = 20)
    @Builder.Default
    private String successRate = "100%";

    public boolean isEnabled() {
        return enabled == null || enabled;
    }

    public int getPriority() {
        return priority != null ? priority : 10;
    }

    public int getExecutions() {
        return executions != null ? executions : 0;
    }

    public Integer getDelayMinutes() {
        return delayMinutes != null ? delayMinutes : 0;
    }

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.enabled == null) this.enabled = true;
        if (this.priority == null) this.priority = 10;
        if (this.executions == null) this.executions = 0;
        if (this.status == null) this.status = "Active";
        if (this.successRate == null) this.successRate = "100%";
        if (this.workflowVersion == null) this.workflowVersion = 1;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
