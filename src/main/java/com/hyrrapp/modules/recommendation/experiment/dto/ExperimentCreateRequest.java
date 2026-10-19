package com.hyrrapp.modules.recommendation.experiment.dto;

import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.experiment.model.ExperimentMetricType;
import com.hyrrapp.modules.recommendation.experiment.model.ExperimentalUnitType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExperimentCreateRequest {

    @NotBlank(message = "Experiment key is required")
    private String experimentKey;

    @NotBlank(message = "Experiment name is required")
    private String name;

    private String description;
    private String hypothesis;

    private RecommendationCategory category;

    @NotNull(message = "Experimental unit type is required")
    @Builder.Default
    private ExperimentalUnitType unitType = ExperimentalUnitType.USER;

    @NotNull(message = "Primary metric is required")
    @Builder.Default
    private ExperimentMetricType primaryMetric = ExperimentMetricType.CLICK_THROUGH_RATE;

    private String secondaryMetrics;

    private Long companyId;

    @Builder.Default
    private String targetAudience = "ALL";

    @Builder.Default
    private Integer minSampleSize = 100;

    @Builder.Default
    private Double confidenceThreshold = 0.95;

    @Builder.Default
    private Double p95LatencyThresholdMs = 150.0;

    @Builder.Default
    private Double maxErrorRateThreshold = 0.05;

    @Builder.Default
    private Double maxDismissalRateThreshold = 0.20;

    @NotEmpty(message = "At least two variants are required (including a control variant)")
    @Valid
    private List<ExperimentVariantDto> variants;
}
