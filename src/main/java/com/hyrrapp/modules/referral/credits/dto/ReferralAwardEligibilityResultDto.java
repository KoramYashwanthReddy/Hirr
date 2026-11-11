package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditAwardEligibilityStatus;
import com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState;
import com.hyrrapp.modules.referral.credits.enums.RewardUnitType;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralAwardEligibilityResultDto {

    private Long referralSubmissionId;
    private Long companyId;
    private Long campaignId;
    private Long jobId;
    private Long referrerUserId;
    private Long candidateUserId;
    private RewardMilestone qualifyingMilestone;
    private String sourceEligibilityType;
    private CreditAwardEligibilityStatus eligibilityStatus;
    private boolean eligible;
    private boolean requiresApproval;
    private CreditRewardLifecycleState recommendedLifecycleState;
    private RewardUnitType rewardUnitType;
    private BigDecimal creditQuantity;
    private Integer retentionDays;
    private Integer expirationDays;
    private Long policyId;
    private String policyReference;
    private Integer policyVersion;
    private String decisionCode;
    private String rationale;
    private List<String> ruleViolations;
    private String existingCreditAwardReference;
    private String existingLedgerTransactionReference;
    private LocalDateTime evaluatedAt;
}

