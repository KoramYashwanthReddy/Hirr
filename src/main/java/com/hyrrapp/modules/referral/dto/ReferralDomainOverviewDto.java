package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralDomainOverviewDto {
    private String domainName;
    private String version;
    private LocalDateTime timestamp;
    private int totalConcepts;
    private int totalBusinessRules;
    private int activeEnforcedRules;
    private int plannedRules;
    private Map<String, Integer> rulesByCategory;
    private List<ReferralDomainConceptDto> concepts;
    private List<ReferralPolicyBoundaryDto> policyBoundaries;
    private boolean eligibilityAndRewardStrictlyDecoupled;
    private boolean financialSettlementDecoupled;
    private boolean multiTenantSchemaIsolationGuaranteed;
    private String readyForNextModule;
}

