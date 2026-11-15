package com.hyrrapp.common.migration.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "support_migration_reconciliations")
public class SupportMigrationReconciliationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reconciliation_id", nullable = false, unique = true, length = 64)
    private String reconciliationId;

    @Column(name = "migration_id", nullable = false, length = 64)
    private String migrationId;

    @Column(name = "source_count", nullable = false)
    private Integer sourceCount;

    @Column(name = "target_count", nullable = false)
    private Integer targetCount;

    @Column(name = "matched_count", nullable = false)
    private Integer matchedCount;

    @Column(name = "discrepancy_count", nullable = false)
    private Integer discrepancyCount;

    @Column(name = "aggregate_source_total", precision = 18, scale = 4)
    private BigDecimal aggregateSourceTotal;

    @Column(name = "aggregate_target_total", precision = 18, scale = 4)
    private BigDecimal aggregateTargetTotal;

    @Column(name = "status", nullable = false, length = 64)
    private String status; // RECONCILED, RECONCILED_WITH_APPROVED_EXCEPTIONS, MISMATCH_FOUND, REQUIRES_REVIEW, INSUFFICIENT_EVIDENCE, BLOCKED

    @Column(name = "findings", columnDefinition = "TEXT")
    private String findings;

    @Column(name = "executed_by", nullable = false, length = 128)
    private String executedBy;

    @Column(name = "executed_at", nullable = false)
    private OffsetDateTime executedAt;

    @PrePersist
    public void prePersist() {
        if (executedAt == null) executedAt = OffsetDateTime.now();
        if (status == null) status = "RECONCILED";
        if (sourceCount == null) sourceCount = 0;
        if (targetCount == null) targetCount = 0;
        if (matchedCount == null) matchedCount = 0;
        if (discrepancyCount == null) discrepancyCount = 0;
        if (aggregateSourceTotal == null) aggregateSourceTotal = BigDecimal.ZERO;
        if (aggregateTargetTotal == null) aggregateTargetTotal = BigDecimal.ZERO;
        if (executedBy == null) executedBy = "reconciliation-engine";
    }
}

