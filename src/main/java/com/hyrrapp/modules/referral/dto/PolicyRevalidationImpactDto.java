package com.hyrrapp.modules.referral.dto;

import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PolicyRevalidationImpactDto {

    private Long policyVersionId;
    private String policyCode;
    private Integer versionNumber;
    private int totalBoundCampaigns;
    private int activeBoundCampaigns;
    private int scheduledBoundCampaigns;
    private int pendingApprovalCampaigns;

    @Builder.Default
    private List<Long> impactedCampaignIds = new ArrayList<>();

    private String summary;
}

