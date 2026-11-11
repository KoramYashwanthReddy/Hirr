package com.hyrrapp.modules.referral.distribution.dto;

import com.hyrrapp.modules.referral.distribution.enums.DistributionStatus;
import com.hyrrapp.modules.referral.distribution.enums.FeeBearingParty;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RewardDistributionResultDto {

    private String distributionReference;
    private Long companyId;
    private Long campaignId;
    private Long referralId;
    private Long applicationId;
    private String rewardObligationReference;
    private Long sourceCalculationId;
    private Long commissionPolicyId;
    private Integer commissionPolicyVersion;
    private Long serviceFeePolicyId;
    private Integer serviceFeePolicyVersion;
    private String currency;
    private BigDecimal grossBountyAmount;
    private BigDecimal platformCommissionAmount;
    private BigDecimal serviceFeeAmount;
    private BigDecimal netReferrerRewardAmount;
    private BigDecimal companyTotalCost;
    private FeeBearingParty commissionFeeBearingParty;
    private FeeBearingParty serviceFeeBearingParty;
    private DistributionStatus distributionStatus;
    private String reservationReference;
    private String idempotencyKey;
    private String breakdownExplanation;
    private LocalDateTime calculatedAt;
}

