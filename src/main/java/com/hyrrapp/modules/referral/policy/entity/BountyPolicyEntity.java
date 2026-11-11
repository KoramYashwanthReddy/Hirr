package com.hyrrapp.modules.referral.policy.entity;

import com.hyrrapp.modules.referral.policy.enums.BountyPolicyStatus;
import com.hyrrapp.modules.referral.policy.enums.BountyType;
import com.hyrrapp.modules.referral.policy.enums.TierAccumulationRule;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "referral_bounty_policies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BountyPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_code", nullable = false, unique = true, length = 64)
    private String policyCode;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "job_id")
    private Long jobId;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "bounty_type", nullable = false, length = 32)
    @Builder.Default
    private BountyType bountyType = BountyType.TIERED_MILESTONE;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    @Builder.Default
    private BountyPolicyStatus status = BountyPolicyStatus.DRAFT;

    @Column(name = "current_version_number", nullable = false)
    @Builder.Default
    private Integer currentVersionNumber = 1;

    @Column(nullable = false, length = 3)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "fixed_bounty_amount", precision = 16, scale = 2)
    private BigDecimal fixedBountyAmount;

    @Column(name = "max_bounty_cap", precision = 16, scale = 2)
    private BigDecimal maxBountyCap;

    @Enumerated(EnumType.STRING)
    @Column(name = "accumulation_rule", nullable = false, length = 32)
    @Builder.Default
    private TierAccumulationRule accumulationRule = TierAccumulationRule.INCREMENTAL_MILESTONES;

    @Column(name = "effective_from")
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_to")
    private LocalDateTime effectiveTo;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "activated_by_user_id")
    private Long activatedByUserId;

    @Column(name = "retired_at")
    private LocalDateTime retiredAt;

    @OneToMany(mappedBy = "policy", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("tierOrder ASC")
    @Builder.Default
    private List<BountyTierDefinitionEntity> tiers = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (updatedAt == null) updatedAt = LocalDateTime.now();
        if (currency == null) currency = "USD";
        if (currentVersionNumber == null) currentVersionNumber = 1;
        if (status == null) status = BountyPolicyStatus.DRAFT;
        if (bountyType == null) bountyType = BountyType.TIERED_MILESTONE;
        if (accumulationRule == null) accumulationRule = TierAccumulationRule.INCREMENTAL_MILESTONES;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public void addTier(BountyTierDefinitionEntity tier) {
        tiers.add(tier);
        tier.setPolicy(this);
    }

    public void removeTier(BountyTierDefinitionEntity tier) {
        tiers.remove(tier);
        tier.setPolicy(null);
    }
}

