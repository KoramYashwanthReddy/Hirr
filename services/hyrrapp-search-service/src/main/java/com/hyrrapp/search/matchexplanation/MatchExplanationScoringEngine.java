package com.hyrrapp.search.matchexplanation;

import com.hyrrapp.search.eligibility.*;
import com.hyrrapp.search.skillmatching.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Pure, stateless, deterministic calculation engine for Candidate Match Explanation and Evidence-Based Scoring (Module 68).
 * <p>
 * Reuses evaluations from Module 66 (Skill Matching) and Module 67 (Eligibility Evaluation) without
 * reimplementing core matching logic or introducing probabilistic/AI models.
 */
@Slf4j
@Component
public class MatchExplanationScoringEngine {

    /**
     * Aggregates evidence and computes an explainable, deterministic match score.
     */
    public CandidateMatchExplanationResponseDto buildMatchExplanation(
            Long candidateId,
            Long jobId,
            String candidateName,
            String jobTitle,
            SkillMatchResponseDto skillMatch,
            CandidateEligibilityResponseDto eligibility,
            MatchScoringConfigDto config
    ) {
        if (config == null || !config.isValid()) {
            config = MatchScoringConfigDto.builder().build();
        }

        LocalDateTime now = LocalDateTime.now();
        String version = config.getVersion();

        // 1. Evaluate Dimension Scores
        Map<MatchScoringDimension, DimensionScoreDto> dimensionScores = new LinkedHashMap<>();
        
        DimensionScoreDto reqSkillScore = evaluateRequiredSkillsDimension(skillMatch, config.getRequiredSkillsWeight());
        DimensionScoreDto prefSkillScore = evaluatePreferredSkillsDimension(skillMatch, config.getPreferredSkillsWeight());
        DimensionScoreDto expScore = evaluateExperienceDimension(eligibility, config.getRelevantExperienceWeight());
        DimensionScoreDto eduScore = evaluateEducationDimension(eligibility, config.getEducationWeight());
        DimensionScoreDto certScore = evaluateCertificationDimension(eligibility, config.getCertificationsWeight());

        dimensionScores.put(MatchScoringDimension.REQUIRED_SKILLS, reqSkillScore);
        dimensionScores.put(MatchScoringDimension.PREFERRED_SKILLS, prefSkillScore);
        dimensionScores.put(MatchScoringDimension.RELEVANT_EXPERIENCE, expScore);
        dimensionScores.put(MatchScoringDimension.EDUCATION, eduScore);
        dimensionScores.put(MatchScoringDimension.CERTIFICATIONS, certScore);

        // 2. Normalize weights for non-applicable dimensions
        normalizeWeightsForApplicability(dimensionScores);

        // 3. Compute Weighted Overall Score
        double rawOverall = 0.0;
        StringBuilder formulaBuilder = new StringBuilder("Overall Score = ");
        boolean firstFormulaPart = true;

        for (DimensionScoreDto dim : dimensionScores.values()) {
            if (dim.isApplicable()) {
                double contribution = dim.getRawScore() * dim.getWeight();
                dim.setWeightedContribution(round(contribution, 2));
                rawOverall += contribution;

                if (!firstFormulaPart) {
                    formulaBuilder.append(" + ");
                }
                formulaBuilder.append(String.format(Locale.ROOT, "(%s: %.1f × %.2f)",
                        dim.getDimensionName(), dim.getRawScore(), dim.getWeight()));
                firstFormulaPart = false;
            }
        }

        rawOverall = Math.max(0.0, Math.min(100.0, rawOverall));
        double overallScore = round(rawOverall, config.getRoundingDecimals());
        formulaBuilder.append(String.format(Locale.ROOT, " = %.1f / 100.0", overallScore));

        // 4. Determine Match Quality Tier
        String matchTier = determineMatchQualityTier(overallScore);

        // 5. Aggregate Granular Evidence Items
        List<MatchEvidenceItemDto> allEvidence = new ArrayList<>();
        aggregateSkillEvidence(skillMatch, allEvidence, version, now);
        aggregateEligibilityEvidence(eligibility, allEvidence, version, now);

        // 6. Partition Evidence by Status
        List<MatchEvidenceItemDto> matched = new ArrayList<>();
        List<MatchEvidenceItemDto> partiallyMatched = new ArrayList<>();
        List<MatchEvidenceItemDto> missing = new ArrayList<>();
        List<MatchEvidenceItemDto> unverified = new ArrayList<>();

        for (MatchEvidenceItemDto ev : allEvidence) {
            switch (ev.getStatus()) {
                case MATCHED -> matched.add(ev);
                case PARTIALLY_MATCHED -> partiallyMatched.add(ev);
                case MISSING, NOT_MET -> missing.add(ev);
                case UNVERIFIED, INSUFFICIENT_INFORMATION -> unverified.add(ev);
                case NOT_EVALUATED -> {}
            }
        }

        // 7. Calculate Quantitative Requirement Counts (Required vs Preferred)
        RequirementCountsDto counts = calculateRequirementCounts(skillMatch, eligibility, allEvidence);

        // 8. Extract Mandatory Failure Reasons
        List<String> unmetMandatoryReasons = new ArrayList<>();
        EligibilityStatus eligibilityStatus = EligibilityStatus.NOT_EVALUATED;
        boolean isEligible = true;

        if (eligibility != null) {
            eligibilityStatus = eligibility.getOverallStatus();
            isEligible = (eligibilityStatus == EligibilityStatus.ELIGIBLE ||
                    eligibilityStatus == EligibilityStatus.POTENTIALLY_ELIGIBLE);

            if (eligibility.getOverallStatus() == EligibilityStatus.INELIGIBLE) {
                if (eligibility.getExperienceEvaluation() != null &&
                        eligibility.getExperienceEvaluation().getTotalExperienceStatus() == ExperienceMatchStatus.BELOW) {
                    unmetMandatoryReasons.add("Total experience is below the mandatory requirement.");
                }
                if (eligibility.getExperienceEvaluation() != null &&
                        eligibility.getExperienceEvaluation().getRelevantExperienceStatus() == ExperienceMatchStatus.BELOW) {
                    unmetMandatoryReasons.add("Relevant experience is below the mandatory requirement.");
                }
                if (eligibility.getEducationEvaluation() != null &&
                        eligibility.getEducationEvaluation().getQualificationMatchStatus() == QualificationMatchStatus.QUALIFICATION_NOT_MET) {
                    unmetMandatoryReasons.add("Highest completed qualification does not satisfy mandatory requirement.");
                }
                if (eligibility.getCertificationEvaluation() != null &&
                        eligibility.getCertificationEvaluation().getExpiredCount() > 0) {
                    unmetMandatoryReasons.add("One or more mandatory certifications are expired.");
                }
            }

            if (skillMatch != null && skillMatch.getMissingRequiredSkills() != null) {
                for (String missingSkill : skillMatch.getMissingRequiredSkills()) {
                    unmetMandatoryReasons.add("Mandatory required skill missing: " + missingSkill);
                }
            }
        }

        // 9. Generate Human-Readable High-Level Summary
        String summary = generateSummaryExplanation(candidateName, overallScore, matchTier, eligibilityStatus, counts);

        return CandidateMatchExplanationResponseDto.builder()
                .candidateId(candidateId)
                .jobId(jobId)
                .candidateName(candidateName != null ? candidateName : "Candidate Profile")
                .jobTitle(jobTitle != null ? jobTitle : "Job Requisition")
                .overallMatchScore(overallScore)
                .rawOverallScore(round(rawOverall, 3))
                .scoreAvailable(true)
                .matchQualityTier(matchTier)
                .eligibilityStatus(eligibilityStatus)
                .isEligible(isEligible)
                .evaluationTimestamp(now)
                .configurationVersion(version)
                .calculationFormula(formulaBuilder.toString())
                .dimensionScores(dimensionScores)
                .requirementCounts(counts)
                .matchedRequirements(matched)
                .partiallyMatchedRequirements(partiallyMatched)
                .missingRequirements(missing)
                .unverifiedRequirements(unverified)
                .unmetMandatoryReasons(unmetMandatoryReasons)
                .summaryExplanation(summary)
                .build();
    }

    // =========================================================================
    // Dimension Scoring Helpers
    // =========================================================================

    private DimensionScoreDto evaluateRequiredSkillsDimension(SkillMatchResponseDto skillMatch, double configuredWeight) {
        if (skillMatch == null || skillMatch.getCoverage() == null) {
            return DimensionScoreDto.builder()
                    .dimension(MatchScoringDimension.REQUIRED_SKILLS)
                    .dimensionName("Required Skills")
                    .rawScore(100.0)
                    .weight(configuredWeight)
                    .statusExplanation("No required skill criteria specified.")
                    .applicable(false)
                    .build();
        }

        SkillCoverageMetricsDto cov = skillMatch.getCoverage();
        if (cov.getTotalRequiredSkills() == 0) {
            return DimensionScoreDto.builder()
                    .dimension(MatchScoringDimension.REQUIRED_SKILLS)
                    .dimensionName("Required Skills")
                    .rawScore(100.0)
                    .weight(configuredWeight)
                    .statusExplanation("No mandatory skills configured for this job requisition.")
                    .applicable(false)
                    .build();
        }

        double raw = cov.getRequiredSkillCoverage();
        String expl = String.format(Locale.ROOT, "Matched %d of %d required skills (%.1f%%)",
                cov.getMatchedRequiredSkills(), cov.getTotalRequiredSkills(), raw);

        return DimensionScoreDto.builder()
                .dimension(MatchScoringDimension.REQUIRED_SKILLS)
                .dimensionName("Required Skills")
                .rawScore(raw)
                .weight(configuredWeight)
                .statusExplanation(expl)
                .applicable(true)
                .build();
    }

    private DimensionScoreDto evaluatePreferredSkillsDimension(SkillMatchResponseDto skillMatch, double configuredWeight) {
        if (skillMatch == null || skillMatch.getCoverage() == null) {
            return DimensionScoreDto.builder()
                    .dimension(MatchScoringDimension.PREFERRED_SKILLS)
                    .dimensionName("Preferred Skills")
                    .rawScore(100.0)
                    .weight(configuredWeight)
                    .statusExplanation("No preferred skill criteria specified.")
                    .applicable(false)
                    .build();
        }

        SkillCoverageMetricsDto cov = skillMatch.getCoverage();
        if (cov.getTotalPreferredSkills() == 0) {
            return DimensionScoreDto.builder()
                    .dimension(MatchScoringDimension.PREFERRED_SKILLS)
                    .dimensionName("Preferred Skills")
                    .rawScore(100.0)
                    .weight(configuredWeight)
                    .statusExplanation("No desirable/preferred skills configured for this requisition.")
                    .applicable(false)
                    .build();
        }

        double raw = cov.getPreferredSkillCoverage();
        String expl = String.format(Locale.ROOT, "Matched %d of %d preferred skills (%.1f%%)",
                cov.getMatchedPreferredSkills(), cov.getTotalPreferredSkills(), raw);

        return DimensionScoreDto.builder()
                .dimension(MatchScoringDimension.PREFERRED_SKILLS)
                .dimensionName("Preferred Skills")
                .rawScore(raw)
                .weight(configuredWeight)
                .statusExplanation(expl)
                .applicable(true)
                .build();
    }

    private DimensionScoreDto evaluateExperienceDimension(CandidateEligibilityResponseDto eligibility, double configuredWeight) {
        if (eligibility == null || eligibility.getExperienceEvaluation() == null) {
            return DimensionScoreDto.builder()
                    .dimension(MatchScoringDimension.RELEVANT_EXPERIENCE)
                    .dimensionName("Relevant Experience")
                    .rawScore(100.0)
                    .weight(configuredWeight)
                    .statusExplanation("No experience requirements evaluated.")
                    .applicable(false)
                    .build();
        }

        ExperienceEvaluationResultDto exp = eligibility.getExperienceEvaluation();
        ExperienceMatchStatus relStatus = exp.getRelevantExperienceStatus();

        double rawScore = 0.0;
        String expl;

        if (relStatus == null || relStatus == ExperienceMatchStatus.NOT_SPECIFIED) {
            ExperienceMatchStatus totStatus = exp.getTotalExperienceStatus();
            if (totStatus == ExperienceMatchStatus.MET || totStatus == ExperienceMatchStatus.EXCEEDS) {
                rawScore = 100.0;
                expl = String.format(Locale.ROOT, "Total experience of %.1f years meets requirement.", exp.getTotalExperienceYears());
            } else if (totStatus == ExperienceMatchStatus.BELOW) {
                rawScore = 40.0;
                expl = String.format(Locale.ROOT, "Total experience of %.1f years is below requirement.", exp.getTotalExperienceYears());
            } else {
                rawScore = 100.0;
                expl = "General experience criteria satisfied.";
            }
        } else if (relStatus == ExperienceMatchStatus.MET || relStatus == ExperienceMatchStatus.EXCEEDS) {
            rawScore = 100.0;
            expl = String.format(Locale.ROOT, "Relevant experience of %.1f years meets or exceeds requirement.",
                    exp.getRelevantExperienceYears() != null ? exp.getRelevantExperienceYears() : 0.0);
        } else if (relStatus == ExperienceMatchStatus.BELOW) {
            rawScore = 50.0;
            expl = String.format(Locale.ROOT, "Relevant experience of %.1f years is below requirement.",
                    exp.getRelevantExperienceYears() != null ? exp.getRelevantExperienceYears() : 0.0);
        } else if (relStatus == ExperienceMatchStatus.INSUFFICIENT_INFORMATION) {
            rawScore = 0.0;
            expl = "Insufficient information provided to calculate relevant experience accurately.";
        } else {
            rawScore = 100.0;
            expl = "Experience requirement satisfied.";
        }

        return DimensionScoreDto.builder()
                .dimension(MatchScoringDimension.RELEVANT_EXPERIENCE)
                .dimensionName("Relevant Experience")
                .rawScore(rawScore)
                .weight(configuredWeight)
                .statusExplanation(expl)
                .applicable(true)
                .build();
    }

    private DimensionScoreDto evaluateEducationDimension(CandidateEligibilityResponseDto eligibility, double configuredWeight) {
        if (eligibility == null || eligibility.getEducationEvaluation() == null) {
            return DimensionScoreDto.builder()
                    .dimension(MatchScoringDimension.EDUCATION)
                    .dimensionName("Education")
                    .rawScore(100.0)
                    .weight(configuredWeight)
                    .statusExplanation("No educational qualifications specified.")
                    .applicable(false)
                    .build();
        }

        EducationEvaluationResultDto edu = eligibility.getEducationEvaluation();
        QualificationMatchStatus status = edu.getQualificationMatchStatus();

        if (status == null || status == QualificationMatchStatus.NOT_EVALUATED) {
            return DimensionScoreDto.builder()
                    .dimension(MatchScoringDimension.EDUCATION)
                    .dimensionName("Education")
                    .rawScore(100.0)
                    .weight(configuredWeight)
                    .statusExplanation("Educational qualification criteria not evaluated.")
                    .applicable(false)
                    .build();
        }

        double rawScore;
        String expl;

        switch (status) {
            case QUALIFICATION_MET -> {
                rawScore = 100.0;
                expl = String.format(Locale.ROOT, "Candidate highest qualification %s satisfies requirement.",
                        edu.getHighestCompletedLevel());
            }
            case QUALIFICATION_PARTIAL -> {
                rawScore = 80.0;
                expl = String.format(Locale.ROOT, "Equivalent degree accepted: %s in %s.",
                        edu.getDegreeMatched(), edu.getFieldOfStudyMatched());
            }
            case QUALIFICATION_UNVERIFIED -> {
                rawScore = 75.0;
                expl = "Candidate self-attests required qualification, but academic verification is pending.";
            }
            case QUALIFICATION_NOT_MET -> {
                rawScore = 30.0;
                expl = String.format(Locale.ROOT, "Candidate level %s is below required academic tier.",
                        edu.getHighestCompletedLevel());
            }
            case QUALIFICATION_NOT_PROVIDED -> {
                rawScore = 0.0;
                expl = "No educational records provided in candidate profile.";
            }
            default -> {
                rawScore = 100.0;
                expl = "Education criteria completed.";
            }
        }

        return DimensionScoreDto.builder()
                .dimension(MatchScoringDimension.EDUCATION)
                .dimensionName("Education")
                .rawScore(rawScore)
                .weight(configuredWeight)
                .statusExplanation(expl)
                .applicable(true)
                .build();
    }

    private DimensionScoreDto evaluateCertificationDimension(CandidateEligibilityResponseDto eligibility, double configuredWeight) {
        if (eligibility == null || eligibility.getCertificationEvaluation() == null) {
            return DimensionScoreDto.builder()
                    .dimension(MatchScoringDimension.CERTIFICATIONS)
                    .dimensionName("Certifications")
                    .rawScore(100.0)
                    .weight(configuredWeight)
                    .statusExplanation("No certification requirements specified.")
                    .applicable(false)
                    .build();
        }

        CertificationEvaluationResultDto cert = eligibility.getCertificationEvaluation();
        if (cert.getTotalRequired() == 0 && cert.getTotalPreferred() == 0) {
            return DimensionScoreDto.builder()
                    .dimension(MatchScoringDimension.CERTIFICATIONS)
                    .dimensionName("Certifications")
                    .rawScore(100.0)
                    .weight(configuredWeight)
                    .statusExplanation("No professional certifications required for this requisition.")
                    .applicable(false)
                    .build();
        }

        double rawScore = 100.0;
        String expl;

        if (cert.getTotalRequired() > 0) {
            if (cert.getExpiredCount() > 0) {
                rawScore = 20.0;
                expl = String.format(Locale.ROOT, "Mandatory certification is expired (%d expired).", cert.getExpiredCount());
            } else {
                double pct = ((double) cert.getMatchedRequired() / cert.getTotalRequired()) * 100.0;
                rawScore = Math.min(100.0, pct);
                expl = String.format(Locale.ROOT, "%d of %d mandatory certifications verified and active.",
                        cert.getMatchedRequired(), cert.getTotalRequired());
            }
        } else {
            // Only preferred certifications configured
            double pct = ((double) cert.getMatchedPreferred() / cert.getTotalPreferred()) * 100.0;
            rawScore = Math.min(100.0, pct);
            expl = String.format(Locale.ROOT, "%d of %d preferred certifications satisfied.",
                    cert.getMatchedPreferred(), cert.getTotalPreferred());
        }

        return DimensionScoreDto.builder()
                .dimension(MatchScoringDimension.CERTIFICATIONS)
                .dimensionName("Certifications")
                .rawScore(rawScore)
                .weight(configuredWeight)
                .statusExplanation(expl)
                .applicable(true)
                .build();
    }

    private void normalizeWeightsForApplicability(Map<MatchScoringDimension, DimensionScoreDto> dimensions) {
        double applicableWeightSum = 0.0;
        for (DimensionScoreDto dim : dimensions.values()) {
            if (dim.isApplicable()) {
                applicableWeightSum += dim.getWeight();
            }
        }

        if (applicableWeightSum > 0.0 && Math.abs(applicableWeightSum - 1.0) > 0.001) {
            for (DimensionScoreDto dim : dimensions.values()) {
                if (dim.isApplicable()) {
                    double normalizedWeight = dim.getWeight() / applicableWeightSum;
                    dim.setWeight(round(normalizedWeight, 4));
                } else {
                    dim.setWeight(0.0);
                }
            }
        }
    }

    private String determineMatchQualityTier(double score) {
        if (score >= 90.0) return "EXCELLENT_MATCH";
        if (score >= 75.0) return "STRONG_MATCH";
        if (score >= 60.0) return "MODERATE_MATCH";
        if (score >= 40.0) return "BASIC_MATCH";
        return "LOW_MATCH";
    }

    // =========================================================================
    // Evidence Transformation & Collection
    // =========================================================================

    private void aggregateSkillEvidence(
            SkillMatchResponseDto skillMatch,
            List<MatchEvidenceItemDto> allEvidence,
            String version,
            LocalDateTime now
    ) {
        if (skillMatch == null) return;

        // 1. Matched skills
        if (skillMatch.getMatches() != null) {
            for (SkillMatchItemDto m : skillMatch.getMatches()) {
                boolean isRequired = m.getRequirementType() == SkillRequirementType.REQUIRED;
                String methodStr = m.getMatchingMethod() != null ? m.getMatchingMethod().name() : "DIRECT_MATCH";
                allEvidence.add(MatchEvidenceItemDto.builder()
                        .evidenceId("ev-skill-" + UUID.randomUUID())
                        .category(isRequired ? MatchRequirementCategory.REQUIRED_SKILL : MatchRequirementCategory.PREFERRED_SKILL)
                        .requirementRef(m.getJobSkill())
                        .requirementDescription(String.format("%s skill: %s", isRequired ? "Mandatory" : "Preferred", m.getJobSkill()))
                        .candidateEvidenceRef(m.getCandidateSkill())
                        .status(MatchEvidenceStatus.MATCHED)
                        .matchingMethod(methodStr)
                        .explanation(String.format(Locale.ROOT, "%s skill '%s' matched candidate skill '%s' via %s.",
                                isRequired ? "Required" : "Preferred", m.getJobSkill(), m.getCandidateSkill(), methodStr))
                        .evidenceSource("CANDIDATE_SKILLS")
                        .evaluationTimestamp(now)
                        .configurationVersion(version)
                        .build());
            }
        }

        // 2. Missing required skills
        if (skillMatch.getMissingRequiredSkills() != null) {
            for (String missing : skillMatch.getMissingRequiredSkills()) {
                allEvidence.add(MatchEvidenceItemDto.builder()
                        .evidenceId("ev-miss-req-" + UUID.randomUUID())
                        .category(MatchRequirementCategory.REQUIRED_SKILL)
                        .requirementRef(missing)
                        .requirementDescription("Mandatory skill: " + missing)
                        .candidateEvidenceRef("None recorded")
                        .status(MatchEvidenceStatus.MISSING)
                        .matchingMethod("CANONICAL_LOOKUP")
                        .explanation(String.format("Mandatory skill '%s' is missing from candidate recorded skills.", missing))
                        .evidenceSource("JOB_REQUISITION_SPECIFICATION")
                        .evaluationTimestamp(now)
                        .configurationVersion(version)
                        .build());
            }
        }

        // 3. Missing preferred skills
        if (skillMatch.getMissingPreferredSkills() != null) {
            for (String missing : skillMatch.getMissingPreferredSkills()) {
                allEvidence.add(MatchEvidenceItemDto.builder()
                        .evidenceId("ev-miss-pref-" + UUID.randomUUID())
                        .category(MatchRequirementCategory.PREFERRED_SKILL)
                        .requirementRef(missing)
                        .requirementDescription("Preferred skill: " + missing)
                        .candidateEvidenceRef("None recorded")
                        .status(MatchEvidenceStatus.MISSING)
                        .matchingMethod("CANONICAL_LOOKUP")
                        .explanation(String.format("Preferred skill '%s' is not present in candidate profile.", missing))
                        .evidenceSource("JOB_REQUISITION_SPECIFICATION")
                        .evaluationTimestamp(now)
                        .configurationVersion(version)
                        .build());
            }
        }
    }

    private void aggregateEligibilityEvidence(
            CandidateEligibilityResponseDto eligibility,
            List<MatchEvidenceItemDto> allEvidence,
            String version,
            LocalDateTime now
    ) {
        if (eligibility == null || eligibility.getEvidenceItems() == null) return;

        for (EligibilityEvidenceItemDto item : eligibility.getEvidenceItems()) {
            MatchRequirementCategory cat;
            if (item.getDimension() != null) {
                cat = switch (item.getDimension()) {
                    case TOTAL_EXPERIENCE -> MatchRequirementCategory.TOTAL_EXPERIENCE;
                    case RELEVANT_EXPERIENCE -> MatchRequirementCategory.RELEVANT_EXPERIENCE;
                    case EDUCATION -> MatchRequirementCategory.EDUCATION;
                    case CERTIFICATION -> MatchRequirementCategory.CERTIFICATION;
                    case EMPLOYMENT_TYPE, WORK_MODE_LOCATION -> MatchRequirementCategory.EMPLOYMENT_ELIGIBILITY;
                    default -> MatchRequirementCategory.OTHER_SUPPORTED_ELIGIBILITY;
                };
            } else {
                cat = MatchRequirementCategory.OTHER_SUPPORTED_ELIGIBILITY;
            }

            MatchEvidenceStatus evStatus;
            if (Boolean.TRUE.equals(item.getPassed())) {
                evStatus = MatchEvidenceStatus.MATCHED;
            } else if (item.getCandidateValue() == null || item.getCandidateValue().contains("Insufficient")
                    || item.getCandidateValue().contains("None")) {
                evStatus = MatchEvidenceStatus.INSUFFICIENT_INFORMATION;
            } else {
                evStatus = MatchEvidenceStatus.NOT_MET;
            }

            allEvidence.add(MatchEvidenceItemDto.builder()
                    .evidenceId("ev-el-" + UUID.randomUUID())
                    .category(cat)
                    .requirementRef(item.getCriterionName() != null ? item.getCriterionName() : "Criteria")
                    .requirementDescription(item.getCriterionName() != null ? item.getCriterionName() : "Criteria")
                    .candidateEvidenceRef(item.getCandidateValue())
                    .status(evStatus)
                    .matchingMethod(item.getEvaluationStatus() != null ? item.getEvaluationStatus() : "DETERMINISTIC_RULE")
                    .explanation(item.getExplanation())
                    .evidenceSource("PROFILE_RECORD")
                    .evaluationTimestamp(now)
                    .configurationVersion(version)
                    .build());
        }
    }

    private RequirementCountsDto calculateRequirementCounts(
            SkillMatchResponseDto skillMatch,
            CandidateEligibilityResponseDto eligibility,
            List<MatchEvidenceItemDto> allEvidence
    ) {
        int totReq = 0;
        int satReq = 0;
        int partReq = 0;
        int notSatReq = 0;
        int insReq = 0;

        int totPref = 0;
        int satPref = 0;
        int missPref = 0;
        int insPref = 0;

        if (skillMatch != null && skillMatch.getCoverage() != null) {
            SkillCoverageMetricsDto cov = skillMatch.getCoverage();
            totReq += cov.getTotalRequiredSkills();
            satReq += cov.getMatchedRequiredSkills();
            notSatReq += cov.getMissingRequiredSkills();

            totPref += cov.getTotalPreferredSkills();
            satPref += cov.getMatchedPreferredSkills();
            missPref += cov.getMissingPreferredSkills();
        }

        if (eligibility != null) {
            // Count experience
            totReq++;
            if (eligibility.getExperienceEvaluation() != null) {
                ExperienceMatchStatus st = eligibility.getExperienceEvaluation().getTotalExperienceStatus();
                if (st == ExperienceMatchStatus.MET || st == ExperienceMatchStatus.EXCEEDS) satReq++;
                else if (st == ExperienceMatchStatus.INSUFFICIENT_INFORMATION) insReq++;
                else notSatReq++;
            }

            // Count education
            totReq++;
            if (eligibility.getEducationEvaluation() != null) {
                QualificationMatchStatus st = eligibility.getEducationEvaluation().getQualificationMatchStatus();
                if (st == QualificationMatchStatus.QUALIFICATION_MET) satReq++;
                else if (st == QualificationMatchStatus.QUALIFICATION_PARTIAL) partReq++;
                else if (st == QualificationMatchStatus.QUALIFICATION_UNVERIFIED) insReq++;
                else notSatReq++;
            }

            // Count certifications
            if (eligibility.getCertificationEvaluation() != null) {
                CertificationEvaluationResultDto c = eligibility.getCertificationEvaluation();
                totReq += c.getTotalRequired();
                satReq += c.getMatchedRequired();
                notSatReq += (c.getTotalRequired() - c.getMatchedRequired());

                totPref += c.getTotalPreferred();
                satPref += c.getMatchedPreferred();
                missPref += (c.getTotalPreferred() - c.getMatchedPreferred());
            }
        }

        return RequirementCountsDto.builder()
                .totalRequired(totReq)
                .satisfiedRequired(satReq)
                .partiallySatisfiedRequired(partReq)
                .notSatisfiedRequired(notSatReq)
                .insufficientInformationRequired(insReq)
                .totalPreferred(totPref)
                .satisfiedPreferred(satPref)
                .missingPreferred(missPref)
                .insufficientInformationPreferred(insPref)
                .build();
    }

    private String generateSummaryExplanation(
            String candidateName,
            double overallScore,
            String matchTier,
            EligibilityStatus eligibilityStatus,
            RequirementCountsDto counts
    ) {
        String name = candidateName != null ? candidateName : "Candidate";
        return String.format(Locale.ROOT,
                "%s achieves an overall match score of %.1f (%s) with status %s. " +
                        "Satisfies %d of %d mandatory requirements and %d of %d preferred criteria.",
                name, overallScore, matchTier, eligibilityStatus,
                counts.getSatisfiedRequired(), counts.getTotalRequired(),
                counts.getSatisfiedPreferred(), counts.getTotalPreferred());
    }

    private double round(double value, int places) {
        if (places < 0) throw new IllegalArgumentException("Places cannot be negative");
        if (Double.isNaN(value) || Double.isInfinite(value)) return 0.0;
        BigDecimal bd = BigDecimal.valueOf(value);
        bd = bd.setScale(places, RoundingMode.HALF_UP);
        return bd.doubleValue();
    }
}
