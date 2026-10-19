package com.hyrrapp.modules.recommendation.experiment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class VariantPerformanceDto {

    private Long variantId;
    private String variantKey;
    private String variantName;
    private Boolean isControl;
    private Double trafficAllocation;
    private Long assignmentCount;
    private Long exposureCount;
    private Long uniqueExposedUnits;
    private Long conversionCount;
    private Double conversionRate; // conversions / uniqueExposedUnits or exposures

    // Statistical comparison vs Control (applicable if not control)
    private Double absoluteLift;
    private Double relativeLiftPercent;
    private Double zScore;
    private Double pValue;
    private Double confidenceIntervalLower;
    private Double confidenceIntervalUpper;
    private Boolean statisticallySignificant;
    private Boolean sampleSufficiencyMet;
}
