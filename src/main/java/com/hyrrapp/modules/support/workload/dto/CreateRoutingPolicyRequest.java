package com.hyrrapp.modules.support.workload.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateRoutingPolicyRequest {

    @NotBlank(message = "Policy name is required")
    private String name;

    private String description;
    private String departmentId;
    private String queueId;
    private List<String> requiredSkills;

    @Builder.Default
    private String minimumProficiency = "INTERMEDIATE";

    @Min(value = 10, message = "maxUtilizationThreshold must be at least 10")
    @Max(value = 100, message = "maxUtilizationThreshold cannot exceed 100")
    @Builder.Default
    private int maxUtilizationThreshold = 85;

    @Builder.Default
    private boolean matchUrgencyPriority = true;

    @Builder.Default
    private boolean active = true;

    @Builder.Default
    private String scopeType = "GLOBAL";

    private String scopeId;
}

