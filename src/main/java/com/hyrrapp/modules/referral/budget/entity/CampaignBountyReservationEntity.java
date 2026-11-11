package com.hyrrapp.modules.referral.budget.entity;

import com.hyrrapp.modules.referral.budget.enums.BountyReservationStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "campaign_bounty_reservations",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_cbr_reference", columnNames = {"reservation_reference"}),
                @UniqueConstraint(name = "uk_cbr_idempotency", columnNames = {"idempotency_key"}),
                @UniqueConstraint(name = "uk_cbr_company_obligation", columnNames = {"company_id", "reward_obligation_reference"})
        },
        indexes = {
                @Index(name = "idx_cbr_budget_status", columnList = "budget_id, status"),
                @Index(name = "idx_cbr_company_campaign", columnList = "company_id, campaign_id"),
                @Index(name = "idx_cbr_referral", columnList = "referral_id"),
                @Index(name = "idx_cbr_obligation", columnList = "reward_obligation_reference")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CampaignBountyReservationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reservation_reference", nullable = false, length = 64)
    private String reservationReference;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "budget_id", nullable = false)
    private CampaignReferralBudgetEntity budget;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "referral_id")
    private Long referralId;

    @Column(name = "application_id")
    private Long applicationId;

    @Column(name = "reward_obligation_reference", nullable = false, length = 128)
    private String rewardObligationReference;

    @Column(name = "reserved_amount", nullable = false, precision = 16, scale = 2)
    private BigDecimal reservedAmount;

    @Column(name = "consumed_amount", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal consumedAmount = BigDecimal.ZERO;

    @Column(name = "remaining_reserved_amount", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal remainingReservedAmount = BigDecimal.ZERO;

    @Column(name = "is_partially_consumed", nullable = false)
    @Builder.Default
    private Boolean isPartiallyConsumed = false;

    public boolean isPartiallyConsumed() {
        return Boolean.TRUE.equals(isPartiallyConsumed);
    }

    @Column(name = "last_consumption_reference", length = 64)
    private String lastConsumptionReference;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private BountyReservationStatus status = BountyReservationStatus.RESERVED;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "hold_expires_at")
    private LocalDateTime holdExpiresAt;

    @Column(name = "released_at")
    private LocalDateTime releasedAt;

    @Column(name = "release_reason", columnDefinition = "TEXT")
    private String releaseReason;

    @Column(name = "consumed_at")
    private LocalDateTime consumedAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "cancellation_reason", columnDefinition = "TEXT")
    private String cancellationReason;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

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

    @PrePersist
    protected void onPrePersist() {
        if (remainingReservedAmount == null || (remainingReservedAmount.compareTo(BigDecimal.ZERO) == 0 && reservedAmount != null && reservedAmount.compareTo(BigDecimal.ZERO) > 0)) {
            remainingReservedAmount = reservedAmount;
        }
        if (consumedAmount == null) {
            consumedAmount = BigDecimal.ZERO;
        }
        if (isPartiallyConsumed == null) {
            isPartiallyConsumed = false;
        }
    }
}

