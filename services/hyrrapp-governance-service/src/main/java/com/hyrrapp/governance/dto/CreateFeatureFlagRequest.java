package com.hyrrapp.governance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateFeatureFlagRequest {
    @NotBlank
    private String name;

    @NotBlank
    @Pattern(regexp = "^[a-z0-9_.-]+$", message = "flagKey must be alphanumeric with underscores, dots or hyphens")
    private String flagKey;

    private String description;
    @NotBlank
    private String category;
    private String owner;
    @Builder.Default
    private boolean enabled = false;
    @Builder.Default
    private String status = "DISABLED";
    @Builder.Default
    private String environment = "Production";
    @Builder.Default
    private String targetingScope = "All Tenants";
    @Builder.Default
    private Integer rolloutPercentage = 0;
    private String tags;
}
