package com.hyrrapp.modules.referral.entity;

import com.hyrrapp.modules.referral.model.BountyRewardType;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_bounty_rule_versions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_ref_bounty_rule_ver", columnNames = {"rule_id", "rule_version"})
        },
        indexes = {
                @Index(name = "idx_ref_bounty_ver_rule", columnList = "rule_id, rule_version"),
                @Index(name = "idx_ref_bounty_ver_comp", columnList = "company_id, rule_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralBountyRuleVersionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_id", nullable = false)
    private Long ruleId;

    @Column(name = "rule_version", nullable = false)
    private Integer ruleVersion;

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
    @Column(name = "reward_type", nullable = false, length = 50)
    private BountyRewardType rewardType;

    @Column(name = "bounty_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal bountyAmount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_milestone", nullable = false, length = 64)
    private RewardMilestone targetMilestone;

    @Column(name = "probation_days")
    private Integer probationDays;

    @Column(name = "rule_priority")
    private Integer rulePriority;

    @Column(name = "effective_start_date")
    private LocalDateTime effectiveStartDate;

    @Column(name = "effective_end_date")
    private LocalDateTime effectiveEndDate;

    @Column(name = "conditions_json", columnDefinition = "TEXT")
    private String conditionsJson;

    @Column(name = "snapshot_reason", length = 255)
    private String snapshotReason;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
