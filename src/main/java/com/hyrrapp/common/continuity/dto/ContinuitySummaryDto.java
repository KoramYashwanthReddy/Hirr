package com.hyrrapp.common.continuity.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContinuitySummaryDto {
    private long totalBiaFunctions;
    private long tier0Functions;
    private long tier1Functions;
    private long totalObjectives;
    private long approvedObjectives;
    private long provisionalObjectives;
    private long compliantObjectives;
    private long backupInventoriesCount;
    private long healthyBackupsCount;
    private long totalScenarios;
    private long totalRunbooks;
    private long totalDrills;
    private long successfulDrills;
    private long readinessChecksCount;
    private long passingReadinessChecks;
    private long blockingReadinessFailures;
    private boolean systemReadyForService;
    private Map<String, Long> functionsByTier;
    private Map<String, Long> drillsByStatus;
}
