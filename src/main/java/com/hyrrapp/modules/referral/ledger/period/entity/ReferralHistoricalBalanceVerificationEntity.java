package com.hyrrapp.modules.referral.ledger.period.entity;

import com.hyrrapp.modules.referral.ledger.period.enums.HistoricalVerificationOutcome;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_historical_balance_verifications",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_hist_bal_ver_ref", columnNames = {"verification_reference"})
        },
        indexes = {
                @Index(name = "idx_ref_hist_bal_ver_period", columnList = "financial_period_id, verified_at"),
                @Index(name = "idx_ref_hist_bal_ver_snap", columnList = "period_snapshot_id"),
                @Index(name = "idx_ref_hist_bal_ver_comp", columnList = "company_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralHistoricalBalanceVerificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "verification_reference", nullable = false, length = 64)
    private String verificationReference;

    @Column(name = "financial_period_id", nullable = false)
    private Long financialPeriodId;

    @Column(name = "period_snapshot_id", nullable = false)
    private Long periodSnapshotId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false, length = 32)
    private HistoricalVerificationOutcome outcome;

    @Column(name = "recalculated_opening_debit", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal recalculatedOpeningDebit = BigDecimal.ZERO;

    @Column(name = "recalculated_opening_credit", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal recalculatedOpeningCredit = BigDecimal.ZERO;

    @Column(name = "recalculated_period_debit", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal recalculatedPeriodDebit = BigDecimal.ZERO;

    @Column(name = "recalculated_period_credit", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal recalculatedPeriodCredit = BigDecimal.ZERO;

    @Column(name = "recalculated_closing_debit", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal recalculatedClosingDebit = BigDecimal.ZERO;

    @Column(name = "recalculated_closing_credit", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal recalculatedClosingCredit = BigDecimal.ZERO;

    @Column(name = "recalculated_journal_count", nullable = false)
    @Builder.Default
    private Integer recalculatedJournalCount = 0;

    @Column(name = "recalculated_entry_count", nullable = false)
    @Builder.Default
    private Integer recalculatedEntryCount = 0;

    @Column(name = "recalculated_integrity_hash", nullable = false, length = 128)
    private String recalculatedIntegrityHash;

    @Column(name = "hash_matches", nullable = false)
    @Builder.Default
    private Boolean hashMatches = false;

    @Column(name = "balances_match", nullable = false)
    @Builder.Default
    private Boolean balancesMatch = false;

    @Column(name = "accounts_verified", nullable = false)
    @Builder.Default
    private Integer accountsVerified = 0;

    @Column(name = "accounts_mismatched", nullable = false)
    @Builder.Default
    private Integer accountsMismatched = 0;

    @Column(name = "discrepancy_details", columnDefinition = "TEXT")
    private String discrepancyDetails;

    @Column(name = "verified_by_user_id")
    private Long verifiedByUserId;

    @Column(name = "verified_at", nullable = false)
    @Builder.Default
    private LocalDateTime verifiedAt = LocalDateTime.now();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

