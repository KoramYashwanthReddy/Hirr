package com.hyrrapp.common.performance.dto;

import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdatePerformanceSloRequest {
    private String endpointPattern;
    private String operationCategory;
    @Positive
    private Integer targetMedianMs;
    @Positive
    private Integer targetP95Ms;
    @Positive
    private Integer targetP99Ms;
    private Double maxErrorRatePercent;
    private Integer measurementWindowMinutes;
    private Boolean enabled;
    private String description;
}

