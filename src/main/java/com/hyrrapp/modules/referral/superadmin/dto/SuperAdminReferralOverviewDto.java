package com.hyrrapp.modules.referral.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SuperAdminReferralOverviewDto {

    private ReferralMetricSummaryDto referralMetrics;
    private CampaignMetricSummaryDto campaignMetrics;
    private FinancialCreditSummaryDto financialMetrics;
    private RewardEligibilitySummaryDto rewardEligibilityMetrics;
    private PipelineOutcomeSummaryDto pipelineOutcomes;
    private OperationalExceptionsSummaryDto operationalExceptions;
    private List<AdminQuickLinkDto> quickLinks;
    private DateRangeFilterDto filterWindow;
    private LocalDateTime generatedAt;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReferralMetricSummaryDto {
        private long totalReferrals;
        private long periodReferrals;
        private long activeInPipeline;
        private long hiredCount;
        private long disqualifiedCount;
        private double conversionRatePercent;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CampaignMetricSummaryDto {
        private long totalCampaigns;
        private long activeCampaigns;
        private long draftCampaigns;
        private long pausedCampaigns;
        private long closedCampaigns;
        private long totalCampaignVolume;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FinancialCreditSummaryDto {
        private BigDecimal totalCreditsIssued;
        private BigDecimal periodCreditsIssued;
        private BigDecimal creditsMatured;
        private BigDecimal creditsReserved;
        private BigDecimal creditsConsumed;
        private BigDecimal creditsExpired;
        private BigDecimal creditsReversed;
        private String unit; // "HC"
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RewardEligibilitySummaryDto {
        private long eligibleRewardsCount;
        private long settledRewardsCount;
        private long pendingRewardsCount;
        private long forfeitedRewardsCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PipelineOutcomeSummaryDto {
        private long inProgressCount;
        private long qualifiedCount;
        private long hiredCount;
        private long terminalCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OperationalExceptionsSummaryDto {
        private long activeQuarantines;
        private long attributionConflicts;
        private long redemptionRecoveryCases;
        private long totalExceptionsCount;
        private String systemHealth; // HEALTHY, DEGRADED, ATTENTION_REQUIRED
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AdminQuickLinkDto {
        private String title;
        private String description;
        private String path;
        private String category;
        private String icon;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DateRangeFilterDto {
        private LocalDateTime startDate;
        private LocalDateTime endDate;
        private String preset; // "7d", "30d", "90d", "custom", "all"
    }
}

