package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ReferralEligibilityStatus;
import com.hyrrapp.modules.referral.model.RewardEligibilityStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralDomainValidationResultDto {
    private boolean valid;
    private ReferralEligibilityStatus referralEligibility;
    private RewardEligibilityStatus rewardEligibility;
    private List<String> ruleViolations;
    private List<String> errorCodes;
    private int evaluatedRulesCount;
    private String financialSettlementAdvice;
}

