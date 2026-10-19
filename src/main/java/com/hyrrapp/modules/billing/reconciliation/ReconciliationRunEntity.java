package com.hyrrapp.modules.billing.reconciliation;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "billing_reconciliation_runs", indexes = {
        @Index(name = "idx_rec_run_status", columnList = "status, created_at DESC"),
        @Index(name = "idx_rec_run_type", columnList = "run_type, created_at DESC")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReconciliationRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_ref", nullable = false, unique = true, length = 128)
    private String runRef;

    @Enumerated(EnumType.STRING)
    @Column(name = "run_type", nullable = false, length = 32)
    @Builder.Default
    private ReconciliationRunType runType = ReconciliationRunType.ON_DEMAND;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, length = 32)
    @Builder.Default
    private ReconciliationScope scope = ReconciliationScope.GLOBAL;

    @Column(name = "scope_target_id")
    private Long scopeTargetId;

    @Column(name = "is_dry_run", nullable = false)
    @Builder.Default
    private boolean dryRun = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private ReconciliationRunStatus status = ReconciliationRunStatus.RUNNING;

    @Column(name = "start_time", nullable = false)
    @Builder.Default
    private LocalDateTime startTime = LocalDateTime.now();

    @Column(name = "end_time")
    private LocalDateTime endTime;

    @Column(name = "items_scanned", nullable = false)
    @Builder.Default
    private int itemsScanned = 0;

    @Column(name = "discrepancies_detected", nullable = false)
    @Builder.Default
    private int discrepanciesDetected = 0;

    @Column(name = "discrepancies_repaired", nullable = false)
    @Builder.Default
    private int discrepanciesRepaired = 0;

    @Column(name = "discrepancies_unresolved", nullable = false)
    @Builder.Default
    private int discrepanciesUnresolved = 0;

    @Column(name = "discrepancies_requiring_review", nullable = false)
    @Builder.Default
    private int discrepanciesRequiringReview = 0;

    @Column(name = "category_counts_json", columnDefinition = "TEXT")
    private String categoryCountsJson;

    @Column(name = "severity_counts_json", columnDefinition = "TEXT")
    private String severityCountsJson;

    @Column(name = "checkpoint_json", columnDefinition = "TEXT")
    private String checkpointJson;

    @Column(name = "rules_executed_count", nullable = false)
    @Builder.Default
    private int rulesExecutedCount = 0;

    @Column(name = "failed_checks_count", nullable = false)
    @Builder.Default
    private int failedChecksCount = 0;

    @Column(name = "provider_available", nullable = false)
    @Builder.Default
    private boolean providerAvailable = true;

    @Column(name = "summary", columnDefinition = "TEXT")
    private String summary;

    @Column(name = "triggered_by", nullable = false, length = 128)
    @Builder.Default
    private String triggeredBy = "SYSTEM";

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) this.createdAt = LocalDateTime.now();
        if (this.updatedAt == null) this.updatedAt = LocalDateTime.now();
        if (this.startTime == null) this.startTime = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
