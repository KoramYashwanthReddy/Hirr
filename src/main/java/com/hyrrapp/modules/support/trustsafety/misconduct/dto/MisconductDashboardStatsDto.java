package com.hyrrapp.modules.support.trustsafety.misconduct.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MisconductDashboardStatsDto {

    private Long totalReports;
    private Long awaitingTriage;
    private Long urgentActive;
    private Long underReview;
    private Long infoRequested;
    private Long closedReports;
    private Long harassmentCount;
    private Long abuseCount;
    private Long impersonationCount;
    private Long misconductCount;
}

