package com.hyrrapp.modules.referral.policy.dto;

import com.hyrrapp.modules.referral.policy.enums.BountyPolicyStatus;
import com.hyrrapp.modules.referral.policy.enums.BountyType;
import com.hyrrapp.modules.referral.policy.enums.TierAccumulationRule;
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
public class BountyPolicyVersionDto {

    private Long id;
    private Long policyId;
    private String policyCode;
    private Integer versionNumber;
    private Long companyId;
    private Long campaignId;
    private Long jobId;
    private BountyType bountyType;
    private BountyPolicyStatus status;
    private String currency;
    private BigDecimal fixedBountyAmount;
    private BigDecimal maxBountyCap;
    private TierAccumulationRule accumulationRule;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private Long publishedByUserId;
    private String changeLog;
    private String tiersSnapshot;
    @Builder.Default
    private List<BountyTierDto> tiers = new ArrayList<>();
    private LocalDateTime createdAt;
}

