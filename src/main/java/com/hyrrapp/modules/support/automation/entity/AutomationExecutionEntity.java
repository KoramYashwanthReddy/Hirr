package com.hyrrapp.modules.support.automation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "aut_executions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutomationExecutionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "execution_id", nullable = false, unique = true, length = 64)
    private String executionId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rule_id", referencedColumnName = "rule_id", nullable = false)
    private AutomationRuleEntity rule;

    @Column(name = "version_number", nullable = false)
    private int versionNumber;

    @Column(name = "version_id", length = 64)
    private String versionId;

    @Column(name = "trigger_type", nullable = false, length = 64)
    private String triggerType;

    @Column(name = "event_id", length = 128)
    private String eventId;

    @Column(name = "target_entity_type", nullable = false, length = 64)
    private String targetEntityType; // TICKET

    @Column(name = "target_entity_reference", nullable = false, length = 128)
    private String targetEntityReference; // e.g. TCK-101

    @Column(name = "company_id", nullable = false, length = 64)
    private String companyId;

    @Column(name = "execution_mode", nullable = false, length = 32)
    private String executionMode; // AUTOMATIC, MANUAL_RUN, DRY_RUN

    @Column(name = "evaluation_outcome", nullable = false, length = 32)
    private String evaluationOutcome; // MATCHED, NOT_MATCHED, INVALID_CONTEXT, SKIPPED, EVALUATION_FAILED

    @Column(name = "overall_outcome", nullable = false, length = 32)
    private String overallOutcome; // COMPLETED, COMPLETED_WITH_ERRORS, FAILED, SKIPPED, DRY_RUN_COMPLETED

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(name = "completion_time")
    private LocalDateTime completionTime;

    @Column(name = "duration_ms")
    private Long durationMs;

    @Column(name = "failure_category", length = 64)
    private String failureCategory;

    @Column(name = "failure_summary", columnDefinition = "TEXT")
    private String failureSummary;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "actor_name", length = 128)
    private String actorName;

    @Builder.Default
    @Column(name = "retry_count", nullable = false)
    private int retryCount = 0;

    @Builder.Default
    @Column(name = "max_retries", nullable = false)
    private int maxRetries = 3;

    @Column(name = "next_retry_at")
    private LocalDateTime nextRetryAt;

    @Column(name = "provenance_chain", columnDefinition = "TEXT")
    private String provenanceChain;

    @Builder.Default
    @Column(name = "deduplicated", nullable = false)
    private boolean deduplicated = false;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "execution", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<AutomationActionExecutionEntity> actionExecutions = new ArrayList<>();
}

