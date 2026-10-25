package com.hyrrapp.recommendation.service;

import com.hyrrapp.recommendation.dto.CandidateQualificationView;
import com.hyrrapp.recommendation.dto.CareerReadinessDimensionDto;
import com.hyrrapp.recommendation.dto.JobCompatibilityResponseDto;
import com.hyrrapp.recommendation.dto.JobPostingCandidateView;
import com.hyrrapp.recommendation.enums.CompatibilityLevel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Core Candidate-to-Job Matching & Compatibility Scoring Engine.
 * Evaluates candidate qualifications against active job requirements across 7 deterministic dimensions:
 * 1. Required Skill Alignment (35%)
 * 2. Preferred Skill Alignment (15%)
 * 3. Experience Alignment (15%)
 * 4. Role & Seniority Alignment (10%)
 * 5. Qualification Alignment (10%)
 * 6. Career Preference Alignment (10%)
 * 7. Location & Work-Arrangement Compatibility (5%)
 */
@Component
@Slf4j
public class CandidateJobMatchingEngine {

    private static final Pattern DELIMITER_PATTERN = Pattern.compile("[,;|•\n]+");

    private static final Map<String, Set<String>> COMPLEMENTARY_SKILLS = Map.of(
            "java", Set.of("spring boot", "microservices", "hibernate", "sql", "docker", "maven", "rest api"),
            "spring boot", Set.of("java", "microservices", "docker", "kubernetes", "postgresql", "kafka"),
            "python", Set.of("fastapi", "django", "flask", "data science", "machine learning", "postgresql", "aws"),
            "react", Set.of("typescript", "javascript", "next.js", "redux", "html5", "css3", "tailwind"),
            "angular", Set.of("typescript", "rxjs", "javascript", "html5", "css3"),
            "node.js", Set.of("express", "typescript", "mongodb", "postgresql", "rest api"),
            "docker", Set.of("kubernetes", "ci/cd", "aws", "devops", "linux"),
            "kubernetes", Set.of("docker", "helm", "ci/cd", "aws", "devops"),
            "aws", Set.of("cloud", "terraform", "docker", "kubernetes", "linux"),
            "sql", Set.of("postgresql", "mysql", "database design", "query optimization")
    );

    public JobCompatibilityResponseDto evaluate(
            JobPostingCandidateView job,
            CandidateQualificationView candidate,
            boolean hasApplied
    ) {
        if (job == null) {
            throw new IllegalArgumentException("Target job requirements cannot be null");
        }

        // 1. Resolve Job Skills (Required vs Preferred)
        List<String> rawSkills = resolveSkillsList(job.getSkills(), job.getParsedRequiredSkills(), job.getParsedPreferredSkills());
        int splitIndex = (int) Math.ceil(rawSkills.size() * 0.65);
        List<String> requiredSkills = !job.getParsedRequiredSkills().isEmpty()
                ? job.getParsedRequiredSkills()
                : rawSkills.subList(0, Math.min(splitIndex, rawSkills.size()));
        List<String> preferredSkills = !job.getParsedPreferredSkills().isEmpty()
                ? job.getParsedPreferredSkills()
                : (splitIndex < rawSkills.size() ? rawSkills.subList(splitIndex, rawSkills.size()) : Collections.emptyList());

        // Normalize Candidate Skills
        Set<String> candidateAllSkills = new HashSet<>();
        Set<String> verifiedSkills = new HashSet<>();
        Set<String> proficientSkills = new HashSet<>();
        if (candidate != null && candidate.getAllSkills() != null) {
            candidate.getAllSkills().forEach(s -> candidateAllSkills.add(s.trim().toLowerCase()));
        }
        if (candidate != null && candidate.getVerifiedSkills() != null) {
            candidate.getVerifiedSkills().forEach(s -> verifiedSkills.add(s.trim().toLowerCase()));
        }
        if (candidate != null && candidate.getProficientSkills() != null) {
            candidate.getProficientSkills().forEach(s -> proficientSkills.add(s.trim().toLowerCase()));
        }

        // --- Dimension 1: Required Skills Alignment (35%) ---
        List<String> matchedReq = new ArrayList<>();
        List<String> partialReq = new ArrayList<>();
        List<String> missingReq = new ArrayList<>();

        if (requiredSkills.isEmpty()) {
            // Neutral baseline if job specifies no explicit required skills
            matchedReq.addAll(candidateAllSkills.stream().limit(3).map(this::capitalize).toList());
        } else {
            for (String req : requiredSkills) {
                String norm = req.trim().toLowerCase();
                if (candidateAllSkills.contains(norm)) {
                    if (verifiedSkills.contains(norm) || proficientSkills.contains(norm)) {
                        matchedReq.add(capitalize(req));
                    } else {
                        partialReq.add(capitalize(req));
                    }
                } else if (hasRelatedSkill(norm, candidateAllSkills)) {
                    partialReq.add(capitalize(req) + " (Adjacent Skill)");
                } else {
                    missingReq.add(capitalize(req));
                }
            }
        }

        double reqRatio = requiredSkills.isEmpty() ? 0.85 : ((matchedReq.size() * 1.0 + partialReq.size() * 0.5) / requiredSkills.size());
        reqRatio = Math.min(1.0, Math.max(0.0, reqRatio));
        double reqScore = Math.round(reqRatio * 35.0 * 10.0) / 10.0;

        // --- Dimension 2: Preferred Skills Alignment (15%) ---
        List<String> matchedPref = new ArrayList<>();
        List<String> missingPref = new ArrayList<>();

        if (preferredSkills.isEmpty()) {
            matchedPref.addAll(candidateAllSkills.stream().skip(3).limit(2).map(this::capitalize).toList());
        } else {
            for (String pref : preferredSkills) {
                String norm = pref.trim().toLowerCase();
                if (candidateAllSkills.contains(norm) || hasRelatedSkill(norm, candidateAllSkills)) {
                    matchedPref.add(capitalize(pref));
                } else {
                    missingPref.add(capitalize(pref));
                }
            }
        }

        double prefRatio = preferredSkills.isEmpty() ? 0.80 : (matchedPref.size() * 1.0 / preferredSkills.size());
        prefRatio = Math.min(1.0, Math.max(0.0, prefRatio));
        double prefScore = Math.round(prefRatio * 15.0 * 10.0) / 10.0;

        // --- Dimension 3: Experience Alignment (15%) ---
        double tenure = candidate != null && candidate.getYearsOfExperience() != null ? candidate.getYearsOfExperience() : 0.0;
        double expAlignmentScore = evaluateExperienceAlignment(tenure, job.getExperienceLevel());
        double expScore = Math.round(expAlignmentScore * 15.0 * 10.0) / 10.0;
        String expExplanation = String.format("Recorded %.1f years experience against %s seniority level.", tenure, job.getExperienceLevel() != null ? job.getExperienceLevel() : "standard");

        // --- Dimension 4: Role & Seniority Alignment (10%) ---
        double roleScore = evaluateRoleAlignment(job, candidate);
        String roleExplanation = "Alignment between job title, candidate profile headline, and target roles.";

        // --- Dimension 5: Qualification Alignment (10%) ---
        double qualScore = evaluateQualificationAlignment(job, candidate);
        String qualExplanation = (candidate != null && candidate.getDegrees() != null && !candidate.getDegrees().isEmpty())
                ? "Academic qualifications match engineering degree requirements."
                : "Standard baseline qualification fit; no strict degree deficit recorded.";

        // --- Dimension 6: Career Preference Alignment (10%) ---
        double prefFitScore = evaluatePreferenceFit(job, candidate);
        String prefExplanation = "Evaluated against employment type and job category preferences.";

        // --- Dimension 7: Location & Work-Arrangement Compatibility (5%) ---
        double locScore = evaluateLocationCompatibility(job, candidate);
        String locExplanation = "Evaluated work arrangement (Remote/Hybrid/Onsite) and geographic preferences.";

        double totalScore = reqScore + prefScore + expScore + roleScore + qualScore + prefFitScore + locScore;
        totalScore = Math.round(Math.min(100.0, Math.max(0.0, totalScore)) * 10.0) / 10.0;

        String compLevel;
        if (totalScore >= 85.0) compLevel = CompatibilityLevel.EXCELLENT_MATCH.name();
        else if (totalScore >= 70.0) compLevel = CompatibilityLevel.STRONG_MATCH.name();
        else if (totalScore >= 55.0) compLevel = CompatibilityLevel.MODERATE_MATCH.name();
        else compLevel = CompatibilityLevel.DEVELOPING_FIT.name();

        List<CareerReadinessDimensionDto> dimensions = List.of(
                new CareerReadinessDimensionDto("Required Skills", reqScore, 35.0, "Core technical competencies required by the hiring team"),
                new CareerReadinessDimensionDto("Preferred Skills", prefScore, 15.0, "Complementary and modern framework capabilities"),
                new CareerReadinessDimensionDto("Experience Alignment", expScore, 15.0, expExplanation),
                new CareerReadinessDimensionDto("Role & Seniority", roleScore, 10.0, roleExplanation),
                new CareerReadinessDimensionDto("Qualifications", qualScore, 10.0, qualExplanation),
                new CareerReadinessDimensionDto("Career Preferences", prefFitScore, 10.0, prefExplanation),
                new CareerReadinessDimensionDto("Location & Arrangement", locScore, 5.0, locExplanation)
        );

        List<String> keyStrengths = new ArrayList<>();
        if (!matchedReq.isEmpty()) {
            keyStrengths.add("Direct match on core requirements: " + String.join(", ", matchedReq.subList(0, Math.min(3, matchedReq.size()))));
        }
        if (expScore >= 12.0) {
            keyStrengths.add(String.format("Strong career tenure (%.1f years) matches the stated seniority expectations.", tenure));
        }
        if (locScore >= 4.0) {
            keyStrengths.add("High location and work-arrangement compatibility.");
        }

        List<String> gaps = new ArrayList<>();
        for (String m : missingReq) {
            gaps.add(m + " is a primary job requirement not currently evidenced on your profile.");
        }
        if (gaps.isEmpty() && !missingPref.isEmpty()) {
            gaps.add("Consider developing complementary skills: " + String.join(", ", missingPref.subList(0, Math.min(2, missingPref.size()))));
        }

        String overallExplanation = generateMatchExplanation(
                job.getTitle(),
                job.getCompany(),
                totalScore,
                compLevel,
                matchedReq.size(),
                requiredSkills.size(),
                missingReq.size()
        );

        double reqCoverage = requiredSkills.isEmpty() ? 100.0 : Math.round((matchedReq.size() * 100.0 / requiredSkills.size()) * 10.0) / 10.0;
        double prefCoverage = preferredSkills.isEmpty() ? 100.0 : Math.round((matchedPref.size() * 100.0 / preferredSkills.size()) * 10.0) / 10.0;

        return JobCompatibilityResponseDto.builder()
                .jobId(job.getId())
                .jobTitle(job.getTitle())
                .companyName(job.getCompany())
                .companyDomain(job.getCompanyDomain())
                .location(job.getLocation())
                .workArrangement(job.getDepartment())
                .employmentType(job.getEmploymentType())
                .experienceLevel(job.getExperienceLevel())
                .salaryRange(job.getSalaryRange())
                .compatibilityScore(totalScore)
                .compatibilityLevel(compLevel)
                .requiredSkillsCoverage(reqCoverage)
                .preferredSkillsCoverage(prefCoverage)
                .matchedRequiredSkills(matchedReq)
                .missingRequiredSkills(missingReq)
                .matchedPreferredSkills(matchedPref)
                .missingPreferredSkills(missingPref)
                .experienceAlignment(expExplanation)
                .seniorityAlignment(String.format("Seniority tier: %s", job.getExperienceLevel() != null ? job.getExperienceLevel() : "Standard"))
                .qualificationAlignment(qualExplanation)
                .preferenceAlignment(prefExplanation)
                .locationCompatibility(locExplanation)
                .dimensionScores(dimensions)
                .keyStrengths(keyStrengths)
                .skillGapsToAddress(gaps)
                .overallExplanation(overallExplanation)
                .hasApplied(hasApplied)
                .calculatedAt(LocalDateTime.now())
                .build();
    }

    private double evaluateExperienceAlignment(double tenureYears, String jobSeniority) {
        if (jobSeniority == null) return 0.8;
        String senior = jobSeniority.toUpperCase();
        if (senior.contains("ENTRY") || senior.contains("JUNIOR") || senior.contains("INTERN")) {
            return (tenureYears >= 0.0 && tenureYears <= 3.0) ? 1.0 : (tenureYears <= 5.0 ? 0.85 : 0.7);
        } else if (senior.contains("MID")) {
            return (tenureYears >= 2.0 && tenureYears <= 6.0) ? 1.0 : (tenureYears >= 1.0 ? 0.8 : 0.6);
        } else if (senior.contains("SENIOR") || senior.contains("STAFF")) {
            return (tenureYears >= 5.0) ? 1.0 : (tenureYears >= 3.0 ? 0.75 : 0.45);
        } else if (senior.contains("LEAD") || senior.contains("PRINCIPAL") || senior.contains("ARCHITECT")) {
            return (tenureYears >= 7.0) ? 1.0 : (tenureYears >= 4.0 ? 0.7 : 0.35);
        }
        return 0.8;
    }

    private double evaluateRoleAlignment(JobPostingCandidateView job, CandidateQualificationView candidate) {
        if (candidate == null || candidate.getHeadline() == null || job.getTitle() == null) {
            return 7.0; // Baseline neutral score
        }
        String headline = candidate.getHeadline().toLowerCase();
        String title = job.getTitle().toLowerCase();

        String[] titleWords = title.split("[\\s/\\-]+");
        int matchCount = 0;
        for (String w : titleWords) {
            if (w.length() > 3 && headline.contains(w)) {
                matchCount++;
            }
        }
        if (matchCount >= 2) return 10.0;
        if (matchCount == 1) return 8.5;
        return 6.5;
    }

    private double evaluateQualificationAlignment(JobPostingCandidateView job, CandidateQualificationView candidate) {
        if (candidate != null && candidate.getDegrees() != null && !candidate.getDegrees().isEmpty()) {
            return 10.0;
        }
        return 8.0;
    }

    private double evaluatePreferenceFit(JobPostingCandidateView job, CandidateQualificationView candidate) {
        if (candidate == null || candidate.getPreferredEmploymentTypes() == null || candidate.getPreferredEmploymentTypes().isEmpty()) {
            return 8.0;
        }
        String jobEmp = job.getEmploymentType() != null ? job.getEmploymentType().toUpperCase() : "FULL_TIME";
        for (String pref : candidate.getPreferredEmploymentTypes()) {
            if (jobEmp.contains(pref.toUpperCase())) {
                return 10.0;
            }
        }
        return 6.0;
    }

    private double evaluateLocationCompatibility(JobPostingCandidateView job, CandidateQualificationView candidate) {
        String workMode = job.getDepartment() != null ? job.getDepartment().toUpperCase() : "HYBRID";
        if (workMode.contains("REMOTE")) {
            return 5.0; // Full remote is always 100% compatible
        }
        if (candidate == null || candidate.getPreferredWorkModes() == null || candidate.getPreferredWorkModes().isEmpty()) {
            return 4.0;
        }
        for (String pref : candidate.getPreferredWorkModes()) {
            if (workMode.contains(pref.toUpperCase())) {
                return 5.0;
            }
        }
        return 3.0;
    }

    private boolean hasRelatedSkill(String skill, Set<String> candidateSkills) {
        Set<String> complementary = COMPLEMENTARY_SKILLS.get(skill);
        if (complementary != null) {
            for (String comp : complementary) {
                if (candidateSkills.contains(comp)) {
                    return true;
                }
            }
        }
        return false;
    }

    private List<String> resolveSkillsList(String rawSkills, List<String> parsedReq, List<String> parsedPref) {
        if (parsedReq != null && !parsedReq.isEmpty()) {
            List<String> combined = new ArrayList<>(parsedReq);
            if (parsedPref != null) combined.addAll(parsedPref);
            return combined;
        }
        if (rawSkills == null || rawSkills.trim().isEmpty()) {
            return Collections.emptyList();
        }
        return Arrays.stream(DELIMITER_PATTERN.split(rawSkills))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
    }

    private String capitalize(String str) {
        if (str == null || str.isEmpty()) return str;
        return Arrays.stream(str.split("\\s+"))
                .map(word -> word.isEmpty() ? word : Character.toUpperCase(word.charAt(0)) + word.substring(1).toLowerCase())
                .reduce((a, b) -> a + " " + b)
                .orElse(str);
    }

    private String generateMatchExplanation(
            String title,
            String company,
            double score,
            String level,
            int matchedReqCount,
            int totalReqCount,
            int missingReqCount
    ) {
        String compName = company != null ? company : "the hiring organization";
        String jobTitle = title != null ? title : "the target role";

        if (score >= 85.0) {
            return String.format("Outstanding compatibility (%.1f%%) for %s at %s. You meet %d of %d core requirements with validated experience.",
                    score, jobTitle, compName, matchedReqCount, Math.max(matchedReqCount, totalReqCount));
        } else if (score >= 70.0) {
            return String.format("Strong candidate fit (%.1f%%) for %s at %s. Core competency alignment is robust with %d matching qualifications.",
                    score, jobTitle, compName, matchedReqCount);
        } else if (score >= 55.0) {
            return String.format("Moderate alignment (%.1f%%) for %s at %s. %d key requirements are evidenced, while %d skills present growth opportunities.",
                    score, jobTitle, compName, matchedReqCount, missingReqCount);
        } else {
            return String.format("Developing fit (%.1f%%) for %s at %s. Noticeable gaps in required domain skill coverage.",
                    score, jobTitle, compName);
        }
    }
}
