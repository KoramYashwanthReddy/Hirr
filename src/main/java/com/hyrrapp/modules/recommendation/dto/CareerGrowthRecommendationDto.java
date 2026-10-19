package com.hyrrapp.modules.recommendation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Career track progression and milestone recommendation DTO.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CareerGrowthRecommendationDto extends BaseRecommendationDto {

    private String actionTitle;
    private String actionType;
    private String description;
    private String expectedCareerImpact;
    private String urgency;
    private String targetTrack;
    private String suggestedTimeline;
}
