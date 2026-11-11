package com.hyrrapp.modules.referral.budget.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_financial_limits",
        indexes = {
                @Index(name = "idx_rfl_company", columnList = "company_id"),
                @Index(name = "idx_rfl_campaign", columnList = "campaign_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralFinancialLimitEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id")
    private Long campaignId; // Null indicates company-wide default limits

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "max_campaign_allocation", precision = 16, scale = 2)
    private BigDecimal maxCampaignAllocation;

    @Column(name = "max_individual_reservation", precision = 16, scale = 2)
    private BigDecimal maxIndividualReservation;

    @Column(name = "max_outstanding_reservations_amount", precision = 16, scale = 2)
    private BigDecimal maxOutstandingReservationsAmount;

    @Column(name = "max_monthly_spend", precision = 16, scale = 2)
    private BigDecimal maxMonthlySpend;

    @Column(name = "current_monthly_spend", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal currentMonthlySpend = BigDecimal.ZERO;

    @Column(name = "spend_period_start")
    private LocalDate spendPeriodStart;

    @Column(name = "is_financial_locked", nullable = false)
    @Builder.Default
    private Boolean isFinancialLocked = false;

    public boolean isFinancialLocked() {
        return Boolean.TRUE.equals(isFinancialLocked);
    }

    public void setFinancialLocked(boolean locked) {
        this.isFinancialLocked = locked;
    }

    public String getFinancialLockReason() {
        return lockReason;
    }

    public void setFinancialLockReason(String reason) {
        this.lockReason = reason;
    }

    public LocalDateTime getFinancialLockedAt() {
        return lockedAt;
    }

    public void setFinancialLockedAt(LocalDateTime at) {
        this.lockedAt = at;
    }

    @Column(name = "lock_reason", columnDefinition = "TEXT")
    private String lockReason;

    @Column(name = "locked_at")
    private LocalDateTime lockedAt;

    @Column(name = "locked_by_user_id")
    private Long lockedByUserId;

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
}

