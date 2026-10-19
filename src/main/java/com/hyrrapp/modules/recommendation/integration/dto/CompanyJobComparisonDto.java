package com.hyrrapp.modules.recommendation.integration.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

/**
 * Comparative analytics and recommendation telemetry for an individual company job opening.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CompanyJobComparisonDto {
    private Long jobId;
    private String jobTitle;
    private String department;
    private String location;
    private String status;
    private Long applicationsCount;
    private Long inReviewCount;
    private Long interviewCount;
    private Long matchedCandidatesCount;
    private Double healthScore;
    private String healthStatus; // HEALTHY, ATTENTION_REQUIRED, AT_RISK
    private String primaryBottleneck;
    private String postedDate;
}
