package com.hyrrapp.modules.recommendation.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Module 24: Deterministic, rule-based skills gap analysis response for an eligible job posting.
 * Compares candidate's explicit profile skills against job required and preferred skills.
 * Guarantees honest missing-skill phrasing: "Not listed in your profile".
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobSkillsGapResponseDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long jobId;
    private String jobTitle;
    private String companyName;

    private String analysisStatus; // COMPLETE, NO_STRUCTURED_SKILLS, INSUFFICIENT_PROFILE_DATA
    private boolean isComplete;
    private boolean profileIncomplete;

    @Builder.Default
    private List<String> candidateSkills = new ArrayList<>();

    @Builder.Default
    private List<String> requiredSkills = new ArrayList<>();

    @Builder.Default
    private List<String> matchingRequiredSkills = new ArrayList<>();

    @Builder.Default
    private List<String> missingRequiredSkills = new ArrayList<>();

    @Builder.Default
    private List<String> preferredSkills = new ArrayList<>();

    @Builder.Default
    private List<String> matchingPreferredSkills = new ArrayList<>();

    @Builder.Default
    private List<String> missingPreferredSkills = new ArrayList<>();

    private int matchingRequiredCount;
    private int totalRequiredCount;
    private int matchingPreferredCount;
    private int totalPreferredCount;

    private Double requiredSkillCoverage; // percentage [0.0 - 100.0] or null if no required skills
    private Double preferredSkillCoverage; // percentage [0.0 - 100.0] or null if no preferred skills

    private String summaryMessage;
    private String adviceMessage;
    private LocalDateTime calculatedAt;
}
