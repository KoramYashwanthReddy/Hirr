package com.hyrrapp.modules.featureflag.dto;

import jakarta.validation.constraints.*;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateFeatureFlagRequest {

    @NotBlank(message = "Feature name is required")
    @Size(max = 100, message = "Feature name must not exceed 100 characters")
    private String name;

    @NotBlank(message = "Feature key is required")
    @Pattern(
            regexp = "^[A-Z0-9_]{3,100}$",
            message = "Feature key must be uppercase alphanumeric with underscores (3-100 characters, e.g. AI_RESUME_PARSER)"
    )
    private String flagKey;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;

    @NotBlank(message = "Category is required")
    @Size(max = 50, message = "Category must not exceed 50 characters")
    private String category;

    @Size(max = 100, message = "Owner must not exceed 100 characters")
    private String owner;

    @Builder.Default
    private Boolean enabled = false;

    @Size(max = 50, message = "Environment must not exceed 50 characters")
    private String environment;

    @Size(max = 50, message = "Targeting scope must not exceed 50 characters")
    private String targetingScope;

    @Min(value = 0, message = "Rollout percentage cannot be less than 0")
    @Max(value = 100, message = "Rollout percentage cannot exceed 100")
    private Integer rolloutPercentage;

    @Size(max = 255, message = "Tags must not exceed 255 characters")
    private String tags;

    @Size(max = 100, message = "Module name must not exceed 100 characters")
    private String moduleName;
}
