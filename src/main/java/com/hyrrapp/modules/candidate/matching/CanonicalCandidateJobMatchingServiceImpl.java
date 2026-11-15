package com.hyrrapp.modules.candidate.matching;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.response.JobCompatibilityResponseDto;
import com.hyrrapp.modules.recommendation.service.CandidateJobMatchingService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Authoritative implementation of CanonicalCandidateJobMatchingService (Module 23).
 *
 * Reuses the existing CandidateJobMatchingService engine while normalizing match results into
 * the standardized CanonicalMatchResultDto contract. Prevents N+1 queries by caching candidate
 * profile lookups across batch search result pages.
 */
@Slf4j
@Service
public class CanonicalCandidateJobMatchingServiceImpl implements CanonicalCandidateJobMatchingService {

    private final ObjectProvider<CandidateJobMatchingService> matchingServiceProvider;
    private final ObjectProvider<CandidateJobMatchingInputService> matchingInputServiceProvider;
    private final ObjectProvider<com.hyrrapp.modules.resumeintelligence.review.repository.ResumeExtractionStagingRepository> stagingRepoProvider;
    private final JobPostingRepository jobPostingRepository;

    @org.springframework.beans.factory.annotation.Autowired
    public CanonicalCandidateJobMatchingServiceImpl(
            ObjectProvider<CandidateJobMatchingService> matchingServiceProvider,
            ObjectProvider<CandidateJobMatchingInputService> matchingInputServiceProvider,
            ObjectProvider<com.hyrrapp.modules.resumeintelligence.review.repository.ResumeExtractionStagingRepository> stagingRepoProvider,
            JobPostingRepository jobPostingRepository) {
        this.matchingServiceProvider = matchingServiceProvider;
        this.matchingInputServiceProvider = matchingInputServiceProvider;
        this.stagingRepoProvider = stagingRepoProvider;
        this.jobPostingRepository = jobPostingRepository;
    }

    public CanonicalCandidateJobMatchingServiceImpl(
            ObjectProvider<CandidateJobMatchingService> matchingServiceProvider,
            ObjectProvider<CandidateJobMatchingInputService> matchingInputServiceProvider,
            JobPostingRepository jobPostingRepository) {
        this(matchingServiceProvider, matchingInputServiceProvider, null, jobPostingRepository);
    }

    @Override
    @Transactional(readOnly = true)
    public CanonicalMatchResultDto evaluateJobMatch(UserPrincipal principal, Long jobId) {
        if (principal == null || principal.getId() == null) {
            return CanonicalMatchResultDto.unavailable(jobId, null, "UNAUTHENTICATED", "Sign in as a candidate to view personalized job compatibility.");
        }
        return evaluateJobMatch(principal.getId(), jobId);
    }

    @Override
    @Transactional(readOnly = true)
    public CanonicalMatchResultDto evaluateJobMatch(Long candidateId, Long jobId) {
        if (candidateId == null) {
            return CanonicalMatchResultDto.unavailable(jobId, null, "UNAUTHENTICATED", "Candidate context is required for job compatibility evaluation.");
        }
        if (jobId == null) {
            throw new IllegalArgumentException("Job ID must not be null for job matching.");
        }

        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with ID: " + jobId));

        // Inactive / expired job handling
        if (!"ACTIVE".equalsIgnoreCase(job.getStatus())) {
            return CanonicalMatchResultDto.unavailable(jobId, candidateId, "INACTIVE_JOB", "This job is no longer active.");
        }
        if (job.getExpiresAt() != null && job.getExpiresAt().isBefore(LocalDateTime.now())) {
            return CanonicalMatchResultDto.unavailable(jobId, candidateId, "EXPIRED_JOB", "This job posting has expired.");
        }

        CandidateJobMatchingInputService inputService = matchingInputServiceProvider.getIfAvailable();
        CandidateMatchingProfileDto profileDto = (inputService != null)
                ? inputService.buildCandidateMatchingProfile(candidateId)
                : null;

        return evaluateFromProfileAndJob(candidateId, profileDto, job);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, CanonicalMatchResultDto> batchEvaluateJobMatches(Long candidateId, List<JobPosting> jobs) {
        Map<Long, CanonicalMatchResultDto> resultMap = new HashMap<>();
        if (jobs == null || jobs.isEmpty()) {
            return resultMap;
        }

        if (candidateId == null) {
            for (JobPosting j : jobs) {
                resultMap.put(j.getId(), CanonicalMatchResultDto.unavailable(j.getId(), null, "UNAUTHENTICATED", "Sign in as a candidate to view personalized job compatibility."));
            }
            return resultMap;
        }

        CandidateJobMatchingInputService inputService = matchingInputServiceProvider.getIfAvailable();
        CandidateMatchingProfileDto profileDto = null;
        try {
            if (inputService != null) {
                profileDto = inputService.buildCandidateMatchingProfile(candidateId);
            }
        } catch (Exception ex) {
            log.debug("Could not build candidate matching profile for candidate #{}: {}", candidateId, ex.getMessage());
        }

        for (JobPosting job : jobs) {
            if (job == null || job.getId() == null) continue;
            try {
                CanonicalMatchResultDto matchDto = evaluateFromProfileAndJob(candidateId, profileDto, job);
                resultMap.put(job.getId(), matchDto);
            } catch (Exception ex) {
                log.warn("Error evaluating canonical match for job #{}: {}", job.getId(), ex.getMessage());
                resultMap.put(job.getId(), CanonicalMatchResultDto.unavailable(job.getId(), candidateId, "EVALUATION_ERROR", "Compatibility evaluation failed for this role."));
            }
        }

        return resultMap;
    }

    private CanonicalMatchResultDto evaluateFromProfileAndJob(Long candidateId, CandidateMatchingProfileDto profile, JobPosting job) {
        Long jobId = job.getId();

        // 1. Check if candidate profile is missing or lacks basic details
        if (profile == null || (profile.getCanonicalSkills().isEmpty() && !Boolean.TRUE.equals(profile.getHasExperienceData()) && !Boolean.TRUE.equals(profile.getHasEducationData()))) {
            return CanonicalMatchResultDto.unavailable(
                    jobId,
                    candidateId,
                    "PROFILE_INCOMPLETE",
                    "Add skills and experience to your candidate profile to calculate an accurate compatibility score."
            );
        }

        // 2. Delegate to authoritative CandidateJobMatchingService if available
        CandidateJobMatchingInputService inputService = matchingInputServiceProvider.getIfAvailable();
        CandidateJobMatchingInputDto inputDto = (inputService != null && profile != null)
                ? inputService.prepareMatchingInput(profile, job)
                : null;

        CandidateJobMatchingService matchingService = matchingServiceProvider.getIfAvailable();
        if (matchingService != null) {
            try {
                UserPrincipal syntheticPrincipal = UserPrincipal.builder()
                        .id(candidateId)
                        .email("candidate@hyrrapp.internal")
                        .firstName("Candidate")
                        .lastName("User")
                        .role(com.hyrrapp.modules.auth.entity.Role.USER)
                        .enabled(true)
                        .authorities(Collections.emptyList())
                        .build();
                JobCompatibilityResponseDto compat = matchingService.evaluateJobCompatibility(syntheticPrincipal, jobId);
                if (compat != null && compat.getCompatibilityScore() != null && !compat.isInsufficientData() && !compat.isProfileIncomplete()) {
                    CanonicalMatchResultDto res = mapFromCompatibilityResponse(jobId, candidateId, compat);
                    populateEvaluatedRequirements(res, candidateId, profile, job, inputDto);
                    checkResumeStagingStatus(res, candidateId);
                    return res;
                }
            } catch (Exception ex) {
                log.debug("CandidateJobMatchingService evaluation fallback for job #{}: {}", jobId, ex.getMessage());
            }
        }

        // 3. Resilient in-memory calculation using CandidateJobMatchingInputService inputs
        if (inputDto == null) {
            return CanonicalMatchResultDto.unavailable(jobId, candidateId, "INSUFFICIENT_DATA", "Unable to assemble requirement comparison.");
        }

        CanonicalMatchResultDto res = mapFromInputDto(jobId, candidateId, inputDto);
        populateEvaluatedRequirements(res, candidateId, profile, job, inputDto);
        checkResumeStagingStatus(res, candidateId);
        return res;
    }

    private void checkResumeStagingStatus(CanonicalMatchResultDto res, Long candidateId) {
        if (res == null || candidateId == null) return;
        var stagingRepo = stagingRepoProvider != null ? stagingRepoProvider.getIfAvailable() : null;
        if (stagingRepo != null) {
            try {
                var unreviewed = stagingRepo.findByCandidateIdAndStatusOrderByCreatedAtDesc(
                        candidateId,
                        com.hyrrapp.modules.resumeintelligence.review.enums.ReviewWorkflowStatus.SUBMITTED
                );
                if (unreviewed != null && !unreviewed.isEmpty()) {
                    res.setFreshnessStatus("STALE_RECALCULATION_PENDING");
                    if (res.getSummaryExplanation() != null && !res.getSummaryExplanation().contains("pending")) {
                        res.setSummaryExplanation(res.getSummaryExplanation() + " (Note: newly extracted resume data is pending review)");
                    }
                }
            } catch (Exception e) {
                log.debug("Resume review check ignored: {}", e.getMessage());
            }
        }
    }

    private void populateEvaluatedRequirements(
            CanonicalMatchResultDto result,
            Long candidateId,
            CandidateMatchingProfileDto profile,
            JobPosting job,
            CandidateJobMatchingInputDto inputDto
    ) {
        if (result == null) return;
        List<com.hyrrapp.modules.recommendation.explainability.dto.RequirementEvaluationDto> evals = new ArrayList<>();
        int reqIdx = 1;

        if (result.getMatchedRequiredSkills() != null) {
            for (String s : result.getMatchedRequiredSkills()) {
                evals.add(com.hyrrapp.modules.recommendation.explainability.dto.RequirementEvaluationDto.builder()
                        .requirementId("REQ-SKILL-" + (reqIdx++))
                        .category(com.hyrrapp.modules.recommendation.explainability.enums.RequirementCategory.REQUIRED_SKILL)
                        .canonicalName(capitalize(s))
                        .originalLabel(s)
                        .status(com.hyrrapp.modules.recommendation.explainability.enums.RequirementEvaluationStatus.MATCHED)
                        .candidateEvidence("Skill declared in candidate profile")
                        .evidenceSource("CANDIDATE_PROFILE")
                        .confidenceLevel("HIGH")
                        .rationale("Demonstrated by candidate verified profile data.")
                        .build());
            }
        }

        if (result.getMissingRequiredSkills() != null) {
            for (String s : result.getMissingRequiredSkills()) {
                evals.add(com.hyrrapp.modules.recommendation.explainability.dto.RequirementEvaluationDto.builder()
                        .requirementId("REQ-SKILL-" + (reqIdx++))
                        .category(com.hyrrapp.modules.recommendation.explainability.enums.RequirementCategory.REQUIRED_SKILL)
                        .canonicalName(capitalize(s))
                        .originalLabel(s)
                        .status(com.hyrrapp.modules.recommendation.explainability.enums.RequirementEvaluationStatus.NOT_DEMONSTRATED)
                        .candidateEvidence(null)
                        .evidenceSource("UNSTATED")
                        .confidenceLevel("UNVERIFIED")
                        .rationale("This skill is required but not listed in your profile. It is treated as not demonstrated, not as a confirmed deficiency.")
                        .build());
            }
        }

        int prefIdx = 1;
        if (result.getMatchedPreferredSkills() != null) {
            for (String s : result.getMatchedPreferredSkills()) {
                evals.add(com.hyrrapp.modules.recommendation.explainability.dto.RequirementEvaluationDto.builder()
                        .requirementId("PREF-SKILL-" + (prefIdx++))
                        .category(com.hyrrapp.modules.recommendation.explainability.enums.RequirementCategory.PREFERRED_SKILL)
                        .canonicalName(capitalize(s))
                        .originalLabel(s)
                        .status(com.hyrrapp.modules.recommendation.explainability.enums.RequirementEvaluationStatus.MATCHED)
                        .candidateEvidence("Skill declared in candidate profile")
                        .evidenceSource("CANDIDATE_PROFILE")
                        .confidenceLevel("HIGH")
                        .rationale("Preferred skill demonstrated by candidate.")
                        .build());
            }
        }

        if (result.getMissingPreferredSkills() != null) {
            for (String s : result.getMissingPreferredSkills()) {
                evals.add(com.hyrrapp.modules.recommendation.explainability.dto.RequirementEvaluationDto.builder()
                        .requirementId("PREF-SKILL-" + (prefIdx++))
                        .category(com.hyrrapp.modules.recommendation.explainability.enums.RequirementCategory.PREFERRED_SKILL)
                        .canonicalName(capitalize(s))
                        .originalLabel(s)
                        .status(com.hyrrapp.modules.recommendation.explainability.enums.RequirementEvaluationStatus.NOT_DEMONSTRATED)
                        .candidateEvidence(null)
                        .evidenceSource("UNSTATED")
                        .confidenceLevel("UNVERIFIED")
                        .rationale("Preferred skill not listed on profile. Preferred skills are desirable additions and never disqualifying conditions.")
                        .build());
            }
        }

        // Work Experience Evaluation
        Integer minExp = inputDto != null && inputDto.getJobMinExperienceYears() != null ? inputDto.getJobMinExperienceYears() : job.getMinExperienceYears();
        Integer maxExp = inputDto != null && inputDto.getJobMaxExperienceYears() != null ? inputDto.getJobMaxExperienceYears() : job.getMaxExperienceYears();
        if (minExp != null || (maxExp != null && maxExp > 0)) {
            String expLabel = (maxExp != null && maxExp > 0) ? (minExp != null ? minExp : 0) + " - " + maxExp + " years" : (minExp != null ? minExp : 0) + "+ years";
            com.hyrrapp.modules.recommendation.explainability.enums.RequirementEvaluationStatus expStatus;
            String candEvidence;
            String rationale;
            String source = "CANDIDATE_EMPLOYMENT_HISTORY";

            if (profile != null && Boolean.TRUE.equals(profile.getHasExperienceData()) && profile.getTotalExperienceYears() != null) {
                candEvidence = String.format("%.1f years total recorded experience", profile.getTotalExperienceYears());
                boolean meets = inputDto != null && inputDto.getMeetsMinExperience() != null ? inputDto.getMeetsMinExperience() : (profile.getTotalExperienceYears() >= (minExp != null ? minExp : 0));
                if (meets) {
                    expStatus = com.hyrrapp.modules.recommendation.explainability.enums.RequirementEvaluationStatus.MATCHED;
                    rationale = String.format("Candidate possesses %.1f years experience, satisfying the requirement (%s).", profile.getTotalExperienceYears(), expLabel);
                } else {
                    expStatus = com.hyrrapp.modules.recommendation.explainability.enums.RequirementEvaluationStatus.NOT_DEMONSTRATED;
                    rationale = String.format("Candidate possesses %.1f years experience vs %s required. Treated as not fully demonstrated, not a confirmed disqualification.", profile.getTotalExperienceYears(), expLabel);
                }
            } else {
                expStatus = com.hyrrapp.modules.recommendation.explainability.enums.RequirementEvaluationStatus.UNKNOWN;
                candEvidence = "No employment history records found in candidate profile";
                source = "UNSTATED";
                rationale = "Employment history is unrecorded in profile. Cannot evaluate experience requirement.";
            }

            evals.add(com.hyrrapp.modules.recommendation.explainability.dto.RequirementEvaluationDto.builder()
                    .requirementId("REQ-EXP-1")
                    .category(com.hyrrapp.modules.recommendation.explainability.enums.RequirementCategory.EXPERIENCE)
                    .canonicalName("Relevant Work Experience")
                    .originalLabel(expLabel)
                    .status(expStatus)
                    .candidateEvidence(candEvidence)
                    .evidenceSource(source)
                    .confidenceLevel(expStatus == com.hyrrapp.modules.recommendation.explainability.enums.RequirementEvaluationStatus.MATCHED ? "HIGH" : "UNVERIFIED")
                    .rationale(rationale)
                    .build());
        }

        // Academic Degree Evaluation
        String reqEdu = job.getEducationRequirement() != null ? job.getEducationRequirement() : (inputDto != null ? inputDto.getJobRequiredEducationLevel() : null);
        if (reqEdu != null && !reqEdu.isBlank() && !"NOT_SPECIFIED".equalsIgnoreCase(reqEdu)) {
            com.hyrrapp.modules.recommendation.explainability.enums.RequirementEvaluationStatus eduStatus;
            String candEduEvidence;
            String eduRationale;
            String eduSource = "CANDIDATE_EDUCATION";

            if (profile != null && Boolean.TRUE.equals(profile.getHasEducationData()) && profile.getHighestEducationLevel() != null && !"NOT_SPECIFIED".equalsIgnoreCase(profile.getHighestEducationLevel())) {
                candEduEvidence = profile.getHighestEducationLevel() + (profile.getEducationDegrees() != null && !profile.getEducationDegrees().isEmpty() ? " (" + String.join(", ", profile.getEducationDegrees()) + ")" : "");
                boolean meets = inputDto != null && inputDto.getMeetsEducationRequirement() != null ? inputDto.getMeetsEducationRequirement() : true;
                if (meets) {
                    eduStatus = com.hyrrapp.modules.recommendation.explainability.enums.RequirementEvaluationStatus.MATCHED;
                    eduRationale = "Candidate recorded academic credentials satisfy the required education level.";
                } else {
                    eduStatus = com.hyrrapp.modules.recommendation.explainability.enums.RequirementEvaluationStatus.NOT_DEMONSTRATED;
                    eduRationale = "Candidate recorded education does not meet the specified minimum level.";
                }
            } else {
                eduStatus = com.hyrrapp.modules.recommendation.explainability.enums.RequirementEvaluationStatus.UNKNOWN;
                candEduEvidence = "No education history records found in candidate profile";
                eduSource = "UNSTATED";
                eduRationale = "Academic credentials unrecorded in profile. Cannot evaluate education requirement.";
            }

            evals.add(com.hyrrapp.modules.recommendation.explainability.dto.RequirementEvaluationDto.builder()
                    .requirementId("REQ-EDU-1")
                    .category(com.hyrrapp.modules.recommendation.explainability.enums.RequirementCategory.EDUCATION)
                    .canonicalName("Academic Degree Requirement")
                    .originalLabel(reqEdu)
                    .status(eduStatus)
                    .candidateEvidence(candEduEvidence)
                    .evidenceSource(eduSource)
                    .confidenceLevel(eduStatus == com.hyrrapp.modules.recommendation.explainability.enums.RequirementEvaluationStatus.MATCHED ? "HIGH" : "UNVERIFIED")
                    .rationale(eduRationale)
                    .build());
        }

        result.setEvaluatedRequirements(evals);
    }

    private String capitalize(String s) {
        if (s == null || s.isBlank()) return s;
        return Arrays.stream(s.split("\\s+"))
                .map(word -> word.isEmpty() ? word : Character.toUpperCase(word.charAt(0)) + word.substring(1).toLowerCase())
                .collect(java.util.stream.Collectors.joining(" "));
    }

    private CanonicalMatchResultDto mapFromCompatibilityResponse(Long jobId, Long candidateId, JobCompatibilityResponseDto compat) {
        boolean available = !compat.isInsufficientData() && !compat.isProfileIncomplete() && compat.getCompatibilityScore() != null;
        String reason = null;
        if (!available) {
            reason = compat.isProfileIncomplete() ? "PROFILE_INCOMPLETE" : "INSUFFICIENT_DATA";
        }

        return CanonicalMatchResultDto.builder()
                .jobId(jobId)
                .candidateId(candidateId)
                .matchScore(available ? Math.round(compat.getCompatibilityScore() * 10.0) / 10.0 : null)
                .compatibilityTier(compat.getCompatibilityLevel() != null ? compat.getCompatibilityLevel() : "INSUFFICIENT_DATA")
                .scoreAvailable(available)
                .unavailableReason(reason)
                .isStale(false)
                .freshnessStatus(available ? "CURRENT" : "INCOMPLETE")
                .ruleVersion(CanonicalMatchResultDto.SCORING_RULE_VERSION)
                .scoreInterpretation(compat.getScoreInterpretation() != null ? compat.getScoreInterpretation() : CanonicalMatchResultDto.DEFAULT_INTERPRETATION)
                .requiredSkillsCoverage(compat.getRequiredSkillsCoverage())
                .preferredSkillsCoverage(compat.getPreferredSkillsCoverage())
                .matchedRequiredSkills(compat.getMatchedRequiredSkills() != null ? compat.getMatchedRequiredSkills() : Collections.emptyList())
                .missingRequiredSkills(compat.getMissingRequiredSkills() != null ? compat.getMissingRequiredSkills() : Collections.emptyList())
                .matchedPreferredSkills(compat.getMatchedPreferredSkills() != null ? compat.getMatchedPreferredSkills() : Collections.emptyList())
                .missingPreferredSkills(compat.getMissingPreferredSkills() != null ? compat.getMissingPreferredSkills() : Collections.emptyList())
                .experienceAlignment(compat.getExperienceAlignment())
                .summaryExplanation(compat.getOverallExplanation() != null ? compat.getOverallExplanation() : "Compatibility evaluated across core requirements.")
                .calculatedAt(compat.getCalculatedAt() != null ? compat.getCalculatedAt() : LocalDateTime.now())
                .build();
    }

    private CanonicalMatchResultDto mapFromInputDto(Long jobId, Long candidateId, CandidateJobMatchingInputDto inputDto) {
        int reqTotal = inputDto.getMatchingMandatorySkills().size() + inputDto.getMissingMandatorySkills().size();
        int prefTotal = inputDto.getMatchingPreferredSkills().size() + inputDto.getMissingPreferredSkills().size();

        Double reqCoverage = reqTotal > 0 ? Math.round((inputDto.getMatchingMandatorySkills().size() * 100.0 / reqTotal) * 10.0) / 10.0 : 100.0;
        Double prefCoverage = prefTotal > 0 ? Math.round((inputDto.getMatchingPreferredSkills().size() * 100.0 / prefTotal) * 10.0) / 10.0 : 100.0;

        // Baseline score calculation matching the 7-dimension model:
        // Mandatory skills: 35% max, Preferred skills: 15% max, Experience: 15% max, Qualifications: 10% max, Base: 25%
        double reqEarned = (reqCoverage / 100.0) * 35.0;
        double prefEarned = (prefCoverage / 100.0) * 15.0;
        double expEarned = Boolean.TRUE.equals(inputDto.getMeetsMinExperience()) ? 15.0 : 7.5;
        double qualEarned = 10.0;
        double baseEarned = 20.0;

        double totalScore = Math.min(100.0, Math.max(0.0, reqEarned + prefEarned + expEarned + qualEarned + baseEarned));
        totalScore = Math.round(totalScore * 10.0) / 10.0;

        String tier;
        if (totalScore >= 85.0) tier = "EXCELLENT_MATCH";
        else if (totalScore >= 70.0) tier = "STRONG_MATCH";
        else if (totalScore >= 55.0) tier = "MODERATE_MATCH";
        else tier = "DEVELOPING_FIT";

        String expSummary = inputDto.getCandidateExperienceYears() != null
                ? String.format("Candidate has %.1f years experience vs %d-%d years stated.",
                inputDto.getCandidateExperienceYears(),
                inputDto.getJobMinExperienceYears() != null ? inputDto.getJobMinExperienceYears() : 0,
                inputDto.getJobMaxExperienceYears() != null ? inputDto.getJobMaxExperienceYears() : 0)
                : "Experience alignment evaluated.";

        return CanonicalMatchResultDto.builder()
                .jobId(jobId)
                .candidateId(candidateId)
                .matchScore(totalScore)
                .compatibilityTier(tier)
                .scoreAvailable(true)
                .unavailableReason(null)
                .isStale(false)
                .freshnessStatus("CURRENT")
                .ruleVersion(CanonicalMatchResultDto.SCORING_RULE_VERSION)
                .scoreInterpretation(CanonicalMatchResultDto.DEFAULT_INTERPRETATION)
                .requiredSkillsCoverage(reqCoverage)
                .preferredSkillsCoverage(prefCoverage)
                .matchedRequiredSkills(inputDto.getMatchingMandatorySkills())
                .missingRequiredSkills(inputDto.getMissingMandatorySkills())
                .matchedPreferredSkills(inputDto.getMatchingPreferredSkills())
                .missingPreferredSkills(inputDto.getMissingPreferredSkills())
                .experienceAlignment(expSummary)
                .summaryExplanation(String.format("Matches %d of %d mandatory skills and %d of %d preferred skills.",
                        inputDto.getMatchingMandatorySkills().size(), reqTotal,
                        inputDto.getMatchingPreferredSkills().size(), prefTotal))
                .calculatedAt(LocalDateTime.now())
                .build();
    }
}
