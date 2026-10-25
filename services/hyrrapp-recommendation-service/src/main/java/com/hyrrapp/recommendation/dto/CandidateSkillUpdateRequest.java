package com.hyrrapp.recommendation.dto;

import com.hyrrapp.recommendation.enums.SkillCategory;
import com.hyrrapp.recommendation.enums.SkillProficiencyLevel;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidateSkillUpdateRequest {

    private SkillCategory category;

    private SkillProficiencyLevel proficiencyLevel;

    private Double yearsOfExperience;

    private Boolean primary;

    private String evidenceSource;

    private Integer lastUsedYear;
}
