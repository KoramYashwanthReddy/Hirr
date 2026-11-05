package com.hyrrapp.search.backfill;

import com.hyrrapp.search.index.multitenant.IndexFamily;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persisted checkpoint representing restartable progress for a specific domain within a backfill run.
 */
@Entity
@Table(name = "search_backfill_checkpoints",
        uniqueConstraints = @UniqueConstraint(name = "uq_backfill_run_domain", columnNames = {"run_id", "domain"}))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BackfillCheckpoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_id", nullable = false, length = 64)
    private String runId;

    @Enumerated(EnumType.STRING)
    @Column(name = "domain", nullable = false, length = 50)
    private IndexFamily domain;

    @Builder.Default
    @Column(name = "last_processed_id")
    private Long lastProcessedId = 0L;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    private BackfillRunStatus status = BackfillRunStatus.NOT_STARTED;

    @Builder.Default
    @Column(name = "discovered_count")
    private long discoveredCount = 0L;

    @Builder.Default
    @Column(name = "eligible_count")
    private long eligibleCount = 0L;

    @Builder.Default
    @Column(name = "indexed_count")
    private long indexedCount = 0L;

    @Builder.Default
    @Column(name = "skipped_count")
    private long skippedCount = 0L;

    @Builder.Default
    @Column(name = "failed_count")
    private long failedCount = 0L;

    @Builder.Default
    @Column(name = "dry_run")
    private boolean dryRun = false;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @PrePersist
    @PreUpdate
    public void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

