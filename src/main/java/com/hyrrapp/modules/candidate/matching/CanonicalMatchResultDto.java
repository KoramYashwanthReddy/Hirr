package com.hyrrapp.modules.candidate.matching;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Standardized Canonical Match Score and Compatibility Result Contract for Module 23.
 *
 * Guarantees a single, authoritative compatibility representation across Job Search,
 * Recommendation Feeds, and Job Details without fabricating percentages or conflating
 * compatibility heuristics with hiring probabilities or eligibility decisions.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CanonicalMatchResultDto implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String SCORING_RULE_VERSION = "v23.1.0";
    public static final String DEFAULT_INTERPRETATION =
            "This compatibility score is a rule-based heuristic calculated from your structured profile and the job's stated requirements. " +
            "It is an exploration guide and not an automated hiring decision, interview guarantee, or validation of employment success.";

    private Long jobId;
    private Long candidateId;

    /**
     * Authoritative normalized compatibility score bounded between 0.0 and 100.0.
     * Null when a meaningful score cannot be calculated (e.g. missing candidate profile).
     */
    private Double matchScore;

    /**
     * Categorical compatibility tier:
     * EXCELLENT_MATCH (>= 85.0), STRONG_MATCH (>= 70.0), MODERATE_MATCH (>= 55.0),
     * DEVELOPING_FIT (< 55.0), or INSUFFICIENT_DATA / UNAVAILABLE.
     */
    private String compatibilityTier;

    /**
     * Whether a valid match score is available.
     * True when sufficient structured data exists; false when profile or requirements data is missing.
     */
    private boolean scoreAvailable;

    /**
     * Reason code or status when score is unavailable:
     * e.g. "PROFILE_INCOMPLETE", "NO_STRUCTURED_SKILLS", "INACTIVE_JOB", "UNAUTHENTICATED".
     */
    private String unavailableReason;

    /**
     * Documented provenance and rule version (e.g. "v23.1.0").
     */
    private String ruleVersion;

    /**
     * Transparent meaning explaining what the score represents.
     */
    private String scoreInterpretation;

    /**
     * Percentage coverage of mandatory/required skills (0.0 - 100.0).
     */
    private Double requiredSkillsCoverage;

    /**
     * Percentage coverage of preferred/desirable skills (0.0 - 100.0).
     */
    private Double preferredSkillsCoverage;

    /**
     * Matched required skills (evidenced in candidate profile).
     */
    @Builder.Default
    private List<String> matchedRequiredSkills = new ArrayList<>();

    /**
     * Missing required skills (absent from candidate profile).
     */
    @Builder.Default
    private List<String> missingRequiredSkills = new ArrayList<>();

    /**
     * Matched preferred skills.
     */
    @Builder.Default
    private List<String> matchedPreferredSkills = new ArrayList<>();

    /**
     * Missing preferred skills. (Never treated as a mandatory disqualification).
     */
    @Builder.Default
    private List<String> missingPreferredSkills = new ArrayList<>();

    /**
     * Detailed requirement breakdown with evidence provenance and evaluation status (Module 24).
     */
    @Builder.Default
    private List<com.hyrrapp.modules.recommendation.explainability.dto.RequirementEvaluationDto> evaluatedRequirements = new ArrayList<>();

    /**
     * Experience alignment summary (e.g. "Candidate has 5.0 yrs vs 3-7 yrs required").
     */
    private String experienceAlignment;

    /**
     * High-level human-readable explanation summary.
     */
    private String summaryExplanation;

    /**
     * Timestamp when the score was evaluated.
     */
    private LocalDateTime calculatedAt;

    /**
     * Whether the evaluation result is stale (e.g. underlying profile or job requirements updated).
     */
    private boolean isStale;

    /**
     * Freshness status: CURRENT, STALE_RECALCULATION_PENDING, INCOMPLETE, UNAVAILABLE.
     */
    private String freshnessStatus;

    /**
     * Helper factory for unavailable scores (missing candidate profile or unauthenticated).
     */
    public static CanonicalMatchResultDto unavailable(Long jobId, Long candidateId, String reason, String explanation) {
        return CanonicalMatchResultDto.builder()
                .jobId(jobId)
                .candidateId(candidateId)
                .matchScore(null)
                .compatibilityTier("INSUFFICIENT_DATA")
                .scoreAvailable(false)
                .unavailableReason(reason)
                .freshnessStatus("UNAVAILABLE")
                .isStale(false)
                .ruleVersion(SCORING_RULE_VERSION)
                .scoreInterpretation(DEFAULT_INTERPRETATION)
                .summaryExplanation(explanation)
                .calculatedAt(LocalDateTime.now())
                .build();
    }
}

