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
@Table(name = "support_workflow_execution_records")
public class SupportWorkflowExecutionRecordEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "execution_id", nullable = false, unique = true, length = 64)
    private String executionId;

    @Column(name = "run_id", nullable = false, length = 64)
    private String runId;

    @Column(name = "role_name", nullable = false, length = 64)
    private String roleName;

    @Column(name = "workflow_key", nullable = false, length = 64)
    private String workflowKey;

    @Column(name = "workflow_name", nullable = false, length = 128)
    private String workflowName;

    @Column(name = "status", nullable = false, length = 32)
    private String status; // PASSED, FAILED, SKIPPED

    @Column(name = "duration_ms", nullable = false)
    private Long durationMs;

    @Column(name = "initial_state", length = 64)
    private String initialState;

    @Column(name = "target_state", length = 64)
    private String targetState;

    @Column(name = "assertions_passed", nullable = false)
    private Integer assertionsPassed;

    @Column(name = "assertions_failed", nullable = false)
    private Integer assertionsFailed;

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @Column(name = "executed_at", nullable = false)
    private OffsetDateTime executedAt;

    @PrePersist
    public void prePersist() {
        if (executedAt == null) executedAt = OffsetDateTime.now();
        if (status == null) status = "PASSED";
        if (durationMs == null) durationMs = 0L;
        if (assertionsPassed == null) assertionsPassed = 0;
        if (assertionsFailed == null) assertionsFailed = 0;
    }
}

