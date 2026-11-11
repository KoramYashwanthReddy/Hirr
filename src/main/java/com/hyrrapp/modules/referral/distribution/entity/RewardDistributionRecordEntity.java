package com.hyrrapp.modules.referral.distribution.entity;

import com.hyrrapp.modules.referral.distribution.enums.DistributionStatus;
import com.hyrrapp.modules.referral.distribution.enums.FeeBearingParty;
import com.hyrrapp.modules.referral.policy.entity.RewardCalculationRecordEntity;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "referral_reward_distributions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RewardDistributionRecordEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "distribution_reference", nullable = false, unique = true, length = 64)
    private String distributionReference;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "referral_id", nullable = false)
    private Long referralId;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    @Column(name = "reward_obligation_reference", nullable = false, length = 128)
    private String rewardObligationReference;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_calculation_id")
    private RewardCalculationRecordEntity sourceCalculation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "commission_policy_id")
    private CommissionPolicyEntity commissionPolicy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "commission_policy_version_id")
    private CommissionPolicyVersionEntity commissionPolicyVersion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_fee_policy_id")
    private CommissionPolicyEntity serviceFeePolicy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_fee_policy_version_id")
    private CommissionPolicyVersionEntity serviceFeePolicyVersion;

    @Column(nullable = false, length = 3)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "gross_bounty_amount", nullable = false, precision = 16, scale = 2)
    private BigDecimal grossBountyAmount;

    @Column(name = "platform_commission_amount", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal platformCommissionAmount = BigDecimal.ZERO;

    @Column(name = "service_fee_amount", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal serviceFeeAmount = BigDecimal.ZERO;

    @Column(name = "net_referrer_reward_amount", nullable = false, precision = 16, scale = 2)
    private BigDecimal netReferrerRewardAmount;

    @Column(name = "company_total_cost", nullable = false, precision = 16, scale = 2)
    private BigDecimal companyTotalCost;

    @Enumerated(EnumType.STRING)
    @Column(name = "commission_fee_bearing_party", nullable = false, length = 32)
    private FeeBearingParty commissionFeeBearingParty;

    @Enumerated(EnumType.STRING)
    @Column(name = "service_fee_bearing_party", nullable = false, length = 32)
    private FeeBearingParty serviceFeeBearingParty;

    @Enumerated(EnumType.STRING)
    @Column(name = "distribution_status", nullable = false, length = 32)
    @Builder.Default
    private DistributionStatus distributionStatus = DistributionStatus.CALCULATED;

    @Column(name = "reservation_reference", length = 64)
    private String reservationReference;

    @Column(name = "idempotency_key", length = 128, unique = true)
    private String idempotencyKey;

    @Column(name = "breakdown_explanation", columnDefinition = "TEXT")
    private String breakdownExplanation;

    @Column(name = "calculated_at", nullable = false, updatable = false)
    private LocalDateTime calculatedAt;

    @PrePersist
    protected void onCreate() {
        if (calculatedAt == null) calculatedAt = LocalDateTime.now();
        if (currency == null) currency = "USD";
        if (distributionStatus == null) distributionStatus = DistributionStatus.CALCULATED;
        if (platformCommissionAmount == null) platformCommissionAmount = BigDecimal.ZERO;
        if (serviceFeeAmount == null) serviceFeeAmount = BigDecimal.ZERO;
    }
}

