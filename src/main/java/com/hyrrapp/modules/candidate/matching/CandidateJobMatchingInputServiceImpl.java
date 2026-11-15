package com.hyrrapp.modules.candidate.matching;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.dto.CandidateCertificationDto;
import com.hyrrapp.modules.candidate.dto.CandidateEducationDto;
import com.hyrrapp.modules.candidate.dto.CandidateEmploymentDto;
import com.hyrrapp.modules.candidate.dto.CandidateProfileDto;
import com.hyrrapp.modules.candidate.dto.CandidateSkillDto;
import com.hyrrapp.modules.candidate.service.CandidateProfileService;
import com.hyrrapp.modules.jobs.requirements.*;
import com.hyrrapp.modules.jobs.taxonomy.service.JobTaxonomyService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Production implementation of Module 21: Candidate Profile, Skills, Experience & Qualification Data Integration.
 * Assembles canonical candidate profiles, job requirements, and matching inputs.
 * Strictly avoids fabricating missing data or calculating arbitrary match percentages.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CandidateJobMatchingInputServiceImpl implements CandidateJobMatchingInputService {

    private final UserRepository userRepository;
    private final CandidateProfileService candidateProfileService;
    private final JobRequirementsService jobRequirementsService;
    private final JobTaxonomyService jobTaxonomyService;
    private final JobPostingRepository jobPostingRepository;

    private static final Map<String, Integer> EDUCATION_HIERARCHY = Map.of(
            "DOCTORATE", 6,
            "MASTERS", 5,
            "PROFESSIONAL", 4,
            "BACHELORS", 3,
            "DIPLOMA", 2,
            "HIGHER_SECONDARY", 1,
            "SECONDARY", 0,
            "OTHER", 0,
            "NOT_SPECIFIED", -1
    );

    @Override
    @Transactional(readOnly = true)
    public CandidateMatchingProfileDto buildCandidateMatchingProfile(Long candidateUserId) {
        log.debug("Building CandidateMatchingProfile for user: {}", candidateUserId);

        User user = userRepository.findById(candidateUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + candidateUserId));

        CandidateProfileDto profile = candidateProfileService.getProfileByUserId(candidateUserId);

        // 1. Calculate non-overlapping experience years
        List<CandidateEmploymentDto> employments = profile.getEmployments() != null ? profile.getEmployments() : Collections.emptyList();
        double calculatedExperienceYears = calculateNonOverlappingExperienceYears(employments);

        // 2. Resolve Canonical Skills without duplicating taxonomy
        List<CandidateSkillDto> skillDtos = profile.getSkills() != null ? profile.getSkills() : Collections.emptyList();
        List<String> rawSkills = new ArrayList<>();
        Set<String> canonicalSkillsSet = new LinkedHashSet<>();

        for (CandidateSkillDto s : skillDtos) {
            if (s.getSkillName() != null && !s.getSkillName().isBlank()) {
                String rawName = s.getSkillName().trim();
                rawSkills.add(rawName);

                // Check normalized or resolve via taxonomy alias
                String canonical = null;
                if (s.getNormalizedSkillName() != null && !s.getNormalizedSkillName().isBlank()) {
                    canonical = s.getNormalizedSkillName().trim().toLowerCase();
                } else {
                    canonical = jobTaxonomyService.resolveSkillAlias(rawName);
                }
                if (canonical != null && !canonical.isBlank()) {
                    canonicalSkillsSet.add(canonical.trim().toLowerCase());
                } else {
                    canonicalSkillsSet.add(rawName.toLowerCase());
                }
            }
        }

        // 3. Evaluate Qualifications & Highest Education Level
        List<CandidateEducationDto> educations = profile.getEducations() != null ? profile.getEducations() : Collections.emptyList();
        List<String> educationDegrees = new ArrayList<>();
        List<String> educationFields = new ArrayList<>();
        String highestEducationLevel = evaluateHighestEducationLevel(educations, educationDegrees, educationFields);

        // 4. Certifications
        List<CandidateCertificationDto> certDtos = profile.getCertifications() != null ? profile.getCertifications() : Collections.emptyList();
        List<String> certifications = certDtos.stream()
                .map(CandidateCertificationDto::getName)
                .filter(name -> name != null && !name.isBlank())
                .map(String::trim)
                .collect(Collectors.toList());

        // 5. Detect missing profile attributes
        List<String> missingAttributes = new ArrayList<>();
        if (employments.isEmpty()) {
            missingAttributes.add("EMPLOYMENT_HISTORY");
        }
        if (skillDtos.isEmpty()) {
            missingAttributes.add("SKILLS");
        }
        if (educations.isEmpty()) {
            missingAttributes.add("EDUCATION");
        }
        if (certifications.isEmpty()) {
            missingAttributes.add("CERTIFICATIONS");
        }

        boolean isFresher = (profile.getTotalYearsOfExperience() != null && profile.getTotalYearsOfExperience() == 0);

        return CandidateMatchingProfileDto.builder()
                .candidateId(profile.getCandidateId())
                .userId(user.getId())
                .totalExperienceYears(calculatedExperienceYears)
                .isFresher(isFresher)
                .employmentRecordsCount(employments.size())
                .rawSkills(rawSkills)
                .canonicalSkills(new ArrayList<>(canonicalSkillsSet))
                .highestEducationLevel(highestEducationLevel)
                .educationDegrees(educationDegrees)
                .educationFieldsOfStudy(educationFields)
                .certifications(certifications)
                .profileCompletenessPercentage(profile.getCompletionPercentage() != null ? profile.getCompletionPercentage() : 0)
                .hasExperienceData(!employments.isEmpty())
                .hasEducationData(!educations.isEmpty())
                .hasSkillsData(!skillDtos.isEmpty())
                .missingProfileAttributes(missingAttributes)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public JobMatchingRequirementsDto buildJobMatchingRequirements(Long jobId) {
        log.debug("Building JobMatchingRequirements for job: {}", jobId);

        JobPosting jobPosting = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + jobId));

        JobRequirementsDto reqs = jobRequirementsService.resolveRequirements(jobPosting);

        // Canonicalize mandatory and preferred skills via taxonomy
        List<String> mandatorySkills = reqs.getRequiredSkills() != null
                ? reqs.getRequiredSkills().stream()
                .map(s -> {
                    String canon = jobTaxonomyService.resolveSkillAlias(s);
                    return canon != null && !canon.isBlank() ? canon.trim().toLowerCase() : s.trim().toLowerCase();
                })
                .distinct()
                .collect(Collectors.toList())
                : new ArrayList<>();

        List<String> preferredSkills = reqs.getPreferredSkills() != null
                ? reqs.getPreferredSkills().stream()
                .map(s -> {
                    String canon = jobTaxonomyService.resolveSkillAlias(s);
                    return canon != null && !canon.isBlank() ? canon.trim().toLowerCase() : s.trim().toLowerCase();
                })
                .distinct()
                .collect(Collectors.toList())
                : new ArrayList<>();

        // Structured Qualifications & Certifications
        List<String> structuredQualifications = new ArrayList<>();
        String minQualLevel = "NOT_SPECIFIED";
        int highestRank = -1;

        if (reqs.getStructuredQualifications() != null) {
            for (JobQualificationItemDto q : reqs.getStructuredQualifications()) {
                if (q.getDegree() != null) {
                    structuredQualifications.add(q.getDegree().trim());
                }
                if (q.getLevel() != null) {
                    int rank = EDUCATION_HIERARCHY.getOrDefault(q.getLevel().name(), 0);
                    if (rank > highestRank) {
                        highestRank = rank;
                        minQualLevel = q.getLevel().name();
                    }
                }
            }
        }

        List<String> mandatoryCerts = new ArrayList<>();
        List<String> preferredCerts = new ArrayList<>();
        if (reqs.getStructuredCertifications() != null) {
            for (JobCertificationItemDto c : reqs.getStructuredCertifications()) {
                if (c.getName() != null && !c.getName().isBlank()) {
                    if (Boolean.TRUE.equals(c.getIsMandatory())) {
                        mandatoryCerts.add(c.getName().trim());
                    } else {
                        preferredCerts.add(c.getName().trim());
                    }
                }
            }
        }

        boolean isRequirementsComplete = reqs.getCompletenessStatus() == RequirementCompletenessStatus.COMPLETE
                || reqs.getCompletenessStatus() == RequirementCompletenessStatus.PARTIAL;

        return JobMatchingRequirementsDto.builder()
                .jobId(jobPosting.getId())
                .jobTitle(jobPosting.getTitle())
                .minExperienceYears(reqs.getMinExperienceYears())
                .maxExperienceYears(reqs.getMaxExperienceYears())
                .isFresherEligible(reqs.getIsFresherEligible())
                .experienceLevel(reqs.getExperienceLevel())
                .mandatorySkills(mandatorySkills)
                .preferredSkills(preferredSkills)
                .minimumQualificationLevel(minQualLevel)
                .structuredQualifications(structuredQualifications)
                .mandatoryCertifications(mandatoryCerts)
                .preferredCertifications(preferredCerts)
                .isJobRequirementsComplete(isRequirementsComplete)
                .missingJobRequirementFields(reqs.getMissingElements() != null ? reqs.getMissingElements() : Collections.emptyList())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateJobMatchingInputDto prepareMatchingInput(UserPrincipal principal, Long jobId) {
        if (principal == null) {
            throw new AccessDeniedException("User must be authenticated to prepare matching input");
        }

        Long candidateUserId = principal.getId();
        log.info("Candidate {} preparing matching input for job {}", candidateUserId, jobId);

        return prepareMatchingInput(candidateUserId, jobId);
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateJobMatchingInputDto prepareMatchingInput(Long candidateUserId, Long jobId) {
        CandidateMatchingProfileDto candidateProfile = buildCandidateMatchingProfile(candidateUserId);
        JobMatchingRequirementsDto jobReqs = buildJobMatchingRequirements(jobId);

        return assembleMatchingInput(candidateProfile, jobReqs);
    }

    @Override
    public CandidateJobMatchingInputDto prepareMatchingInput(CandidateMatchingProfileDto candidateProfile, JobPosting jobPosting) {
        JobRequirementsDto reqs = jobRequirementsService.resolveRequirements(jobPosting);
        JobMatchingRequirementsDto jobReqs = JobMatchingRequirementsDto.builder()
                .jobId(jobPosting.getId())
                .jobTitle(jobPosting.getTitle())
                .minExperienceYears(reqs.getMinExperienceYears())
                .maxExperienceYears(reqs.getMaxExperienceYears())
                .isFresherEligible(reqs.getIsFresherEligible())
                .experienceLevel(reqs.getExperienceLevel())
                .mandatorySkills(reqs.getRequiredSkills() != null ? reqs.getRequiredSkills() : Collections.emptyList())
                .preferredSkills(reqs.getPreferredSkills() != null ? reqs.getPreferredSkills() : Collections.emptyList())
                .build();

        return assembleMatchingInput(candidateProfile, jobReqs);
    }

    private CandidateJobMatchingInputDto assembleMatchingInput(CandidateMatchingProfileDto candidateProfile, JobMatchingRequirementsDto jobReqs) {
        // 1. Skill Matching Breakdown
        Set<String> candidateSkillSet = candidateProfile.getCanonicalSkills().stream()
                .map(String::toLowerCase)
                .collect(Collectors.toSet());

        List<String> matchingMandatorySkills = new ArrayList<>();
        List<String> missingMandatorySkills = new ArrayList<>();
        for (String skill : jobReqs.getMandatorySkills()) {
            if (candidateSkillSet.contains(skill.toLowerCase())) {
                matchingMandatorySkills.add(skill);
            } else {
                missingMandatorySkills.add(skill);
            }
        }

        List<String> matchingPreferredSkills = new ArrayList<>();
        List<String> missingPreferredSkills = new ArrayList<>();
        for (String skill : jobReqs.getPreferredSkills()) {
            if (candidateSkillSet.contains(skill.toLowerCase())) {
                matchingPreferredSkills.add(skill);
            } else {
                missingPreferredSkills.add(skill);
            }
        }

        // 2. Experience Comparison Breakdown
        Double candExp = candidateProfile.getTotalExperienceYears() != null ? candidateProfile.getTotalExperienceYears() : 0.0;
        Integer minExp = jobReqs.getMinExperienceYears();
        Integer maxExp = jobReqs.getMaxExperienceYears();

        Boolean meetsMinExp = null;
        Double expDelta = null;
        if (minExp != null) {
            meetsMinExp = candExp >= minExp;
            expDelta = BigDecimal.valueOf(candExp - minExp).setScale(1, RoundingMode.HALF_UP).doubleValue();
        } else if (Boolean.TRUE.equals(jobReqs.getIsFresherEligible())) {
            meetsMinExp = true;
            expDelta = candExp;
        }

        Boolean exceedsMaxExp = null;
        if (maxExp != null && maxExp > 0) {
            exceedsMaxExp = candExp > maxExp;
        }

        Boolean fresherEligibleMatch = Boolean.TRUE.equals(jobReqs.getIsFresherEligible()) && Boolean.TRUE.equals(candidateProfile.getIsFresher());

        // 3. Education Comparison Breakdown
        String candHighestEdu = candidateProfile.getHighestEducationLevel();
        String jobReqEdu = jobReqs.getMinimumQualificationLevel();
        Boolean meetsEducation = null;
        List<String> matchedDegrees = new ArrayList<>();

        if (jobReqEdu != null && !jobReqEdu.equalsIgnoreCase("NOT_SPECIFIED")) {
            int candidateRank = EDUCATION_HIERARCHY.getOrDefault(candHighestEdu != null ? candHighestEdu.toUpperCase() : "NOT_SPECIFIED", -1);
            int jobRank = EDUCATION_HIERARCHY.getOrDefault(jobReqEdu.toUpperCase(), -1);
            meetsEducation = candidateRank >= jobRank && candidateRank >= 0;

            // Direct degree matching
            if (jobReqs.getStructuredQualifications() != null) {
                for (String jobDegree : jobReqs.getStructuredQualifications()) {
                    for (String candDegree : candidateProfile.getEducationDegrees()) {
                        if (candDegree.toLowerCase().contains(jobDegree.toLowerCase()) || jobDegree.toLowerCase().contains(candDegree.toLowerCase())) {
                            matchedDegrees.add(candDegree);
                        }
                    }
                }
            }
        }

        // 4. Certification Comparison Breakdown
        Set<String> candidateCertSet = candidateProfile.getCertifications().stream()
                .map(String::toLowerCase)
                .collect(Collectors.toSet());

        List<String> matchingCerts = new ArrayList<>();
        List<String> missingMandatoryCerts = new ArrayList<>();
        List<String> missingPreferredCerts = new ArrayList<>();

        for (String cert : jobReqs.getMandatoryCertifications()) {
            if (candidateCertSet.stream().anyMatch(c -> c.contains(cert.toLowerCase()) || cert.toLowerCase().contains(c))) {
                matchingCerts.add(cert);
            } else {
                missingMandatoryCerts.add(cert);
            }
        }

        for (String cert : jobReqs.getPreferredCertifications()) {
            if (candidateCertSet.stream().anyMatch(c -> c.contains(cert.toLowerCase()) || cert.toLowerCase().contains(c))) {
                matchingCerts.add(cert);
            } else {
                missingPreferredCerts.add(cert);
            }
        }

        // 5. Track Missing Input Factors & Deterministic Readiness
        List<String> missingInputFactors = new ArrayList<>();
        if (Boolean.FALSE.equals(candidateProfile.getHasSkillsData())) {
            missingInputFactors.add("CANDIDATE_SKILLS_MISSING");
        }
        if (Boolean.FALSE.equals(candidateProfile.getHasExperienceData()) && !Boolean.TRUE.equals(candidateProfile.getIsFresher())) {
            missingInputFactors.add("CANDIDATE_EXPERIENCE_MISSING");
        }
        if (jobReqs.getMandatorySkills().isEmpty()) {
            missingInputFactors.add("JOB_MANDATORY_SKILLS_NOT_SPECIFIED");
        }
        if (jobReqs.getMinExperienceYears() == null && !Boolean.TRUE.equals(jobReqs.getIsFresherEligible())) {
            missingInputFactors.add("JOB_EXPERIENCE_REQUIREMENT_NOT_SPECIFIED");
        }

        boolean isSufficient = missingInputFactors.isEmpty() || (missingInputFactors.size() == 1 && missingInputFactors.contains("JOB_EXPERIENCE_REQUIREMENT_NOT_SPECIFIED"));

        String readinessSummary = isSufficient
                ? "Data inputs are complete and validated for deterministic evaluation."
                : "Missing critical input factors: " + String.join(", ", missingInputFactors);

        return CandidateJobMatchingInputDto.builder()
                .candidateId(candidateProfile.getCandidateId())
                .jobId(jobReqs.getJobId())
                .candidateProfile(candidateProfile)
                .jobRequirements(jobReqs)
                .matchingMandatorySkills(matchingMandatorySkills)
                .missingMandatorySkills(missingMandatorySkills)
                .matchingPreferredSkills(matchingPreferredSkills)
                .missingPreferredSkills(missingPreferredSkills)
                .candidateExperienceYears(candExp)
                .jobMinExperienceYears(minExp)
                .jobMaxExperienceYears(maxExp)
                .meetsMinExperience(meetsMinExp)
                .exceedsMaxExperience(exceedsMaxExp)
                .fresherEligibleMatch(fresherEligibleMatch)
                .experienceDeltaYears(expDelta)
                .candidateHighestEducationLevel(candHighestEdu)
                .jobRequiredEducationLevel(jobReqEdu)
                .meetsEducationRequirement(meetsEducation)
                .matchedDegrees(matchedDegrees)
                .matchingCertifications(matchingCerts)
                .missingMandatoryCertifications(missingMandatoryCerts)
                .missingPreferredCertifications(missingPreferredCerts)
                .missingInputFactors(missingInputFactors)
                .isSufficientForDeterministicMatching(isSufficient)
                .dataReadinessSummary(readinessSummary)
                .build();
    }

    /**
     * Calculates total non-overlapping experience in years across all employment intervals.
     * Prevents double-counting concurrent employment periods.
     */
    private double calculateNonOverlappingExperienceYears(List<CandidateEmploymentDto> employments) {
        if (employments == null || employments.isEmpty()) {
            return 0.0;
        }

        List<DateInterval> intervals = new ArrayList<>();
        LocalDate today = LocalDate.now();

        for (CandidateEmploymentDto emp : employments) {
            LocalDate start = emp.getStartDate();
            if (start == null) continue;

            LocalDate end = emp.getEndDate();
            if (end == null || Boolean.TRUE.equals(emp.getCurrent())) {
                end = today;
            }

            if (!end.isBefore(start)) {
                intervals.add(new DateInterval(start, end));
            }
        }

        if (intervals.isEmpty()) {
            return 0.0;
        }

        // Sort intervals by start date
        intervals.sort(Comparator.comparing(DateInterval::getStart));

        // Merge overlapping or contiguous intervals
        List<DateInterval> merged = new ArrayList<>();
        DateInterval current = intervals.get(0);

        for (int i = 1; i < intervals.size(); i++) {
            DateInterval next = intervals.get(i);
            if (!next.getStart().isAfter(current.getEnd())) {
                // Overlapping or adjacent: extend current interval
                LocalDate newEnd = next.getEnd().isAfter(current.getEnd()) ? next.getEnd() : current.getEnd();
                current = new DateInterval(current.getStart(), newEnd);
            } else {
                merged.add(current);
                current = next;
            }
        }
        merged.add(current);

        // Sum non-overlapping days
        long totalDays = 0;
        for (DateInterval interval : merged) {
            totalDays += ChronoUnit.DAYS.between(interval.getStart(), interval.getEnd());
        }

        double years = (double) totalDays / 365.25;
        return BigDecimal.valueOf(years).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    private String evaluateHighestEducationLevel(
            List<CandidateEducationDto> educations,
            List<String> degreeNamesOut,
            List<String> fieldsOfStudyOut
    ) {
        if (educations == null || educations.isEmpty()) {
            return "NOT_SPECIFIED";
        }

        int highestRank = -1;
        String highestLevel = "NOT_SPECIFIED";

        for (CandidateEducationDto edu : educations) {
            if (edu.getDegree() != null && !edu.getDegree().isBlank()) {
                degreeNamesOut.add(edu.getDegree().trim());
                String degUpper = edu.getDegree().toUpperCase();

                String level = "OTHER";
                if (degUpper.contains("PHD") || degUpper.contains("DOCTOR") || degUpper.contains("PH.D")) {
                    level = "DOCTORATE";
                } else if (degUpper.contains("MASTER") || degUpper.contains("MBA") || degUpper.contains("M.TECH") || degUpper.contains("M.S") || degUpper.contains("MCA")) {
                    level = "MASTERS";
                } else if (degUpper.contains("BACHELOR") || degUpper.contains("B.TECH") || degUpper.contains("B.E") || degUpper.contains("B.S") || degUpper.contains("BCA") || degUpper.contains("B.COM")) {
                    level = "BACHELORS";
                } else if (degUpper.contains("DIPLOMA")) {
                    level = "DIPLOMA";
                } else if (degUpper.contains("12TH") || degUpper.contains("HIGHER SECONDARY") || degUpper.contains("HSC")) {
                    level = "HIGHER_SECONDARY";
                } else if (degUpper.contains("10TH") || degUpper.contains("SECONDARY") || degUpper.contains("SSC")) {
                    level = "SECONDARY";
                }

                int rank = EDUCATION_HIERARCHY.getOrDefault(level, 0);
                if (rank > highestRank) {
                    highestRank = rank;
                    highestLevel = level;
                }
            }

            if (edu.getFieldOfStudy() != null && !edu.getFieldOfStudy().isBlank()) {
                fieldsOfStudyOut.add(edu.getFieldOfStudy().trim());
            }
        }

        return highestLevel;
    }

    private static class DateInterval {
        private final LocalDate start;
        private final LocalDate end;

        public DateInterval(LocalDate start, LocalDate end) {
            this.start = start;
            this.end = end;
        }

        public LocalDate getStart() {
            return start;
        }

        public LocalDate getEnd() {
            return end;
        }
    }
}

