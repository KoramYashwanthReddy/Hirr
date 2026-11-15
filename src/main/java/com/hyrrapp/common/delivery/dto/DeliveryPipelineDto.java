package com.hyrrapp.common.delivery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeliveryPipelineDto {
    private String pipelineId;
    private String name;
    private String branchPattern;
    private String targetEnvironment;
    private Boolean autoDeploy;
    private String qualityGateProfile;
    private Boolean enabled;
    private String description;
    private String createdBy;
    private String updatedBy;
    private String createdAt;
    private String updatedAt;
}

