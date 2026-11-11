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
public class BountyPolicyDto {

    private Long id;
    private String policyCode;
    private Long companyId;
    private Long campaignId;
    private Long jobId;
    private String name;
    private String description;
    private BountyType bountyType;
    private BountyPolicyStatus status;
    private Integer currentVersionNumber;
    private String currency;
    private BigDecimal fixedBountyAmount;
    private BigDecimal maxBountyCap;
    private TierAccumulationRule accumulationRule;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private Long createdByUserId;
    private Long activatedByUserId;
    private LocalDateTime retiredAt;
    @Builder.Default
    private List<BountyTierDto> tiers = new ArrayList<>();
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

