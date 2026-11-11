package com.hyrrapp.modules.referral.credits.entity;

import com.hyrrapp.modules.referral.credits.enums.CreditRedemptionWorkflowType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persistent audit record for an on-demand or scheduled Hirr Credits cross-system
 * reconciliation run (Module 70 Sections 10 & 11).
 */
@Entity
@Table(
        name = "hirr_credit_reconciliation_runs",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_hc_recon_run_ref", columnNames = {"run_reference"}),
                @UniqueConstraint(name = "uk_hc_recon_run_idem", columnNames = {"idempotency_key"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HirrCreditReconciliationRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_reference", nullable = false, length = 64)
    private String runReference;

    @Column(name = "trigger_mode", nullable = false, length = 32)
    @Builder.Default
    private String triggerMode = "ON_DEMAND";

    @Column(name = "scope_type", nullable = false, length = 32)
    @Builder.Default
    private String scopeType = "PLATFORM_WIDE";

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "owner_user_id")
    private Long ownerUserId;

    @Column(name = "account_position_id")
    private Long accountPositionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "workflow_filter", length = 48)
    private CreditRedemptionWorkflowType workflowFilter;

    @Column(name = "auto_repair_enabled", nullable = false)
    @Builder.Default
    private Boolean autoRepairEnabled = true;

    @Column(name = "stale_threshold_minutes", nullable = false)
    @Builder.Default
    private Integer staleThresholdMinutes = 15;

    @Column(name = "batch_limit", nullable = false)
    @Builder.Default
    private Integer batchLimit = 200;

    @Column(name = "run_status", nullable = false, length = 32)
    @Builder.Default
    private String runStatus = "RUNNING";

    @Column(name = "wallets_scanned", nullable = false)
    @Builder.Default
    private Integer walletsScanned = 0;

    @Column(name = "reservations_scanned", nullable = false)
    @Builder.Default
    private Integer reservationsScanned = 0;

    @Column(name = "redemptions_scanned", nullable = false)
    @Builder.Default
    private Integer redemptionsScanned = 0;

    @Column(name = "inconsistencies_detected", nullable = false)
    @Builder.Default
    private Integer inconsistenciesDetected = 0;

    @Column(name = "auto_repaired_count", nullable = false)
    @Builder.Default
    private Integer autoRepairedCount = 0;

    @Column(name = "manual_review_count", nullable = false)
    @Builder.Default
    private Integer manualReviewCount = 0;

    @Column(name = "failed_repairs_count", nullable = false)
    @Builder.Default
    private Integer failedRepairsCount = 0;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "summary_notes", columnDefinition = "TEXT")
    private String summaryNotes;

    @Column(name = "initiated_by_user_id")
    private Long initiatedByUserId;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.startedAt == null) {
            this.startedAt = now;
        }
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
        if (this.version == null) {
            this.version = 0L;
        }
        if (this.autoRepairEnabled == null) {
            this.autoRepairEnabled = true;
        }
        if (this.staleThresholdMinutes == null || this.staleThresholdMinutes <= 0) {
            this.staleThresholdMinutes = 15;
        }
        if (this.batchLimit == null || this.batchLimit <= 0) {
            this.batchLimit = 200;
        }
        if (this.walletsScanned == null) this.walletsScanned = 0;
        if (this.reservationsScanned == null) this.reservationsScanned = 0;
        if (this.redemptionsScanned == null) this.redemptionsScanned = 0;
        if (this.inconsistenciesDetected == null) this.inconsistenciesDetected = 0;
        if (this.autoRepairedCount == null) this.autoRepairedCount = 0;
        if (this.manualReviewCount == null) this.manualReviewCount = 0;
        if (this.failedRepairsCount == null) this.failedRepairsCount = 0;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

