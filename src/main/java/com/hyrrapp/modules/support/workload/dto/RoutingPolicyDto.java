package com.hyrrapp.modules.support.workload.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoutingPolicyDto {
    private String policyId;
    private String name;
    private String description;
    private String departmentId;
    private String departmentName;
    private String queueId;
    private String queueName;
    private List<String> requiredSkills;
    private String minimumProficiency;
    private int maxUtilizationThreshold;
    private boolean matchUrgencyPriority;
    private boolean active;
    private String scopeType;
    private String scopeId;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

