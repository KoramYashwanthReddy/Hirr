package com.hyrrapp.recommendation.dto;

import com.hyrrapp.recommendation.enums.SkillCategory;
import com.hyrrapp.recommendation.enums.SkillPriority;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SkillRecommendationDto {

    private String skillName;
    private SkillCategory category;
    private SkillPriority priority;
    private int marketDemandScore;
    private int relevanceRank;
    private String rationale;
    private List<String> prerequisites;
    private List<String> practicalProjectIdeas;
}
