package com.hyrrapp.modules.referral.credits.entity;

import com.hyrrapp.modules.referral.credits.enums.CreditStatementPeriodType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * Persistent snapshot of a generated credit wallet statement for a specified period (Module 72).
 */
@Entity
@Table(
        name = "hirr_credit_wallet_statements",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_hc_wallet_stmt_ref", columnNames = {"statement_reference"}),
                @UniqueConstraint(name = "uk_hc_wallet_stmt_acct_period", columnNames = {"account_position_id", "period_type", "period_start", "period_end"})
        },
        indexes = {
                @Index(name = "idx_hc_wallet_stmt_acct_created", columnList = "account_position_id, created_at DESC"),
                @Index(name = "idx_hc_wallet_stmt_comp_created", columnList = "company_id, created_at DESC"),
                @Index(name = "idx_hc_wallet_stmt_user_created", columnList = "owner_user_id, created_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HirrCreditWalletStatementEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "statement_reference", nullable = false, length = 64)
    private String statementReference;

    @Column(name = "account_position_id", nullable = false)
    private Long accountPositionId;

    @Column(name = "wallet_reference", nullable = false, length = 64)
    private String walletReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 48)
    private HirrCreditAccountType accountType;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "owner_user_id")
    private Long ownerUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "period_type", nullable = false, length = 32)
    @Builder.Default
    private CreditStatementPeriodType periodType = CreditStatementPeriodType.CALENDAR_MONTH;

    @Column(name = "period_start", nullable = false)
    private LocalDateTime periodStart;

    @Column(name = "period_end", nullable = false)
    private LocalDateTime periodEnd;

    @Column(name = "opening_available_credits", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal openingAvailableCredits = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "opening_pending_credits", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal openingPendingCredits = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "opening_reserved_credits", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal openingReservedCredits = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "closing_available_credits", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal closingAvailableCredits = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "closing_pending_credits", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal closingPendingCredits = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "closing_reserved_credits", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal closingReservedCredits = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "total_credits_earned", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal totalCreditsEarned = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "total_credits_matured", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal totalCreditsMatured = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "total_credits_consumed", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal totalCreditsConsumed = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "total_credits_refunded", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal totalCreditsRefunded = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "total_credits_reversed", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal totalCreditsReversed = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "total_credits_expired", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal totalCreditsExpired = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "net_available_delta", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal netAvailableDelta = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "total_transactions_count", nullable = false)
    @Builder.Default
    private Integer totalTransactionsCount = 0;

    @Column(name = "unrecovered_deficit_amount", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal unrecoveredDeficitAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "recovery_restriction_active", nullable = false)
    @Builder.Default
    private Boolean recoveryRestrictionActive = false;

    @Column(name = "generated_by_user_id")
    private Long generatedByUserId;

    @Column(name = "generated_by_role", length = 64)
    private String generatedByRole;

    @Column(name = "statement_status", nullable = false, length = 32)
    @Builder.Default
    private String statementStatus = "COMMITTED";

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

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

