package com.hyrrapp.modules.support.analytics.bi.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BiSlaAndResponseAnalyticsDto {

    // SLA Compliance (INV-ABI-02)
    private long slaEligibleCount;
    private long slaCompliantCount;
    private long slaBreachedCount;
    private long slaApproachingWarningCount;
    private long slaPausedCount;
    private long slaExemptOrNoPolicyCount;
    private Double slaComplianceRatePercent; // null when slaEligibleCount == 0
    private String slaDataStatus; // AVAILABLE, UNAVAILABLE_NO_ELIGIBLE_RECORDS

    // Human First-Response Time (INV-ABI-03)
    private long firstResponseSampleSize;
    private long excludedAutomatedAckCount;
    private long missingFirstResponseCount;
    private Double avgFirstResponseMinutes;
    private Double medianFirstResponseMinutes;
    private Double p90FirstResponseMinutes;
    private String firstResponseDataStatus;

    // Resolution Duration & Data Quality (INV-ABI-04)
    private long resolutionSampleSize;
    private long excludedOpenTicketsCount;
    private long excludedImpossibleTimestampCount;
    private Double avgResolutionMinutes;
    private Double medianResolutionMinutes;
    private Double p90ResolutionMinutes;
    private long reopenedTicketCount;
    private Double reopenRatePercent;
    private String resolutionDataStatus;

    // Customer Satisfaction (CSAT) (INV-ABI-02)
    private long csatResponseCount;
    private Double avgCsatScore;
    private Double csatPositiveRatePercent;
    private String csatDataStatus;
}

