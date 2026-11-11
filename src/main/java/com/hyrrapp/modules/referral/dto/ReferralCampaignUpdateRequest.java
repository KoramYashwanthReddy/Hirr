package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ReferralType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralCampaignUpdateRequest {

    @Size(max = 255, message = "Campaign name must not exceed 255 characters")
    private String name;

    private String description;

    private ReferralType referralType;

    @DecimalMin(value = "0.0", message = "Bounty amount cannot be negative")
    private BigDecimal bountyAmount;

    @Size(min = 3, max = 3, message = "Currency must be a 3-letter ISO code")
    private String currency;

    @DecimalMin(value = "0.0", message = "Max bounty cap cannot be negative")
    private BigDecimal maxBountyCap;

    private com.hyrrapp.modules.referral.credits.enums.RewardUnitType rewardUnitType;

    @DecimalMin(value = "0.0", message = "Default credit reward cannot be negative")
    private BigDecimal defaultCreditReward;

    @DecimalMin(value = "0.0", message = "Max credit reward cap cannot be negative")
    private BigDecimal maxCreditRewardCap;

    private LocalDateTime startDate;

    private LocalDateTime endDate;

    private Long ownerUserId;

    private String adminNotes;
}

