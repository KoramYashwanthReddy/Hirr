package com.hyrrapp.modules.recommendation.experiment.dto;

import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.experiment.model.ExperimentMetricType;
import com.hyrrapp.modules.recommendation.experiment.model.ExperimentalUnitType;
import jakarta.validation.Valid;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExperimentUpdateRequest {

    private String name;
    private String description;
    private String hypothesis;
    private RecommendationCategory category;
    private ExperimentalUnitType unitType;
    private ExperimentMetricType primaryMetric;
    private String secondaryMetrics;
    private String targetAudience;
    private Integer minSampleSize;
    private Double confidenceThreshold;
    private Double p95LatencyThresholdMs;
    private Double maxErrorRateThreshold;
    private Double maxDismissalRateThreshold;

    @Valid
    private List<ExperimentVariantDto> variants;
}
