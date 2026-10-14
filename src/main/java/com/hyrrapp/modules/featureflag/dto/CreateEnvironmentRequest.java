package com.hyrrapp.modules.featureflag.dto;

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

    @NotBlank(message = "Environment name is required")
    @Size(max = 100, message = "Environment name must not exceed 100 characters")
    private String name;

    @NotBlank(message = "Environment key is required")
    @Size(max = 100, message = "Environment key must not exceed 100 characters")
    @Pattern(regexp = "^[a-z0-9_-]+$", message = "Environment key must contain only lowercase alphanumeric characters, underscores, and hyphens")
    private String key;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;

    private Boolean isDefault;
}
