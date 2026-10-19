package com.hyrrapp.modules.recommendation.experiment.dto;

import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExperimentExposureRequest {

    @NotNull(message = "Experiment ID is required")
    private Long experimentId;

    @NotNull(message = "Variant ID is required")
    private Long variantId;

    @NotBlank(message = "Unit ID is required")
    private String unitId;

    private String trackingId;

    @NotNull(message = "Recommendation category is required")
    private RecommendationCategory category;

    @NotNull(message = "Target ID is required")
    private Long targetId;

    private Integer position;
    private String rankingVersion;
}
