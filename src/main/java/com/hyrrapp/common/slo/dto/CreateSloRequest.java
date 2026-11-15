package com.hyrrapp.common.slo.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateSloRequest {
    @NotBlank(message = "SLO Name is required")
    private String name;

    private String description;

    @NotBlank(message = "SLI ID is required")
    private String sliId;

    @NotNull(message = "Target percentage is required")
    @DecimalMin(value = "0.01", message = "Target must be greater than 0")
    @DecimalMax(value = "100.00", message = "Target cannot exceed 100")
    private BigDecimal targetPercentage;

    private Integer latencyThresholdMs;

    @Builder.Default
    private Integer measurementWindowDays = 30;

    @Builder.Default
    private Integer evaluationFrequencySeconds = 60;

    @Builder.Default
    private String criticality = "TIER_1_CORE";
}

