package com.hyrrapp.modules.recommendation.experiment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.experiment.model.ExperimentMetricType;
import com.hyrrapp.modules.recommendation.experiment.model.ExperimentResultStatus;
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
public class ExperimentEvaluationDto {

    private Long experimentId;
    private String experimentKey;
    private String experimentName;
    private ExperimentMetricType primaryMetric;
    private Integer minSampleSize;
    private Double confidenceThreshold;
    private LocalDateTime evaluationTimestamp;

    private Long totalAssignments;
    private Long totalExposures;
    private Long totalUniqueExposedUnits;

    @Builder.Default
    private List<VariantPerformanceDto> variantPerformances = new ArrayList<>();

    private ExperimentGuardrailReportDto guardrailReport;

    private ExperimentResultStatus resultStatus;
    private String winningVariantKey;
    private String summaryRecommendation;
    private List<String> methodologicalNotes;
}
