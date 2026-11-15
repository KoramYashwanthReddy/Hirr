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
public class CapacityScenarioResponse {

    private double baselineDailyThroughput;
    private double simulatedDailyThroughput;
    private double throughputAdjustmentPercent;
    private int additionalResolvers;
    private int horizonDays;

    private long currentBacklog;
    private long projectedIntake;
    private long baselineProjectedBacklogAtHorizon;
    private long simulatedProjectedBacklogAtHorizon;
    private long netBacklogImpact; // reduction (positive) or growth (negative)
    private String scenarioOutcome; // DEFICIT_ELIMINATED, DEFICIT_MITIGATED, DEFICIT_EXPANDING

    private boolean isHypothetical;
    private String disclaimer;
    private List<CapacityOverviewResponse.TrajectoryPointDto> simulatedTrajectory;
}

