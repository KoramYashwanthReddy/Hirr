package com.hyrrapp.notification.featureflag.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
public class RolloutAdjustmentRequest {

    @NotNull(message = "Rollout percentage is required")
    @Min(value = 0, message = "Rollout percentage must be >= 0")
    @Max(value = 100, message = "Rollout percentage must be <= 100")
    private Integer rolloutPercentage;

    @Size(max = 500, message = "Reason must not exceed 500 characters")
    private String reason;
}

