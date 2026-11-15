package com.hyrrapp.modules.support.workload.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentCapacityDetailDto {
    private Long agentUserId;
    private String name;
    private String email;
    private String teamId;
    private String teamName;
    private String departmentId;
    private String departmentName;
    private String availabilityStatus; // AVAILABLE, BUSY, AWAY, OFFLINE
    private int maxCapacity;
    private int activeWorkload;
    private int remainingCapacity;
    private double utilizationPercentage;
    private boolean overloaded;
    private List<String> verifiedSkills;
    private List<String> assignedQueues;
}

