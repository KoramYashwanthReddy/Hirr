package com.hyrrapp.profile.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FullProfileDto {

    private Long userId;
    private String email;
    private String fullName;
    private String firstName;
    private String lastName;
    private String additionalName;
    private String pronouns;
    private String headline;
    private String industry;
    private String currentPosition;
    private String country;
    private String state;
    private String city;
    private String phone;
    private String phoneType;
    private String profilePhotoUrl;
    private String coverPhotoUrl;
    private String aboutSummary;
    private String customUrl;
    private Boolean publicVisibility;
    private Boolean shareUpdates;
    private Boolean recruiterSignal;
    private String websiteUrl;
    private String websiteType;
    private String instantMessaging;
    private String birthdayMonth;
    private String birthdayDay;
    private String address;

    // Sections
    private List<ExperienceDto> experiences;
    private List<EducationDto> educations;
    private List<SkillDto> skills;
    private List<CertificationDto> certifications;
    private List<ProjectDto> projects;
    private JobPreferenceDto jobPreferences;

    // Profile Completion Guidance
    private Integer profileCompletionPercentage;
    private List<String> incompleteSections;
}
