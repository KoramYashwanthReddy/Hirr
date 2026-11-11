package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.BountyRewardType;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Pattern;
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
public class UpdateBountyRuleRequest {

    private String ruleName;

    private String description;

    private BountyRewardType rewardType;

    @DecimalMin(value = "0.00", message = "Bounty amount cannot be negative")
    private BigDecimal bountyAmount;

    @Pattern(regexp = "^[A-Z]{3}$", message = "Currency must be a valid 3-letter ISO-4217 code")
    private String currency;

    private com.hyrrapp.modules.referral.credits.enums.RewardUnitType rewardUnitType;

    @DecimalMin(value = "0.00", message = "Credit reward quantity cannot be negative")
    private BigDecimal creditRewardQuantity;

    private RewardMilestone targetMilestone;

    private Long jobId;

    private Integer probationDays;

    private Integer rulePriority;

    private LocalDateTime effectiveStartDate;

    private LocalDateTime effectiveEndDate;

    private String conditionsJson;

    private String changeReason;
}

