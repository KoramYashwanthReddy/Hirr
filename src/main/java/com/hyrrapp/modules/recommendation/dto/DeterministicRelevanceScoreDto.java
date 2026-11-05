package com.hyrrapp.modules.recommendation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic, explainable relevance score breakdown between a candidate and a job posting (Module 31).
 * Strictly non-AI, reproducible with documented scoring policy version.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeterministicRelevanceScoreDto implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * Overall compatibility score bounded strictly between 0.0 and 100.0.
     */
    private double totalScore;

    /**
     * Weighted sub-score components:
     * - Required Skills: max 40.0
     * - Preferred Skills: max 20.0
     * - Experience Compatibility: max 20.0
     * - Location & Work-Mode: max 10.0
     * - Employment-Type Preference: max 10.0
     */
    private double requiredSkillsScore;
    private double preferredSkillsScore;
    private double experienceScore;
    private double locationWorkModeScore;
    private double employmentTypeScore;

    /**
     * Version of the scoring policy used for this calculation (e.g., "v1.0-deterministic").
     */
    @Builder.Default
    private String scoringPolicyVersion = "v1.0-deterministic";

    /**
     * Explicit skills breakdown.
     */
    @Builder.Default
    private List<String> matchedRequiredSkills = new ArrayList<>();

    @Builder.Default
    private List<String> missingRequiredSkills = new ArrayList<>();

    @Builder.Default
    private List<String> matchedPreferredSkills = new ArrayList<>();

    @Builder.Default
    private List<String> missingPreferredSkills = new ArrayList<>();

    /**
     * Experience alignment details.
     */
    private Double candidateExperienceYears;
    private Double requiredExperienceYears;
    private Double experienceDeltaYears;

    /**
     * Categorical matches.
     */
    private boolean workModeMatched;
    private boolean locationMatched;
    private boolean employmentTypeMatched;

    /**
     * Mandatory eligibility check (e.g. required certifications, legal work rights).
     */
    private boolean eligible;

    /**
     * Human-readable explanations for each dimension.
     */
    @Builder.Default
    private List<String> explanations = new ArrayList<>();

    private Instant calculatedAt;
}

