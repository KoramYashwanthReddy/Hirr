package com.hyrrapp.common.workflow.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "support_workflow_verification_runs")
public class SupportWorkflowVerificationRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_id", nullable = false, unique = true, length = 64)
    private String runId;

    @Column(name = "module_code", nullable = false, length = 32)
    private String moduleCode;

    @Column(name = "status", nullable = false, length = 32)
    private String status; // PASSED, FAILED, RUNNING, CANCELLED

    @Column(name = "target_environment", nullable = false, length = 64)
    private String targetEnvironment; // DEVELOPMENT, STAGING, PRODUCTION

    @Column(name = "total_workflows", nullable = false)
    private Integer totalWorkflows;

    @Column(name = "passed_workflows", nullable = false)
    private Integer passedWorkflows;

    @Column(name = "failed_workflows", nullable = false)
    private Integer failedWorkflows;

    @Column(name = "duration_ms", nullable = false)
    private Long durationMs;

    @Column(name = "started_at", nullable = false)
    private OffsetDateTime startedAt;

    @Column(name = "completed_at", nullable = false)
    private OffsetDateTime completedAt;

    @Column(name = "executed_by", nullable = false, length = 128)
    private String executedBy;

    @Column(name = "summary", columnDefinition = "TEXT")
    private String summary;

    @PrePersist
    public void prePersist() {
        if (startedAt == null) startedAt = OffsetDateTime.now();
        if (completedAt == null) completedAt = OffsetDateTime.now();
        if (moduleCode == null) moduleCode = "MODULE-116";
        if (status == null) status = "PASSED";
        if (targetEnvironment == null) targetEnvironment = "STAGING";
        if (totalWorkflows == null) totalWorkflows = 0;
        if (passedWorkflows == null) passedWorkflows = 0;
        if (failedWorkflows == null) failedWorkflows = 0;
        if (durationMs == null) durationMs = 0L;
        if (executedBy == null) executedBy = "sre-quality-architect";
    }
}

