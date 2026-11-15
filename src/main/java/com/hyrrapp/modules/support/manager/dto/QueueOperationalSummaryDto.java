package com.hyrrapp.modules.support.manager.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QueueOperationalSummaryDto {
    private String queueId;
    private String queueName;
    private String departmentId;
    private String departmentName;
    private String teamId;
    private String teamName;
    private String specialistRoleRequirement;
    private long backlogCount;
    private long unassignedCount;
    private long activeCount;
    private long breachedCount;
    private boolean enabled;
    private Map<String, Long> priorityDistribution;
}

