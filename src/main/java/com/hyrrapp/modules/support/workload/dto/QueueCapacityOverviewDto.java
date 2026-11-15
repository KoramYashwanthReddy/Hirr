package com.hyrrapp.modules.support.workload.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QueueCapacityOverviewDto {
    private String queueId;
    private String queueName;
    private String departmentId;
    private String departmentName;
    private String teamId;
    private String teamName;
    private String specialistRoleRequirement;
    private int waitingBacklogCount;
    private int assignedActiveCount;
    private int eligibleAgentCount;
    private int availableAgentCount;
    private double capacityUtilizationPercentage;
    private boolean capacityShortage;
    private String shortageReason;
}

