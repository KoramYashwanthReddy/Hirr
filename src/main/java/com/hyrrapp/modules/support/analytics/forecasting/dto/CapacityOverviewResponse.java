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
public class CapacityOverviewResponse {

    private long currentBacklog;
    private double historicalDailyThroughput;
    private long projectedIntake;
    private long projectedCapacity;
    private long capacityGap; // projectedCapacity - projectedIntake
    private Double workloadPressureRatio;
    private boolean isThroughputProxy;
    private String capacityStatus; // SURPLUS, BALANCED, CAPACITY_DEFICIT

    private List<TrajectoryPointDto> backlogTrajectory;
    private List<String> assumptions;
    private List<String> limitations;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TrajectoryPointDto {
        private String date;
        private double projectedIntake;
        private double projectedResolutions;
        private double projectedBacklog;
    }
}

