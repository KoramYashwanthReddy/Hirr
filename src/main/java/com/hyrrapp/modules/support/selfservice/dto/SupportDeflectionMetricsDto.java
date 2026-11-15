package com.hyrrapp.modules.support.selfservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportDeflectionMetricsDto {
    private long totalSessions;
    private long completedSessions;
    private long confirmedResolutions; // Explicitly verified self-service resolutions
    private long unresolvedSessions;
    private long escalatedSessions;
    private long abandonedSessions;
    private double deflectionRatePercentage;
    private double escalationRatePercentage;
}

