package com.hyrrapp.modules.resumeintelligence.review.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StagedSkillDto {
    private Long id;

    @Size(max = 100, message = "Skill name cannot exceed 100 characters")
    private String skillName;

    @Size(max = 100, message = "Canonical skill name cannot exceed 100 characters")
    private String canonicalSkillName;

    private String category;
    private String proficiencyLevel;
    private Integer experienceYears;

    @Builder.Default
    private Boolean primary = false;

    private String matchMethod;
    private Integer displayOrder;
}

