package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Cross-campaign comparison analytics container (Module 80).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CampaignComparisonSummaryDto {
    private List<CampaignBudgetPerformanceDto> campaigns;
    private Long topPerformingCampaignId;
    private Long topConvertingCampaignId;
    private Long mostCostEffectiveCampaignId;
    private LocalDateTime generatedAt;
}

