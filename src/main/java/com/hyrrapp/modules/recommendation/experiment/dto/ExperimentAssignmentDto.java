package com.hyrrapp.modules.recommendation.experiment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.experiment.model.ExperimentalUnitType;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ExperimentAssignmentDto {

    private Long id;
    private Long experimentId;
    private String experimentKey;
    private ExperimentalUnitType unitType;
    private String unitId;
    private Long variantId;
    private String variantKey;
    private String variantName;
    private Boolean isControl;
    private String rankingStrategy;
    private Double freshnessWeight;
    private Double preferenceWeight;
    private Double minScoreThreshold;
    private String customWeightsJson;
    private LocalDateTime assignedAt;
}
