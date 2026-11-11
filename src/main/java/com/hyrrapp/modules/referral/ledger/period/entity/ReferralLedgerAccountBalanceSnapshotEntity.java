package com.hyrrapp.modules.referral.ledger.period.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_ledger_account_balance_snapshots",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_ledger_acct_snap_line", columnNames = {"period_snapshot_id", "account_code", "currency"})
        },
        indexes = {
                @Index(name = "idx_ref_ledger_acct_snap_per", columnList = "period_snapshot_id"),
                @Index(name = "idx_ref_ledger_acct_snap_code", columnList = "account_code, currency")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralLedgerAccountBalanceSnapshotEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "period_snapshot_id", nullable = false)
    private ReferralLedgerPeriodSnapshotEntity periodSnapshot;

    @Column(name = "financial_period_id", nullable = false)
    private Long financialPeriodId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "account_code", nullable = false, length = 64)
    private String accountCode;

    @Column(name = "account_name", nullable = false, length = 128)
    private String accountName;

    @Column(name = "account_type", nullable = false, length = 32)
    private String accountType;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "opening_debit", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal openingDebit = BigDecimal.ZERO;

    @Column(name = "opening_credit", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal openingCredit = BigDecimal.ZERO;

    @Column(name = "opening_net_balance", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal openingNetBalance = BigDecimal.ZERO;

    @Column(name = "period_debit", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal periodDebit = BigDecimal.ZERO;

    @Column(name = "period_credit", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal periodCredit = BigDecimal.ZERO;

    @Column(name = "period_net_change", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal periodNetChange = BigDecimal.ZERO;

    @Column(name = "closing_debit", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal closingDebit = BigDecimal.ZERO;

    @Column(name = "closing_credit", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal closingCredit = BigDecimal.ZERO;

    @Column(name = "closing_net_balance", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal closingNetBalance = BigDecimal.ZERO;

    @Column(name = "entry_count", nullable = false)
    @Builder.Default
    private Integer entryCount = 0;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

