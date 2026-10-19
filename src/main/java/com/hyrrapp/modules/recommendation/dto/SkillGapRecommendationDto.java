package com.hyrrapp.modules.recommendation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Skill gap and learning recommendation DTO for candidate career growth.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SkillGapRecommendationDto extends BaseRecommendationDto {

    private Long skillId;
    private String skillName;
    private String skillCategory;
    private Integer marketDemandScore; // 0-100
    private Long openJobsRequiringSkill;
    private String skillGapDescription;
    private String targetRoleTitle;
    private com.hyrrapp.modules.recommendation.enums.SkillPriority priority;
    private com.hyrrapp.modules.recommendation.enums.SkillGapStatus gapStatus;
    private String requirementType; // REQUIRED or PREFERRED
    private String userProficiency;
    private String actionableAdvice;

    @Builder.Default
    private List<String> prerequisiteSkills = new ArrayList<>();

    @Builder.Default
    private List<String> recommendedLearningPaths = new ArrayList<>();
}
