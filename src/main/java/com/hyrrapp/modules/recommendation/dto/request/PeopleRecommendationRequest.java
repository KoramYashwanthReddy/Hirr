package com.hyrrapp.modules.recommendation.dto.request;

import com.hyrrapp.modules.recommendation.criteria.RecommendationQueryCriteria;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.*;

/**
 * Filter criteria request for candidate professional network & people recommendation feeds.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PeopleRecommendationRequest {

    @Builder.Default
    private RecommendationQueryCriteria criteria = new RecommendationQueryCriteria();

    @Size(max = 100, message = "Search query must not exceed 100 characters")
    private String query;

    @Size(max = 50, message = "Role filter must not exceed 50 characters")
    private String role;

    @Size(max = 50, message = "Category filter must not exceed 50 characters")
    private String categoryFilter; // FOR_YOU, PROFESSIONALS, RECRUITERS, HIRING_MANAGERS, PEERS

    @Size(max = 100, message = "Skill filter must not exceed 100 characters")
    private String skill;

    @Size(max = 100, message = "Industry filter must not exceed 100 characters")
    private String industry;

    @Size(max = 100, message = "Location filter must not exceed 100 characters")
    private String location;

    @Min(value = 0, message = "Minimum score cannot be less than 0")
    @Max(value = 100, message = "Minimum score cannot exceed 100")
    private Integer minScore;

    @Builder.Default
    private Boolean excludeDismissed = true;

    @Builder.Default
    private Boolean excludeFollowed = true;
}
