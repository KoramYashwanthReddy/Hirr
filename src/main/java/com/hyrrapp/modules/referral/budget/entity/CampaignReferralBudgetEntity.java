package com.hyrrapp.modules.referral.budget.entity;

import com.hyrrapp.modules.referral.budget.enums.CampaignBudgetStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "campaign_referral_budgets",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_crb_code", columnNames = {"budget_code"}),
                @UniqueConstraint(name = "uk_crb_company_campaign", columnNames = {"company_id", "campaign_id"})
        },
        indexes = {
                @Index(name = "idx_crb_company", columnList = "company_id"),
                @Index(name = "idx_crb_campaign", columnList = "campaign_id"),
                @Index(name = "idx_crb_status", columnList = "company_id, status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CampaignReferralBudgetEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "budget_code", nullable = false, length = 64)
    private String budgetCode;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "allocated_budget", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal allocatedBudget = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "reserved_amount", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal reservedAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "consumed_amount", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal consumedAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "available_budget", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal availableBudget = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private CampaignBudgetStatus status = CampaignBudgetStatus.ACTIVE;

    @Column(name = "recovered_amount", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal recoveredAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "last_recovered_at")
    private LocalDateTime lastRecoveredAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "recovery_status", nullable = false, length = 32)
    @Builder.Default
    private com.hyrrapp.modules.referral.recovery.enums.CampaignRecoveryStatus recoveryStatus = com.hyrrapp.modules.referral.recovery.enums.CampaignRecoveryStatus.NOT_REQUESTED;

    @Column(name = "is_exhausted", nullable = false)
    @Builder.Default
    private boolean isExhausted = false;

    @Column(name = "exhausted_at")
    private LocalDateTime exhaustedAt;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "updated_by_user_id")
    private Long updatedByUserId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    public void recalculateAvailableBudget() {
        if (allocatedBudget == null) allocatedBudget = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (reservedAmount == null) reservedAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (consumedAmount == null) consumedAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        this.availableBudget = allocatedBudget.subtract(reservedAmount).subtract(consumedAmount);
        if (this.availableBudget.compareTo(BigDecimal.ZERO) < 0) {
            this.availableBudget = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        boolean nowExhausted = this.availableBudget.compareTo(BigDecimal.ZERO) <= 0;
        if (nowExhausted && !this.isExhausted) {
            this.isExhausted = true;
            this.exhaustedAt = LocalDateTime.now();
            if (this.status == CampaignBudgetStatus.ACTIVE) {
                this.status = CampaignBudgetStatus.EXHAUSTED;
            }
        } else if (!nowExhausted && this.isExhausted) {
            this.isExhausted = false;
            this.exhaustedAt = null;
            if (this.status == CampaignBudgetStatus.EXHAUSTED) {
                this.status = CampaignBudgetStatus.ACTIVE;
            }
        }
    }

    public void increaseAllocation(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Allocation increase must be strictly positive");
        }
        this.allocatedBudget = this.allocatedBudget.add(amount.setScale(2, RoundingMode.HALF_UP));
        recalculateAvailableBudget();
    }

    public void decreaseAllocation(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Allocation decrease must be strictly positive");
        }
        BigDecimal scaled = amount.setScale(2, RoundingMode.HALF_UP);
        BigDecimal minRequired = this.reservedAmount.add(this.consumedAmount);
        BigDecimal newAllocated = this.allocatedBudget.subtract(scaled);

        if (newAllocated.compareTo(minRequired) < 0) {
            throw new IllegalStateException("Cannot reduce campaign budget below outstanding commitments. Required: "
                    + minRequired + " " + currency + ", Proposed new allocated: " + newAllocated + " " + currency);
        }
        this.allocatedBudget = newAllocated;
        recalculateAvailableBudget();
    }

    public void reserveBounty(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Bounty reservation amount must be strictly positive");
        }
        BigDecimal scaled = amount.setScale(2, RoundingMode.HALF_UP);
        if (this.availableBudget.compareTo(scaled) < 0) {
            throw new IllegalStateException("Insufficient available campaign budget. Requested: "
                    + scaled + " " + currency + ", Available: " + this.availableBudget + " " + currency);
        }
        this.reservedAmount = this.reservedAmount.add(scaled);
        recalculateAvailableBudget();
    }

    public void releaseReservation(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Reservation release amount must be strictly positive");
        }
        BigDecimal scaled = amount.setScale(2, RoundingMode.HALF_UP);
        if (this.reservedAmount.compareTo(scaled) < 0) {
            throw new IllegalStateException("Cannot release more than active reserved bounty amount. Active: "
                    + this.reservedAmount + ", Release requested: " + scaled);
        }
        this.reservedAmount = this.reservedAmount.subtract(scaled);
        recalculateAvailableBudget();
    }

    public void consumeReservation(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Reservation consumption amount must be strictly positive");
        }
        BigDecimal scaled = amount.setScale(2, RoundingMode.HALF_UP);
        if (this.reservedAmount.compareTo(scaled) < 0) {
            throw new IllegalStateException("Cannot consume more than active reserved bounty amount. Active: "
                    + this.reservedAmount + ", Consumption requested: " + scaled);
        }
        this.reservedAmount = this.reservedAmount.subtract(scaled);
        this.consumedAmount = this.consumedAmount.add(scaled);
        recalculateAvailableBudget();
    }
}

