package com.hyrrapp.profile.dto;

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
public class SkillDto {
    private Long id;

    @NotBlank(message = "Skill name is required")
    @Size(max = 100, message = "Skill name must not exceed 100 characters")
    private String skillName;

    private Boolean primary;

    @Size(max = 30, message = "Proficiency level must not exceed 30 characters")
    private String proficiencyLevel;

    private Double yearsOfExperience;

    @Size(max = 30, message = "Verified status must not exceed 30 characters")
    private String verifiedStatus;
}
