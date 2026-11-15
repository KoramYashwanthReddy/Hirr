package com.hyrrapp.modules.support.workflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateWorkflowConfigurationRequest {

    @NotBlank(message = "configId is required")
    @Size(max = 64, message = "configId cannot exceed 64 characters")
    private String configId;

    @NotBlank(message = "configType is required")
    @Size(max = 64, message = "configType cannot exceed 64 characters")
    private String configType;

    @NotBlank(message = "name is required")
    @Size(max = 128, message = "name cannot exceed 128 characters")
    private String name;

    private String description;

    @Builder.Default
    private String scopeType = "GLOBAL";

    private String scopeId;

    @Builder.Default
    private String schemaVersion = "1.0";

    private String initialPayload;
}

