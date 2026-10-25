package com.hyrrapp.recommendation.dto;

import com.hyrrapp.recommendation.enums.DemandLevel;
import com.hyrrapp.recommendation.enums.SkillCategory;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SkillMarketTrendDto {

    private String skillName;
    private String normalizedName;
    private SkillCategory category;
    private int demandScore;
    private int jobPostingsCount;
    private Double growthRatePercentage;
    private DemandLevel demandLevel;
    private List<String> coOccurringSkills;
}
