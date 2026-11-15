package com.hyrrapp.common.acceptance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AcceptanceSummaryDto {
    private Long totalCampaigns;
    private Long passedCampaigns;
    private Long failedCampaigns;
    private Long totalExecutions;
    private Long passedExecutions;
    private Long failedExecutions;
    private Long openDefects;
    private Long resolvedDefects;
    private Double overallPassRate;
    private String productionReadinessVerdict; // ACCEPTED, CONDITIONAL, BLOCKED
    private List<DimensionScorecardDto> scorecards;
    private AcceptanceCampaignDto latestCampaign;
}

