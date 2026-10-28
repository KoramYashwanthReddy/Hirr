package com.hyrrapp.modules.recommendation.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Unified response DTO for Candidate-to-Job Compatibility and Matching (Module 16).
 * Evaluates candidate qualifications, skills, experience, and career preferences against job requirements.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobCompatibilityResponseDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long jobId;
    private String jobTitle;
    private String companyName;
    private String companyDomain;
    private String location;
    private String workArrangement;
    private String employmentType;
    private String experienceLevel;
    private String salaryRange;

    private Double compatibilityScore; // 0.0 - 100.0
    private String compatibilityLevel;  // EXCELLENT_MATCH, STRONG_MATCH, MODERATE_MATCH, DEVELOPING_FIT, INSUFFICIENT_DATA

    private Double requiredSkillsCoverage;
    private Double preferredSkillsCoverage;

    @Builder.Default
    private List<String> matchedRequiredSkills = new ArrayList<>();

    @Builder.Default
    private List<String> missingRequiredSkills = new ArrayList<>();

    @Builder.Default
    private List<String> matchedPreferredSkills = new ArrayList<>();

    @Builder.Default
    private List<String> missingPreferredSkills = new ArrayList<>();

    private String experienceAlignment;
    private String seniorityAlignment;
    private String qualificationAlignment;
    private String preferenceAlignment;
    private String locationCompatibility;

    @Builder.Default
    private List<CareerReadinessDimensionDto> dimensionScores = new ArrayList<>();

    @Builder.Default
    private List<String> keyStrengths = new ArrayList<>();

    @Builder.Default
    private List<String> skillGapsToAddress = new ArrayList<>();

    private String overallExplanation;
    private String scoreInterpretation; // Compatibility heuristic based on structured attributes, not a hiring guarantee

    @Builder.Default
    private List<String> reasonCodes = new ArrayList<>();

    @Builder.Default
    private List<String> reasonDescriptions = new ArrayList<>();

    private Boolean hasApplied;
    private boolean insufficientData;
    private boolean profileIncomplete;
    private LocalDateTime calculatedAt;
}
