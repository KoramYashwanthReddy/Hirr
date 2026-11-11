package com.hyrrapp.modules.referral.policy.dto;

import com.hyrrapp.modules.referral.policy.enums.RewardMilestone;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BountyTierDto {

    private Long id;
    private String tierCode;

    @NotBlank(message = "Tier name is required")
    private String tierName;

    @NotNull(message = "Reward milestone is required")
    private RewardMilestone rewardMilestone;

    @NotNull(message = "Reward amount is required")
    @DecimalMin(value = "0.01", message = "Reward amount must be greater than zero")
    private BigDecimal rewardAmount;

    private String currency;
    private Integer tierOrder;
    private Integer holdDurationDays;
    private String conditionsJson;
}

