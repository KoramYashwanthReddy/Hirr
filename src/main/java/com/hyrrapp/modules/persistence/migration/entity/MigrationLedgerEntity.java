package com.hyrrapp.modules.persistence.migration.entity;

import com.hyrrapp.modules.persistence.migration.MigrationFailureCategory;
import com.hyrrapp.modules.persistence.migration.MigrationPhase;
import com.hyrrapp.modules.persistence.migration.MigrationStatus;
import com.hyrrapp.modules.persistence.migration.ReconciliationSummary;
import com.hyrrapp.modules.persistence.ownership.DatabaseDomain;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Enterprise database migration ledger tracking durable checkpoints, record counts,
 * execution phases, and failure recovery states (Module 48).
 */
@Entity
@Table(name = "migration_ledger_records", indexes = {
        @Index(name = "idx_migration_ledger_id", columnList = "migration_id", unique = true),
        @Index(name = "idx_migration_ledger_status", columnList = "status"),
        @Index(name = "idx_migration_ledger_source_target", columnList = "source_domain, target_domain"),
        @Index(name = "idx_migration_ledger_table", columnList = "table_name")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MigrationLedgerEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "migration_id", nullable = false, unique = true, length = 128)
    private String migrationId;

    @Column(name = "migration_version", nullable = false, length = 32)
    private String migrationVersion;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_domain", nullable = false, length = 64)
    private DatabaseDomain sourceDomain;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_domain", nullable = false, length = 64)
    private DatabaseDomain targetDomain;

    @Column(name = "table_name", nullable = false, length = 128)
    private String tableName;

    @Enumerated(EnumType.STRING)
    @Column(name = "phase", nullable = false, length = 32)
    @Builder.Default
    private MigrationPhase phase = MigrationPhase.EXPAND;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private MigrationStatus status = MigrationStatus.PENDING;

    /**
     * Durable checkpoint: Last successfully processed primary key (ID).
     * Interrupted migrations resume strictly from lastProcessedId + 1.
     */
    @Column(name = "last_processed_id")
    private Long lastProcessedId;

    @Column(name = "checkpoint_cursor", length = 1000)
    private String checkpointCursor;

    @Column(name = "total_expected_records", nullable = false)
    @Builder.Default
    private long totalExpectedRecords = 0L;

    @Column(name = "records_processed", nullable = false)
    @Builder.Default
    private long recordsProcessed = 0L;

    @Column(name = "records_rejected", nullable = false)
    @Builder.Default
    private long recordsRejected = 0L;

    @Column(name = "retry_count", nullable = false)
    @Builder.Default
    private int retryCount = 0;

    @Column(name = "max_retries", nullable = false)
    @Builder.Default
    private int maxRetries = 3;

    @Enumerated(EnumType.STRING)
    @Column(name = "failure_category", nullable = false, length = 64)
    @Builder.Default
    private MigrationFailureCategory failureCategory = MigrationFailureCategory.NONE;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "recovery_instructions", length = 2000)
    private String recoveryInstructions;

    @Enumerated(EnumType.STRING)
    @Column(name = "reconciliation_status", length = 32)
    private ReconciliationSummary.ReconciliationStatus reconciliationStatus;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "last_checkpoint_at")
    private LocalDateTime lastCheckpointAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) this.createdAt = now;
        if (this.updatedAt == null) this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
