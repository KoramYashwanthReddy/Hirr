package com.hyrrapp.search.skillmatching;

import lombok.*;

/**
 * Input DTO representing an explicit job skill requirement (Module 66).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobSkillRequirementInputDto {

    private String skillName;

    @Builder.Default
    private SkillRequirementType requirementType = SkillRequirementType.REQUIRED;

    private String minimumProficiency; // BEGINNER, INTERMEDIATE, ADVANCED, EXPERT
    private Double minimumYearsExperience;
}
