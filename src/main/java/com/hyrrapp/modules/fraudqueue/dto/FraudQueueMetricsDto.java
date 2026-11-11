package com.hyrrapp.modules.fraudqueue.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FraudQueueMetricsDto {
    private long totalCases;
    private long openCases;
    private long underInvestigationCases;
    private long pendingDecisionCases;
    private long resolvedCases;
    private long criticalPriorityCases;
    private long highPriorityCases;
    private long totalEnforcementsProposed;
    private long pendingEnforcementApprovals;
    private long executedEnforcements;
    private Map<String, Long> statusDistribution;
    private Map<String, Long> priorityDistribution;
    private Map<String, Long> decisionDistribution;
}

