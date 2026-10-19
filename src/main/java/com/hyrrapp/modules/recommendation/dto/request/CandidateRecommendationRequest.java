package com.hyrrapp.modules.recommendation.dto.request;

import com.hyrrapp.modules.recommendation.criteria.RecommendationQueryCriteria;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Filter criteria for recruiter candidate discovery requests.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidateRecommendationRequest {

    @Builder.Default
    private RecommendationQueryCriteria criteria = new RecommendationQueryCriteria();

    private Long requisitionId;

    @Builder.Default
    private List<String> requiredSkills = new ArrayList<>();

    @Size(max = 100, message = "Location filter must not exceed 100 characters")
    private String location;

    private String experienceLevel;

    @DecimalMin(value = "0.0", message = "Minimum experience cannot be negative")
    private Double minYearsExperience;

    private String workMode;

    @Builder.Default
    private Boolean excludeExistingApplicants = false;
}
