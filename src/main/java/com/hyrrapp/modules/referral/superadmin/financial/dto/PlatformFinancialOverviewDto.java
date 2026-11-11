package com.hyrrapp.modules.referral.superadmin.financial.dto;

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
public class PlatformFinancialOverviewDto {

    private BigDecimal totalCreditsIssued;
    private BigDecimal periodCreditsIssued;
    private BigDecimal totalCreditsConsumed;
    private BigDecimal periodCreditsConsumed;

    private BigDecimal currentAvailableBalance;
    private BigDecimal currentReservedBalance;
    private BigDecimal currentPendingObligations;

    private BigDecimal periodCreditsExpired;
    private BigDecimal periodCreditsReversed;
    private BigDecimal periodCreditsRefunded;

    private BigDecimal outstandingIssuedExposure;

    private BigDecimal totalCampaignAllocated;
    private BigDecimal totalCampaignConsumed;
    private BigDecimal totalCampaignRemaining;

    private List<MonetaryFundingSummaryDto> fundingSummaries;
    private FinancialReconciliationSummaryDto latestReconciliation;

    @Builder.Default
    private String unit = "HC";

    @Builder.Default
    private boolean monetary = false;

    private LocalDateTime startDate;
    private LocalDateTime endDate;
    private String preset;
    private LocalDateTime generatedAt;
}

