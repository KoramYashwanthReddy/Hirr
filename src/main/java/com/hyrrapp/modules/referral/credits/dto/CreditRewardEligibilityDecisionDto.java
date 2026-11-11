package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.RewardUnitType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditRewardEligibilityDecisionDto {
    private boolean eligible;
    private CreditRewardLifecycleState recommendedState;
    private RewardUnitType rewardUnitType;
    private HirrCreditAccountType beneficiaryAccountType;
    private Long beneficiaryUserId;
    private Long companyId;
    private BigDecimal approvedCreditQuantity;
    private Integer boundPolicyVersion;
    private LocalDateTime projectedExpirationAt;
    private String decisionCode;
    private String rationale;
    private List<String> ruleViolations;
}

