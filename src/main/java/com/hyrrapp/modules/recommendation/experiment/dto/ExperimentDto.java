package com.hyrrapp.modules.recommendation.experiment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.experiment.model.ExperimentMetricType;
import com.hyrrapp.modules.recommendation.experiment.model.ExperimentStatus;
import com.hyrrapp.modules.recommendation.experiment.model.ExperimentalUnitType;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ExperimentDto {

    private Long id;
    private String experimentKey;
    private String name;
    private String description;
    private String hypothesis;
    private RecommendationCategory category;
    private ExperimentStatus status;
    private ExperimentalUnitType unitType;
    private ExperimentMetricType primaryMetric;
    private String secondaryMetrics;
    private Long companyId;
    private String targetAudience;
    private Integer minSampleSize;
    private Double confidenceThreshold;
    private Double p95LatencyThresholdMs;
    private Double maxErrorRateThreshold;
    private Double maxDismissalRateThreshold;
    private Integer configurationVersion;
    private LocalDateTime startDate;
    private LocalDateTime endDate;
    private Long createdBy;
    private Long approvedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @Builder.Default
    private List<ExperimentVariantDto> variants = new ArrayList<>();

    private Long totalAssignments;
    private Long totalExposures;
}
