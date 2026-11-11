package com.hyrrapp.modules.anomaly.dto;

import lombok.*;

import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralAnomalyMetricsDto {

    private long totalFindings;
    private long recentFindings;
    private long totalObservations;
    private Map<String, Long> findingsByCategory;
    private Map<String, Long> findingsBySeverity;
}

