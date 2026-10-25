package com.hyrrapp.modules.candidate.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateSkillDto {

    private Long id;

    @NotBlank(message = "Skill name is required")
    @Size(max = 100, message = "Skill name cannot exceed 100 characters")
    private String skillName;

    private String normalizedSkillName;

    private Integer experienceYears;

    @Size(max = 50, message = "Proficiency level cannot exceed 50 characters")
    private String proficiencyLevel;

    @Builder.Default
    private Boolean primary = false;

    private Integer displayOrder;
}
