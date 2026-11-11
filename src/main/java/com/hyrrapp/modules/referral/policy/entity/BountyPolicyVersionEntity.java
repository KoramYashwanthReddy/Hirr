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
@Table(name = "referral_bounty_policy_versions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BountyPolicyVersionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "policy_id", nullable = false)
    private BountyPolicyEntity policy;

    @Column(name = "policy_code", nullable = false, length = 64)
    private String policyCode;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "job_id")
    private Long jobId;

    @Enumerated(EnumType.STRING)
    @Column(name = "bounty_type", nullable = false, length = 32)
    private BountyType bountyType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private BountyPolicyStatus status;

    @Column(nullable = false, length = 3)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "fixed_bounty_amount", precision = 16, scale = 2)
    private BigDecimal fixedBountyAmount;

    @Column(name = "max_bounty_cap", precision = 16, scale = 2)
    private BigDecimal maxBountyCap;

    @Enumerated(EnumType.STRING)
    @Column(name = "accumulation_rule", nullable = false, length = 32)
    private TierAccumulationRule accumulationRule;

    @Column(name = "effective_from")
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_to")
    private LocalDateTime effectiveTo;

    @Column(name = "published_by_user_id")
    private Long publishedByUserId;

    @Column(name = "change_log", columnDefinition = "TEXT")
    private String changeLog;

    @Column(name = "tiers_snapshot", columnDefinition = "TEXT")
    private String tiersSnapshot;

    @OneToMany(mappedBy = "policyVersion", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("tierOrder ASC")
    @Builder.Default
    private List<BountyTierDefinitionEntity> tiers = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (currency == null) currency = "USD";
    }

    public void addTier(BountyTierDefinitionEntity tier) {
        tiers.add(tier);
        tier.setPolicyVersion(this);
    }
}

