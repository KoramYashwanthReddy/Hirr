package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ReferralType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralCampaignCreateRequest {

    private Long companyId;

    @Size(min = 3, max = 64, message = "Campaign code must be between 3 and 64 characters if provided")
    private String campaignCode;

    @NotBlank(message = "Campaign name is required")
    @Size(max = 255, message = "Campaign name must not exceed 255 characters")
    private String name;

    private String description;

    @Builder.Default
    private ReferralType referralType = ReferralType.EMPLOYEE_INTERNAL;

    @DecimalMin(value = "0.0", message = "Bounty amount cannot be negative")
    @Builder.Default
    private BigDecimal bountyAmount = BigDecimal.ZERO;

    @Size(min = 3, max = 3, message = "Currency must be a 3-letter ISO code")
    @Builder.Default
    private String currency = "USD";

    @DecimalMin(value = "0.0", message = "Max bounty cap cannot be negative")
    private BigDecimal maxBountyCap;

    private com.hyrrapp.modules.referral.credits.enums.RewardUnitType rewardUnitType;

    @DecimalMin(value = "0.0", message = "Default credit reward cannot be negative")
    private BigDecimal defaultCreditReward;

    @DecimalMin(value = "0.0", message = "Max credit reward cap cannot be negative")
    private BigDecimal maxCreditRewardCap;

    @NotNull(message = "Start date / scheduled activation timestamp is required")
    private LocalDateTime startDate;

    private LocalDateTime endDate;

    private Long ownerUserId;

    private String adminNotes;
}

