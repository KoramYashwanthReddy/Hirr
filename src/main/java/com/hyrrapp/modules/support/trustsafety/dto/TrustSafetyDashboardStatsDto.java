package com.hyrrapp.modules.support.trustsafety.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustSafetyDashboardStatsDto {

    private long openInvestigations;
    private long criticalSeverityCount;
    private long overdueCount;
    private long awaitingReviewCount;
    private long escalatedCount;
    private long closedCount;
    private long myAssignedCount;
}

