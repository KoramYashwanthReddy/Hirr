package com.hyrrapp.common.supplychain.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupplyChainSummaryDto {
    private Integer healthScore;
    private Integer totalDependencies;
    private Integer mavenDependencies;
    private Integer npmDependencies;
    private Integer totalVulnerabilities;
    private Integer criticalCount;
    private Integer highCount;
    private Integer mediumCount;
    private Integer lowCount;
    private Integer pendingTriageCount;
    private Integer activeExceptionsCount;
    private Integer sbomComponentsCount;
}

