package com.hyrrapp.modules.referral.policy.dto;

import com.hyrrapp.modules.referral.policy.enums.BountyType;
import com.hyrrapp.modules.referral.policy.enums.TierAccumulationRule;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateBountyPolicyRequest {

    @NotBlank(message = "Policy name is required")
    private String name;

    private String description;
    private Long jobId;

    @NotNull(message = "Bounty type is required")
    private BountyType bountyType;

    private String currency;

    @DecimalMin(value = "0.00", message = "Fixed bounty amount must be non-negative")
    private BigDecimal fixedBountyAmount;

    @DecimalMin(value = "0.00", message = "Max bounty cap must be non-negative")
    private BigDecimal maxBountyCap;

    private TierAccumulationRule accumulationRule;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;

    @Valid
    @Builder.Default
    private List<BountyTierDto> tiers = new ArrayList<>();
}

