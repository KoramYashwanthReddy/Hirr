package com.hyrrapp.common.performance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreatePerformanceSloRequest {

    @NotBlank(message = "sloId is required")
    private String sloId;

    @NotBlank(message = "endpointPattern is required")
    private String endpointPattern;

    @NotBlank(message = "operationCategory is required")
    private String operationCategory;

    @NotNull(message = "targetMedianMs is required")
    @Positive
    private Integer targetMedianMs;

    @NotNull(message = "targetP95Ms is required")
    @Positive
    private Integer targetP95Ms;

    @NotNull(message = "targetP99Ms is required")
    @Positive
    private Integer targetP99Ms;

    private Double maxErrorRatePercent;
    private Integer measurementWindowMinutes;
    private Boolean enabled;
    private String description;
}

