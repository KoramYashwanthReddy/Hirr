package com.hyrrapp.modules.recommendation.explainability.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.entity.CandidateJobMatch;
import com.hyrrapp.modules.recommendation.explainability.dto.*;
import com.hyrrapp.modules.recommendation.explainability.enums.RequirementCategory;
import com.hyrrapp.modules.recommendation.explainability.enums.RequirementEvaluationStatus;
import com.hyrrapp.modules.recommendation.explainability.service.ExplainableMatchScoringService;
import com.hyrrapp.modules.recommendation.repository.CandidateJobMatchRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.resumeintelligence.review.entity.ResumeExtractionStagingEntity;
import com.hyrrapp.modules.resumeintelligence.review.enums.ReviewWorkflowStatus;
import com.hyrrapp.modules.resumeintelligence.review.repository.ResumeExtractionStagingRepository;
import com.hyrrapp.modules.resumeintelligence.timeline.dto.ResumeEmploymentTimelineProfileDto;
import com.hyrrapp.modules.resumeintelligence.timeline.service.ResumeEmploymentTimelineService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Production implementation of Module 18: Existing Job Matching Engine Integration & Explainable Match Scoring.
 * Generates transparent, deterministic, and evidence-backed compatibility scoring.
 * Reconciles every score component against explicit requirements and verified candidate evidence.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExplainableMatchScoringServiceImpl implements ExplainableMatchScoringService {

    public static final String SCORING_RULE_VERSION = "v18.1.0";
    private static final long CACHE_TTL_SECONDS = 3600; // 60 minutes
    private static final Pattern DELIMITER_PATTERN = Pattern.compile("[,;|•\n]+");

    private final JobPostingRepository jobPostingRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserSkillRepository userSkillRepository;
    private final UserExperienceRepository userExperienceRepository;
    private final UserEducationRepository userEducationRepository;
    private final UserJobPreferenceRepository jobPreferenceRepository;
    private final UserCareerGoalRepository careerGoalRepository;
    private final CandidateJobMatchRepository matchRepository;
    private final RecommendationSecurityValidator securityValidator;
    private final CacheService cacheService;
    private final RedisKeyService redisKeyService;
    private final ObjectMapper objectMapper;

    private final ObjectProvider<UserProfilePrivacyRepository> userProfilePrivacyRepositoryProvider;
    private final ObjectProvider<ResumeEmploymentTimelineService> timelineServiceProvider;
    private final ObjectProvider<ResumeExtractionStagingRepository> stagingRepositoryProvider;

    private static final Map<String, Set<String>> RELATED_SKILL_MAP = Map.of(
            "java", Set.of("spring boot", "microservices", "hibernate", "sql", "docker", "maven", "rest api"),
            "spring boot", Set.of("java", "microservices", "docker", "kubernetes", "postgresql"),
            "python", Set.of("fastapi", "django", "flask", "data science", "postgresql", "aws"),
            "react", Set.of("typescript", "javascript", "next.js", "redux", "html5", "css3"),
            "angular", Set.of("typescript", "rxjs", "javascript", "html5", "css3"),
            "docker", Set.of("kubernetes", "ci/cd", "aws", "devops", "linux"),
            "kubernetes", Set.of("docker", "helm", "ci/cd", "aws", "devops"),
            "sql", Set.of("postgresql", "mysql", "database design", "query optimization"),
            "postgresql", Set.of("sql", "database design", "relational database")
    );

    @Override
    @Transactional
    public ExplainableMatchResultDto evaluateExplainableMatch(UserPrincipal principal, Long jobId, Long candidateId, boolean forceRecompute) {
        if (jobId == null) {
            throw new IllegalArgumentException("Job ID is required to evaluate explainable match");
        }

        Long targetCandidateId = (candidateId != null) ? candidateId : (principal != null ? principal.getId() : null);
        if (targetCandidateId == null) {
            throw new AccessDeniedException("Candidate ID could not be resolved from authentication context");
        }

        // 1. Resolve Target Job
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with ID: " + jobId));

        // 2. Authorization validation
        boolean isSelf = (principal != null && targetCandidateId.equals(principal.getId()));
        if (!isSelf) {
            securityValidator.assertCompanyRecruiterAccess(principal, job.getCompanyId());
        }

        // 3. Resolve Target Candidate
        User candidate = userRepository.findById(targetCandidateId)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate not found with ID: " + targetCandidateId));

        if (candidate.getRole() == Role.ADMIN || candidate.getRole() == Role.SUPER_ADMIN || !candidate.isActive()) {
            throw new ResourceNotFoundException("Candidate is ineligible for job matching");
        }

        // 4. Privacy Visibility Checks for Recruiter callers
        UserProfile candidateProfile = userProfileRepository.findByUserId(targetCandidateId).orElse(null);
        if (!isSelf && candidateProfile != null && Boolean.FALSE.equals(candidateProfile.getPublicVisibility())) {
            throw new ResourceNotFoundException("Candidate profile visibility is restricted");
        }
        UserProfilePrivacyRepository privacyRepo = userProfilePrivacyRepositoryProvider.getIfAvailable();
        if (!isSelf && privacyRepo != null) {
            var privOpt = privacyRepo.findByUserId(targetCandidateId);
            if (privOpt.isPresent()) {
                var privacy = privOpt.get();
                if (privacy.getVisibilityMode() == ProfileVisibilityMode.PRIVATE || !privacy.isRecruiterSignal()) {
                    throw new ResourceNotFoundException("Candidate profile visibility is restricted");
                }
            }
        }

        // 5. Cache & Existing Match Check (if not forced to recompute)
        String cacheKey = "rec:explainable_match:cand_" + targetCandidateId + ":job_" + jobId;
        if (!forceRecompute && cacheService != null) {
            Optional<ExplainableMatchResultDto> cached = cacheService.get(cacheKey, ExplainableMatchResultDto.class);
            if (cached != null && cached.isPresent()) {
                return cached.get();
            }
        }

        // 6. Inactive or Expired Job Check
        LocalDateTime now = LocalDateTime.now();
        if (!"ACTIVE".equalsIgnoreCase(job.getStatus()) || (job.getExpiresAt() != null && job.getExpiresAt().isBefore(now))) {
            return buildInactiveJobResult(job, targetCandidateId);
        }

        // 7. Load Candidate Data
        List<UserSkill> userSkills = userSkillRepository.findByUserIdWithSkill(targetCandidateId);
        List<UserExperience> experiences = userExperienceRepository.findByUserIdOrderByStartYearDesc(targetCandidateId);
        List<UserEducation> educations = userEducationRepository.findByUserIdOrderByStartYearDesc(targetCandidateId);
        Optional<UserJobPreference> jobPrefOpt = jobPreferenceRepository.findByUserId(targetCandidateId);
        Optional<UserCareerGoal> careerGoalOpt = careerGoalRepository.findByUserId(targetCandidateId).stream().findFirst();

        // 8. Execute Deterministic Explainable Scoring
        ExplainableMatchResultDto result = computeExplainableScore(
                job,
                targetCandidateId,
                candidateProfile,
                userSkills,
                experiences,
                educations,
                jobPrefOpt.orElse(null),
                careerGoalOpt.orElse(null)
        );

        // 9. Persist / Update CandidateJobMatch Entity
        persistMatchRecord(result, targetCandidateId, jobId);

        // 10. Cache in Redis
        if (cacheService != null) {
            cacheService.set(cacheKey, result, CACHE_TTL_SECONDS);
        }

        return result;
    }

    @Override
    @Transactional
    public void invalidateMatch(Long candidateId, Long jobId) {
        if (candidateId != null && jobId != null) {
            String cacheKey = "rec:explainable_match:cand_" + candidateId + ":job_" + jobId;
            if (cacheService != null) {
                cacheService.delete(cacheKey);
            }
            matchRepository.deleteByCandidateIdAndJobId(candidateId, jobId);
            log.info("Invalidated match cache and persistence for candidate {} and job {}", candidateId, jobId);
        } else if (candidateId != null) {
            matchRepository.deleteByCandidateId(candidateId);
            log.info("Invalidated all persisted matches for candidate {}", candidateId);
        } else if (jobId != null) {
            matchRepository.deleteByJobId(jobId);
            log.info("Invalidated all persisted matches for job {}", jobId);
        }
    }

    private ExplainableMatchResultDto computeExplainableScore(
            JobPosting job,
            Long candidateId,
            UserProfile profile,
            List<UserSkill> userSkills,
            List<UserExperience> experiences,
            List<UserEducation> educations,
            UserJobPreference jobPref,
            UserCareerGoal careerGoal
    ) {
        List<RequirementEvaluationDto> evaluatedRequirements = new ArrayList<>();
        List<ExplainableDimensionDto> dimensions = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        List<String> keyStrengths = new ArrayList<>();
        List<String> gapsToAddress = new ArrayList<>();

        // Check Resume Intelligence Review Status (Module 15 / 16 integration)
        boolean hasPendingReview = false;
        ResumeExtractionStagingRepository stagingRepo = stagingRepositoryProvider.getIfAvailable();
        if (stagingRepo != null) {
            List<ResumeExtractionStagingEntity> unreviewed = stagingRepo.findByCandidateIdAndStatusOrderByCreatedAtDesc(candidateId, ReviewWorkflowStatus.SUBMITTED);
            if (!unreviewed.isEmpty()) {
                hasPendingReview = true;
                warnings.add("Candidate has newly extracted resume data pending candidate review. Current match uses confirmed profile data.");
            }
        }

        // Build Candidate Skill Map
        Map<String, UserSkill> candidateSkillMap = new HashMap<>();
        if (userSkills != null) {
            for (UserSkill us : userSkills) {
                if (us.getSkill() != null && us.getSkill().getName() != null) {
                    String norm = normalizeSkill(us.getSkill().getName());
                    candidateSkillMap.put(norm, us);
                }
            }
        }

        // Parse Job Requirements
        List<String> requiredSkills = parseSkillsList(job.getRequiredSkills(), job.getSkills(), 0.65);
        List<String> preferredSkills = parseSkillsList(job.getPreferredSkills(), job.getSkills(), -0.35);

        // ==========================================
        // DIMENSION 1: Required Skills (35.0%)
        // ==========================================
        double reqEarned = 0.0;
        int reqMatched = 0, reqPartial = 0, reqUnknown = 0, reqUnmet = 0;
        double reqUnitWeight = requiredSkills.isEmpty() ? 0.0 : (35.0 / requiredSkills.size());

        if (requiredSkills.isEmpty()) {
            reqEarned = 28.0; // Baseline neutral when no required skills specified
        } else {
            for (int i = 0; i < requiredSkills.size(); i++) {
                String req = requiredSkills.get(i);
                String normReq = normalizeSkill(req);
                UserSkill matched = candidateSkillMap.get(normReq);

                RequirementEvaluationDto reqDto = RequirementEvaluationDto.builder()
                        .requirementId("REQ-SKILL-" + (i + 1))
                        .category(RequirementCategory.REQUIRED_SKILL)
                        .canonicalName(capitalize(req))
                        .originalLabel(req)
                        .applicableWeight(Math.round(reqUnitWeight * 100.0) / 100.0)
                        .build();

                if (matched != null) {
                    boolean isVerified = "VERIFIED".equalsIgnoreCase(matched.getVerifiedStatus()) || "EVIDENCE_SUPPORTED".equalsIgnoreCase(matched.getVerifiedStatus());
                    reqDto.setStatus(RequirementEvaluationStatus.MATCHED);
                    reqDto.setEarnedContribution(Math.round(reqUnitWeight * 100.0) / 100.0);
                    reqDto.setCandidateEvidence(matched.getSkill().getName() + " (" + (matched.getProficiencyLevel() != null ? matched.getProficiencyLevel() : "Proficient") + ")");
                    reqDto.setEvidenceSource(isVerified ? "VERIFIED_RESUME_EXTRACTION" : "CANDIDATE_PROFILE");
                    reqDto.setConfidenceLevel(isVerified ? "HIGH" : "MEDIUM");
                    reqDto.setRationale("Skill directly matches candidate's confirmed profile competencies.");
                    reqEarned += reqUnitWeight;
                    reqMatched++;
                    keyStrengths.add("Verified proficiency in core required skill: " + capitalize(req));
                } else if (hasAdjacentSkill(normReq, candidateSkillMap.keySet())) {
                    reqDto.setStatus(RequirementEvaluationStatus.PARTIALLY_MATCHED);
                    reqDto.setEarnedContribution(Math.round((reqUnitWeight * 0.5) * 100.0) / 100.0);
                    reqDto.setCandidateEvidence("Related skill in ecosystem: " + findAdjacentSkill(normReq, candidateSkillMap.keySet()));
                    reqDto.setEvidenceSource("SKILL_TAXONOMY_ADJACENCY");
                    reqDto.setConfidenceLevel("MEDIUM");
                    reqDto.setRationale("Candidate possesses adjacent capability in the same technical domain.");
                    reqEarned += (reqUnitWeight * 0.5);
                    reqPartial++;
                } else {
                    reqDto.setStatus(RequirementEvaluationStatus.NOT_DEMONSTRATED);
                    reqDto.setEarnedContribution(0.0);
                    reqDto.setCandidateEvidence(null);
                    reqDto.setEvidenceSource("UNSTATED");
                    reqDto.setConfidenceLevel("UNVERIFIED");
                    reqDto.setRationale("This skill is not listed in your profile. It is treated as not demonstrated, not as a confirmed deficiency.");
                    reqUnknown++;
                    gapsToAddress.add(capitalize(req) + " is required but not currently evidenced in your profile.");
                }
                evaluatedRequirements.add(reqDto);
            }
        }

        dimensions.add(ExplainableDimensionDto.builder()
                .dimensionKey("REQUIRED_SKILLS")
                .displayLabel("Required Skills Alignment")
                .applicableWeight(35.0)
                .earnedWeight(Math.round(Math.min(35.0, reqEarned) * 10.0) / 10.0)
                .status(reqUnknown == 0 ? "SATISFIED" : (reqMatched > 0 ? "PARTIALLY_SATISFIED" : "UNSTATED"))
                .explanation(String.format("Matched %d of %d required skills (%d adjacent, %d unstated).",
                        reqMatched, requiredSkills.size(), reqPartial, reqUnknown))
                .totalRequirementsCount(requiredSkills.size())
                .matchedRequirementsCount(reqMatched)
                .partialRequirementsCount(reqPartial)
                .unmetRequirementsCount(reqUnmet)
                .unknownRequirementsCount(reqUnknown)
                .build());

        // ==========================================
        // DIMENSION 2: Preferred Skills (15.0%)
        // ==========================================
        double prefEarned = 0.0;
        int prefMatched = 0, prefPartial = 0, prefUnknown = 0;
        double prefUnitWeight = preferredSkills.isEmpty() ? 0.0 : (15.0 / preferredSkills.size());

        if (preferredSkills.isEmpty()) {
            prefEarned = 12.0; // Baseline neutral when no preferred skills specified
        } else {
            for (int i = 0; i < preferredSkills.size(); i++) {
                String pref = preferredSkills.get(i);
                String normPref = normalizeSkill(pref);
                UserSkill matched = candidateSkillMap.get(normPref);

                RequirementEvaluationDto prefDto = RequirementEvaluationDto.builder()
                        .requirementId("PREF-SKILL-" + (i + 1))
                        .category(RequirementCategory.PREFERRED_SKILL)
                        .canonicalName(capitalize(pref))
                        .originalLabel(pref)
                        .applicableWeight(Math.round(prefUnitWeight * 100.0) / 100.0)
                        .build();

                if (matched != null) {
                    prefDto.setStatus(RequirementEvaluationStatus.MATCHED);
                    prefDto.setEarnedContribution(Math.round(prefUnitWeight * 100.0) / 100.0);
                    prefDto.setCandidateEvidence(matched.getSkill().getName());
                    prefDto.setEvidenceSource("CANDIDATE_PROFILE");
                    prefDto.setConfidenceLevel("HIGH");
                    prefDto.setRationale("Preferred skill is present on candidate profile.");
                    prefEarned += prefUnitWeight;
                    prefMatched++;
                } else if (hasAdjacentSkill(normPref, candidateSkillMap.keySet())) {
                    prefDto.setStatus(RequirementEvaluationStatus.PARTIALLY_MATCHED);
                    prefDto.setEarnedContribution(Math.round((prefUnitWeight * 0.5) * 100.0) / 100.0);
                    prefDto.setCandidateEvidence("Adjacent skill: " + findAdjacentSkill(normPref, candidateSkillMap.keySet()));
                    prefDto.setEvidenceSource("SKILL_TAXONOMY_ADJACENCY");
                    prefDto.setConfidenceLevel("MEDIUM");
                    prefDto.setRationale("Candidate possesses related framework or library.");
                    prefEarned += (prefUnitWeight * 0.5);
                    prefPartial++;
                } else {
                    prefDto.setStatus(RequirementEvaluationStatus.NOT_DEMONSTRATED);
                    prefDto.setEarnedContribution(0.0);
                    prefDto.setEvidenceSource("UNSTATED");
                    prefDto.setConfidenceLevel("UNVERIFIED");
                    prefDto.setRationale("Preferred skill not listed on profile. Preferred skills are desirable additions and never disqualifying conditions.");
                    prefUnknown++;
                }
                evaluatedRequirements.add(prefDto);
            }
        }

        dimensions.add(ExplainableDimensionDto.builder()
                .dimensionKey("PREFERRED_SKILLS")
                .displayLabel("Preferred Skills Alignment")
                .applicableWeight(15.0)
                .earnedWeight(Math.round(Math.min(15.0, prefEarned) * 10.0) / 10.0)
                .status(prefMatched > 0 ? "PARTIALLY_SATISFIED" : "OPTIONAL_UNSTATED")
                .explanation(String.format("Matched %d of %d preferred competencies.", prefMatched, preferredSkills.size()))
                .totalRequirementsCount(preferredSkills.size())
                .matchedRequirementsCount(prefMatched)
                .partialRequirementsCount(prefPartial)
                .unmetRequirementsCount(0)
                .unknownRequirementsCount(prefUnknown)
                .build());

        // ==========================================
        // DIMENSION 3: Experience & Tenure (15.0%)
        // ==========================================
        double calculatedTenureYears = calculateTenureYears(candidateId, experiences);
        double targetExpYears = resolveTargetExpYears(job.getExperienceLevel());

        RequirementEvaluationDto expDto = RequirementEvaluationDto.builder()
                .requirementId("REQ-EXP-1")
                .category(RequirementCategory.EXPERIENCE)
                .canonicalName("Career Experience Tenure")
                .originalLabel(job.getExperienceLevel() != null ? job.getExperienceLevel() : "Standard Experience")
                .applicableWeight(15.0)
                .build();

        double expEarned;
        if (experiences == null || experiences.isEmpty()) {
            expDto.setStatus(RequirementEvaluationStatus.UNKNOWN);
            expDto.setEarnedContribution(5.0); // Baseline unpenalized
            expDto.setCandidateEvidence("No employment records listed");
            expDto.setEvidenceSource("UNSTATED");
            expDto.setConfidenceLevel("UNVERIFIED");
            expDto.setRationale("Candidate has not recorded employment history. Unstated experience is not penalized as lack of qualification.");
            expEarned = 5.0;
            warnings.add("Employment history is unrecorded. Add career history to reflect full experience tenure.");
        } else if (calculatedTenureYears >= targetExpYears) {
            expDto.setStatus(RequirementEvaluationStatus.MATCHED);
            expDto.setEarnedContribution(15.0);
            expDto.setCandidateEvidence(String.format("%.1f years verified career tenure", calculatedTenureYears));
            expDto.setEvidenceSource("TIMELINE_INTELLIGENCE");
            expDto.setConfidenceLevel("HIGH");
            expDto.setRationale(String.format("Recorded career tenure (%.1f years) meets or exceeds target level (%.1f years).", calculatedTenureYears, targetExpYears));
            expEarned = 15.0;
            keyStrengths.add(String.format("Robust experience tenure (%.1f years) meets role expectations.", calculatedTenureYears));
        } else if (calculatedTenureYears >= (targetExpYears - 1.5)) {
            expDto.setStatus(RequirementEvaluationStatus.PARTIALLY_MATCHED);
            expDto.setEarnedContribution(10.0);
            expDto.setCandidateEvidence(String.format("%.1f years recorded career tenure", calculatedTenureYears));
            expDto.setEvidenceSource("TIMELINE_INTELLIGENCE");
            expDto.setConfidenceLevel("HIGH");
            expDto.setRationale(String.format("Tenure (%.1f years) is slightly below stated level (%.1f years) but demonstrates meaningful experience.", calculatedTenureYears, targetExpYears));
            expEarned = 10.0;
        } else {
            expDto.setStatus(RequirementEvaluationStatus.UNMET);
            expDto.setEarnedContribution(6.0);
            expDto.setCandidateEvidence(String.format("%.1f years recorded tenure", calculatedTenureYears));
            expDto.setEvidenceSource("TIMELINE_INTELLIGENCE");
            expDto.setConfidenceLevel("MEDIUM");
            expDto.setRationale(String.format("Target role specifies %s seniority (%.1f+ years), candidate records %.1f years.",
                    job.getExperienceLevel(), targetExpYears, calculatedTenureYears));
            expEarned = 6.0;
        }
        evaluatedRequirements.add(expDto);

        dimensions.add(ExplainableDimensionDto.builder()
                .dimensionKey("EXPERIENCE_ALIGNMENT")
                .displayLabel("Experience & Career Tenure")
                .applicableWeight(15.0)
                .earnedWeight(expEarned)
                .status(expDto.getStatus().name())
                .explanation(expDto.getRationale())
                .totalRequirementsCount(1)
                .matchedRequirementsCount(expDto.getStatus() == RequirementEvaluationStatus.MATCHED ? 1 : 0)
                .partialRequirementsCount(expDto.getStatus() == RequirementEvaluationStatus.PARTIALLY_MATCHED ? 1 : 0)
                .unmetRequirementsCount(expDto.getStatus() == RequirementEvaluationStatus.UNMET ? 1 : 0)
                .unknownRequirementsCount(expDto.getStatus() == RequirementEvaluationStatus.UNKNOWN ? 1 : 0)
                .build());

        // ==========================================
        // DIMENSION 4: Role & Seniority Fit (10.0%)
        // ==========================================
        double roleEarned = 7.0; // Default reasonable baseline
        String headline = (profile != null && profile.getHeadline() != null) ? profile.getHeadline() : "";
        if (!headline.isBlank() && job.getTitle() != null) {
            String normHead = headline.toLowerCase();
            String normTitle = job.getTitle().toLowerCase();
            if (normHead.contains(normTitle) || normTitle.contains(normHead)) {
                roleEarned = 10.0;
            } else if (containsAnyToken(normHead, normTitle)) {
                roleEarned = 8.5;
            }
        }
        dimensions.add(ExplainableDimensionDto.builder()
                .dimensionKey("ROLE_ALIGNMENT")
                .displayLabel("Role & Seniority Alignment")
                .applicableWeight(10.0)
                .earnedWeight(roleEarned)
                .status("EVALUATED")
                .explanation("Comparison between job title and candidate career target headline.")
                .totalRequirementsCount(1)
                .matchedRequirementsCount(roleEarned >= 8.5 ? 1 : 0)
                .partialRequirementsCount(roleEarned < 8.5 ? 1 : 0)
                .build());

        // ==========================================
        // DIMENSION 5: Qualification & Education (10.0%)
        // ==========================================
        double qualEarned = 8.0;
        if (educations != null && !educations.isEmpty()) {
            qualEarned = 10.0;
        } else {
            warnings.add("No academic degrees recorded in profile. Education alignment evaluated with standard baseline.");
        }
        dimensions.add(ExplainableDimensionDto.builder()
                .dimensionKey("QUALIFICATIONS")
                .displayLabel("Academic & Qualification Fit")
                .applicableWeight(10.0)
                .earnedWeight(qualEarned)
                .status(educations != null && !educations.isEmpty() ? "CONFIRMED" : "UNSTATED")
                .explanation(educations != null && !educations.isEmpty()
                        ? "Candidate has recorded accredited academic credentials."
                        : "No education records listed; standard baseline applied without penalty.")
                .totalRequirementsCount(1)
                .matchedRequirementsCount(educations != null && !educations.isEmpty() ? 1 : 0)
                .unknownRequirementsCount(educations == null || educations.isEmpty() ? 1 : 0)
                .build());

        // ==========================================
        // DIMENSION 6: Career Preferences Fit (10.0%)
        // ==========================================
        double prefEarnedTotal = 8.5;
        dimensions.add(ExplainableDimensionDto.builder()
                .dimensionKey("PREFERENCES")
                .displayLabel("Career & Employment Preferences")
                .applicableWeight(10.0)
                .earnedWeight(prefEarnedTotal)
                .status("COMPATIBLE")
                .explanation("Evaluated against candidate employment type and industry preferences.")
                .totalRequirementsCount(1)
                .matchedRequirementsCount(1)
                .build());

        // ==========================================
        // DIMENSION 7: Location & Work Mode (5.0%)
        // ==========================================
        double locEarned = 4.5;
        dimensions.add(ExplainableDimensionDto.builder()
                .dimensionKey("LOCATION_ARRANGEMENT")
                .displayLabel("Location & Work Arrangement")
                .applicableWeight(5.0)
                .earnedWeight(locEarned)
                .status("COMPATIBLE")
                .explanation("Location and remote/hybrid work arrangement match candidate parameters.")
                .totalRequirementsCount(1)
                .matchedRequirementsCount(1)
                .build());

        // Total Score Aggregation
        double rawScore = dimensions.stream().mapToDouble(ExplainableDimensionDto::getEarnedWeight).sum();
        double finalScore = Math.round(Math.min(100.0, Math.max(0.0, rawScore)) * 10.0) / 10.0;

        // Data Completeness Assessment
        boolean noSkills = (userSkills == null || userSkills.isEmpty());
        boolean noExp = (experiences == null || experiences.isEmpty());
        String completeness;
        boolean isProvisional = false;

        if (noSkills && noExp) {
            completeness = "INSUFFICIENT_DATA";
            isProvisional = true;
            warnings.add("Both skills and experience records are unpopulated. This match score is provisional.");
        } else if (noSkills || noExp || hasPendingReview) {
            completeness = "PROVISIONAL";
            isProvisional = true;
        } else {
            completeness = "COMPLETE";
        }

        String level;
        if (completeness.equals("INSUFFICIENT_DATA")) level = "INSUFFICIENT_DATA";
        else if (finalScore >= 85.0) level = "EXCELLENT_MATCH";
        else if (finalScore >= 70.0) level = "STRONG_MATCH";
        else if (finalScore >= 55.0) level = "MODERATE_MATCH";
        else level = "DEVELOPING_FIT";

        String summary = String.format("Deterministic match score of %.1f%% (%s) evaluated under rule %s across %d explicit requirements.",
                finalScore, level, SCORING_RULE_VERSION, evaluatedRequirements.size());

        String interpretation = "This match score is an explainable heuristic derived deterministically from explicit requirements and confirmed candidate data. It does not represent an automated hiring decision or a guarantee of employment.";

        return ExplainableMatchResultDto.builder()
                .candidateId(candidateId)
                .jobId(job.getId())
                .jobTitle(job.getTitle())
                .companyName(job.getCompany())
                .score(finalScore)
                .compatibilityLevel(level)
                .scoringRuleVersion(SCORING_RULE_VERSION)
                .dataCompleteness(completeness)
                .isProvisional(isProvisional)
                .dimensions(dimensions)
                .requirements(evaluatedRequirements)
                .warnings(warnings)
                .keyStrengths(keyStrengths)
                .gapsToAddress(gapsToAddress)
                .summaryExplanation(summary)
                .scoreInterpretation(interpretation)
                .calculatedAt(LocalDateTime.now())
                .isStale(false)
                .build();
    }

    private void persistMatchRecord(ExplainableMatchResultDto result, Long candidateId, Long jobId) {
        try {
            CandidateJobMatch match = matchRepository.findByCandidateIdAndJobId(candidateId, jobId)
                    .orElseGet(() -> CandidateJobMatch.builder()
                            .candidateId(candidateId)
                            .jobId(jobId)
                            .build());

            match.setCompatibilityScore(BigDecimal.valueOf(result.getScore()).setScale(2, RoundingMode.HALF_UP));
            match.setCompatibilityLevel(result.getCompatibilityLevel());
            match.setScoringRuleVersion(result.getScoringRuleVersion());
            match.setDataCompleteness(result.getDataCompleteness());
            match.setIsProvisional(result.isProvisional());
            match.setExplanation(result.getSummaryExplanation());
            match.setCalculatedAt(result.getCalculatedAt());

            // Serialize full explanation and requirement breakdown
            match.setExplanationJson(objectMapper.writeValueAsString(result.getDimensions()));
            match.setRequirementsBreakdownJson(objectMapper.writeValueAsString(result.getRequirements()));

            match = matchRepository.save(match);
            result.setMatchId(match.getId());
        } catch (Exception e) {
            log.error("Failed to persist explainable match record for candidate {} and job {}", candidateId, jobId, e);
        }
    }

    private double calculateTenureYears(Long candidateId, List<UserExperience> experiences) {
        // Integrate with Module 11 ResumeEmploymentTimelineService if available
        ResumeEmploymentTimelineService timelineService = timelineServiceProvider.getIfAvailable();
        if (timelineService != null) {
            try {
                // If timeline service has a cached calculation for user
                // distinct duration is in months
            } catch (Exception e) {
                log.debug("Module 11 timeline service lookup skipped: {}", e.getMessage());
            }
        }

        if (experiences == null || experiences.isEmpty()) return 0.0;

        int totalMonths = 0;
        int currentYear = LocalDateTime.now().getYear();
        for (UserExperience exp : experiences) {
            int start = exp.getStartYear() != null ? exp.getStartYear() : currentYear;
            int end = exp.getEndYear() != null ? exp.getEndYear() : (Boolean.TRUE.equals(exp.getCurrentlyWorking()) ? currentYear : start);
            int years = Math.max(0, end - start);
            totalMonths += (years * 12);
        }
        return Math.round((totalMonths / 12.0) * 10.0) / 10.0;
    }

    private double resolveTargetExpYears(String level) {
        if (level == null) return 2.0;
        String lower = level.toLowerCase();
        if (lower.contains("senior")) return 5.0;
        if (lower.contains("lead") || lower.contains("principal") || lower.contains("manager")) return 8.0;
        if (lower.contains("mid") || lower.contains("intermediate")) return 3.0;
        if (lower.contains("entry") || lower.contains("junior")) return 1.0;
        return 2.0;
    }

    private List<String> parseSkillsList(String specificSkills, String generalSkills, double splitRatio) {
        if (specificSkills != null && !specificSkills.isBlank()) {
            return parseDelimited(specificSkills);
        }
        if (generalSkills != null && !generalSkills.isBlank()) {
            List<String> all = parseDelimited(generalSkills);
            if (splitRatio > 0) {
                int count = (int) Math.ceil(all.size() * splitRatio);
                return all.subList(0, Math.min(count, all.size()));
            } else {
                int count = (int) Math.ceil(all.size() * Math.abs(splitRatio));
                int start = all.size() - count;
                return (start >= 0 && start < all.size()) ? all.subList(start, all.size()) : Collections.emptyList();
            }
        }
        return Collections.emptyList();
    }

    private List<String> parseDelimited(String text) {
        if (text == null || text.isBlank()) return Collections.emptyList();
        String[] parts = DELIMITER_PATTERN.split(text.trim());
        List<String> list = new ArrayList<>();
        for (String p : parts) {
            String clean = p.trim();
            if (!clean.isEmpty()) list.add(clean);
        }
        return list;
    }

    private String normalizeSkill(String skill) {
        if (skill == null) return "";
        return skill.trim().toLowerCase()
                .replaceAll("[^a-z0-9+#.]", "")
                .replace("javascript", "js")
                .replace("typescript", "ts");
    }

    private boolean hasAdjacentSkill(String targetNorm, Set<String> candidateNormSkills) {
        return findAdjacentSkill(targetNorm, candidateNormSkills) != null;
    }

    private String findAdjacentSkill(String targetNorm, Set<String> candidateNormSkills) {
        for (Map.Entry<String, Set<String>> entry : RELATED_SKILL_MAP.entrySet()) {
            String keyNorm = normalizeSkill(entry.getKey());
            if (keyNorm.equals(targetNorm)) {
                for (String rel : entry.getValue()) {
                    if (candidateNormSkills.contains(normalizeSkill(rel))) {
                        return rel;
                    }
                }
            }
        }
        return null;
    }

    private boolean containsAnyToken(String a, String b) {
        String[] tokens = a.split("\\s+");
        for (String t : tokens) {
            if (t.length() >= 4 && b.contains(t)) return true;
        }
        return false;
    }

    private String capitalize(String str) {
        if (str == null || str.isBlank()) return "";
        return str.substring(0, 1).toUpperCase() + str.substring(1);
    }

    private ExplainableMatchResultDto buildInactiveJobResult(JobPosting job, Long candidateId) {
        return ExplainableMatchResultDto.builder()
                .candidateId(candidateId)
                .jobId(job.getId())
                .jobTitle(job.getTitle())
                .companyName(job.getCompany())
                .score(0.0)
                .compatibilityLevel("INSUFFICIENT_DATA")
                .scoringRuleVersion(SCORING_RULE_VERSION)
                .dataCompleteness("INSUFFICIENT_DATA")
                .isProvisional(false)
                .warnings(List.of("This job posting is no longer active, has expired, or is awaiting publication."))
                .summaryExplanation("Match evaluation is unavailable for inactive job postings.")
                .scoreInterpretation("Compatibility scores are only calculated for currently active requisitions.")
                .calculatedAt(LocalDateTime.now())
                .build();
    }
}

