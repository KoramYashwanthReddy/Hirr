package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.BountyRewardType;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
public class CreateBountyRuleRequest {

    @NotBlank(message = "Rule name is required")
    private String ruleName;

    private String description;

    @Builder.Default
    private BountyRewardType rewardType = BountyRewardType.FIXED_AMOUNT;

    @NotNull(message = "Bounty amount is required")
    @DecimalMin(value = "0.00", message = "Bounty amount cannot be negative")
    private BigDecimal bountyAmount;

    @Builder.Default
    @Pattern(regexp = "^[A-Z]{3}$", message = "Currency must be a valid 3-letter ISO-4217 code")
    private String currency = "USD";

    private com.hyrrapp.modules.referral.credits.enums.RewardUnitType rewardUnitType;

    @DecimalMin(value = "0.00", message = "Credit reward quantity cannot be negative")
    private BigDecimal creditRewardQuantity;

    @NotNull(message = "Target milestone is required")
    @Builder.Default
    private RewardMilestone targetMilestone = RewardMilestone.CANDIDATE_HIRED;

    private Long jobId;

    @Builder.Default
    private Integer probationDays = 90;

    @Builder.Default
    private Integer rulePriority = 0;

    private LocalDateTime effectiveStartDate;

    private LocalDateTime effectiveEndDate;

    private String conditionsJson;
}

