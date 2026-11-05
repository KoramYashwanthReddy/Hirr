package com.hyrrapp.search.comparison;

import com.hyrrapp.search.crossprofile.CompetencyDefinitionDto;
import com.hyrrapp.search.crossprofile.CompetencyTaxonomyRegistry;
import com.hyrrapp.search.eligibility.CandidateEligibilityResponseDto;
import com.hyrrapp.search.eligibility.EligibilityStatus;
import com.hyrrapp.search.matchexplanation.CandidateMatchExplanationResponseDto;
import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.skillmatching.SkillCoverageMetricsDto;
import com.hyrrapp.search.skillmatching.SkillMatchItemDto;
import com.hyrrapp.search.skillmatching.SkillMatchResponseDto;
import com.hyrrapp.search.skillmatching.SkillMatchStatus;
import com.hyrrapp.search.skillmatching.SkillRequirementType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Pure, deterministic, stateless calculation engine for multi-candidate search result
 * comparison and evaluation against a common job requisition (Module 70).
 * <p>
 * Aggregates evidence across Modules 66, 67, 68, and 69.
 * Does not use AI, LLMs, external services, or probabilistic heuristics.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CandidateComparisonEvaluationEngine {

    private final CompetencyTaxonomyRegistry competencyRegistry;

    /**
     * Executes deterministic multi-candidate evaluation against a common job requisition.
     */
    public CandidateComparisonEvaluationResponseDto evaluateComparison(
            JobSearchProjection job,
            List<CandidateSearchProjection> candidates,
            Map<Long, SkillMatchResponseDto> skillResults,
            Map<Long, CandidateEligibilityResponseDto> eligibilityResults,
            Map<Long, CandidateMatchExplanationResponseDto> matchExplResults,
            String comparisonName
    ) {
        if (job == null) {
            throw new IllegalArgumentException("Job requisition cannot be null for comparison evaluation.");
        }
        if (candidates == null || candidates.size() < 2 || candidates.size() > 10) {
            throw new IllegalArgumentException("Candidate cohort size must be between 2 and 10 candidates.");
        }

        LocalDateTime now = LocalDateTime.now();
        List<CandidateEvaluationSummaryDto> summaries = new ArrayList<>();

        // 1. Build Candidate Summaries
        for (CandidateSearchProjection cand : candidates) {
            Long cId = cand.getId() != null ? cand.getId() : cand.getUserId();
            SkillMatchResponseDto skillDto = skillResults.get(cId);
            CandidateEligibilityResponseDto eligDto = eligibilityResults.get(cId);
            CandidateMatchExplanationResponseDto explDto = matchExplResults.get(cId);

            CandidateEvaluationSummaryDto summary = buildCandidateSummary(cand, skillDto, eligDto, explDto);
            summaries.add(summary);
        }

        // 2. Build Side-by-Side Matrix Rows
        List<ComparisonMatrixRowDto> matrixRows = buildMatrixRows(job, candidates, skillResults, eligibilityResults, matchExplResults);

        // 3. Generate Deterministic Comparative Insights
        List<ComparativeInsightDto> insights = generateComparativeInsights(job, candidates, summaries, skillResults, eligibilityResults, matchExplResults);

        // 4. Build Overall Deterministic Summary
        long eligibleCount = summaries.stream().filter(s -> s.getEligibilityStatus() == EligibilityStatus.ELIGIBLE).count();
        double avgScore = summaries.stream().mapToDouble(s -> s.getOverallMatchScore() != null ? s.getOverallMatchScore() : 0.0).average().orElse(0.0);
        double roundedAvgScore = Math.round(avgScore * 10.0) / 10.0;

        String summaryText = String.format(Locale.ROOT,
                "Evaluated %d candidates against '%s' (Job ID: %d). %d of %d candidates are ELIGIBLE. Cohort average match score is %.1f / 100.",
                candidates.size(), job.getTitle(), job.getId(), eligibleCount, candidates.size(), roundedAvgScore);

        String scoringVersion = matchExplResults.values().stream()
                .map(CandidateMatchExplanationResponseDto::getConfigurationVersion)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse("v1.0.0");

        return CandidateComparisonEvaluationResponseDto.builder()
                .comparisonName(comparisonName != null && !comparisonName.isBlank() ? comparisonName : "Comparison: " + job.getTitle())
                .jobId(job.getId())
                .jobTitle(job.getTitle())
                .companyName(job.getCompanyName())
                .companyId(job.getCompanyId())
                .evaluatedAt(now)
                .scoringConfigVersion(scoringVersion)
                .candidateCount(candidates.size())
                .candidates(summaries)
                .matrixRows(matrixRows)
                .insights(insights)
                .overallSummary(summaryText)
                .build();
    }

    // =========================================================================
    // Candidate Summary Builder
    // =========================================================================

    private CandidateEvaluationSummaryDto buildCandidateSummary(
            CandidateSearchProjection cand,
            SkillMatchResponseDto skillDto,
            CandidateEligibilityResponseDto eligDto,
            CandidateMatchExplanationResponseDto explDto
    ) {
        Long cId = cand.getId() != null ? cand.getId() : cand.getUserId();
        List<String> strengths = new ArrayList<>();
        List<String> gaps = new ArrayList<>();

        SkillCoverageMetricsDto cov = skillDto != null ? skillDto.getCoverage() : null;
        double reqCoverage = cov != null ? cov.getRequiredSkillCoverage() : 0.0;
        int matchedReq = cov != null ? cov.getMatchedRequiredSkills() : 0;
        int totalReq = cov != null ? cov.getTotalRequiredSkills() : 0;

        double prefCoverage = cov != null ? cov.getPreferredSkillCoverage() : 0.0;
        int matchedPref = cov != null ? cov.getMatchedPreferredSkills() : 0;
        int totalPref = cov != null ? cov.getTotalPreferredSkills() : 0;

        if (reqCoverage >= 100.0 && totalReq > 0) {
            strengths.add("100% Required Skills Satisfied");
        } else if (reqCoverage >= 75.0) {
            strengths.add(String.format(Locale.ROOT, "High Required Skill Coverage (%.0f%%)", reqCoverage));
        }

        if (skillDto != null && skillDto.getMissingRequiredSkills() != null && !skillDto.getMissingRequiredSkills().isEmpty()) {
            gaps.add("Missing Required Skills: " + String.join(", ", skillDto.getMissingRequiredSkills()));
        }

        Double totalExp = cand.getExperienceYears() != null ? cand.getExperienceYears().doubleValue() : 0.0;
        Double relExp = totalExp;
        String relExpStatus = "SATISFIED";

        if (eligDto != null && eligDto.getExperienceEvaluation() != null) {
            if (eligDto.getExperienceEvaluation().getRelevantExperienceYears() != null) {
                relExp = eligDto.getExperienceEvaluation().getRelevantExperienceYears();
            }
            if (eligDto.getExperienceEvaluation().getRelevantExperienceStatus() != null) {
                relExpStatus = eligDto.getExperienceEvaluation().getRelevantExperienceStatus().name();
            }
            if ("BELOW".equalsIgnoreCase(relExpStatus)) {
                gaps.add("Experience below minimum requirement (" + relExp + " yrs)");
            } else if ("MET".equalsIgnoreCase(relExpStatus) || "EXCEEDS".equalsIgnoreCase(relExpStatus)) {
                strengths.add("Relevant Experience Satisfied (" + relExp + " yrs)");
            }
        }

        String eduStatus = "SATISFIED";
        String highestEdu = "Not Recorded";
        if (eligDto != null && eligDto.getEducationEvaluation() != null) {
            if (eligDto.getEducationEvaluation().getQualificationMatchStatus() != null) {
                eduStatus = eligDto.getEducationEvaluation().getQualificationMatchStatus().name();
            }
            if (eligDto.getEducationEvaluation().getDegreeMatched() != null) {
                highestEdu = eligDto.getEducationEvaluation().getDegreeMatched();
            } else if (eligDto.getEducationEvaluation().getHighestCompletedLevel() != null) {
                highestEdu = eligDto.getEducationEvaluation().getHighestCompletedLevel().name();
            }
        }

        String certStatus = "NOT_EVALUATED";
        int verifiedCerts = 0;
        if (eligDto != null && eligDto.getCertificationEvaluation() != null) {
            verifiedCerts = eligDto.getCertificationEvaluation().getMatchedRequired() + eligDto.getCertificationEvaluation().getMatchedPreferred();
            certStatus = verifiedCerts > 0 ? "VERIFIED" : "NOT_RECORDED";
            if (verifiedCerts > 0) {
                strengths.add(verifiedCerts + " Certified Qualification(s)");
            }
        }

        // Functional Competencies Coverage
        List<String> rawSkills = parseSkills(cand.getSkills());
        Set<String> satisfiedCompetencies = new HashSet<>();
        for (String rawSkill : rawSkills) {
            List<CompetencyDefinitionDto> comps = competencyRegistry.getCompetenciesForSkill(rawSkill);
            for (CompetencyDefinitionDto comp : comps) {
                satisfiedCompetencies.add(comp.getCompetencyId());
            }
        }
        int totalCompetencies = competencyRegistry.getAllCompetencies().size();
        double compCoverage = totalCompetencies > 0 ? (double) satisfiedCompetencies.size() / totalCompetencies * 100.0 : 0.0;
        compCoverage = Math.round(compCoverage * 10.0) / 10.0;

        Double overallScore = explDto != null ? explDto.getOverallMatchScore() : 0.0;
        String tier = explDto != null ? explDto.getMatchQualityTier() : "MODERATE";
        EligibilityStatus eligStatus = eligDto != null && eligDto.getOverallStatus() != null ? eligDto.getOverallStatus() : EligibilityStatus.ELIGIBLE;

        return CandidateEvaluationSummaryDto.builder()
                .candidateId(cId)
                .candidateName(cand.getFullName())
                .currentCompany(cand.getCurrentCompany() != null ? cand.getCurrentCompany() : "Not Disclosed")
                .headline(cand.getHeadline() != null ? cand.getHeadline() : "Candidate")
                .location(cand.getLocation() != null ? cand.getLocation() : "Unspecified")
                .avatarUrl(cand.getAvatarUrl())
                .overallMatchScore(overallScore)
                .matchQualityTier(tier)
                .eligibilityStatus(eligStatus)
                .requiredSkillCoveragePercent(reqCoverage)
                .matchedRequiredSkillsCount(matchedReq)
                .totalRequiredSkillsCount(totalReq)
                .preferredSkillCoveragePercent(prefCoverage)
                .matchedPreferredSkillsCount(matchedPref)
                .totalPreferredSkillsCount(totalPref)
                .totalExperienceYears(totalExp)
                .relevantExperienceYears(relExp)
                .relevantExperienceStatus(relExpStatus)
                .educationMatchStatus(eduStatus)
                .highestRecordedEducation(highestEdu)
                .certificationMatchStatus(certStatus)
                .verifiedCertificationsCount(verifiedCerts)
                .competencyCoveragePercent(compCoverage)
                .satisfiedCompetenciesCount(satisfiedCompetencies.size())
                .candidateStrengths(strengths)
                .candidateGaps(gaps)
                .build();
    }

    // =========================================================================
    // Side-by-Side Matrix Row Generator
    // =========================================================================

    private List<ComparisonMatrixRowDto> buildMatrixRows(
            JobSearchProjection job,
            List<CandidateSearchProjection> candidates,
            Map<Long, SkillMatchResponseDto> skillResults,
            Map<Long, CandidateEligibilityResponseDto> eligibilityResults,
            Map<Long, CandidateMatchExplanationResponseDto> matchExplResults
    ) {
        List<ComparisonMatrixRowDto> rows = new ArrayList<>();

        // 1. Overall Match Score Row
        ComparisonMatrixRowDto scoreRow = ComparisonMatrixRowDto.builder()
                .dimension(ComparisonEvaluationDimension.MATCH_SCORE)
                .criterionKey("OVERALL_MATCH_SCORE")
                .criterionLabel("Overall Match Score")
                .required(true)
                .requirementBenchmark("100.0 Maximum Score")
                .build();
        for (CandidateSearchProjection c : candidates) {
            Long cId = c.getId() != null ? c.getId() : c.getUserId();
            CandidateMatchExplanationResponseDto expl = matchExplResults.get(cId);
            double s = expl != null ? expl.getOverallMatchScore() : 0.0;
            scoreRow.getValuesPerCandidate().put(cId, String.format(Locale.ROOT, "%.1f / 100", s));
            scoreRow.getStatusPerCandidate().put(cId, expl != null && expl.getMatchQualityTier() != null ? expl.getMatchQualityTier() : "MODERATE");
        }
        rows.add(scoreRow);

        // 2. Eligibility Status Row
        ComparisonMatrixRowDto eligRow = ComparisonMatrixRowDto.builder()
                .dimension(ComparisonEvaluationDimension.ELIGIBILITY)
                .criterionKey("ELIGIBILITY_OUTCOME")
                .criterionLabel("Eligibility Decision")
                .required(true)
                .requirementBenchmark("Mandatory Requirements Satisfied")
                .build();
        for (CandidateSearchProjection c : candidates) {
            Long cId = c.getId() != null ? c.getId() : c.getUserId();
            CandidateEligibilityResponseDto el = eligibilityResults.get(cId);
            EligibilityStatus st = el != null && el.getOverallStatus() != null ? el.getOverallStatus() : EligibilityStatus.ELIGIBLE;
            eligRow.getValuesPerCandidate().put(cId, st.name());
            eligRow.getStatusPerCandidate().put(cId, st.name());
        }
        rows.add(eligRow);

        // 3. Required Skills Aggregate Row
        ComparisonMatrixRowDto reqSkillsAgg = ComparisonMatrixRowDto.builder()
                .dimension(ComparisonEvaluationDimension.REQUIRED_SKILLS)
                .criterionKey("REQUIRED_SKILLS_AGGREGATE")
                .criterionLabel("Required Skills Coverage")
                .required(true)
                .requirementBenchmark("100% Target")
                .build();
        for (CandidateSearchProjection c : candidates) {
            Long cId = c.getId() != null ? c.getId() : c.getUserId();
            SkillMatchResponseDto sk = skillResults.get(cId);
            SkillCoverageMetricsDto cov = sk != null ? sk.getCoverage() : null;
            double pct = cov != null ? cov.getRequiredSkillCoverage() : 0.0;
            int m = cov != null ? cov.getMatchedRequiredSkills() : 0;
            int t = cov != null ? cov.getTotalRequiredSkills() : 0;
            reqSkillsAgg.getValuesPerCandidate().put(cId, String.format(Locale.ROOT, "%.0f%% (%d/%d)", pct, m, t));
            reqSkillsAgg.getStatusPerCandidate().put(cId, pct >= 100.0 ? "SATISFIED" : pct >= 50.0 ? "PARTIAL" : "MISSING");
        }
        rows.add(reqSkillsAgg);

        // Individual Required Skills Rows
        Set<String> allRequiredSkills = new LinkedHashSet<>();
        for (SkillMatchResponseDto sk : skillResults.values()) {
            if (sk != null && sk.getMatches() != null) {
                for (SkillMatchItemDto m : sk.getMatches()) {
                    if (m.getRequirementType() == SkillRequirementType.REQUIRED) {
                        allRequiredSkills.add(m.getJobSkill());
                    }
                }
            }
            if (sk != null && sk.getMissingRequiredSkills() != null) {
                allRequiredSkills.addAll(sk.getMissingRequiredSkills());
            }
        }

        for (String reqSkill : allRequiredSkills) {
            ComparisonMatrixRowDto itemRow = ComparisonMatrixRowDto.builder()
                    .dimension(ComparisonEvaluationDimension.REQUIRED_SKILLS)
                    .criterionKey("REQ_SKILL_" + reqSkill.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_]", "_"))
                    .criterionLabel("Skill: " + reqSkill)
                    .required(true)
                    .requirementBenchmark("Required")
                    .build();

            for (CandidateSearchProjection c : candidates) {
                Long cId = c.getId() != null ? c.getId() : c.getUserId();
                SkillMatchResponseDto sk = skillResults.get(cId);
                boolean matched = false;
                String originalName = reqSkill;

                if (sk != null && sk.getMatches() != null) {
                    for (SkillMatchItemDto m : sk.getMatches()) {
                        if (m.getJobSkill() != null && m.getJobSkill().equalsIgnoreCase(reqSkill) && m.getMatchStatus() == SkillMatchStatus.MATCHED) {
                            matched = true;
                            originalName = m.getCandidateSkill() != null ? m.getCandidateSkill() : reqSkill;
                            break;
                        }
                    }
                }

                if (matched) {
                    itemRow.getValuesPerCandidate().put(cId, "Satisfied (" + originalName + ")");
                    itemRow.getStatusPerCandidate().put(cId, "SATISFIED");
                } else {
                    itemRow.getValuesPerCandidate().put(cId, "Missing");
                    itemRow.getStatusPerCandidate().put(cId, "MISSING");
                }
            }
            rows.add(itemRow);
        }

        // 4. Preferred Skills Aggregate Row
        ComparisonMatrixRowDto prefSkillsAgg = ComparisonMatrixRowDto.builder()
                .dimension(ComparisonEvaluationDimension.PREFERRED_SKILLS)
                .criterionKey("PREFERRED_SKILLS_AGGREGATE")
                .criterionLabel("Preferred Skills Coverage")
                .required(false)
                .requirementBenchmark("Preferred")
                .build();
        for (CandidateSearchProjection c : candidates) {
            Long cId = c.getId() != null ? c.getId() : c.getUserId();
            SkillMatchResponseDto sk = skillResults.get(cId);
            SkillCoverageMetricsDto cov = sk != null ? sk.getCoverage() : null;
            double pct = cov != null ? cov.getPreferredSkillCoverage() : 0.0;
            int m = cov != null ? cov.getMatchedPreferredSkills() : 0;
            int t = cov != null ? cov.getTotalPreferredSkills() : 0;
            prefSkillsAgg.getValuesPerCandidate().put(cId, String.format(Locale.ROOT, "%.0f%% (%d/%d)", pct, m, t));
            prefSkillsAgg.getStatusPerCandidate().put(cId, pct > 0.0 ? "SATISFIED" : "MISSING");
        }
        rows.add(prefSkillsAgg);

        // 5. Total Experience Row
        ComparisonMatrixRowDto totalExpRow = ComparisonMatrixRowDto.builder()
                .dimension(ComparisonEvaluationDimension.TOTAL_EXPERIENCE)
                .criterionKey("TOTAL_EXPERIENCE")
                .criterionLabel("Total Experience")
                .required(false)
                .requirementBenchmark("Recorded Years")
                .build();
        for (CandidateSearchProjection c : candidates) {
            Long cId = c.getId() != null ? c.getId() : c.getUserId();
            double exp = c.getExperienceYears() != null ? c.getExperienceYears().doubleValue() : 0.0;
            totalExpRow.getValuesPerCandidate().put(cId, String.format(Locale.ROOT, "%.1f Years", exp));
            totalExpRow.getStatusPerCandidate().put(cId, exp > 0 ? "SATISFIED" : "NOT_RECORDED");
        }
        rows.add(totalExpRow);

        // 6. Relevant Experience Evaluation Row
        ComparisonMatrixRowDto relExpRow = ComparisonMatrixRowDto.builder()
                .dimension(ComparisonEvaluationDimension.RELEVANT_EXPERIENCE)
                .criterionKey("RELEVANT_EXPERIENCE")
                .criterionLabel("Relevant Experience Match")
                .required(true)
                .requirementBenchmark("Requisition Benchmark")
                .build();
        for (CandidateSearchProjection c : candidates) {
            Long cId = c.getId() != null ? c.getId() : c.getUserId();
            CandidateEligibilityResponseDto el = eligibilityResults.get(cId);
            if (el != null && el.getExperienceEvaluation() != null) {
                relExpRow.getValuesPerCandidate().put(cId, String.format(Locale.ROOT, "%.1f Yrs (%s)",
                        el.getExperienceEvaluation().getRelevantExperienceYears() != null ? el.getExperienceEvaluation().getRelevantExperienceYears() : 0.0,
                        el.getExperienceEvaluation().getRelevantExperienceStatus() != null ? el.getExperienceEvaluation().getRelevantExperienceStatus() : "SATISFIED"));
                relExpRow.getStatusPerCandidate().put(cId, el.getExperienceEvaluation().getRelevantExperienceStatus() != null ? el.getExperienceEvaluation().getRelevantExperienceStatus().name() : "SATISFIED");
            } else {
                relExpRow.getValuesPerCandidate().put(cId, "Not Evaluated");
                relExpRow.getStatusPerCandidate().put(cId, "NOT_EVALUATED");
            }
        }
        rows.add(relExpRow);

        // 7. Education Qualification Row
        ComparisonMatrixRowDto eduRow = ComparisonMatrixRowDto.builder()
                .dimension(ComparisonEvaluationDimension.EDUCATION)
                .criterionKey("EDUCATION_QUALIFICATION")
                .criterionLabel("Educational Qualification")
                .required(false)
                .requirementBenchmark("Degree Requirement")
                .build();
        for (CandidateSearchProjection c : candidates) {
            Long cId = c.getId() != null ? c.getId() : c.getUserId();
            CandidateEligibilityResponseDto el = eligibilityResults.get(cId);
            if (el != null && el.getEducationEvaluation() != null) {
                String deg = el.getEducationEvaluation().getDegreeMatched() != null ? el.getEducationEvaluation().getDegreeMatched() : "Degree Verified";
                String st = el.getEducationEvaluation().getQualificationMatchStatus() != null ? el.getEducationEvaluation().getQualificationMatchStatus().name() : "SATISFIED";
                eduRow.getValuesPerCandidate().put(cId, deg + " (" + st + ")");
                eduRow.getStatusPerCandidate().put(cId, st);
            } else {
                eduRow.getValuesPerCandidate().put(cId, "Not Recorded");
                eduRow.getStatusPerCandidate().put(cId, "NOT_RECORDED");
            }
        }
        rows.add(eduRow);

        // 8. Certifications Row
        ComparisonMatrixRowDto certRow = ComparisonMatrixRowDto.builder()
                .dimension(ComparisonEvaluationDimension.CERTIFICATIONS)
                .criterionKey("CERTIFICATIONS")
                .criterionLabel("Verified Certifications")
                .required(false)
                .requirementBenchmark("Required/Preferred Certs")
                .build();
        for (CandidateSearchProjection c : candidates) {
            Long cId = c.getId() != null ? c.getId() : c.getUserId();
            CandidateEligibilityResponseDto el = eligibilityResults.get(cId);
            if (el != null && el.getCertificationEvaluation() != null) {
                int matched = el.getCertificationEvaluation().getMatchedRequired() + el.getCertificationEvaluation().getMatchedPreferred();
                if (matched > 0) {
                    certRow.getValuesPerCandidate().put(cId, matched + " Verified");
                    certRow.getStatusPerCandidate().put(cId, "VERIFIED");
                } else {
                    certRow.getValuesPerCandidate().put(cId, "None Recorded");
                    certRow.getStatusPerCandidate().put(cId, "NOT_RECORDED");
                }
            } else {
                certRow.getValuesPerCandidate().put(cId, "None Recorded");
                certRow.getStatusPerCandidate().put(cId, "NOT_RECORDED");
            }
        }
        rows.add(certRow);

        // 9. Competency Coverage Rows
        for (CompetencyDefinitionDto comp : competencyRegistry.getAllCompetencies()) {
            ComparisonMatrixRowDto compRow = ComparisonMatrixRowDto.builder()
                    .dimension(ComparisonEvaluationDimension.COMPETENCY_COVERAGE)
                    .criterionKey("COMP_" + comp.getCompetencyId())
                    .criterionLabel("Competency: " + comp.getName())
                    .required(false)
                    .requirementBenchmark(comp.getCategory())
                    .build();

            for (CandidateSearchProjection c : candidates) {
                Long cId = c.getId() != null ? c.getId() : c.getUserId();
                List<String> rawSkills = parseSkills(c.getSkills());
                boolean covered = false;
                List<String> contributing = new ArrayList<>();

                for (String raw : rawSkills) {
                    List<CompetencyDefinitionDto> mappedComps = competencyRegistry.getCompetenciesForSkill(raw);
                    for (CompetencyDefinitionDto mc : mappedComps) {
                        if (mc.getCompetencyId().equals(comp.getCompetencyId())) {
                            covered = true;
                            contributing.add(raw);
                        }
                    }
                }

                if (covered) {
                    compRow.getValuesPerCandidate().put(cId, "Covered (" + String.join(", ", contributing) + ")");
                    compRow.getStatusPerCandidate().put(cId, "SATISFIED");
                } else {
                    compRow.getValuesPerCandidate().put(cId, "Missing");
                    compRow.getStatusPerCandidate().put(cId, "MISSING");
                }
            }
            rows.add(compRow);
        }

        return rows;
    }

    // =========================================================================
    // Deterministic Comparative Insights Generator
    // =========================================================================

    private List<ComparativeInsightDto> generateComparativeInsights(
            JobSearchProjection job,
            List<CandidateSearchProjection> candidates,
            List<CandidateEvaluationSummaryDto> summaries,
            Map<Long, SkillMatchResponseDto> skillResults,
            Map<Long, CandidateEligibilityResponseDto> eligibilityResults,
            Map<Long, CandidateMatchExplanationResponseDto> matchExplResults
    ) {
        List<ComparativeInsightDto> insights = new ArrayList<>();
        int cohortSize = candidates.size();

        // 1. Shared Skills (Present in all candidates)
        Map<String, List<Long>> skillPossessors = new LinkedHashMap<>();
        for (CandidateSearchProjection c : candidates) {
            Long cId = c.getId() != null ? c.getId() : c.getUserId();
            SkillMatchResponseDto sk = skillResults.get(cId);
            if (sk != null && sk.getMatches() != null) {
                for (SkillMatchItemDto m : sk.getMatches()) {
                    if (m.getMatchStatus() == SkillMatchStatus.MATCHED && m.getJobSkill() != null) {
                        skillPossessors.computeIfAbsent(m.getJobSkill(), k -> new ArrayList<>()).add(cId);
                    }
                }
            }
        }

        for (Map.Entry<String, List<Long>> entry : skillPossessors.entrySet()) {
            if (entry.getValue().size() == cohortSize) {
                insights.add(ComparativeInsightDto.builder()
                        .type(ComparativeInsightType.SHARED_STRENGTH)
                        .dimension(ComparisonEvaluationDimension.REQUIRED_SKILLS)
                        .title("Shared Core Skill: " + entry.getKey())
                        .description(String.format(Locale.ROOT, "All %d candidates in the comparison cohort satisfy the requirement for '%s'.", cohortSize, entry.getKey()))
                        .candidateIds(new ArrayList<>(entry.getValue()))
                        .candidateNames(candidates.stream().map(CandidateSearchProjection::getFullName).toList())
                        .evidence("100% cohort overlap on canonical skill: " + entry.getKey())
                        .build());
            }
        }

        // 2. Unique Differentiators (Skills possessed by only 1 candidate)
        for (Map.Entry<String, List<Long>> entry : skillPossessors.entrySet()) {
            if (entry.getValue().size() == 1) {
                Long uniqueCandId = entry.getValue().get(0);
                CandidateSearchProjection cand = candidates.stream()
                        .filter(c -> (c.getId() != null ? c.getId() : c.getUserId()).equals(uniqueCandId))
                        .findFirst().orElse(null);

                if (cand != null) {
                    insights.add(ComparativeInsightDto.builder()
                            .type(ComparativeInsightType.UNIQUE_DIFFERENTIATOR)
                            .dimension(ComparisonEvaluationDimension.REQUIRED_SKILLS)
                            .title("Unique Skill Differentiator: " + entry.getKey())
                            .description(String.format(Locale.ROOT, "%s is the only candidate in the cohort possessing recorded experience with '%s'.", cand.getFullName(), entry.getKey()))
                            .candidateIds(List.of(uniqueCandId))
                            .candidateNames(List.of(cand.getFullName()))
                            .evidence("Exclusive skill coverage in cohort")
                            .build());
                }
            }
        }

        // 3. Common Requirement Gaps (Missing in all candidates)
        Set<String> allReqSkills = new LinkedHashSet<>();
        for (SkillMatchResponseDto sk : skillResults.values()) {
            if (sk != null && sk.getMissingRequiredSkills() != null) {
                allReqSkills.addAll(sk.getMissingRequiredSkills());
            }
        }
        for (String reqSkill : allReqSkills) {
            List<Long> matchedCandidates = skillPossessors.getOrDefault(reqSkill, Collections.emptyList());
            if (matchedCandidates.isEmpty()) {
                insights.add(ComparativeInsightDto.builder()
                        .type(ComparativeInsightType.COMMON_GAP)
                        .dimension(ComparisonEvaluationDimension.REQUIRED_SKILLS)
                        .title("Common Requirement Gap: " + reqSkill)
                        .description(String.format(Locale.ROOT, "No candidate in the cohort has recorded evidence for required skill '%s'.", reqSkill))
                        .candidateIds(Collections.emptyList())
                        .evidence("0/" + cohortSize + " candidates satisfy required skill")
                        .build());
            }
        }

        // 4. Experience Advantage (Candidate with highest relevant experience)
        CandidateEvaluationSummaryDto maxExpSummary = summaries.stream()
                .filter(s -> s.getRelevantExperienceYears() != null && s.getRelevantExperienceYears() > 0)
                .max(Comparator.comparingDouble(CandidateEvaluationSummaryDto::getRelevantExperienceYears))
                .orElse(null);

        if (maxExpSummary != null && maxExpSummary.getRelevantExperienceYears() > 0) {
            insights.add(ComparativeInsightDto.builder()
                    .type(ComparativeInsightType.EXPERIENCE_ADVANTAGE)
                    .dimension(ComparisonEvaluationDimension.RELEVANT_EXPERIENCE)
                    .title("Experience Leader: " + maxExpSummary.getCandidateName())
                    .description(String.format(Locale.ROOT, "%s has the highest recorded relevant experience (%.1f years).",
                            maxExpSummary.getCandidateName(), maxExpSummary.getRelevantExperienceYears()))
                    .candidateIds(List.of(maxExpSummary.getCandidateId()))
                    .candidateNames(List.of(maxExpSummary.getCandidateName()))
                    .evidence(String.format(Locale.ROOT, "%.1f years vs cohort average", maxExpSummary.getRelevantExperienceYears()))
                    .build());
        }

        // 5. Data Gap Identification (Candidates with unrecorded qualification or experience)
        for (CandidateEvaluationSummaryDto s : summaries) {
            if ("QUALIFICATION_NOT_PROVIDED".equalsIgnoreCase(s.getEducationMatchStatus())
                    || "NOT_RECORDED".equalsIgnoreCase(s.getEducationMatchStatus())
                    || "INSUFFICIENT_INFORMATION".equalsIgnoreCase(s.getRelevantExperienceStatus())
                    || "INSUFFICIENT_DATA".equalsIgnoreCase(s.getRelevantExperienceStatus())) {
                insights.add(ComparativeInsightDto.builder()
                        .type(ComparativeInsightType.DATA_GAP)
                        .dimension(ComparisonEvaluationDimension.EDUCATION)
                        .title("Unrecorded Profile Data: " + s.getCandidateName())
                        .description(String.format(Locale.ROOT, "%s has missing or unverified qualification data in their public profile record.", s.getCandidateName()))
                        .candidateIds(List.of(s.getCandidateId()))
                        .candidateNames(List.of(s.getCandidateName()))
                        .evidence("Status: " + s.getEducationMatchStatus())
                        .build());
            }
        }

        // 6. Eligibility Summary
        long eligibleCount = summaries.stream().filter(s -> s.getEligibilityStatus() == EligibilityStatus.ELIGIBLE).count();
        insights.add(ComparativeInsightDto.builder()
                .type(ComparativeInsightType.ELIGIBILITY_SUMMARY)
                .dimension(ComparisonEvaluationDimension.ELIGIBILITY)
                .title("Cohort Eligibility Assessment")
                .description(String.format(Locale.ROOT, "%d of %d candidates meet all mandatory eligibility criteria for '%s'.",
                        eligibleCount, cohortSize, job.getTitle()))
                .candidateIds(summaries.stream().filter(s -> s.getEligibilityStatus() == EligibilityStatus.ELIGIBLE).map(CandidateEvaluationSummaryDto::getCandidateId).toList())
                .evidence(String.format(Locale.ROOT, "%d/%d Eligible", eligibleCount, cohortSize))
                .build());

        return insights;
    }

    private List<String> parseSkills(String skillsStr) {
        if (skillsStr == null || skillsStr.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(skillsStr.split("[,;|\\n]+"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
    }
}
