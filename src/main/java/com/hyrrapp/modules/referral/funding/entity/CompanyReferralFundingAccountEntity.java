package com.hyrrapp.modules.referral.funding.entity;

import com.hyrrapp.modules.referral.funding.enums.FundingAccountStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "company_referral_funding_accounts",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_comp_ref_funding_account_comp_curr", columnNames = {"company_id", "currency"}),
                @UniqueConstraint(name = "uk_comp_ref_funding_account_num", columnNames = {"account_number"})
        },
        indexes = {
                @Index(name = "idx_comp_rfa_company", columnList = "company_id"),
                @Index(name = "idx_comp_rfa_status", columnList = "status"),
                @Index(name = "idx_comp_rfa_curr", columnList = "currency")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyReferralFundingAccountEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "account_number", nullable = false, length = 64)
    private String accountNumber;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private FundingAccountStatus status = FundingAccountStatus.ACTIVE;

    @Column(name = "total_funded_balance", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal totalFundedBalance = BigDecimal.ZERO;

    @Column(name = "reserved_balance", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal reservedBalance = BigDecimal.ZERO;

    @Column(name = "restricted_balance", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal restrictedBalance = BigDecimal.ZERO;

    @Column(name = "available_balance", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal availableBalance = BigDecimal.ZERO;

    @Column(name = "lifetime_funded", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal lifetimeFunded = BigDecimal.ZERO;

    @Column(name = "lifetime_disbursed", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal lifetimeDisbursed = BigDecimal.ZERO;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public void recalculateAvailableBalance() {
        if (totalFundedBalance == null) totalFundedBalance = BigDecimal.ZERO;
        if (reservedBalance == null) reservedBalance = BigDecimal.ZERO;
        if (restrictedBalance == null) restrictedBalance = BigDecimal.ZERO;

        BigDecimal calculated = totalFundedBalance.subtract(reservedBalance).subtract(restrictedBalance);
        if (calculated.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Available balance cannot be negative: " + calculated);
        }
        this.availableBalance = calculated;
    }

    public void creditDeposit(BigDecimal depositAmount) {
        if (depositAmount == null || depositAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Deposit amount must be strictly positive");
        }
        if (totalFundedBalance == null) totalFundedBalance = BigDecimal.ZERO;
        if (lifetimeFunded == null) lifetimeFunded = BigDecimal.ZERO;

        this.totalFundedBalance = this.totalFundedBalance.add(depositAmount);
        this.lifetimeFunded = this.lifetimeFunded.add(depositAmount);
        recalculateAvailableBalance();
    }

    public void debitAdjustment(BigDecimal adjustmentAmount) {
        if (adjustmentAmount == null || adjustmentAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Adjustment amount must be strictly positive");
        }
        if (this.availableBalance.compareTo(adjustmentAmount) < 0) {
            throw new IllegalStateException("Insufficient available balance for debit adjustment. Available: " 
                    + this.availableBalance + ", Requested: " + adjustmentAmount);
        }
        this.totalFundedBalance = this.totalFundedBalance.subtract(adjustmentAmount);
        recalculateAvailableBalance();
    }
}

