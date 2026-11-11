package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.BountyRewardType;
import com.hyrrapp.modules.referral.model.BountyRuleStatus;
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
public class ReferralBountyRuleDto {
    private Long id;
    private Long companyId;
    private Long campaignId;
    private Long jobId;
    private String jobTitle;
    private String ruleName;
    private String description;
    private BountyRuleStatus status;
    private BountyRewardType rewardType;
    private BigDecimal bountyAmount;
    private String currency;
    private com.hyrrapp.modules.referral.credits.enums.RewardUnitType rewardUnitType;
    private BigDecimal creditRewardQuantity;
    private RewardMilestone targetMilestone;
    private Integer probationDays;
    private Integer rulePriority;
    private LocalDateTime effectiveStartDate;
    private LocalDateTime effectiveEndDate;
    private String conditionsJson;
    private Integer ruleVersion;
    private Long createdByUserId;
    private Long updatedByUserId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

