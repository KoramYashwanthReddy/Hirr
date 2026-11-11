package com.hyrrapp.modules.referral.budget.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_budget_consumption_records",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_rbcr_reference", columnNames = {"consumption_reference"}),
                @UniqueConstraint(name = "uk_rbcr_idempotency", columnNames = {"idempotency_key"})
        },
        indexes = {
                @Index(name = "idx_rbcr_company_campaign", columnList = "company_id, campaign_id"),
                @Index(name = "idx_rbcr_reservation", columnList = "reservation_id"),
                @Index(name = "idx_rbcr_obligation", columnList = "reward_obligation_reference"),
                @Index(name = "idx_rbcr_created_at", columnList = "company_id, created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralBudgetConsumptionRecordEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consumption_reference", nullable = false, length = 64)
    private String consumptionReference;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reservation_id", nullable = false)
    private CampaignBountyReservationEntity reservation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "budget_id", nullable = false)
    private CampaignReferralBudgetEntity budget;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "reward_obligation_reference", nullable = false, length = 128)
    private String rewardObligationReference;

    @Column(name = "consumed_amount", nullable = false, precision = 16, scale = 2)
    private BigDecimal consumedAmount;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "payout_reference", length = 128)
    private String payoutReference;

    @Column(name = "is_partial", nullable = false)
    @Builder.Default
    private Boolean isPartial = false;

    @Column(name = "remaining_reserved_after", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal remainingReservedAfter = BigDecimal.ZERO;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "consumed_by_user_id")
    private Long consumedByUserId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

