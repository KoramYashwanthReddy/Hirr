package com.hyrrapp.modules.support.verification.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerVerificationSummaryDto {
    private int totalPolicies;
    private int activePolicies;
    private int criticalPoliciesCount;
    private int highPoliciesCount;
    private int totalChallenges;
    private int pendingChallenges;
    private int verifiedChallenges;
    private int consumedChallenges;
    private int abuseBlocksCount;
    private List<String> securityGuarantees;
}

