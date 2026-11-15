package com.hyrrapp.modules.support.job.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateRetryPolicyRequest {

    @NotBlank(message = "name is required")
    private String name;

    @Min(value = 1, message = "maxAttempts must be at least 1")
    @Max(value = 10, message = "maxAttempts must not exceed 10")
    private Integer maxAttempts;

    @Min(value = 1, message = "initialDelaySeconds must be at least 1")
    @Max(value = 3600, message = "initialDelaySeconds must not exceed 3600")
    private Long initialDelaySeconds;

    @Min(value = 1, message = "backoffMultiplier must be at least 1.0")
    @Max(value = 5, message = "backoffMultiplier must not exceed 5.0")
    private Double backoffMultiplier;

    @Min(value = 1, message = "maxDelaySeconds must be at least 1")
    @Max(value = 86400, message = "maxDelaySeconds must not exceed 86400")
    private Long maxDelaySeconds;

    @Min(value = 0, message = "jitterPercent must be at least 0")
    @Max(value = 50, message = "jitterPercent must not exceed 50")
    private Double jitterPercent;

    private List<String> retryableErrorCategories;

    private String description;
}

