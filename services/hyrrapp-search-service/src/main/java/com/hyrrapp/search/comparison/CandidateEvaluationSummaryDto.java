package com.hyrrapp.search.comparison;

import com.hyrrapp.search.eligibility.EligibilityStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * High-level evaluation metrics and profile metadata for an individual candidate within a comparison (Module 70).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateEvaluationSummaryDto {

    private Long candidateId;
    private String candidateName;
    private String currentCompany;
    private String headline;
    private String location;
    private String avatarUrl;

    // Overall Match Metrics (from Module 68)
    private Double overallMatchScore;
    private String matchQualityTier;
    private EligibilityStatus eligibilityStatus;

    // Dimension Metrics
    private Double requiredSkillCoveragePercent;
    private Integer matchedRequiredSkillsCount;
    private Integer totalRequiredSkillsCount;

    private Double preferredSkillCoveragePercent;
    private Integer matchedPreferredSkillsCount;
    private Integer totalPreferredSkillsCount;

    private Double totalExperienceYears;
    private Double relevantExperienceYears;
    private String relevantExperienceStatus;

    private String educationMatchStatus;
    private String highestRecordedEducation;

    private String certificationMatchStatus;
    private Integer verifiedCertificationsCount;

    private Double competencyCoveragePercent;
    private Integer satisfiedCompetenciesCount;

    @Builder.Default
    private List<String> candidateStrengths = new ArrayList<>();

    @Builder.Default
    private List<String> candidateGaps = new ArrayList<>();
}

