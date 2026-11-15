package com.hyrrapp.modules.support.requirements.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequirementsSummaryDto {
    private long totalRequirements;
    private long functionalRequirements;
    private long nonFunctionalRequirements;
    private long securityRequirements;
    private long businessRuleRequirements;
    private long workflowRequirements;
    private long mappedToRoadmapModules;
    private long missingAcceptanceCriteria;
    private long awaitingDecisions;
    private long unresolvedConflicts;
    private Map<String, Long> requirementsByPriority;
    private Map<String, Long> requirementsByStatus;
    private Map<String, Long> requirementsByDomain;
    private double criteriaCoveragePercentage;
    private double roadmapMappingPercentage;
}

