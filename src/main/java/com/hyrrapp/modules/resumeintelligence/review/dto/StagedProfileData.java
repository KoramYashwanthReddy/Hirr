package com.hyrrapp.modules.resumeintelligence.review.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StagedProfileData {
    private StagedPersonalInfoDto personalInfo;
    private List<StagedEmploymentDto> employments;
    private List<StagedEducationDto> educations;
    private List<StagedSkillDto> skills;
    private List<StagedCertificationDto> certifications;
    private List<StagedProjectDto> projects;
    private List<StagedLanguageDto> languages;
}

