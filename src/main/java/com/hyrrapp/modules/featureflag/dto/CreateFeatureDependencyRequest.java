package com.hyrrapp.modules.featureflag.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateFeatureDependencyRequest {

    @NotNull(message = "Dependent feature flag ID is required")
    private Long dependentFlagId;

    @NotNull(message = "Required feature flag ID is required")
    private Long requiredFlagId;

    @Size(max = 500, message = "Description cannot exceed 500 characters")
    private String description;
}
