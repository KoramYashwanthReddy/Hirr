package com.hyrrapp.modules.integration.environment.dto;

import com.hyrrapp.modules.integration.environment.model.EnvironmentLifecycleStatus;
import com.hyrrapp.modules.integration.environment.model.EnvironmentType;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateEnvironmentRequest {

    @Size(max = 100, message = "Environment name cannot exceed 100 characters")
    private String name;

    private EnvironmentType environmentType;

    @Size(max = 500, message = "Description cannot exceed 500 characters")
    private String description;

    private EnvironmentLifecycleStatus status;

    private Integer orderIndex;

    private Boolean isProduction;
}
