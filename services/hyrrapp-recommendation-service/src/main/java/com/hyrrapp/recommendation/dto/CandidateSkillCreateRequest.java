package com.hyrrapp.recommendation.dto;

import com.hyrrapp.recommendation.enums.SkillCategory;
import com.hyrrapp.recommendation.enums.SkillProficiencyLevel;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidateSkillCreateRequest {

    @NotBlank(message = "Skill name is mandatory")
    private String skillName;

    private SkillCategory category;

    private SkillProficiencyLevel proficiencyLevel;

    private Double yearsOfExperience;

    private boolean primary;

    private String evidenceSource;

    private Integer lastUsedYear;
}
