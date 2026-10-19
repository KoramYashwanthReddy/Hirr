package com.hyrrapp.modules.recommendation.dto.ranking;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.enums.RankingFamily;
import com.hyrrapp.modules.recommendation.enums.RankingStrategyType;
import com.hyrrapp.modules.recommendation.enums.ScoreSemantics;
import lombok.*;

import java.util.List;

/**
 * Metadata descriptor for an available ranking strategy in the engine.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RankingStrategyInfoDto {

    private RankingStrategyType strategyType;
    private String name;
    private String description;
    private List<RankingFamily> supportedFamilies;
    private List<ScoreSemantics> supportedSemantics;
    private boolean active;
}
