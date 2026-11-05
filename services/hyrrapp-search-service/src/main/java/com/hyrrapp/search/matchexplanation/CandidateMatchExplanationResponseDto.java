package com.hyrrapp.search.matchexplanation;

import com.hyrrapp.search.eligibility.EligibilityStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Complete, transparent, evidence-based candidate match explanation (Module 68).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateMatchExplanationResponseDto {

    private Long candidateId;
    private Long jobId;
    private String candidateName;
    private String jobTitle;

    // Quantitative Scoring
    private double overallMatchScore;      // Rounded to configured decimals, e.g. 88.5
    private double rawOverallScore;        // Unrounded internal score, e.g. 88.487
    @Builder.Default
    private boolean scoreAvailable = true;
    private String matchQualityTier;       // e.g. EXCELLENT_MATCH, STRONG_MATCH, MODERATE_MATCH, BASIC_MATCH, LOW_MATCH

    // Eligibility Dimension Separation
    private EligibilityStatus eligibilityStatus;
    private boolean isEligible;

    // Evaluation Metadata & Versioning
    private LocalDateTime evaluationTimestamp;
    @Builder.Default
    private String configurationVersion = "v1.0.0";
    private String calculationFormula;

    // Disaggregated Dimensional Scores
    @Builder.Default
    private Map<MatchScoringDimension, DimensionScoreDto> dimensionScores = new HashMap<>();

    // Requirement Satisfaction Metrics
    private RequirementCountsDto requirementCounts;

    // Categorized Evidence Trail
    @Builder.Default
    private List<MatchEvidenceItemDto> matchedRequirements = new ArrayList<>();

    @Builder.Default
    private List<MatchEvidenceItemDto> partiallyMatchedRequirements = new ArrayList<>();

    @Builder.Default
    private List<MatchEvidenceItemDto> missingRequirements = new ArrayList<>();

    @Builder.Default
    private List<MatchEvidenceItemDto> unverifiedRequirements = new ArrayList<>();

    // Mandatory Failure Reasons (if any)
    @Builder.Default
    private List<String> unmetMandatoryReasons = new ArrayList<>();

    // High-Level Human Readable Summary
    private String summaryExplanation;

    // Legal & Ethical Transparency Invariant
    @Builder.Default
    private String disclaimer = "Deterministic evaluation against configured job requirements. " +
            "A match score is a comparison against recorded job specifications, not a measure of candidate quality, merit, or probability of employment success.";
}

