package com.hyrrapp.modules.recommendation.explainability.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Breakdown of an individual scoring dimension in Module 18.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ExplainableDimensionDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String dimensionKey;
    private String displayLabel;
    private Double applicableWeight;
    private Double earnedWeight;
    private String status;
    private String explanation;
    private int totalRequirementsCount;
    private int matchedRequirementsCount;
    private int partialRequirementsCount;
    private int unmetRequirementsCount;
    private int unknownRequirementsCount;
}

