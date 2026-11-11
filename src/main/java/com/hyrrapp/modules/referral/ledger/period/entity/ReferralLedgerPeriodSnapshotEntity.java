package com.hyrrapp.modules.referral.ledger.period.entity;

import com.hyrrapp.modules.referral.ledger.period.enums.LedgerSnapshotStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "referral_ledger_period_snapshots",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_ledger_per_snap_ref", columnNames = {"snapshot_reference"}),
                @UniqueConstraint(name = "uk_ref_ledger_per_snap_ver", columnNames = {"financial_period_id", "snapshot_version"})
        },
        indexes = {
                @Index(name = "idx_ref_ledger_per_snap_period", columnList = "financial_period_id, status"),
                @Index(name = "idx_ref_ledger_per_snap_comp", columnList = "company_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralLedgerPeriodSnapshotEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "snapshot_reference", nullable = false, length = 64)
    private String snapshotReference;

    @Column(name = "financial_period_id", nullable = false)
    private Long financialPeriodId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "snapshot_version", nullable = false)
    @Builder.Default
    private Integer snapshotVersion = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private LedgerSnapshotStatus status = LedgerSnapshotStatus.FINALIZED;

    @Column(name = "period_start", nullable = false)
    private LocalDateTime periodStart;

    @Column(name = "period_end", nullable = false)
    private LocalDateTime periodEnd;

    @Column(name = "opening_total_debit", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal openingTotalDebit = BigDecimal.ZERO;

    @Column(name = "opening_total_credit", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal openingTotalCredit = BigDecimal.ZERO;

    @Column(name = "period_total_debit", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal periodTotalDebit = BigDecimal.ZERO;

    @Column(name = "period_total_credit", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal periodTotalCredit = BigDecimal.ZERO;

    @Column(name = "closing_total_debit", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal closingTotalDebit = BigDecimal.ZERO;

    @Column(name = "closing_total_credit", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal closingTotalCredit = BigDecimal.ZERO;

    @Column(name = "journal_count", nullable = false)
    @Builder.Default
    private Integer journalCount = 0;

    @Column(name = "entry_count", nullable = false)
    @Builder.Default
    private Integer entryCount = 0;

    @Column(name = "active_escrow_balance", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal activeEscrowBalance = BigDecimal.ZERO;

    @Column(name = "pending_payable_balance", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal pendingPayableBalance = BigDecimal.ZERO;

    @Column(name = "compensated_amount_total", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal compensatedAmountTotal = BigDecimal.ZERO;

    @Column(name = "reconciliation_run_id")
    private Long reconciliationRunId;

    @Column(name = "integrity_hash", nullable = false, length = 128)
    private String integrityHash;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "finalized_at", nullable = false)
    @Builder.Default
    private LocalDateTime finalizedAt = LocalDateTime.now();

    @OneToMany(mappedBy = "periodSnapshot", cascade = CascadeType.ALL, orphanRemoval = false, fetch = FetchType.LAZY)
    @Builder.Default
    private List<ReferralLedgerAccountBalanceSnapshotEntity> accountBalances = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

