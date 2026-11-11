package com.hyrrapp.modules.fraudgovernance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GovernanceMetricsDto {
    private long totalRules;
    private long activeRules;
    private long draftRules;
    private long validationPendingRules;
    private long pendingApprovalsCount;
    private long totalActivations;
    private long totalRollbacks;
    private long totalDegradationAlerts;
    private Map<String, Long> statusDistribution;
    private Map<String, Long> categoryDistribution;
}

