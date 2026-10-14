package com.hyrrapp.modules.integration.environment.dto;

import com.hyrrapp.modules.integration.environment.model.EnvironmentType;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateEnvironmentRequest {

    @NotBlank(message = "Environment key is required")
    @Pattern(regexp = "^[a-z0-9_\\-]{2,50}$", message = "Environment key must be 2-50 characters alphanumeric lowercase, hyphens, or underscores")
    private String envKey;

    @NotBlank(message = "Environment name is required")
    @Size(max = 100, message = "Environment name cannot exceed 100 characters")
    private String name;

    private EnvironmentType environmentType;

    @Size(max = 500, message = "Description cannot exceed 500 characters")
    private String description;

    private IntegrationScope scope;

    private Long companyId;

    private Integer orderIndex;

    private Boolean isProduction;
}
