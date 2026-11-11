package com.hyrrapp.modules.referral.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SuperAdminCampaignSummaryDto {

    private long totalCampaigns;
    private long activeCampaigns;
    private long draftCampaigns;
    private long pausedCampaigns;
    private long closedCampaigns;
    private BigDecimal averageCreditReward;
    private Map<String, Long> statusDistribution;
    private List<TopCampaignItemDto> topCampaigns;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TopCampaignItemDto {
        private Long campaignId;
        private String campaignCode;
        private String name;
        private Long companyId;
        private String status;
        private BigDecimal creditReward;
        private long referralCount;
    }
}

