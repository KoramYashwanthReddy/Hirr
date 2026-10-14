package com.hyrrapp.modules.featureflag.dto;

import com.hyrrapp.modules.featureflag.entity.RolloutUnit;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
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
public class CreateRolloutRequest {

    @NotNull(message = "Feature Flag ID is required")
    private Long featureFlagId;

    @NotNull(message = "Environment ID is required")
    private Long environmentId;

    @NotBlank(message = "Rollout name is required")
    @Size(max = 150, message = "Rollout name must not exceed 150 characters")
    private String name;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;

    @NotNull(message = "Rollout percentage is required")
    @Min(value = 0, message = "Rollout percentage cannot be less than 0")
    @Max(value = 100, message = "Rollout percentage cannot exceed 100")
    private Integer rolloutPercentage;

    @NotNull(message = "Rollout unit is required (USER or COMPANY)")
    private RolloutUnit rolloutUnit;
}
