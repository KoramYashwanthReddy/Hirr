package com.hyrrapp.modules.recommendation.dto.response;

import com.hyrrapp.modules.recommendation.dto.DimensionScoreDto;
import com.hyrrapp.modules.recommendation.enums.BehavioralIntent;
import com.hyrrapp.modules.recommendation.enums.InterestDimension;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Comprehensive user interest profile response containing behavioral intent classification,
 * explainability metadata, and ranked dimension affinities.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserInterestProfileDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long userId;

    private BehavioralIntent primaryIntent;

    private BehavioralIntent secondaryIntent;

    private Integer intentConfidence;

    private String intentExplanation;

    @Builder.Default
    private List<DimensionScoreDto> topSkills = new ArrayList<>();

    @Builder.Default
    private List<DimensionScoreDto> topJobTitles = new ArrayList<>();

    @Builder.Default
    private List<DimensionScoreDto> topIndustries = new ArrayList<>();

    @Builder.Default
    private List<DimensionScoreDto> topLocations = new ArrayList<>();

    @Builder.Default
    private List<DimensionScoreDto> topCategories = new ArrayList<>();

    @Builder.Default
    private Map<InterestDimension, List<DimensionScoreDto>> dimensionScores = new HashMap<>();

    private Long profileVersion;

    private LocalDateTime lastCalculatedAt;
}
