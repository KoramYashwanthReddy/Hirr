package com.hyrrapp.modules.recommendation.integration.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

/**
 * Quantified recruitment bottleneck supported by verified application and interview records.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class HiringBottleneckDto {
    private String id;
    private String type; // STALLED_CANDIDATES, PENDING_EVALUATIONS, LOW_CANDIDATE_VOLUME, REQUISITION_AGING
    private String title;
    private String description;
    private String severity; // CRITICAL, HIGH, MEDIUM, LOW
    private Long jobId;
    private String jobTitle;
    private Long affectedCount;
    private String recommendedAction;
    private String actionUrl;
    private String category;
}
