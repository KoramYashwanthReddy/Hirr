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
public class TriggerDeploymentRequest {

    @NotBlank(message = "pipelineId is required")
    private String pipelineId;

    @NotBlank(message = "artifactId is required")
    private String artifactId;
}

