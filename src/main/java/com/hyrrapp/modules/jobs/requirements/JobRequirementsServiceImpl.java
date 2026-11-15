package com.hyrrapp.modules.jobs.requirements;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Enterprise implementation of JobRequirementsService for Module 18.
 * Provides requirement validation, taxonomy mapping, structured benefit extraction,
 * qualification and skill parsing, and requirement completeness scoring.
 */
@Slf4j
@Service
public class JobRequirementsServiceImpl implements JobRequirementsService {

    private static final String POLICY_VERSION = "v1.0";
    private static final Pattern DELIMITER_PATTERN = Pattern.compile("[,;\\n\\r]+");

    @Override
    public JobRequirementsDto resolveRequirements(JobPosting job) {
        if (job == null) {
            return JobRequirementsDto.builder()
                    .completenessStatus(RequirementCompletenessStatus.INSUFFICIENT)
                    .completenessScore(0)
                    .missingElements(List.of("Job record unavailable"))
                    .policyVersion(POLICY_VERSION)
                    .build();
        }

        // 1. Experience & Fresher Eligibility
        Integer minExp = job.getMinExperienceYears();
        Integer maxExp = job.getMaxExperienceYears();
        String expLevel = job.getExperienceLevel();

        boolean isFresher = determineFresherEligibility(minExp, expLevel, job.getTitle(), job.getDescription());
        String formattedExp = formatExperienceRange(minExp, maxExp, expLevel, isFresher);

        // 2. Skills
        List<String> requiredSkills = parseDelimitedList(job.getRequiredSkills());
        if (requiredSkills.isEmpty() && job.getSkills() != null && !job.getSkills().isBlank()) {
            requiredSkills = parseDelimitedList(job.getSkills());
        }
        List<String> preferredSkills = parseDelimitedList(job.getPreferredSkills());

        // 3. Educational Qualifications
        String rawEducation = job.getEducationRequirement();
        String rawReqQual = job.getRequiredQualifications();
        List<JobQualificationItemDto> structuredQuals = parseQualifications(rawEducation, rawReqQual);

        // 4. Professional Certifications
        String rawCerts = job.getCertificationsRequirement();
        List<JobCertificationItemDto> structuredCerts = parseCertifications(rawCerts);

        // 5. Benefits & Taxonomy Classification
        String rawBenefits = job.getBenefits();
        List<JobBenefitItemDto> structuredBenefits = parseBenefits(rawBenefits);
        List<String> benefitsList = structuredBenefits.stream()
                .map(JobBenefitItemDto::getName)
                .collect(Collectors.toList());

        // 6. Completeness Evaluation
        int completenessScore = 0;
        List<String> missingElements = new ArrayList<>();

        // Experience completeness: 25 points
        if (minExp != null || (expLevel != null && !expLevel.isBlank())) {
            completenessScore += 25;
        } else {
            missingElements.add("Experience bounds");
        }

        // Required skills completeness: 25 points
        if (!requiredSkills.isEmpty()) {
            completenessScore += 25;
        } else {
            missingElements.add("Required skills");
        }

        // Educational qualifications: 25 points
        if ((rawEducation != null && !rawEducation.isBlank()) || (rawReqQual != null && !rawReqQual.isBlank()) || !structuredQuals.isEmpty()) {
            completenessScore += 25;
        } else {
            missingElements.add("Educational qualifications");
        }

        // Benefits package: 15 points
        if (!structuredBenefits.isEmpty() || (rawBenefits != null && !rawBenefits.isBlank())) {
            completenessScore += 15;
        } else {
            missingElements.add("Benefits package");
        }

        // Additional specifications (preferred skills or certifications): 10 points
        if (!preferredSkills.isEmpty() || !structuredCerts.isEmpty()) {
            completenessScore += 10;
        }

        RequirementCompletenessStatus status;
        if (completenessScore >= 75) {
            status = RequirementCompletenessStatus.COMPLETE;
        } else if (completenessScore >= 40) {
            status = RequirementCompletenessStatus.PARTIAL;
        } else {
            status = RequirementCompletenessStatus.INSUFFICIENT;
        }

        String summary;
        if (status == RequirementCompletenessStatus.COMPLETE) {
            summary = "Requirements Complete (" + completenessScore + "/100)";
        } else if (status == RequirementCompletenessStatus.PARTIAL) {
            summary = "Requirements Partially Disclosed (" + completenessScore + "/100) — Missing: " + String.join(", ", missingElements);
        } else {
            summary = "Requirements Insufficient (" + completenessScore + "/100) — Missing: " + String.join(", ", missingElements);
        }

        return JobRequirementsDto.builder()
                .jobId(job.getId())
                .minExperienceYears(minExp)
                .maxExperienceYears(maxExp)
                .experienceLevel(expLevel)
                .experienceRangeFormatted(formattedExp)
                .isFresherEligible(isFresher)
                .requiredSkills(requiredSkills)
                .preferredSkills(preferredSkills)
                .structuredQualifications(structuredQuals)
                .rawEducationRequirement(rawEducation)
                .structuredCertifications(structuredCerts)
                .rawCertificationsRequirement(rawCerts)
                .structuredBenefits(structuredBenefits)
                .benefitsList(benefitsList)
                .rawBenefits(rawBenefits)
                .completenessStatus(status)
                .completenessScore(completenessScore)
                .missingElements(missingElements)
                .completenessSummary(summary)
                .policyVersion(POLICY_VERSION)
                .build();
    }

    @Override
    public void validateRequirements(Integer minExperience, Integer maxExperience, Boolean fresherEligible, String education, String skills) {
        if (minExperience != null && minExperience < 0) {
            throw new BadRequestException("Minimum experience years cannot be negative");
        }
        if (maxExperience != null && maxExperience < 0) {
            throw new BadRequestException("Maximum experience years cannot be negative");
        }
        if (minExperience != null && maxExperience != null && minExperience > maxExperience) {
            throw new BadRequestException("Minimum experience cannot exceed maximum experience");
        }
        if (Boolean.TRUE.equals(fresherEligible) && minExperience != null && minExperience > 0) {
            throw new BadRequestException("Job cannot be marked fresher-eligible when minimum experience exceeds 0 years");
        }
    }

    private boolean determineFresherEligibility(Integer minExp, String expLevel, String title, String description) {
        if (minExp != null && minExp == 0) {
            return true;
        }
        if (minExp != null && minExp > 0) {
            return false;
        }
        if (expLevel != null) {
            String lower = expLevel.toLowerCase();
            if (lower.contains("entry") || lower.contains("fresher") || lower.contains("intern") || lower.contains("graduate")) {
                return true;
            }
        }
        if (title != null) {
            String lower = title.toLowerCase();
            if (lower.contains("fresher") || lower.contains("trainee") || lower.contains("intern") || lower.contains("entry level")) {
                return true;
            }
        }
        return false;
    }

    private String formatExperienceRange(Integer min, Integer max, String level, boolean isFresher) {
        if (min != null && max != null) {
            if (min == 0) {
                return "0-" + max + " yrs (Fresher Friendly)";
            }
            return min + "-" + max + " yrs";
        }
        if (min != null) {
            if (min == 0) {
                return "Fresher / 0+ yrs";
            }
            return min + "+ yrs";
        }
        if (max != null) {
            return "Up to " + max + " yrs";
        }
        if (isFresher) {
            return "Fresher Friendly";
        }
        if (level != null && !level.isBlank()) {
            return level;
        }
        return "Experience not specified";
    }

    private List<String> parseDelimitedList(String raw) {
        if (raw == null || raw.isBlank()) {
            return new ArrayList<>();
        }
        // Handle potential JSON array string like ["Java", "Spring"]
        String cleaned = raw.trim();
        if (cleaned.startsWith("[") && cleaned.endsWith("]")) {
            cleaned = cleaned.substring(1, cleaned.length() - 1).replace("\"", "");
        }
        String[] tokens = DELIMITER_PATTERN.split(cleaned);
        List<String> result = new ArrayList<>();
        for (String t : tokens) {
            String clean = cleanToken(t);
            if (!clean.isEmpty() && !result.contains(clean)) {
                result.add(clean);
            }
        }
        return result;
    }

    private List<JobQualificationItemDto> parseQualifications(String rawEducation, String rawReqQual) {
        List<JobQualificationItemDto> items = new ArrayList<>();
        List<String> tokens = new ArrayList<>();
        if (rawEducation != null && !rawEducation.isBlank()) {
            tokens.addAll(parseDelimitedList(rawEducation));
        }
        if (rawReqQual != null && !rawReqQual.isBlank()) {
            tokens.addAll(parseDelimitedList(rawReqQual));
        }

        for (String token : tokens) {
            QualificationLevel level = detectQualificationLevel(token);
            items.add(JobQualificationItemDto.builder()
                    .degree(token)
                    .level(level)
                    .isMandatory(Boolean.TRUE)
                    .build());
        }
        return items;
    }

    private QualificationLevel detectQualificationLevel(String degree) {
        if (degree == null) return QualificationLevel.NOT_SPECIFIED;
        String lower = degree.toLowerCase();
        if (lower.contains("ph.d") || lower.contains("phd") || lower.contains("doctorate") || lower.contains("doctoral")) {
            return QualificationLevel.DOCTORATE;
        }
        if (lower.contains("master") || lower.contains("m.tech") || lower.contains("m.e") || lower.contains("mca")
                || lower.contains("mba") || lower.contains("m.sc") || lower.contains("post graduate") || lower.contains("postgraduate")) {
            return QualificationLevel.MASTERS;
        }
        if (lower.contains("bachelor") || lower.contains("b.tech") || lower.contains("b.e") || lower.contains("bca")
                || lower.contains("b.sc") || lower.contains("b.com") || lower.contains("bba") || lower.contains("graduate") || lower.contains("degree")) {
            return QualificationLevel.BACHELORS;
        }
        if (lower.contains("diploma") || lower.contains("polytechnic")) {
            return QualificationLevel.DIPLOMA;
        }
        if (lower.contains("12th") || lower.contains("+2") || lower.contains("higher secondary") || lower.contains("hsc")) {
            return QualificationLevel.HIGHER_SECONDARY;
        }
        if (lower.contains("10th") || lower.contains("secondary") || lower.contains("sslc") || lower.contains("matriculation")) {
            return QualificationLevel.SECONDARY;
        }
        if (lower.contains("ca") || lower.contains("cpa") || lower.contains("cfa") || lower.contains("chartered")) {
            return QualificationLevel.PROFESSIONAL;
        }
        return QualificationLevel.OTHER;
    }

    private List<JobCertificationItemDto> parseCertifications(String rawCerts) {
        List<JobCertificationItemDto> items = new ArrayList<>();
        List<String> tokens = parseDelimitedList(rawCerts);
        for (String token : tokens) {
            items.add(JobCertificationItemDto.builder()
                    .name(token)
                    .isMandatory(Boolean.FALSE)
                    .build());
        }
        return items;
    }

    private List<JobBenefitItemDto> parseBenefits(String rawBenefits) {
        List<JobBenefitItemDto> items = new ArrayList<>();
        List<String> tokens = parseDelimitedList(rawBenefits);
        for (String token : tokens) {
            JobBenefitCategory category = detectBenefitCategory(token);
            items.add(JobBenefitItemDto.builder()
                    .name(token)
                    .category(category)
                    .build());
        }
        return items;
    }

    private JobBenefitCategory detectBenefitCategory(String benefit) {
        if (benefit == null) return JobBenefitCategory.OTHER;
        String lower = benefit.toLowerCase();
        if (lower.contains("health") || lower.contains("medical") || lower.contains("insurance") || lower.contains("dental") || lower.contains("vision") || lower.contains("esi")) {
            return JobBenefitCategory.HEALTH_AND_INSURANCE;
        }
        if (lower.contains("leave") || lower.contains("vacation") || lower.contains("pto") || lower.contains("holiday") || lower.contains("sick") || lower.contains("parental") || lower.contains("maternity") || lower.contains("paternity")) {
            return JobBenefitCategory.PAID_LEAVE_AND_TIME_OFF;
        }
        if (lower.contains("pf") || lower.contains("provident") || lower.contains("pension") || lower.contains("401k") || lower.contains("401(k)") || lower.contains("gratuity") || lower.contains("retirement")) {
            return JobBenefitCategory.RETIREMENT_AND_PF;
        }
        if (lower.contains("bonus") || lower.contains("incentive") || lower.contains("commission") || lower.contains("variable")) {
            return JobBenefitCategory.PERFORMANCE_BONUS_AND_INCENTIVE;
        }
        if (lower.contains("flex") || lower.contains("flextime") || lower.contains("hours")) {
            return JobBenefitCategory.FLEXIBLE_WORK_AND_HOURS;
        }
        if (lower.contains("remote") || lower.contains("wfh") || lower.contains("cab") || lower.contains("transport") || lower.contains("commute") || lower.contains("travel allowance") || lower.contains("internet") || lower.contains("wifi")) {
            return JobBenefitCategory.REMOTE_AND_COMMUTE_SUPPORT;
        }
        if (lower.contains("learn") || lower.contains("education") || lower.contains("tuition") || lower.contains("certif") || lower.contains("course") || lower.contains("upskill") || lower.contains("training") || lower.contains("book")) {
            return JobBenefitCategory.LEARNING_AND_EDUCATION;
        }
        if (lower.contains("equity") || lower.contains("esop") || lower.contains("stock") || lower.contains("shares") || lower.contains("rsu")) {
            return JobBenefitCategory.EQUITY_AND_STOCK_OPTIONS;
        }
        if (lower.contains("gym") || lower.contains("wellness") || lower.contains("fitness") || lower.contains("mental") || lower.contains("counseling") || lower.contains("snack") || lower.contains("meal") || lower.contains("lunch") || lower.contains("food")) {
            return JobBenefitCategory.WELLNESS_AND_LIFESTYLE;
        }
        return JobBenefitCategory.OTHER;
    }

    private String cleanToken(String token) {
        if (token == null) return "";
        return token.trim()
                .replaceAll("^[\\-\\*\\•\\d+\\.\\)\\s]+", "")
                .trim();
    }
}

