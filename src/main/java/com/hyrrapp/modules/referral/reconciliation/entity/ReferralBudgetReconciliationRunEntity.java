package com.hyrrapp.modules.referral.reconciliation.entity;

import com.hyrrapp.modules.referral.reconciliation.enums.ExecutionTrigger;
import com.hyrrapp.modules.referral.reconciliation.enums.ReconciliationRunStatus;
import com.hyrrapp.modules.referral.reconciliation.enums.ReconciliationScope;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "referral_budget_reconciliation_runs",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_rbrr_reference", columnNames = {"reconciliation_reference"})
        },
        indexes = {
                @Index(name = "idx_rbrr_company_status", columnList = "company_id, status"),
                @Index(name = "idx_rbrr_campaign", columnList = "campaign_id"),
                @Index(name = "idx_rbrr_started", columnList = "company_id, started_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralBudgetReconciliationRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reconciliation_reference", nullable = false, length = 64)
    private String reconciliationReference;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id")
    private Long campaignId;

    @Enumerated(EnumType.STRING)
    @Column(name = "reconciliation_scope", nullable = false, length = 32)
    @Builder.Default
    private ReconciliationScope reconciliationScope = ReconciliationScope.COMPANY_WIDE;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private ReconciliationRunStatus status = ReconciliationRunStatus.PENDING;

    @Column(name = "records_examined", nullable = false)
    @Builder.Default
    private Integer recordsExamined = 0;

    @Column(name = "discrepancies_detected", nullable = false)
    @Builder.Default
    private Integer discrepanciesDetected = 0;

    @Column(name = "discrepancies_resolved", nullable = false)
    @Builder.Default
    private Integer discrepanciesResolved = 0;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "initiated_by_user_id")
    private Long initiatedByUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "execution_trigger", nullable = false, length = 32)
    @Builder.Default
    private ExecutionTrigger executionTrigger = ExecutionTrigger.MANUAL;

    @Column(name = "snapshot_cutoff", nullable = false)
    private LocalDateTime snapshotCutoff;

    @Column(name = "summary_notes", columnDefinition = "TEXT")
    private String summaryNotes;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @OneToMany(mappedBy = "reconciliationRun", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ReferralBudgetDiscrepancyEntity> discrepancies = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (snapshotCutoff == null) snapshotCutoff = LocalDateTime.now();
        if (recordsExamined == null) recordsExamined = 0;
        if (discrepanciesDetected == null) discrepanciesDetected = 0;
        if (discrepanciesResolved == null) discrepanciesResolved = 0;
    }
}

