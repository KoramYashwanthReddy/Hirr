package com.hyrrapp.modules.referral.ledger.period.entity;

import com.hyrrapp.modules.referral.ledger.period.enums.FinancialPeriodStatus;
import com.hyrrapp.modules.referral.ledger.period.enums.FinancialPeriodType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_financial_periods",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_fin_period_ref", columnNames = {"period_reference"}),
                @UniqueConstraint(name = "uk_ref_fin_period_idem", columnNames = {"idempotency_key"})
        },
        indexes = {
                @Index(name = "idx_ref_fin_period_comp_status", columnList = "company_id, status"),
                @Index(name = "idx_ref_fin_period_dates", columnList = "company_id, currency, period_start, period_end"),
                @Index(name = "idx_ref_fin_period_created", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralFinancialPeriodEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "period_reference", nullable = false, length = 64)
    private String periodReference;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "period_name", nullable = false, length = 128)
    private String periodName;

    @Enumerated(EnumType.STRING)
    @Column(name = "period_type", nullable = false, length = 32)
    @Builder.Default
    private FinancialPeriodType periodType = FinancialPeriodType.MONTHLY;

    @Column(name = "period_start", nullable = false)
    private LocalDateTime periodStart;

    @Column(name = "period_end", nullable = false)
    private LocalDateTime periodEnd;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private FinancialPeriodStatus status = FinancialPeriodStatus.OPEN;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "closed_by_user_id")
    private Long closedByUserId;

    @Column(name = "reopened_at")
    private LocalDateTime reopenedAt;

    @Column(name = "reopened_by_user_id")
    private Long reopenedByUserId;

    @Column(name = "reopen_reason", columnDefinition = "TEXT")
    private String reopenReason;

    @Column(name = "closing_reconciliation_run_id")
    private Long closingReconciliationRunId;

    @Column(name = "latest_snapshot_id")
    private Long latestSnapshotId;

    @Column(name = "latest_snapshot_version", nullable = false)
    @Builder.Default
    private Integer latestSnapshotVersion = 0;

    @Column(name = "closing_notes", columnDefinition = "TEXT")
    private String closingNotes;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

