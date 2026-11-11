package com.hyrrapp.modules.referral.entity;

import com.hyrrapp.modules.referral.model.BountyRewardType;
import com.hyrrapp.modules.referral.model.BountyRuleStatus;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_bounty_rules",
        indexes = {
                @Index(name = "idx_ref_bounty_comp_camp", columnList = "company_id, campaign_id"),
                @Index(name = "idx_ref_bounty_job", columnList = "job_id"),
                @Index(name = "idx_ref_bounty_status", columnList = "company_id, campaign_id, status"),
                @Index(name = "idx_ref_bounty_milestone", columnList = "campaign_id, target_milestone"),
                @Index(name = "idx_ref_bounty_priority", columnList = "campaign_id, rule_priority DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralBountyRuleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "rule_name", nullable = false, length = 255)
    private String ruleName;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    @Builder.Default
    private BountyRuleStatus status = BountyRuleStatus.DRAFT;

    @Enumerated(EnumType.STRING)
    @Column(name = "reward_type", nullable = false, length = 50)
    @Builder.Default
    private BountyRewardType rewardType = BountyRewardType.FIXED_AMOUNT;

    @Column(name = "bounty_amount", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal bountyAmount = BigDecimal.ZERO;

    @Column(nullable = false, length = 3)
    @Builder.Default
    private String currency = "USD";

    @Enumerated(EnumType.STRING)
    @Column(name = "reward_unit_type", nullable = false, length = 32)
    @Builder.Default
    private com.hyrrapp.modules.referral.credits.enums.RewardUnitType rewardUnitType =
            com.hyrrapp.modules.referral.credits.enums.RewardUnitType.HIRR_CREDITS;

    @Column(name = "credit_reward_quantity", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal creditRewardQuantity = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_milestone", nullable = false, length = 64)
    @Builder.Default
    private RewardMilestone targetMilestone = RewardMilestone.CANDIDATE_HIRED;

    @Column(name = "probation_days")
    @Builder.Default
    private Integer probationDays = 90;

    @Column(name = "rule_priority", nullable = false)
    @Builder.Default
    private Integer rulePriority = 0;

    @Column(name = "effective_start_date")
    private LocalDateTime effectiveStartDate;

    @Column(name = "effective_end_date")
    private LocalDateTime effectiveEndDate;

    @Column(name = "conditions_json", columnDefinition = "TEXT")
    private String conditionsJson;

    @Column(name = "rule_version", nullable = false)
    @Builder.Default
    private Integer ruleVersion = 1;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "updated_by_user_id")
    private Long updatedByUserId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", insertable = false, updatable = false)
    private ReferralCampaignEntity campaign;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", insertable = false, updatable = false)
    private JobPosting jobPosting;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) this.createdAt = now;
        if (this.updatedAt == null) this.updatedAt = now;
        if (this.status == null) this.status = BountyRuleStatus.DRAFT;
        if (this.rewardType == null) this.rewardType = BountyRewardType.FIXED_AMOUNT;
        if (this.bountyAmount == null) this.bountyAmount = BigDecimal.ZERO;
        if (this.currency == null) this.currency = "USD";
        if (this.targetMilestone == null) this.targetMilestone = RewardMilestone.CANDIDATE_HIRED;
        if (this.rulePriority == null) this.rulePriority = 0;
        if (this.ruleVersion == null) this.ruleVersion = 1;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

