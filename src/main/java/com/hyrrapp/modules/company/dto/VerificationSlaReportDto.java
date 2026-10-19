package com.hyrrapp.modules.company.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationSlaReportDto {

    private long totalTrackers;
    private long onTrackCount;
    private long approachingDeadlineCount;
    private long overdueCount;
    private long escalatedCount;
    private long completedCount;
    private double slaComplianceRatePercent;
}
