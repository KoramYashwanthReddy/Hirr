package com.hyrrapp.search.observability;

import lombok.Builder;
import lombok.Value;

import java.util.List;

/**
 * Metric catalog definition representing an emitted HUSP operational metric (Module 45).
 */
@Value
@Builder
public class SearchMetricDefinitionDto {
    String metricName;
    String type;
    String unit;
    String description;
    List<String> allowedTags;
    String emissionPoint;
}

