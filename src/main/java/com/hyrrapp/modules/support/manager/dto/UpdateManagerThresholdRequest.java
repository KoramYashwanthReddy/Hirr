package com.hyrrapp.modules.support.manager.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateManagerThresholdRequest {

    @Min(value = 1, message = "maxUnassignedMinutes must be at least 1")
    @Max(value = 1440, message = "maxUnassignedMinutes cannot exceed 1440")
    private Integer maxUnassignedMinutes;

    @Min(value = 10, message = "breachWarningPercentage must be at least 10")
    @Max(value = 99, message = "breachWarningPercentage cannot exceed 99")
    private Integer breachWarningPercentage;

    @Min(value = 1, message = "backlogWarningThreshold must be at least 1")
    @Max(value = 1000, message = "backlogWarningThreshold cannot exceed 1000")
    private Integer backlogWarningThreshold;

    @Min(value = 1, message = "criticalResolutionMinutes must be at least 1")
    @Max(value = 10080, message = "criticalResolutionMinutes cannot exceed 10080")
    private Integer criticalResolutionMinutes;
}

