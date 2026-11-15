package com.hyrrapp.common.migration.entity;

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
@Table(name = "support_migration_batches")
public class SupportMigrationBatchEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "batch_id", nullable = false, unique = true, length = 64)
    private String batchId;

    @Column(name = "migration_id", nullable = false, length = 64)
    private String migrationId;

    @Column(name = "batch_sequence", nullable = false)
    private Integer batchSequence;

    @Column(name = "status", nullable = false, length = 32)
    private String status; // RUNNING, COMPLETED, FAILED

    @Column(name = "records_processed", nullable = false)
    private Integer recordsProcessed;

    @Column(name = "records_failed", nullable = false)
    private Integer recordsFailed;

    @Column(name = "duration_ms", nullable = false)
    private Long durationMs;

    @Column(name = "started_at", nullable = false)
    private OffsetDateTime startedAt;

    @Column(name = "completed_at", nullable = false)
    private OffsetDateTime completedAt;

    @PrePersist
    public void prePersist() {
        if (startedAt == null) startedAt = OffsetDateTime.now();
        if (completedAt == null) completedAt = OffsetDateTime.now();
        if (status == null) status = "COMPLETED";
        if (batchSequence == null) batchSequence = 1;
        if (recordsProcessed == null) recordsProcessed = 0;
        if (recordsFailed == null) recordsFailed = 0;
        if (durationMs == null) durationMs = 0L;
    }
}

