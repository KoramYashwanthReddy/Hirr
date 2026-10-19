package com.hyrrapp.modules.recommendation.integration.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

/**
 * Stage-by-stage applicant pipeline count and percentage distribution.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PipelineStageDistributionDto {
    private String stage;
    private String displayName;
    private Long count;
    private Double percentage;
    private String color;
}
