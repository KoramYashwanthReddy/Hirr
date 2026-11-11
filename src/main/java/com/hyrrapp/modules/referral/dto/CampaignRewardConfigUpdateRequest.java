package com.hyrrapp.modules.referral.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Request to modify reward configuration for an active/draft campaign before referrals are attributed (Module 80).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CampaignRewardConfigUpdateRequest {

    @NotNull(message = "Default credit reward is required")
    @DecimalMin(value = "0.00", message = "Default credit reward cannot be negative")
    @JsonProperty("defaultCreditReward")
    private BigDecimal defaultCreditReward;

    @DecimalMin(value = "0.00", message = "Max credit reward cap cannot be negative")
    @JsonProperty("maxCreditRewardCap")
    private BigDecimal maxCreditRewardCap;

    @DecimalMin(value = "0.00", message = "Bounty amount cannot be negative")
    @JsonProperty("bountyAmount")
    private BigDecimal bountyAmount;

    @JsonProperty("notes")
    private String notes;
}

