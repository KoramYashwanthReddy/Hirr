package com.hyrrapp.modules.recommendation.experiment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ExperimentVariantDto {

    private Long id;
    private Long experimentId;

    @NotBlank(message = "Variant key is required")
    private String variantKey;

    @NotBlank(message = "Variant name is required")
    private String name;

    @Builder.Default
    private Boolean isControl = false;

    @NotNull(message = "Traffic allocation is required")
    @DecimalMin(value = "0.0", message = "Traffic allocation must be at least 0.0")
    @DecimalMax(value = "100.0", message = "Traffic allocation cannot exceed 100.0")
    private Double trafficAllocation;

    @Builder.Default
    private String rankingStrategy = "BALANCED";

    private Double freshnessWeight;
    private Double preferenceWeight;
    private Double minScoreThreshold;
    private String customWeightsJson;

    @Builder.Default
    private Boolean active = true;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
