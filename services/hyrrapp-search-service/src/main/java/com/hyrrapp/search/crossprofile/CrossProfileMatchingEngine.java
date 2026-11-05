package com.hyrrapp.search.crossprofile;

import com.hyrrapp.search.skillmatching.JobSkillRequirementInputDto;
import com.hyrrapp.search.skillmatching.SkillRequirementType;
import com.hyrrapp.search.skillmatching.SkillTaxonomyRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Pure, stateless, deterministic calculation engine for Cross-Profile Skill and Competency Matching (Module 69).
 * <p>
 * Evaluates skill overlap, distinct candidate strengths, complementary capabilities,
 * and competency coverage across multiple profiles without using AI or external services.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CrossProfileMatchingEngine {

    private final SkillTaxonomyRegistry skillTaxonomyRegistry;
    private final CompetencyTaxonomyRegistry competencyRegistry;

    /**
     * Executes cross-profile comparison across 2 to 10 candidate profiles.
     */
    public CrossProfileComparisonResponseDto compareProfiles(
            List<ProfileSkillSummaryDto> rawCandidates,
            List<String> targetCompetencyIds
    ) {
        if (rawCandidates == null || rawCandidates.size() < 2) {
            throw new IllegalArgumentException("Cross-profile comparison requires at least 2 candidate profiles.");
        }

        int k = rawCandidates.size();
        List<ProfileSkillSummaryDto> processedCandidates = new ArrayList<>();
        Map<Long, Set<String>> candidateToCanonicalSkills = new LinkedHashMap<>();

        // 1. Normalize and resolve canonical skills for each candidate
        for (ProfileSkillSummaryDto c : rawCandidates) {
            Long cId = c.getCandidateId();
            Set<String> canonSet = new LinkedHashSet<>();
            List<String> rawSkills = c.getRawSkills() != null ? c.getRawSkills() : Collections.emptyList();

            for (String raw : rawSkills) {
                if (raw != null && !raw.isBlank()) {
                    String canonical = skillTaxonomyRegistry.resolveCanonical(raw)
                            .orElse(raw.trim());
                    canonSet.add(canonical);
                }
            }

            // Identify competencies satisfied by candidate
            Set<String> satisfiedComps = new LinkedHashSet<>();
            for (String canon : canonSet) {
                List<CompetencyDefinitionDto> comps = competencyRegistry.getCompetenciesForSkill(canon);
                for (CompetencyDefinitionDto comp : comps) {
                    satisfiedComps.add(comp.getName());
                }
            }

            ProfileSkillSummaryDto processed = ProfileSkillSummaryDto.builder()
                    .candidateId(cId)
                    .candidateName(c.getCandidateName() != null ? c.getCandidateName() : "Candidate " + cId)
                    .headline(c.getHeadline())
                    .experienceYears(c.getExperienceYears())
                    .currentCompany(c.getCurrentCompany())
                    .rawSkills(new ArrayList<>(rawSkills))
                    .canonicalSkills(new ArrayList<>(canonSet))
                    .satisfiedCompetencies(new ArrayList<>(satisfiedComps))
                    .build();

            processedCandidates.add(processed);
            candidateToCanonicalSkills.put(cId, canonSet);
        }

        // 2. Aggregate all distinct canonical skills
        Set<String> allDistinctSkills = new LinkedHashSet<>();
        for (Set<String> set : candidateToCanonicalSkills.values()) {
            allDistinctSkills.addAll(set);
        }

        List<String> sharedAll = new ArrayList<>();
        List<String> sharedSubset = new ArrayList<>();
        Map<Long, List<String>> uniqueByCandidate = new LinkedHashMap<>();
        for (ProfileSkillSummaryDto c : processedCandidates) {
            uniqueByCandidate.put(c.getCandidateId(), new ArrayList<>());
        }

        List<SkillComparisonItemDto> matrix = new ArrayList<>();
        List<SkillComparisonItemDto> complementaryList = new ArrayList<>();

        // 3. Classify each skill: Shared (all), Shared (subset), or Unique
        for (String skill : allDistinctSkills) {
            List<Long> possessing = new ArrayList<>();
            List<Long> missing = new ArrayList<>();
            Map<Long, String> rawNames = new HashMap<>();

            for (ProfileSkillSummaryDto c : processedCandidates) {
                Long cId = c.getCandidateId();
                if (candidateToCanonicalSkills.get(cId).contains(skill)) {
                    possessing.add(cId);
                    // find original raw name if available
                    String orig = findOriginalName(skill, c.getRawSkills());
                    rawNames.put(cId, orig);
                } else {
                    missing.add(cId);
                }
            }

            CrossProfileComparisonStatus status;
            CompetencyMatchType matchType = determineMatchType(skill, rawNames);

            List<CompetencyDefinitionDto> compDefs = competencyRegistry.getCompetenciesForSkill(skill);
            List<String> compNames = compDefs.stream().map(CompetencyDefinitionDto::getName).toList();
            String category = compDefs.isEmpty() ? "Uncategorized" : compDefs.get(0).getCategory();

            String explanation;
            if (possessing.size() == k) {
                status = CrossProfileComparisonStatus.SHARED;
                sharedAll.add(skill);
                explanation = "Shared by all " + k + " compared profiles.";
            } else if (possessing.size() >= 2) {
                status = CrossProfileComparisonStatus.SHARED;
                sharedSubset.add(skill);
                explanation = "Shared by " + possessing.size() + " of " + k + " profiles (" + getCandidateNames(possessing, processedCandidates) + ").";
            } else {
                status = CrossProfileComparisonStatus.UNIQUE;
                Long soleOwner = possessing.get(0);
                uniqueByCandidate.get(soleOwner).add(skill);
                String ownerName = getCandidateName(soleOwner, processedCandidates);
                explanation = "Unique to " + ownerName + " within this cohort.";

                // Check if this unique skill provides complementary competency
                if (!compDefs.isEmpty()) {
                    boolean isComp = false;
                    for (Long otherId : missing) {
                        Set<String> otherSkills = candidateToCanonicalSkills.get(otherId);
                        for (String otherSkill : otherSkills) {
                            if (competencyRegistry.areSkillsComplementary(skill, otherSkill)) {
                                isComp = true;
                                break;
                            }
                        }
                        if (isComp) break;
                    }
                    if (isComp) {
                        SkillComparisonItemDto compItem = SkillComparisonItemDto.builder()
                                .canonicalSkillName(skill)
                                .category(category)
                                .status(CrossProfileComparisonStatus.COMPLEMENTARY)
                                .matchType(CompetencyMatchType.EXPLICIT_COMPETENCY_MAPPING)
                                .candidatesPossessing(possessing)
                                .candidatesMissing(missing)
                                .originalNamesByCandidate(rawNames)
                                .mappedCompetencies(compNames)
                                .explanation(ownerName + " provides complementary capability in " + compNames.get(0) + ".")
                                .build();
                        complementaryList.add(compItem);
                    }
                }
            }

            SkillComparisonItemDto item = SkillComparisonItemDto.builder()
                    .canonicalSkillName(skill)
                    .category(category)
                    .status(status)
                    .matchType(matchType)
                    .candidatesPossessing(possessing)
                    .candidatesMissing(missing)
                    .originalNamesByCandidate(rawNames)
                    .mappedCompetencies(compNames)
                    .explanation(explanation)
                    .build();

            matrix.add(item);
        }

        // Populate unique skills on processed candidate summaries
        for (ProfileSkillSummaryDto c : processedCandidates) {
            c.setUniqueSkills(uniqueByCandidate.getOrDefault(c.getCandidateId(), Collections.emptyList()));
        }

        // 4. Competency Coverage Evaluation
        List<CompetencyDefinitionDto> targetDefs;
        if (targetCompetencyIds != null && !targetCompetencyIds.isEmpty()) {
            targetDefs = targetCompetencyIds.stream()
                    .map(competencyRegistry::getCompetency)
                    .filter(Optional::isPresent)
                    .map(Optional::get)
                    .toList();
        } else {
            targetDefs = competencyRegistry.getAllCompetencies();
        }

        List<CompetencyCoverageDto> coverageList = new ArrayList<>();
        int satisfiedCount = 0;

        for (CompetencyDefinitionDto def : targetDefs) {
            List<Long> coveringCandidates = new ArrayList<>();
            List<String> contributing = new ArrayList<>();
            List<String> missing = new ArrayList<>();

            for (String mappedSkill : def.getMappedCanonicalSkills()) {
                if (allDistinctSkills.contains(mappedSkill)) {
                    contributing.add(mappedSkill);
                } else {
                    missing.add(mappedSkill);
                }
            }

            for (ProfileSkillSummaryDto c : processedCandidates) {
                Set<String> cSkills = candidateToCanonicalSkills.get(c.getCandidateId());
                long matchedInComp = def.getMappedCanonicalSkills().stream()
                        .filter(cSkills::contains)
                        .count();
                if (matchedInComp >= def.getMinimumSkillsRequired()) {
                    coveringCandidates.add(c.getCandidateId());
                }
            }

            boolean satisfied = !coveringCandidates.isEmpty();
            if (satisfied) satisfiedCount++;

            coverageList.add(CompetencyCoverageDto.builder()
                    .competencyId(def.getCompetencyId())
                    .competencyName(def.getName())
                    .category(def.getCategory())
                    .satisfied(satisfied)
                    .candidatesCovering(coveringCandidates)
                    .contributingSkills(contributing)
                    .missingSkills(missing)
                    .build());
        }

        // 5. Calculate Metrics
        int totalDistinct = allDistinctSkills.size();
        int sharedCount = sharedAll.size() + sharedSubset.size();
        double sharedCoveragePct = (totalDistinct > 0)
                ? Math.round(((double) sharedCount / totalDistinct) * 1000.0) / 10.0
                : 0.0;

        double compCoveragePct = (!targetDefs.isEmpty())
                ? Math.round(((double) satisfiedCount / targetDefs.size()) * 1000.0) / 10.0
                : 0.0;

        // 6. Generate deterministic summary
        String summary = generateComparisonSummary(
                k,
                sharedAll,
                sharedSubset,
                uniqueByCandidate,
                complementaryList,
                sharedCoveragePct,
                compCoveragePct
        );

        return CrossProfileComparisonResponseDto.builder()
                .candidateCount(k)
                .candidates(processedCandidates)
                .sharedAllSkills(sharedAll)
                .sharedSubsetSkills(sharedSubset)
                .uniqueSkillsByCandidate(uniqueByCandidate)
                .complementarySkills(complementaryList)
                .competencyCoverage(coverageList)
                .skillComparisonMatrix(matrix)
                .sharedSkillCoveragePercent(sharedCoveragePct)
                .competencyCoveragePercent(compCoveragePct)
                .comparisonSummary(summary)
                .build();
    }

    /**
     * Compares multiple candidate profiles against a specific job requisition's requirements.
     */
    public CandidateJobComparisonResponseDto compareAgainstJob(
            Long jobId,
            String jobTitle,
            String companyName,
            List<JobSkillRequirementInputDto> jobRequirements,
            List<ProfileSkillSummaryDto> candidates
    ) {
        if (candidates == null || candidates.size() < 2) {
            throw new IllegalArgumentException("Job requirement comparison requires at least 2 candidate profiles.");
        }

        List<String> requiredSkills = new ArrayList<>();
        List<String> preferredSkills = new ArrayList<>();

        if (jobRequirements != null) {
            for (JobSkillRequirementInputDto req : jobRequirements) {
                String canon = skillTaxonomyRegistry.resolveCanonical(req.getSkillName())
                        .orElse(req.getSkillName().trim());
                if (req.getRequirementType() == SkillRequirementType.REQUIRED) {
                    requiredSkills.add(canon);
                } else {
                    preferredSkills.add(canon);
                }
            }
        }

        // Normalize candidate skills
        Map<Long, Set<String>> candidateSkillMap = new LinkedHashMap<>();
        for (ProfileSkillSummaryDto c : candidates) {
            Set<String> canonSet = new LinkedHashSet<>();
            if (c.getRawSkills() != null) {
                for (String raw : c.getRawSkills()) {
                    if (raw != null && !raw.isBlank()) {
                        canonSet.add(skillTaxonomyRegistry.resolveCanonical(raw).orElse(raw.trim()));
                    }
                }
            }
            c.setCanonicalSkills(new ArrayList<>(canonSet));
            candidateSkillMap.put(c.getCandidateId(), canonSet);
        }

        List<String> sharedJobSkills = new ArrayList<>();
        Map<Long, List<String>> candidateStrengths = new LinkedHashMap<>();
        for (ProfileSkillSummaryDto c : candidates) {
            candidateStrengths.put(c.getCandidateId(), new ArrayList<>());
        }
        List<String> commonGaps = new ArrayList<>();
        List<SkillComparisonItemDto> matrix = new ArrayList<>();

        // Evaluate all job skills (Required first, then Preferred)
        List<String> allJobSkills = new ArrayList<>(requiredSkills);
        allJobSkills.addAll(preferredSkills);

        for (String skill : allJobSkills) {
            boolean isReq = requiredSkills.contains(skill);
            List<Long> possessing = new ArrayList<>();
            List<Long> missing = new ArrayList<>();

            for (ProfileSkillSummaryDto c : candidates) {
                Long cId = c.getCandidateId();
                if (candidateSkillMap.get(cId).contains(skill)) {
                    possessing.add(cId);
                } else {
                    missing.add(cId);
                }
            }

            CrossProfileComparisonStatus status;
            String explanation;
            if (possessing.size() == candidates.size()) {
                status = CrossProfileComparisonStatus.SHARED;
                sharedJobSkills.add(skill);
                explanation = "Satisfied by all " + candidates.size() + " compared candidates.";
            } else if (possessing.size() == 1) {
                status = CrossProfileComparisonStatus.UNIQUE;
                Long sole = possessing.get(0);
                candidateStrengths.get(sole).add(skill);
                explanation = "Exclusive strength for " + getCandidateName(sole, candidates) + "; missing from other candidates.";
            } else if (possessing.isEmpty()) {
                status = CrossProfileComparisonStatus.MISSING;
                commonGaps.add(skill);
                explanation = "Common requirement gap: Not evidenced in any of the compared profiles.";
            } else {
                status = CrossProfileComparisonStatus.SHARED;
                explanation = "Partially satisfied across cohort: Present in " + possessing.size() + " candidates.";
            }

            matrix.add(SkillComparisonItemDto.builder()
                    .canonicalSkillName(skill)
                    .category(isReq ? "Required Job Skill" : "Preferred Job Skill")
                    .status(status)
                    .matchType(CompetencyMatchType.CANONICAL)
                    .candidatesPossessing(possessing)
                    .candidatesMissing(missing)
                    .explanation(explanation)
                    .build());
        }

        // Build deterministic summary
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("Comparison of %d candidates against %s (%s). ", candidates.size(), jobTitle, companyName));
        sb.append(String.format("%d required skills shared by all candidates: %s. ",
                sharedJobSkills.size(),
                sharedJobSkills.isEmpty() ? "None" : String.join(", ", sharedJobSkills)));
        if (!commonGaps.isEmpty()) {
            sb.append(String.format("Critical gaps missing across all profiles: %s. ", String.join(", ", commonGaps)));
        }

        return CandidateJobComparisonResponseDto.builder()
                .jobId(jobId)
                .jobTitle(jobTitle)
                .companyName(companyName)
                .requiredSkills(requiredSkills)
                .preferredSkills(preferredSkills)
                .candidates(candidates)
                .sharedJobSkills(sharedJobSkills)
                .candidateStrengths(candidateStrengths)
                .commonGaps(commonGaps)
                .requirementComparisonMatrix(matrix)
                .comparisonSummary(sb.toString().trim())
                .build();
    }

    private CompetencyMatchType determineMatchType(String canonicalSkill, Map<Long, String> rawNames) {
        for (String raw : rawNames.values()) {
            if (raw == null) continue;
            if (raw.equalsIgnoreCase(canonicalSkill)) {
                return CompetencyMatchType.CANONICAL;
            }
            if (skillTaxonomyRegistry.resolveCanonical(raw).isPresent()) {
                return CompetencyMatchType.CONFIGURED_SYNONYM;
            }
        }
        return CompetencyMatchType.NORMALIZED;
    }

    private String findOriginalName(String canonical, List<String> rawSkills) {
        if (rawSkills == null) return canonical;
        for (String raw : rawSkills) {
            if (raw == null) continue;
            Optional<String> canonOpt = skillTaxonomyRegistry.resolveCanonical(raw);
            if (canonOpt.isPresent() && canonOpt.get().equalsIgnoreCase(canonical)) {
                return raw;
            }
            if (raw.trim().equalsIgnoreCase(canonical)) {
                return raw;
            }
        }
        return canonical;
    }

    private String getCandidateName(Long id, List<ProfileSkillSummaryDto> candidates) {
        for (ProfileSkillSummaryDto c : candidates) {
            if (c.getCandidateId().equals(id)) return c.getCandidateName();
        }
        return "Candidate " + id;
    }

    private String getCandidateNames(List<Long> ids, List<ProfileSkillSummaryDto> candidates) {
        return ids.stream()
                .map(id -> getCandidateName(id, candidates))
                .collect(Collectors.joining(", "));
    }

    private String generateComparisonSummary(
            int k,
            List<String> sharedAll,
            List<String> sharedSubset,
            Map<Long, List<String>> uniqueByCandidate,
            List<SkillComparisonItemDto> complementary,
            double sharedCoveragePct,
            double compCoveragePct
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("Evaluated %d candidate profiles. ", k));
        sb.append(String.format("Cohort shares %d core skill(s) across all profiles (%s), ",
                sharedAll.size(),
                sharedAll.isEmpty() ? "None" : String.join(", ", sharedAll)));
        sb.append(String.format("with %.1f%% overall skill commonality. ", sharedCoveragePct));

        if (!complementary.isEmpty()) {
            sb.append(String.format("Identified %d complementary competency capability(ies) across profiles. ", complementary.size()));
        }

        sb.append(String.format("Cohort achieves %.1f%% competency coverage across standard functional domains.", compCoveragePct));
        return sb.toString().trim();
    }
}

