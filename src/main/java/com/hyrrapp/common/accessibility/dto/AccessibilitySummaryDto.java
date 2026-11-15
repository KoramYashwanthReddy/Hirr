package com.hyrrapp.common.accessibility.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AccessibilitySummaryDto {
    private BigDecimal overallComplianceScore;
    private Long totalRulesCount;
    private Long activeRulesCount;
    private Long totalEvaluationsCount;
    private Long openIssuesCount;
    private Long resolvedIssuesCount;
    private Long verifiedIssuesCount;
    private Long criticalIssuesCount;
    private Long majorIssuesCount;
    private Map<String, Long> issuesByPrinciple;
    private Map<String, Long> issuesBySeverity;
    private String wcagStandardLevel;
}

