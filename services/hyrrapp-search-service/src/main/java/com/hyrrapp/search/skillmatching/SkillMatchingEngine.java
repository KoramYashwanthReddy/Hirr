package com.hyrrapp.search.skillmatching;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Deterministic Recruitment Skill Matching and Coverage Evaluation Engine (Module 66).
 * <p>
 * Evaluates relationships between candidate skills and job requirements (disaggregating required vs preferred),
 * normalizes skills, resolves canonical synonyms, validates negative-match constraints,
 * performs optional proficiency and experience comparisons, and produces explainable evidence records.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SkillMatchingEngine {

    private final SkillTaxonomyRegistry taxonomyRegistry;

    private static final Map<String, Integer> PROFICIENCY_RANKS = Map.of(
            "BEGINNER", 1,
            "BASIC", 1,
            "JUNIOR", 1,
            "INTERMEDIATE", 2,
            "MID", 2,
            "ADVANCED", 3,
            "SENIOR", 3,
            "EXPERT", 4,
            "LEAD", 4,
            "PRINCIPAL", 4
    );

    /**
     * Evaluates skill matching between job requirements and candidate qualifications.
     */
    public SkillMatchResponseDto evaluateMatch(
            Long jobId,
            Long candidateId,
            String jobTitle,
            String candidateName,
            List<JobSkillRequirementInputDto> jobRequirements,
            List<CandidateSkillInputDto> candidateSkills,
            Integer candidateOverallExpYears,
            Integer jobRequiredExpYears
    ) {
        List<JobSkillRequirementInputDto> safeJobReqs = (jobRequirements != null) ? jobRequirements : Collections.emptyList();
        List<CandidateSkillInputDto> safeCandidateSkills = (candidateSkills != null) ? candidateSkills : Collections.emptyList();

        List<SkillMatchItemDto> items = new ArrayList<>();
        List<String> matchedReqList = new ArrayList<>();
        List<String> missingReqList = new ArrayList<>();
        List<String> matchedPrefList = new ArrayList<>();
        List<String> missingPrefList = new ArrayList<>();
        Set<String> matchedCandidateSkills = new HashSet<>();

        int totalReqCount = 0;
        int matchedReqCount = 0;
        int totalPrefCount = 0;
        int matchedPrefCount = 0;

        for (JobSkillRequirementInputDto req : safeJobReqs) {
            String rawJobSkill = (req.getSkillName() != null) ? req.getSkillName().trim() : "";
            if (rawJobSkill.isBlank()) continue;

            SkillRequirementType reqType = req.getRequirementType() != null
                    ? req.getRequirementType() : SkillRequirementType.REQUIRED;

            if (reqType == SkillRequirementType.REQUIRED) {
                totalReqCount++;
            } else {
                totalPrefCount++;
            }

            Optional<String> canonicalOpt = taxonomyRegistry.resolveCanonical(rawJobSkill);
            String canonicalDisplay = canonicalOpt.orElse(rawJobSkill);

            // Attempt matching against candidate skills
            CandidateSkillInputDto bestCandidateMatch = null;
            SkillMatchMethod bestMethod = SkillMatchMethod.NONE;

            for (CandidateSkillInputDto candSkill : safeCandidateSkills) {
                String rawCandSkill = (candSkill.getSkillName() != null) ? candSkill.getSkillName().trim() : "";
                if (rawCandSkill.isBlank()) continue;

                // Check negative match rule
                if (taxonomyRegistry.isNegativeMatch(rawJobSkill, rawCandSkill)) {
                    continue;
                }

                SkillMatchMethod method = determineMatchMethod(rawJobSkill, rawCandSkill, canonicalOpt);
                if (method != SkillMatchMethod.NONE) {
                    bestCandidateMatch = candSkill;
                    bestMethod = method;
                    matchedCandidateSkills.add(candSkill.getSkillName().trim().toLowerCase(Locale.ROOT));
                    break;
                }
            }

            if (bestCandidateMatch != null) {
                // MATCHED
                if (reqType == SkillRequirementType.REQUIRED) {
                    matchedReqCount++;
                    matchedReqList.add(canonicalDisplay);
                } else {
                    matchedPrefCount++;
                    matchedPrefList.add(canonicalDisplay);
                }

                ProficiencyComparison profComp = compareProficiency(
                        bestCandidateMatch.getProficiencyLevel(),
                        req.getMinimumProficiency()
                );

                ExperienceComparison expComp = compareExperience(
                        bestCandidateMatch.getYearsOfExperience(),
                        req.getMinimumYearsExperience()
                );

                String explanation = buildMatchExplanation(
                        rawJobSkill,
                        bestCandidateMatch.getSkillName(),
                        canonicalDisplay,
                        bestMethod,
                        reqType,
                        profComp,
                        expComp
                );

                items.add(SkillMatchItemDto.builder()
                        .jobSkill(rawJobSkill)
                        .candidateSkill(bestCandidateMatch.getSkillName())
                        .canonicalSkill(canonicalDisplay)
                        .requirementType(reqType)
                        .matchStatus(SkillMatchStatus.MATCHED)
                        .matchingMethod(bestMethod)
                        .proficiencyComparison(profComp)
                        .experienceComparison(expComp)
                        .explanation(explanation)
                        .matchWeight(1.0)
                        .build());
            } else {
                // MISSING
                if (reqType == SkillRequirementType.REQUIRED) {
                    missingReqList.add(canonicalDisplay);
                } else {
                    missingPrefList.add(canonicalDisplay);
                }

                String explanation = String.format("Missing %s skill '%s' - no matching qualification or recognized synonym identified in candidate profile.",
                        reqType.name().toLowerCase(Locale.ROOT), rawJobSkill);

                items.add(SkillMatchItemDto.builder()
                        .jobSkill(rawJobSkill)
                        .canonicalSkill(canonicalDisplay)
                        .requirementType(reqType)
                        .matchStatus(SkillMatchStatus.MISSING)
                        .matchingMethod(SkillMatchMethod.NONE)
                        .proficiencyComparison(ProficiencyComparison.NOT_SPECIFIED)
                        .experienceComparison(ExperienceComparison.NOT_SPECIFIED)
                        .explanation(explanation)
                        .matchWeight(0.0)
                        .build());
            }
        }

        // Additional Candidate Skills
        List<String> additionalSkills = new ArrayList<>();
        for (CandidateSkillInputDto cand : safeCandidateSkills) {
            String raw = (cand.getSkillName() != null) ? cand.getSkillName().trim() : "";
            if (!raw.isBlank() && !matchedCandidateSkills.contains(raw.toLowerCase(Locale.ROOT))) {
                Optional<String> canon = taxonomyRegistry.resolveCanonical(raw);
                additionalSkills.add(canon.orElse(raw));
            }
        }

        // Calculate Coverage & Composite Score
        double reqCoverage = (totalReqCount > 0)
                ? (matchedReqCount * 100.0 / totalReqCount)
                : 100.0;
        double prefCoverage = (totalPrefCount > 0)
                ? (matchedPrefCount * 100.0 / totalPrefCount)
                : 100.0;

        reqCoverage = Math.round(reqCoverage * 10.0) / 10.0;
        prefCoverage = Math.round(prefCoverage * 10.0) / 10.0;

        double composite = Math.round(((reqCoverage * 0.70) + (prefCoverage * 0.30)) * 10.0) / 10.0;

        SkillCoverageMetricsDto metrics = SkillCoverageMetricsDto.builder()
                .totalRequiredSkills(totalReqCount)
                .matchedRequiredSkills(matchedReqCount)
                .missingRequiredSkills(totalReqCount - matchedReqCount)
                .requiredSkillCoverage(reqCoverage)
                .totalPreferredSkills(totalPrefCount)
                .matchedPreferredSkills(matchedPrefCount)
                .missingPreferredSkills(totalPrefCount - matchedPrefCount)
                .preferredSkillCoverage(prefCoverage)
                .compositeScore(composite)
                .build();

        String summary = String.format("Candidate matches %d of %d required skills (%.1f%%) and %d of %d preferred skills (%.1f%%). Composite alignment score: %.1f%%.",
                matchedReqCount, totalReqCount, reqCoverage,
                matchedPrefCount, totalPrefCount, prefCoverage,
                composite);

        return SkillMatchResponseDto.builder()
                .jobId(jobId)
                .candidateId(candidateId)
                .jobTitle(jobTitle != null ? jobTitle : "Job Requisition")
                .candidateName(candidateName != null ? candidateName : "Candidate Profile")
                .coverage(metrics)
                .matches(items)
                .matchedRequiredSkills(matchedReqList)
                .missingRequiredSkills(missingReqList)
                .matchedPreferredSkills(matchedPrefList)
                .missingPreferredSkills(missingPrefList)
                .candidateAdditionalSkills(additionalSkills)
                .summaryExplanation(summary)
                .build();
    }

    private SkillMatchMethod determineMatchMethod(
            String jobSkill,
            String candSkill,
            Optional<String> jobCanonicalOpt
    ) {
        if (jobSkill.equalsIgnoreCase(candSkill)) {
            return SkillMatchMethod.EXACT;
        }

        String normJob = taxonomyRegistry.normalizeString(jobSkill);
        String normCand = taxonomyRegistry.normalizeString(candSkill);

        if (normJob.equals(normCand)) {
            return SkillMatchMethod.NORMALIZED;
        }

        Optional<String> candCanonicalOpt = taxonomyRegistry.resolveCanonical(candSkill);

        if (jobCanonicalOpt.isPresent() && candCanonicalOpt.isPresent()) {
            if (jobCanonicalOpt.get().equalsIgnoreCase(candCanonicalOpt.get())) {
                return SkillMatchMethod.CONFIGURED_SYNONYM;
            }
        } else if (jobCanonicalOpt.isPresent()) {
            if (jobCanonicalOpt.get().equalsIgnoreCase(candSkill) ||
                taxonomyRegistry.normalizeString(jobCanonicalOpt.get()).equals(normCand)) {
                return SkillMatchMethod.CANONICAL;
            }
        } else if (candCanonicalOpt.isPresent()) {
            if (candCanonicalOpt.get().equalsIgnoreCase(jobSkill) ||
                taxonomyRegistry.normalizeString(candCanonicalOpt.get()).equals(normJob)) {
                return SkillMatchMethod.CANONICAL;
            }
        }

        return SkillMatchMethod.NONE;
    }

    private ProficiencyComparison compareProficiency(String candidateLevel, String requiredLevel) {
        if (requiredLevel == null || requiredLevel.isBlank()) {
            return ProficiencyComparison.NOT_SPECIFIED;
        }
        if (candidateLevel == null || candidateLevel.isBlank()) {
            return ProficiencyComparison.INSUFFICIENT_EVIDENCE;
        }

        int candRank = PROFICIENCY_RANKS.getOrDefault(candidateLevel.trim().toUpperCase(Locale.ROOT), 2);
        int reqRank = PROFICIENCY_RANKS.getOrDefault(requiredLevel.trim().toUpperCase(Locale.ROOT), 2);

        if (candRank > reqRank) {
            return ProficiencyComparison.EXCEEDS_REQUIREMENT;
        } else if (candRank == reqRank) {
            return ProficiencyComparison.MEETS_REQUIREMENT;
        } else {
            return ProficiencyComparison.BELOW_REQUIREMENT;
        }
    }

    private ExperienceComparison compareExperience(Double candidateYears, Double requiredYears) {
        if (requiredYears == null || requiredYears <= 0.0) {
            return ExperienceComparison.NOT_SPECIFIED;
        }
        if (candidateYears == null) {
            return ExperienceComparison.NOT_SPECIFIED;
        }

        if (candidateYears > requiredYears) {
            return ExperienceComparison.EXCEEDS_REQUIREMENT;
        } else if (candidateYears.equals(requiredYears) || Math.abs(candidateYears - requiredYears) < 0.1) {
            return ExperienceComparison.MEETS_REQUIREMENT;
        } else {
            return ExperienceComparison.BELOW_REQUIREMENT;
        }
    }

    private String buildMatchExplanation(
            String jobSkill,
            String candidateSkill,
            String canonicalSkill,
            SkillMatchMethod method,
            SkillRequirementType reqType,
            ProficiencyComparison profComp,
            ExperienceComparison expComp
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("Matched ").append(reqType.name().toLowerCase(Locale.ROOT)).append(" skill '").append(jobSkill).append("'");

        if (method == SkillMatchMethod.EXACT) {
            sb.append(" via exact match.");
        } else if (method == SkillMatchMethod.NORMALIZED) {
            sb.append(" via normalized match with candidate skill '").append(candidateSkill).append("'.");
        } else if (method == SkillMatchMethod.CONFIGURED_SYNONYM || method == SkillMatchMethod.CANONICAL) {
            sb.append(" via canonical synonym mapping to '").append(canonicalSkill).append("' from candidate skill '").append(candidateSkill).append("'.");
        } else {
            sb.append(".");
        }

        if (profComp == ProficiencyComparison.MEETS_REQUIREMENT) {
            sb.append(" Proficiency level meets job requirement.");
        } else if (profComp == ProficiencyComparison.EXCEEDS_REQUIREMENT) {
            sb.append(" Proficiency level exceeds job requirement.");
        } else if (profComp == ProficiencyComparison.BELOW_REQUIREMENT) {
            sb.append(" Proficiency level is below requested minimum.");
        }

        if (expComp == ExperienceComparison.MEETS_REQUIREMENT) {
            sb.append(" Experience meets requirement.");
        } else if (expComp == ExperienceComparison.EXCEEDS_REQUIREMENT) {
            sb.append(" Experience exceeds requirement.");
        } else if (expComp == ExperienceComparison.BELOW_REQUIREMENT) {
            sb.append(" Experience is below expectation.");
        }

        return sb.toString();
    }
}
