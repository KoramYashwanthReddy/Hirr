package com.hyrrapp.modules.support.workload.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CapacityPlanningSummaryDto {
    private int totalActiveAgents;
    private int availableAgents;
    private int busyAgents;
    private int awayOfflineAgents;
    private int totalConfiguredCapacity;
    private int totalActiveWorkload;
    private int totalRemainingCapacity;
    private double overallUtilizationPercentage;
    private int overloadedAgentsCount;
    private int capacityShortageQueuesCount;
    private int unassignedBacklogCount;
    private Instant calculatedAt;
    private String scopeType;
    private String scopeId;
}

