package com.hyrrapp.recommendation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.io.Serializable;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UserRecommendationPreferenceDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long userId;
    private String discoveryPace;
    private Boolean includeRemoteOutsideCountry;
    private Boolean notifyOnHighConfidenceMatch;
    private Integer minMatchScoreThreshold;
    private List<String> preferredJobTypes;
    private List<String> preferredLocations;
    private List<String> excludedCategories;
}
