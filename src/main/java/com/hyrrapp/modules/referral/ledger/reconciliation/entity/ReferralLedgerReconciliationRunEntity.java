package com.hyrrapp.modules.referral.ledger.reconciliation.entity;

import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerReconciliationRunStatus;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerReconciliationScope;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerReconciliationType;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.ReconciliationTrigger;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "referral_ledger_reconciliation_runs",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_ledger_rec_run_ref", columnNames = {"run_reference"}),
                @UniqueConstraint(name = "uk_ref_ledger_rec_run_idem", columnNames = {"idempotency_key"})
        },
        indexes = {
                @Index(name = "idx_ref_ledger_rec_run_comp", columnList = "company_id"),
                @Index(name = "idx_ref_ledger_rec_run_status", columnList = "status"),
                @Index(name = "idx_ref_ledger_rec_run_started", columnList = "started_at"),
                @Index(name = "idx_ref_ledger_rec_run_created", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralLedgerReconciliationRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_reference", nullable = false, length = 64)
    private String runReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "reconciliation_type", nullable = false, length = 40)
    @Builder.Default
    private LedgerReconciliationType reconciliationType = LedgerReconciliationType.FULL_END_TO_END;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, length = 32)
    @Builder.Default
    private LedgerReconciliationScope scope = LedgerReconciliationScope.COMPANY_SPECIFIC;

    @Column(name = "company_id")
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private LedgerReconciliationRunStatus status = LedgerReconciliationRunStatus.PENDING;

    @Column(name = "records_examined", nullable = false)
    @Builder.Default
    private Integer recordsExamined = 0;

    @Column(name = "discrepancies_detected", nullable = false)
    @Builder.Default
    private Integer discrepanciesDetected = 0;

    @Column(name = "checks_passed", nullable = false)
    @Builder.Default
    private Integer checksPassed = 0;

    @Column(name = "checks_failed", nullable = false)
    @Builder.Default
    private Integer checksFailed = 0;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "initiated_by_user_id")
    private Long initiatedByUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", nullable = false, length = 32)
    @Builder.Default
    private ReconciliationTrigger triggerType = ReconciliationTrigger.MANUAL;

    @Column(name = "period_start")
    private LocalDateTime periodStart;

    @Column(name = "period_end")
    private LocalDateTime periodEnd;

    @Column(name = "summary_notes", columnDefinition = "TEXT")
    private String summaryNotes;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @OneToMany(mappedBy = "reconciliationRun", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<ReferralLedgerDiscrepancyEntity> discrepancies = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

