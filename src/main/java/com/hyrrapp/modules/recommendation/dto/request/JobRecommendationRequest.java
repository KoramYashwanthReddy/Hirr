package com.hyrrapp.modules.recommendation.dto.request;

import com.hyrrapp.modules.recommendation.criteria.RecommendationQueryCriteria;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

/**
 * Filter criteria request for candidate job recommendation feeds.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobRecommendationRequest {

    @Builder.Default
    private RecommendationQueryCriteria criteria = new RecommendationQueryCriteria();

    @Size(max = 100, message = "Search query must not exceed 100 characters")
    private String query;

    @Size(max = 100, message = "Location filter must not exceed 100 characters")
    private String location;

    @Builder.Default
    private Set<String> workModes = new HashSet<>();

    private String employmentType;
    private String department;

    @DecimalMin(value = "0.0", message = "Minimum salary cannot be negative")
    private BigDecimal minSalary;

    @DecimalMin(value = "0.0", message = "Maximum salary cannot be negative")
    private BigDecimal maxSalary;

    @Builder.Default
    private Boolean excludeApplied = true;

    @Builder.Default
    private Boolean excludeDismissed = true;
}
