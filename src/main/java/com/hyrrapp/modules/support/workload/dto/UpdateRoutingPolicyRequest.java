package com.hyrrapp.modules.support.workload.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateRoutingPolicyRequest {

    private String name;
    private String description;
    private String departmentId;
    private String queueId;
    private List<String> requiredSkills;
    private String minimumProficiency;

    @Min(value = 10, message = "maxUtilizationThreshold must be at least 10")
    @Max(value = 100, message = "maxUtilizationThreshold cannot exceed 100")
    private Integer maxUtilizationThreshold;

    private Boolean matchUrgencyPriority;
    private Boolean active;
}

