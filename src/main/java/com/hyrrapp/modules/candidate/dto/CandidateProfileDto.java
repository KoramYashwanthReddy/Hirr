package com.hyrrapp.modules.candidate.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CandidateProfileDto {

    private Long candidateId;
    private Long userId;
    private String email;
    private String firstName;
    private String lastName;
    private String fullName;
    private String headline;
    private String summary;
    private String currentJobTitle;
    private Integer totalYearsOfExperience;
    private String currentStatus;

    // Contact & links
    private String phone;
    private String city;
    private String country;
    private String websiteUrl;
    private String linkedinUrl;
    private String githubUrl;
    private String portfolioUrl;
    private String photoUrl;
    private String coverPhotoUrl;

    // Preferences
    private List<String> preferredEmploymentTypes;
    private List<String> preferredWorkArrangements;
    private List<String> preferredLocations;

    // Completeness & Privacy
    private Integer completionPercentage;
    private String visibility;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Sections summary
    private List<CandidateSkillDto> skills;
    private List<CandidateEmploymentDto> employments;
    private List<CandidateEducationDto> educations;
    private List<CandidateCertificationDto> certifications;
    private List<CandidateProjectDto> projects;
    private List<CandidateResumeDto> resumes;
}
