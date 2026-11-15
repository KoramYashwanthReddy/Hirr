package com.hyrrapp.common.orchestration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrchestrationClusterDto {
    private String clusterId;
    private String name;
    private String orchestrationType;
    private String environment;
    private String status;
    private Integer nodeCount;
    private Integer activeServicesCount;
    private String networkMode;
    private String description;
    private String createdAt;
    private String updatedAt;
}

