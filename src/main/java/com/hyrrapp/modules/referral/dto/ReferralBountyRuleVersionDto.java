package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.BountyRewardType;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralBountyRuleVersionDto {
    private Long id;
    private Long ruleId;
    private Integer ruleVersion;
    private Long companyId;
    private Long campaignId;
    private Long jobId;
    private String ruleName;
    private String description;
    private BountyRewardType rewardType;
    private BigDecimal bountyAmount;
    private String currency;
    private RewardMilestone targetMilestone;
    private Integer probationDays;
    private Integer rulePriority;
    private LocalDateTime effectiveStartDate;
    private LocalDateTime effectiveEndDate;
    private String conditionsJson;
    private String snapshotReason;
    private Long createdByUserId;
    private LocalDateTime createdAt;
}

