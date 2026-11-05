package com.hyrrapp.search.skillmatching;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

/**
 * Detailed evidence and evaluation record for an individual job requirement (Module 66).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SkillMatchItemDto {

    private String jobSkill;
    private String candidateSkill;
    private String canonicalSkill;
    private SkillRequirementType requirementType;
    private SkillMatchStatus matchStatus;
    private SkillMatchMethod matchingMethod;
    private ProficiencyComparison proficiencyComparison;
    private ExperienceComparison experienceComparison;
    private String explanation;
    private Double matchWeight;
}
