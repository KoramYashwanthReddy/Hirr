package com.hyrrapp.modules.referral.policy.entity;

import com.hyrrapp.modules.referral.policy.enums.RewardMilestone;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "referral_bounty_tiers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BountyTierDefinitionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "policy_id")
    private BountyPolicyEntity policy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "policy_version_id")
    private BountyPolicyVersionEntity policyVersion;

    @Column(name = "tier_code", nullable = false, length = 64)
    private String tierCode;

    @Column(name = "tier_name", nullable = false, length = 128)
    private String tierName;

    @Enumerated(EnumType.STRING)
    @Column(name = "reward_milestone", nullable = false, length = 64)
    private RewardMilestone rewardMilestone;

    @Column(name = "reward_amount", nullable = false, precision = 16, scale = 2)
    private BigDecimal rewardAmount;

    @Column(nullable = false, length = 3)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "tier_order", nullable = false)
    @Builder.Default
    private Integer tierOrder = 1;

    @Column(name = "hold_duration_days", nullable = false)
    @Builder.Default
    private Integer holdDurationDays = 30;

    @Column(name = "conditions_json", columnDefinition = "TEXT")
    private String conditionsJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (currency == null) currency = "USD";
        if (tierOrder == null) tierOrder = 1;
        if (holdDurationDays == null) holdDurationDays = 30;
    }
}

