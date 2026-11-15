package com.hyrrapp.modules.support.automation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "aut_rules")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutomationRuleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_id", nullable = false, unique = true, length = 64)
    private String ruleId;

    public String getRuleKey() {
        return ruleId;
    }

    @Column(name = "company_id", nullable = false, length = 64)
    private String companyId; // 'ALL' or specific company ID

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "business_purpose", columnDefinition = "TEXT")
    private String businessPurpose;

    @Column(name = "trigger_type", nullable = false, length = 64)
    private String triggerType;

    @Column(name = "priority", nullable = false)
    private int priority; // e.g. 10 (higher priority evaluated earlier)

    @Column(name = "conflict_policy", nullable = false, length = 64)
    private String conflictPolicy; // STOP_AFTER_FIRST_MATCH, EXECUTE_ALL_MATCHING

    @Column(name = "execution_mode", nullable = false, length = 64)
    private String executionMode; // AUTOMATIC, MANUAL_RUN, DRY_RUN

    @Column(name = "status", nullable = false, length = 32)
    private String status; // DRAFT, VALIDATED, PENDING_APPROVAL, PUBLISHED, PAUSED, RETIRED

    @Column(name = "current_version", nullable = false)
    private int currentVersion;

    @Column(name = "requires_approval", nullable = false)
    private boolean requiresApproval;

    @Column(name = "conditions_json", nullable = false, columnDefinition = "TEXT")
    private String conditionsJson;

    @Column(name = "actions_json", nullable = false, columnDefinition = "TEXT")
    private String actionsJson;

    @Column(name = "created_by_id", nullable = false)
    private Long createdById;

    @Column(name = "created_by_name", nullable = false, length = 128)
    private String createdByName;

    @Column(name = "updated_by_id")
    private Long updatedById;

    @Column(name = "updated_by_name", length = 128)
    private String updatedByName;

    @Column(name = "published_by_id")
    private Long publishedById;

    @Column(name = "published_by_name", length = 128)
    private String publishedByName;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "effective_from")
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_to")
    private LocalDateTime effectiveTo;

    @Column(name = "last_successful_execution_at")
    private LocalDateTime lastSuccessfulExecutionAt;

    @Column(name = "last_failure_at")
    private LocalDateTime lastFailureAt;

    @Column(name = "last_failure_summary", columnDefinition = "TEXT")
    private String lastFailureSummary;

    @Builder.Default
    @Column(name = "max_executions_per_hour", nullable = false)
    private int maxExecutionsPerHour = 100;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;
}

