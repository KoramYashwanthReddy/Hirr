package com.hyrrapp.modules.referral.dispute.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DisputeMetricsDto {

    private long totalDisputes;
    private long submittedCount;
    private long underReviewCount;
    private long awaitingInfoCount;
    private long escalatedCount;
    private long resolvedCount;
    private long rejectedCount;
    private long withdrawnCount;
    private long closedCount;
    private long pendingAdjustmentsCount;
    private BigDecimal totalAdjustedCredits;
}

