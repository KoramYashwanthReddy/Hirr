package com.hyrrapp.modules.recommendation.dto.ranking;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.*;

/**
 * DTO for reading and updating recommendation ranking configurations and weights.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RankingConfigDto {

    private boolean rankingEnabled;

    private String defaultStrategy;

    @DecimalMin("0.0")
    @DecimalMax("1.0")
    private double freshnessWeight;

    @DecimalMin("0.0")
    @DecimalMax("1.0")
    private double preferenceWeight;

    @DecimalMin("0.0")
    @DecimalMax("100.0")
    private double minScoreThreshold;

    @Min(10)
    @Max(500)
    private int candidatePoolLimit;

    private int cacheTtlMinutes;

    private String version;
}
