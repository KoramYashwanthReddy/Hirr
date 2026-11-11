package com.hyrrapp.modules.referral.superadmin.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * Filter request for referral performance analytics queries.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralAnalyticsFilterRequest {

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime startDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime endDate;

    private Long companyId;

    private Long campaignId;

    @Builder.Default
    private String interval = "DAILY"; // DAILY, WEEKLY, MONTHLY
}

