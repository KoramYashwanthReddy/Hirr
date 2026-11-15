package com.hyrrapp.common.performance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PerformanceSloDto {
    private String sloId;
    private String endpointPattern;
    private String operationCategory;
    private Integer targetMedianMs;
    private Integer targetP95Ms;
    private Integer targetP99Ms;
    private Double maxErrorRatePercent;
    private Integer measurementWindowMinutes;
    private Boolean enabled;
    private String description;
    private String createdBy;
    private String updatedBy;
    private String createdAt;
    private String updatedAt;
}

