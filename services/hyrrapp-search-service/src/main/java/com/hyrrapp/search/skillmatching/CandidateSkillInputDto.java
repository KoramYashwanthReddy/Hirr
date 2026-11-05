package com.hyrrapp.search.skillmatching;

import lombok.*;

/**
 * Input DTO representing a candidate's skill attributes (Module 66).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateSkillInputDto {

    private String skillName;
    private String proficiencyLevel; // BEGINNER, INTERMEDIATE, ADVANCED, EXPERT
    private Double yearsOfExperience;
    private Boolean verified;
}
