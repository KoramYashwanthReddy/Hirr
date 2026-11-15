package com.hyrrapp.modules.support.analytics.forecasting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkloadImbalanceDto {

    private String overallStatus; // BALANCED, ELEVATED_PRESSURE, SEVERELY_IMBALANCED
    private String governanceNotice;
    private List<QueueImbalanceItemDto> queueImbalances;
    private List<TeamImbalanceItemDto> teamImbalances;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QueueImbalanceItemDto {
        private String queueId;
        private String queueName;
        private long currentBacklog;
        private long forecastIntake;
        private double throughputProxy;
        private Double pressureRatio;
        private String status; // NORMAL, ELEVATED, CRITICAL
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TeamImbalanceItemDto {
        private String teamId;
        private String teamName;
        private long currentBacklog;
        private long forecastIntake;
        private double throughputProxy;
        private Double pressureRatio;
        private String status; // NORMAL, ELEVATED, CRITICAL
    }
}

