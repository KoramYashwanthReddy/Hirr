package com.hyrrapp.common.audit.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_audit_retention_runs")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditRetentionRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_id", nullable = false, unique = true, length = 64)
    private String runId;

    @Column(name = "policy_id", nullable = false, length = 64)
    private String policyId;

    @Column(name = "is_dry_run", nullable = false)
    private boolean dryRun;

    @Column(name = "evaluated_count", nullable = false)
    private Integer evaluatedCount;

    @Column(name = "eligible_count", nullable = false)
    private Integer eligibleCount;

    @Column(name = "held_count", nullable = false)
    private Integer heldCount;

    @Column(name = "processed_count", nullable = false)
    private Integer processedCount;

    @Column(name = "status", nullable = false, length = 32)
    private String status; // COMPLETED, FAILED, PARTIAL

    @Column(name = "executed_by", nullable = false, length = 255)
    private String executedBy;

    @Column(name = "execution_summary", columnDefinition = "TEXT")
    private String executionSummary;

    @Column(name = "executed_at", nullable = false)
    private Instant executedAt;

    @PrePersist
    public void prePersist() {
        if (executedAt == null) {
            executedAt = Instant.now();
        }
        if (status == null) {
            status = "COMPLETED";
        }
        if (evaluatedCount == null) evaluatedCount = 0;
        if (eligibleCount == null) eligibleCount = 0;
        if (heldCount == null) heldCount = 0;
        if (processedCount == null) processedCount = 0;
    }
}

