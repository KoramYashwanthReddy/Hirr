package com.hyrrapp.modules.referral.superadmin.policy.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GlobalPolicyMetricsDto {
    private long totalPolicies;
    private long activePolicies;
    private long draftPolicies;
    private long scheduledPolicies;
    private long retiredPolicies;
    private Map<String, Long> categoryDistribution;
    private Map<String, Long> statusDistribution;
}

