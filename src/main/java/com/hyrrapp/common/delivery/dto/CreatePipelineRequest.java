package com.hyrrapp.common.delivery.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreatePipelineRequest {

    @NotBlank(message = "pipelineId is required")
    private String pipelineId;

    @NotBlank(message = "name is required")
    private String name;

    private String branchPattern;

    @NotBlank(message = "targetEnvironment is required")
    private String targetEnvironment; // SANDBOX, STAGING, PRODUCTION

    private Boolean autoDeploy;
    private String qualityGateProfile; // STRICT, STANDARD
    private Boolean enabled;
    private String description;
}

