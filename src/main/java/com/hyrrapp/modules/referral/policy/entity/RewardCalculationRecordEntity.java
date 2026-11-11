package com.hyrrapp.modules.referral.policy.entity;

import com.hyrrapp.modules.referral.policy.enums.CalculationOutcome;
import com.hyrrapp.modules.referral.policy.enums.RewardMilestone;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "referral_reward_calculations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RewardCalculationRecordEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "calculation_reference", nullable = false, unique = true, length = 64)
    private String calculationReference;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "referral_id", nullable = false)
    private Long referralId;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    @Column(name = "candidate_id")
    private Long candidateId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "policy_id", nullable = false)
    private BountyPolicyEntity policy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "policy_version_id", nullable = false)
    private BountyPolicyVersionEntity policyVersion;

    @Column(name = "policy_version_number", nullable = false)
    private Integer policyVersionNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "qualifying_milestone", nullable = false, length = 64)
    private RewardMilestone qualifyingMilestone;

    @Column(name = "qualifying_tier_code", length = 64)
    private String qualifyingTierCode;

    @Column(name = "calculated_reward_amount", nullable = false, precision = 16, scale = 2)
    private BigDecimal calculatedRewardAmount;

    @Column(nullable = false, length = 3)
    @Builder.Default
    private String currency = "USD";

    @Enumerated(EnumType.STRING)
    @Column(name = "eligibility_outcome", nullable = false, length = 32)
    private CalculationOutcome eligibilityOutcome;

    @Column(name = "calculation_reason", columnDefinition = "TEXT")
    private String calculationReason;

    @Column(name = "reward_obligation_reference", nullable = false, length = 128)
    private String rewardObligationReference;

    @Column(name = "reservation_reference", length = 64)
    private String reservationReference;

    @Column(name = "is_reserved", nullable = false)
    @Builder.Default
    private Boolean isReserved = false;

    @Column(name = "idempotency_key", length = 128, unique = true)
    private String idempotencyKey;

    @Column(name = "calculated_at", nullable = false, updatable = false)
    private LocalDateTime calculatedAt;

    @PrePersist
    protected void onCreate() {
        if (calculatedAt == null) calculatedAt = LocalDateTime.now();
        if (currency == null) currency = "USD";
        if (isReserved == null) isReserved = false;
    }
}

