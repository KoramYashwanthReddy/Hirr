package com.hyrrapp.modules.support.workload.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TeamCapacityOverviewDto {
    private String teamId;
    private String teamName;
    private String departmentId;
    private String departmentName;
    private int totalAgents;
    private int availableAgents;
    private int totalCapacity;
    private int activeWorkload;
    private int remainingCapacity;
    private double utilizationPercentage;
    private int overloadedCount;
    private int unassignedBacklogCount;
    private String capacityStatus; // NORMAL, ELEVATED, CRITICAL_OVERLOAD, SHORTAGE
}

