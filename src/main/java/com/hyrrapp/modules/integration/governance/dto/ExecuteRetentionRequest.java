package com.hyrrapp.modules.integration.governance.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class ExecuteRetentionRequest {
    @Min(value = 30, message = "Retention days must be at least 30")
    @Max(value = 2555, message = "Retention days cannot exceed 2555 (7 years)")
    private Integer retentionDays = 365;

    private Boolean dryRun = true;
    private String reason;
}
