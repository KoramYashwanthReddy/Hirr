package com.hyrrapp.modules.recommendation.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.recommendation.dto.DeterministicRelevanceScoreDto;
import com.hyrrapp.modules.recommendation.service.DeterministicRelevanceScoringEngine;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.UserExperience;
import com.hyrrapp.modules.user.entity.UserJobPreference;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserSkill;
import com.hyrrapp.modules.user.repository.UserExperienceRepository;
import com.hyrrapp.modules.user.repository.UserJobPreferenceRepository;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import com.hyrrapp.modules.user.repository.UserSkillRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Production implementation of DeterministicRelevanceScoringEngine (Module 31).
 * Strictly non-AI, explainable, and reproducible scoring policy v1.0.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DeterministicRelevanceScoringEngineImpl implements DeterministicRelevanceScoringEngine {

    public static final String SCORING_POLICY_VERSION = "v1.0-deterministic";

    private final JobPostingRepository jobPostingRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserSkillRepository userSkillRepository;
    private final UserExperienceRepository userExperienceRepository;
    private final UserJobPreferenceRepository userJobPreferenceRepository;

    private static final Pattern DELIMITER_PATTERN = Pattern.compile("[,;|•\n]+");

    // Canonical, version-controlled synonym dictionary
    private static final Map<String, Set<String>> SYNONYMS = new HashMap<>();

    static {
        registerSynonyms("java", "core java", "java se", "java ee", "java 21", "java 17", "java 11", "java 8");
        registerSynonyms("spring boot", "springboot", "spring-boot", "spring framework", "spring");
        registerSynonyms("react", "reactjs", "react.js", "react js");
        registerSynonyms("angular", "angularjs", "angular.js", "angular 2+");
        registerSynonyms("vue", "vuejs", "vue.js", "vue 3");
        registerSynonyms("node.js", "nodejs", "node js", "node");
        registerSynonyms("postgresql", "postgres", "psql", "postgre sql");
        registerSynonyms("kubernetes", "k8s");
        registerSynonyms("docker", "containerization", "containers");
        registerSynonyms("aws", "amazon web services", "amazon cloud");
        registerSynonyms("gcp", "google cloud platform", "google cloud");
        registerSynonyms("azure", "microsoft azure");
        registerSynonyms("typescript", "ts");
        registerSynonyms("javascript", "js", "ecmascript");
        registerSynonyms("rest api", "rest", "restful", "restful api", "web api");
        registerSynonyms("python", "python3", "python 3");
        registerSynonyms("ci/cd", "cicd", "ci-cd", "continuous integration", "continuous deployment");
        registerSynonyms("sql", "structured query language", "relational database", "rdbms");
        registerSynonyms("microservices", "microservice architecture", "distributed systems");
        registerSynonyms("kafka", "apache kafka");
        registerSynonyms("redis", "redis cache");
        registerSynonyms("mongodb", "mongo", "nosql");
    }

    private static void registerSynonyms(String canonical, String... aliases) {
        Set<String> set = new HashSet<>();
        set.add(canonical.toLowerCase(Locale.ROOT));
        for (String a : aliases) {
            set.add(a.toLowerCase(Locale.ROOT));
        }
        for (String item : set) {
            SYNONYMS.put(item, set);
        }
    }

    @Override
    public DeterministicRelevanceScoreDto calculateScore(
            List<String> candidateSkills,
            Double candidateExpYears,
            String candidateLocation,
            String candidateWorkMode,
            String candidateEmpType,
            List<String> requiredSkills,
            List<String> preferredSkills,
            Double minExpYears,
            String jobLocation,
            String jobWorkMode,
            String jobEmpType
    ) {
        List<String> explanations = new ArrayList<>();

        // 1. Required Skills Alignment (Weight: 40 points)
        List<String> normCandidateSkills = (candidateSkills != null)
                ? candidateSkills.stream().filter(StringUtils::hasText).map(this::normalizeSkill).collect(Collectors.toList())
                : Collections.emptyList();

        List<String> normRequiredSkills = (requiredSkills != null)
                ? requiredSkills.stream().filter(StringUtils::hasText).map(this::normalizeSkill).collect(Collectors.toList())
                : Collections.emptyList();

        List<String> matchedReq = new ArrayList<>();
        List<String> missingReq = new ArrayList<>();

        for (String req : normRequiredSkills) {
            if (hasSkillMatch(normCandidateSkills, req)) {
                matchedReq.add(req);
            } else {
                missingReq.add(req);
            }
        }

        double reqScore;
        if (normRequiredSkills.isEmpty()) {
            reqScore = 40.0;
            explanations.add("Required Skills: No mandatory skills specified on job requisition (Full 40.0 pts awarded).");
        } else {
            double ratio = (double) matchedReq.size() / normRequiredSkills.size();
            reqScore = round(ratio * 40.0);
            explanations.add(String.format("Required Skills: %d of %d matched (%.1f / 40.0 pts). Matched: %s; Missing: %s",
                    matchedReq.size(), normRequiredSkills.size(), reqScore,
                    matchedReq.isEmpty() ? "None" : matchedReq,
                    missingReq.isEmpty() ? "None" : missingReq));
        }

        // 2. Preferred Skills Alignment (Weight: 20 points)
        List<String> normPreferredSkills = (preferredSkills != null)
                ? preferredSkills.stream().filter(StringUtils::hasText).map(this::normalizeSkill).collect(Collectors.toList())
                : Collections.emptyList();

        List<String> matchedPref = new ArrayList<>();
        List<String> missingPref = new ArrayList<>();

        for (String pref : normPreferredSkills) {
            if (hasSkillMatch(normCandidateSkills, pref)) {
                matchedPref.add(pref);
            } else {
                missingPref.add(pref);
            }
        }

        double prefScore;
        if (normPreferredSkills.isEmpty()) {
            prefScore = 20.0;
            explanations.add("Preferred Skills: No preferred skills specified (Full 20.0 pts awarded).");
        } else {
            double ratio = (double) matchedPref.size() / normPreferredSkills.size();
            prefScore = round(ratio * 20.0);
            explanations.add(String.format("Preferred Skills: %d of %d matched (%.1f / 20.0 pts). Matched: %s",
                    matchedPref.size(), normPreferredSkills.size(), prefScore,
                    matchedPref.isEmpty() ? "None" : matchedPref));
        }

        // 3. Experience Compatibility (Weight: 20 points)
        double candExp = (candidateExpYears != null && candidateExpYears >= 0) ? candidateExpYears : 0.0;
        double reqExp = (minExpYears != null && minExpYears >= 0) ? minExpYears : 0.0;
        double expDelta = round(candExp - reqExp);

        double expScore;
        if (reqExp <= 0.0) {
            expScore = 20.0;
            explanations.add(String.format("Experience: Entry-level / No minimum years required (Candidate: %.1f yrs -> 20.0 / 20.0 pts).", candExp));
        } else if (candExp >= reqExp) {
            expScore = 20.0;
            explanations.add(String.format("Experience: Candidate meets/exceeds requirement (Candidate: %.1f yrs, Required: %.1f yrs -> 20.0 / 20.0 pts).", candExp, reqExp));
        } else {
            double expRatio = candExp / reqExp;
            expScore = round(expRatio * 20.0);
            explanations.add(String.format("Experience: Below minimum requirement (Candidate: %.1f yrs, Required: %.1f yrs -> %.1f / 20.0 pts).", candExp, reqExp, expScore));
        }

        // 4. Location & Work-Mode Compatibility (Weight: 10 points)
        // 5 pts for work mode, 5 pts for location (or full 10 if remote)
        double locWorkModeScore = 0.0;
        boolean workModeMatch = false;
        boolean locationMatch = false;

        String candWm = normalizeCategory(candidateWorkMode);
        String jobWm = normalizeCategory(jobWorkMode);

        if ("REMOTE".equalsIgnoreCase(jobWm) || "ANY".equalsIgnoreCase(candWm) || (StringUtils.hasText(candWm) && candWm.equalsIgnoreCase(jobWm))) {
            workModeMatch = true;
            locWorkModeScore += 5.0;
        }

        String candLoc = normalizeCategory(candidateLocation);
        String jobLoc = normalizeCategory(jobLocation);

        if ("REMOTE".equalsIgnoreCase(jobWm)) {
            locationMatch = true;
            locWorkModeScore += 5.0;
            explanations.add("Location & Work-Mode: Fully Remote opportunity (Full 10.0 / 10.0 pts).");
        } else {
            if (StringUtils.hasText(candLoc) && StringUtils.hasText(jobLoc) &&
                    (candLoc.contains(jobLoc) || jobLoc.contains(candLoc))) {
                locationMatch = true;
                locWorkModeScore += 5.0;
            }
            explanations.add(String.format("Location & Work-Mode: Work-mode match: %s; Geographic match: %s (%.1f / 10.0 pts).",
                    workModeMatch, locationMatch, locWorkModeScore));
        }

        // 5. Employment-Type Preference (Weight: 10 points)
        double empTypeScore = 0.0;
        boolean empTypeMatch = false;
        String candEmp = normalizeCategory(candidateEmpType);
        String jobEmp = normalizeCategory(jobEmpType);

        if (!StringUtils.hasText(jobEmp) || !StringUtils.hasText(candEmp) || candEmp.equalsIgnoreCase(jobEmp) || "ANY".equalsIgnoreCase(candEmp)) {
            empTypeMatch = true;
            empTypeScore = 10.0;
            explanations.add(String.format("Employment Type: Matched (%s) (10.0 / 10.0 pts).", jobEmp != null ? jobEmp : "Any"));
        } else {
            explanations.add(String.format("Employment Type: Mismatch (Candidate: %s, Job: %s -> 0.0 / 10.0 pts).", candEmp, jobEmp));
        }

        // Total Bounded Score [0.0 - 100.0]
        double totalScore = round(Math.min(100.0, Math.max(0.0, reqScore + prefScore + expScore + locWorkModeScore + empTypeScore)));

        // Eligibility check
        boolean eligible = missingReq.size() <= Math.max(1, normRequiredSkills.size() / 2);

        return DeterministicRelevanceScoreDto.builder()
                .totalScore(totalScore)
                .requiredSkillsScore(reqScore)
                .preferredSkillsScore(prefScore)
                .experienceScore(expScore)
                .locationWorkModeScore(locWorkModeScore)
                .employmentTypeScore(empTypeScore)
                .scoringPolicyVersion(SCORING_POLICY_VERSION)
                .matchedRequiredSkills(matchedReq)
                .missingRequiredSkills(missingReq)
                .matchedPreferredSkills(matchedPref)
                .missingPreferredSkills(missingPref)
                .candidateExperienceYears(candExp)
                .requiredExperienceYears(reqExp)
                .experienceDeltaYears(expDelta)
                .workModeMatched(workModeMatch)
                .locationMatched(locationMatch)
                .employmentTypeMatched(empTypeMatch)
                .eligible(eligible)
                .explanations(explanations)
                .calculatedAt(Instant.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public DeterministicRelevanceScoreDto evaluateCandidateForJob(Long candidateId, Long jobId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("JobPosting", "id", jobId));

        // Fetch candidate profile, skills, experience, and preferences
        Optional<UserProfile> profileOpt = userProfileRepository.findByUserId(candidateId);
        List<UserSkill> skills = userSkillRepository.findByUserId(candidateId);
        List<UserExperience> experiences = userExperienceRepository.findByUserIdOrderByStartYearDesc(candidateId);
        Optional<UserJobPreference> prefOpt = userJobPreferenceRepository.findByUserId(candidateId);

        List<String> candSkillNames = skills.stream()
                .map(s -> s.getSkill() != null ? s.getSkill().getName() : null)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        double candExp = calculateExperienceYears(experiences);

        String candLoc = profileOpt.map(p -> (StringUtils.hasText(p.getCity()) ? p.getCity() + ", " : "") + (p.getCountry() != null ? p.getCountry() : "")).orElse(null);
        String candWm = prefOpt.filter(p -> p.getWorkModes() != null && !p.getWorkModes().isEmpty())
                .map(p -> p.getWorkModes().iterator().next()).orElse(null);
        String candEmp = prefOpt.filter(p -> p.getEmploymentTypes() != null && !p.getEmploymentTypes().isEmpty())
                .map(p -> p.getEmploymentTypes().iterator().next()).orElse(null);

        List<String> reqSkills = parseSkillsList(StringUtils.hasText(job.getRequiredSkills()) ? job.getRequiredSkills() : job.getSkills());
        List<String> prefSkills = parseSkillsList(job.getPreferredSkills());
        Double minExp = job.getMinExperienceYears() != null ? job.getMinExperienceYears().doubleValue() : 0.0;

        return calculateScore(
                candSkillNames,
                candExp,
                candLoc,
                candWm,
                candEmp,
                reqSkills,
                prefSkills,
                minExp,
                job.getLocation(),
                job.getWorkMode(),
                job.getEmploymentType()
        );
    }

    @Override
    public String normalizeSkill(String rawSkill) {
        if (!StringUtils.hasText(rawSkill)) {
            return "";
        }
        return rawSkill.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    @Override
    public boolean areSkillsEquivalent(String skillA, String skillB) {
        if (!StringUtils.hasText(skillA) || !StringUtils.hasText(skillB)) {
            return false;
        }
        String normA = normalizeSkill(skillA);
        String normB = normalizeSkill(skillB);
        if (normA.equals(normB)) {
            return true;
        }
        Set<String> synonymsA = SYNONYMS.get(normA);
        return synonymsA != null && synonymsA.contains(normB);
    }

    private boolean hasSkillMatch(List<String> candidateSkills, String targetSkill) {
        for (String cand : candidateSkills) {
            if (areSkillsEquivalent(cand, targetSkill)) {
                return true;
            }
        }
        return false;
    }

    private List<String> parseSkillsList(String rawSkills) {
        if (!StringUtils.hasText(rawSkills)) {
            return Collections.emptyList();
        }
        return Arrays.stream(DELIMITER_PATTERN.split(rawSkills))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .collect(Collectors.toList());
    }

    private double calculateExperienceYears(List<UserExperience> experiences) {
        if (experiences == null || experiences.isEmpty()) {
            return 0.0;
        }
        int totalMonths = 0;
        int currentYear = LocalDate.now().getYear();
        for (UserExperience exp : experiences) {
            int startYear = exp.getStartYear() != null ? exp.getStartYear() : currentYear;
            int startMonth = parseMonth(exp.getStartMonth(), 1);
            boolean isCurrent = Boolean.TRUE.equals(exp.getCurrentlyWorking());
            int endYear = isCurrent || exp.getEndYear() == null ? currentYear : exp.getEndYear();
            int endMonth = isCurrent ? LocalDate.now().getMonthValue() : parseMonth(exp.getEndMonth(), 12);
            int months = Math.max(0, (endYear - startYear) * 12 + (endMonth - startMonth));
            totalMonths += months;
        }
        return round(totalMonths / 12.0);
    }

    private int parseMonth(String monthStr, int fallback) {
        if (!StringUtils.hasText(monthStr)) return fallback;
        try {
            return Integer.parseInt(monthStr.trim());
        } catch (NumberFormatException e) {
            String m = monthStr.trim().toLowerCase(Locale.ROOT);
            if (m.startsWith("jan")) return 1;
            if (m.startsWith("feb")) return 2;
            if (m.startsWith("mar")) return 3;
            if (m.startsWith("apr")) return 4;
            if (m.startsWith("may")) return 5;
            if (m.startsWith("jun")) return 6;
            if (m.startsWith("jul")) return 7;
            if (m.startsWith("aug")) return 8;
            if (m.startsWith("sep")) return 9;
            if (m.startsWith("oct")) return 10;
            if (m.startsWith("nov")) return 11;
            if (m.startsWith("dec")) return 12;
            return fallback;
        }
    }

    private String normalizeCategory(String val) {
        if (!StringUtils.hasText(val)) return "";
        return val.trim().toUpperCase(Locale.ROOT);
    }

    private double round(double val) {
        return BigDecimal.valueOf(val).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }
}

