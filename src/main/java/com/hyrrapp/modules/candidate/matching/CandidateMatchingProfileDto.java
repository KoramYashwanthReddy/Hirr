package com.hyrrapp.modules.candidate.matching;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Standardized Canonical Candidate Matching Profile for Module 21.
 * Encapsulates normalized skills, calculated non-overlapping experience,
 * highest and structured qualifications, certifications, and completeness/privacy posture.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CandidateMatchingProfileDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long candidateId;
    private Long userId;

    // Experience calculations
    private Double totalExperienceYears;
    private Boolean isFresher;
    private Integer employmentRecordsCount;

    // Skills
    @Builder.Default
    private List<String> canonicalSkills = new ArrayList<>();
    @Builder.Default
    private List<String> rawSkills = new ArrayList<>();

    // Qualifications & Education
    private String highestEducationLevel; // E.g., BACHELORS, MASTERS, DOCTORATE
    @Builder.Default
    private List<String> educationDegrees = new ArrayList<>();
    @Builder.Default
    private List<String> educationFieldsOfStudy = new ArrayList<>();

    // Certifications
    @Builder.Default
    private List<String> certifications = new ArrayList<>();

    // Completeness & Profile posture
    private Integer profileCompletenessPercentage;
    private Boolean hasExperienceData;
    private Boolean hasEducationData;
    private Boolean hasSkillsData;

    // Missing profile attributes explicitly tracked
    @Builder.Default
    private List<String> missingProfileAttributes = new ArrayList<>();
}

