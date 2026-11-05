package com.hyrrapp.search.reconciliation;

import com.hyrrapp.search.index.multitenant.IndexFamily;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persisted checkpoint representing restartable reconciliation progress for a domain.
 */
@Entity
@Table(
        name = "search_reconciliation_checkpoints",
        uniqueConstraints = @UniqueConstraint(name = "uq_reconciliation_run_domain", columnNames = {"run_id", "domain"})
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReconciliationCheckpoint {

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
    private ReconciliationRunState status = ReconciliationRunState.NOT_STARTED;

    @Builder.Default
    @Column(name = "scanned_count")
    private long scannedCount = 0L;

    @Builder.Default
    @Column(name = "missing_count")
    private long missingCount = 0L;

    @Builder.Default
    @Column(name = "stale_count")
    private long staleCount = 0L;

    @Builder.Default
    @Column(name = "orphaned_count")
    private long orphanedCount = 0L;

    @Builder.Default
    @Column(name = "ineligible_count")
    private long ineligibleCount = 0L;

    @Builder.Default
    @Column(name = "repaired_count")
    private long repairedCount = 0L;

    @Builder.Default
    @Column(name = "skipped_count")
    private long skippedCount = 0L;

    @Builder.Default
    @Column(name = "failed_count")
    private long failedCount = 0L;

    @Builder.Default
    @Column(name = "dry_run")
    private boolean dryRun = true;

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

