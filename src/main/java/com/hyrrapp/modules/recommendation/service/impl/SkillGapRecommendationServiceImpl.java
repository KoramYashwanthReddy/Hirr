package com.hyrrapp.modules.recommendation.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.user.entity.Skill;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserSkill;
import com.hyrrapp.modules.user.repository.SkillRepository;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import com.hyrrapp.modules.user.repository.UserSkillRepository;
import com.hyrrapp.modules.recommendation.dto.CareerGrowthRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.SkillGapRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.UserLearningObjectiveDto;
import com.hyrrapp.modules.recommendation.dto.request.UserLearningObjectiveRequest;
import com.hyrrapp.modules.recommendation.dto.response.CareerReadinessDimensionDto;
import com.hyrrapp.modules.recommendation.dto.response.LearningProgressSummaryDto;
import com.hyrrapp.modules.recommendation.dto.response.SkillGapAnalysisResponseDto;
import com.hyrrapp.modules.recommendation.dto.response.SkillGapDetailDto;
import com.hyrrapp.modules.recommendation.entity.UserLearningObjective;
import com.hyrrapp.modules.recommendation.entity.UserRecommendationPreference;
import com.hyrrapp.modules.recommendation.enums.LearningObjectiveStatus;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.enums.SkillGapStatus;
import com.hyrrapp.modules.recommendation.enums.SkillPriority;
import com.hyrrapp.modules.recommendation.repository.UserLearningObjectiveRepository;
import com.hyrrapp.modules.recommendation.repository.UserRecommendationPreferenceRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.RecommendationConfigService;
import com.hyrrapp.modules.recommendation.service.SkillGapRecommendationService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.UserCareerGoal;
import com.hyrrapp.modules.user.entity.UserExperience;
import com.hyrrapp.modules.user.entity.UserJobPreference;
import com.hyrrapp.modules.user.repository.UserCareerGoalRepository;
import com.hyrrapp.modules.user.repository.UserExperienceRepository;
import com.hyrrapp.modules.user.repository.UserJobPreferenceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Production-grade implementation of Skills Gap, Career Growth & Learning Recommendations (Module 15).
 * Integrates canonical user profiles, skills, job requirements, career readiness scoring, and Redis caching.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SkillGapRecommendationServiceImpl implements SkillGapRecommendationService {

    private final RecommendationSecurityValidator securityValidator;
    private final RecommendationConfigService configService;
    private final UserRecommendationPreferenceRepository preferenceRepository;
    private final UserJobPreferenceRepository jobPreferenceRepository;
    private final UserCareerGoalRepository careerGoalRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserSkillRepository userSkillRepository;
    private final UserExperienceRepository userExperienceRepository;
    private final SkillRepository skillRepository;
    private final JobPostingRepository jobPostingRepository;
    private final UserLearningObjectiveRepository learningObjectiveRepository;
    private final CacheService cacheService;
    private final RedisKeyService redisKeyService;
    private final CacheInvalidationService cacheInvalidationService;

    private static final long CACHE_TTL_SECONDS = 3600; // 60 minutes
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

    @Override
    @Transactional(readOnly = true)
    public SkillGapAnalysisResponseDto analyzeSkillGap(UserPrincipal principal, String targetRole) {
        securityValidator.assertUserNotAdmin(principal);
        Long userId = principal.getId();

        // 1. Check Global Engine and Category Feature Flags
        if (!configService.isEngineEnabled(null) || !configService.isCategoryEnabled(RecommendationCategory.SKILLS, null)) {
            log.info("Skill gap recommendation engine disabled by configuration");
            return buildDisabledResponse("Skill gap recommendation engine is currently disabled by administrator configuration.");
        }

        // 2. Check User Preferences for SKILLS Category Exclusion
        Optional<UserRecommendationPreference> userPrefOpt = preferenceRepository.findByUserId(userId);
        if (userPrefOpt.isPresent()) {
            String excluded = userPrefOpt.get().getExcludedCategories();
            if (excluded != null && excluded.toUpperCase().contains(RecommendationCategory.SKILLS.name())) {
                log.info("User #{} has excluded SKILLS category from recommendations", userId);
                return buildDisabledResponse("You have opted out of Skill Gap and Learning recommendations in your settings.");
            }
        }

        // 3. Resolve Target Role & Available Candidate Roles
        List<String> availableRoles = resolveAvailableTargetRoles(userId);
        String effectiveTargetRole = (targetRole != null && !targetRole.trim().isEmpty())
                ? targetRole.trim()
                : (availableRoles.isEmpty() ? "Software Engineer" : availableRoles.get(0));

        // 4. Redis Cache Check
        String cacheKey = redisKeyService.getSkillGapAnalysisKey(userId, effectiveTargetRole);
        if (cacheService != null) {
            SkillGapAnalysisResponseDto cached = cacheService.get(cacheKey, SkillGapAnalysisResponseDto.class).orElse(null);
            if (cached != null) {
                return cached;
            }
        }

        // 5. Aggregate Active Job Market Requirements
        List<JobPosting> activeJobs = jobPostingRepository.findActiveJobsWithSkills();
        List<JobPosting> roleMatchingJobs = filterJobsForTargetRole(activeJobs, effectiveTargetRole);

        if (roleMatchingJobs.isEmpty() && activeJobs.isEmpty()) {
            return buildInsufficientDataResponse(effectiveTargetRole, availableRoles,
                    "No active job market postings found. Please check back later or update your target career track.");
        }

        List<JobPosting> analysisJobs = roleMatchingJobs.isEmpty() ? activeJobs : roleMatchingJobs;
        int totalJobsAnalyzed = analysisJobs.size();

        // 6. Extract and Count Job Skill Requirements
        Map<String, SkillMarketStats> marketStats = extractJobSkillRequirements(analysisJobs);

        // 7. Load Current User Skills and Experience
        List<UserSkill> userSkills = userSkillRepository.findByUserIdWithSkill(userId);
        Map<String, UserSkill> userSkillMap = new HashMap<>();
        for (UserSkill us : userSkills) {
            if (us.getSkill() != null && us.getSkill().getName() != null) {
                userSkillMap.put(us.getSkill().getName().trim().toLowerCase(), us);
            }
        }

        List<UserExperience> experiences = userExperienceRepository.findByUserIdOrderByStartYearDesc(userId);
        double totalExpYears = calculateTotalExperienceYears(experiences);

        // 8. Classify Each Market Skill & Compute Gap Details
        List<SkillGapDetailDto> gapDetails = new ArrayList<>();
        int matchedReqCount = 0;
        int partialReqCount = 0;
        int relatedReqCount = 0;
        int totalReqCount = 0;

        int matchedPrefCount = 0;
        int partialPrefCount = 0;
        int totalPrefCount = 0;

        int verifiedEvidenceCount = 0;

        for (Map.Entry<String, SkillMarketStats> entry : marketStats.entrySet()) {
            String skillName = entry.getKey();
            SkillMarketStats stats = entry.getValue();
            boolean isRequired = stats.isRequired;

            if (isRequired) totalReqCount++;
            else totalPrefCount++;

            String norm = skillName.toLowerCase();
            UserSkill userSkill = userSkillMap.get(norm);

            SkillGapStatus gapStatus;
            String userEvidence = "NONE";
            String userProficiency = "NONE";
            Double skillYears = 0.0;
            SkillPriority priority;

            if (userSkill != null) {
                userProficiency = userSkill.getProficiencyLevel() != null ? userSkill.getProficiencyLevel() : "INTERMEDIATE";
                userEvidence = userSkill.getVerifiedStatus() != null ? userSkill.getVerifiedStatus() : "DECLARED";
                skillYears = userSkill.getYearsOfExperience() != null ? userSkill.getYearsOfExperience() : 1.0;

                boolean hasHighEvidence = "VERIFIED".equalsIgnoreCase(userEvidence) || "EVIDENCE_SUPPORTED".equalsIgnoreCase(userEvidence);
                boolean isProficient = "INTERMEDIATE".equalsIgnoreCase(userProficiency)
                        || "ADVANCED".equalsIgnoreCase(userProficiency)
                        || "EXPERT".equalsIgnoreCase(userProficiency);

                if (hasHighEvidence || isProficient) {
                    gapStatus = SkillGapStatus.STRONG_MATCH;
                    if (isRequired) matchedReqCount++;
                    else matchedPrefCount++;
                } else {
                    gapStatus = SkillGapStatus.PARTIAL_MATCH;
                    if (isRequired) partialReqCount++;
                    else partialPrefCount++;
                }

                if (hasHighEvidence) {
                    verifiedEvidenceCount++;
                }
            } else if (hasRelatedSkill(norm, userSkillMap.keySet())) {
                gapStatus = SkillGapStatus.RELATED_MATCH;
                userEvidence = "RELATED_EXPERIENCE";
                if (isRequired) relatedReqCount++;
                else partialPrefCount++;
            } else {
                gapStatus = isRequired ? SkillGapStatus.MISSING_SKILL : SkillGapStatus.OPTIONAL_SKILL;
            }

            // Assign Priority
            if (gapStatus == SkillGapStatus.MISSING_SKILL) {
                priority = stats.demandScore >= 60 ? SkillPriority.CRITICAL : (stats.demandScore >= 30 ? SkillPriority.HIGH : SkillPriority.MEDIUM);
            } else if (gapStatus == SkillGapStatus.PARTIAL_MATCH) {
                priority = stats.demandScore >= 50 ? SkillPriority.HIGH : SkillPriority.MEDIUM;
            } else if (gapStatus == SkillGapStatus.RELATED_MATCH) {
                priority = SkillPriority.MEDIUM;
            } else if (gapStatus == SkillGapStatus.OPTIONAL_SKILL) {
                priority = stats.demandScore >= 40 ? SkillPriority.MEDIUM : SkillPriority.LOW;
            } else {
                priority = SkillPriority.LOW;
            }

            String advice = generateActionableAdvice(skillName, gapStatus, stats.demandScore, userProficiency);

            gapDetails.add(SkillGapDetailDto.builder()
                    .skillId(userSkill != null && userSkill.getSkill() != null ? userSkill.getSkill().getId() : null)
                    .skillName(capitalize(skillName))
                    .skillCategory(stats.category)
                    .requirementType(isRequired ? "REQUIRED" : "PREFERRED")
                    .userEvidence(userEvidence)
                    .userProficiency(userProficiency)
                    .yearsOfExperience(skillYears)
                    .gapStatus(gapStatus)
                    .priority(priority)
                    .marketDemandScore(stats.demandScore)
                    .matchingJobsCount(stats.jobCount)
                    .actionableAdvice(advice)
                    .build());
        }

        // Sort gapDetails: Missing/Partial by priority and demand score
        gapDetails.sort((a, b) -> {
            int pCompare = a.getPriority().compareTo(b.getPriority());
            if (pCompare != 0) return pCompare;
            return Integer.compare(b.getMarketDemandScore(), a.getMarketDemandScore());
        });

        // 9. Compute Career Readiness Score (0 to 100)
        double reqCoverage = totalReqCount > 0
                ? Math.min(1.0, ((double) matchedReqCount + (0.5 * partialReqCount) + (0.3 * relatedReqCount)) / totalReqCount)
                : 1.0;
        double prefCoverage = totalPrefCount > 0
                ? Math.min(1.0, ((double) matchedPrefCount + (0.5 * partialPrefCount)) / totalPrefCount)
                : 1.0;

        // Experience alignment score (15%)
        double expAlignmentScore = evaluateExperienceAlignmentScore(totalExpYears, analysisJobs);

        // Preference alignment (10%)
        double prefAlignmentScore = availableRoles.stream().anyMatch(r -> r.equalsIgnoreCase(effectiveTargetRole)) ? 1.0 : 0.75;

        // Verified evidence score (10%)
        double verifScore = userSkills.isEmpty() ? 0.0 : Math.min(1.0, (double) verifiedEvidenceCount / userSkills.size());

        // Composite Readiness Formula: 50% Req + 15% Pref + 15% Exp + 10% Goal + 10% Verif
        double compositeReadiness = (reqCoverage * 50.0)
                + (prefCoverage * 15.0)
                + (expAlignmentScore * 15.0)
                + (prefAlignmentScore * 10.0)
                + (verifScore * 10.0);

        compositeReadiness = Math.round(Math.min(100.0, Math.max(0.0, compositeReadiness)) * 10.0) / 10.0;

        String readinessLevel;
        if (compositeReadiness >= 80.0) {
            readinessLevel = "READY_FOR_TARGET_ROLE";
        } else if (compositeReadiness >= 60.0) {
            readinessLevel = "MODERATELY_PREPARED";
        } else {
            readinessLevel = "DEVELOPING_SKILLS";
        }

        List<CareerReadinessDimensionDto> dimensionScores = List.of(
                new CareerReadinessDimensionDto("Required Skills Coverage", reqCoverage * 50.0, 50.0, "Core technical requirements from active hiring roles"),
                new CareerReadinessDimensionDto("Preferred Skills Coverage", prefCoverage * 15.0, 15.0, "Secondary and modern complementary capabilities"),
                new CareerReadinessDimensionDto("Experience Alignment", expAlignmentScore * 15.0, 15.0, "Total verified career tenure against seniority levels"),
                new CareerReadinessDimensionDto("Career Goal Alignment", prefAlignmentScore * 10.0, 10.0, "Congruence with your declared target job titles"),
                new CareerReadinessDimensionDto("Verified Proficiency", verifScore * 10.0, 10.0, "Evidence-supported and assessment-verified competencies")
        );

        // 10. Build Top Actionable Recommendations
        List<SkillGapRecommendationDto> topRecommendations = buildTopSkillRecommendations(gapDetails, effectiveTargetRole, 6);
        List<CareerGrowthRecommendationDto> careerGrowthActions = buildCareerGrowthActions(gapDetails, effectiveTargetRole, compositeReadiness);

        String explanation = generateReadinessExplanation(effectiveTargetRole, compositeReadiness, matchedReqCount, totalReqCount, totalJobsAnalyzed);

        int matchedTotal = matchedReqCount + matchedPrefCount;
        int missingTotal = (int) gapDetails.stream().filter(g -> g.getGapStatus() == SkillGapStatus.MISSING_SKILL).count();

        SkillGapAnalysisResponseDto response = SkillGapAnalysisResponseDto.builder()
                .targetRole(effectiveTargetRole)
                .availableTargetRoles(availableRoles)
                .readinessScore(compositeReadiness)
                .readinessLevel(readinessLevel)
                .requiredSkillsCoverage(Math.round(reqCoverage * 1000.0) / 10.0)
                .preferredSkillsCoverage(Math.round(prefCoverage * 1000.0) / 10.0)
                .matchedSkillsCount(matchedTotal)
                .missingSkillsCount(missingTotal)
                .totalTargetSkillsCount(gapDetails.size())
                .totalMatchingJobsAnalyzed(totalJobsAnalyzed)
                .insufficientData(false)
                .dimensionScores(dimensionScores)
                .explanation(explanation)
                .skills(gapDetails)
                .recommendedSkills(topRecommendations)
                .careerGrowthActions(careerGrowthActions)
                .calculatedAt(LocalDateTime.now())
                .build();

        // 11. Cache result in Redis
        if (cacheService != null) {
            cacheService.set(cacheKey, response, CACHE_TTL_SECONDS);
        }

        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SkillGapRecommendationDto> getPrioritizedSkillRecommendations(UserPrincipal principal, String targetRole, int limit) {
        SkillGapAnalysisResponseDto analysis = analyzeSkillGap(principal, targetRole);
        if (analysis == null || analysis.getRecommendedSkills() == null) {
            return Collections.emptyList();
        }
        int clampedLimit = Math.max(1, Math.min(limit, 50));
        return analysis.getRecommendedSkills().stream()
                .limit(clampedLimit)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserLearningObjectiveDto> getUserLearningObjectives(UserPrincipal principal) {
        securityValidator.assertUserNotAdmin(principal);
        return learningObjectiveRepository.findByUserIdOrderByCreatedAtDesc(principal.getId()).stream()
                .map(this::toLearningObjectiveDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public UserLearningObjectiveDto createLearningObjective(UserPrincipal principal, UserLearningObjectiveRequest request) {
        securityValidator.assertUserNotAdmin(principal);
        if (request == null || request.getSkillName() == null || request.getSkillName().trim().isEmpty()) {
            throw new IllegalArgumentException("Skill name is required to create a learning objective");
        }

        Long userId = principal.getId();
        String skillName = request.getSkillName().trim();
        String targetRole = (request.getTargetRole() != null && !request.getTargetRole().trim().isEmpty())
                ? request.getTargetRole().trim()
                : "General Career Track";

        Optional<UserLearningObjective> existingOpt = learningObjectiveRepository
                .findByUserIdAndSkillNameIgnoreCaseAndTargetRoleIgnoreCase(userId, skillName, targetRole);

        UserLearningObjective entity;
        if (existingOpt.isPresent()) {
            entity = existingOpt.get();
            if (request.getStatus() != null) entity.setStatus(request.getStatus());
            if (request.getPriority() != null) entity.setPriority(request.getPriority());
            if (request.getNotes() != null) entity.setNotes(request.getNotes());
            if (request.getTargetCompletionDate() != null) entity.setTargetCompletionDate(request.getTargetCompletionDate());
        } else {
            // Find canonical skill if skillId not provided
            Long skillId = request.getSkillId();
            if (skillId == null) {
                Optional<Skill> canonicalSkill = skillRepository.findByNameIgnoreCase(skillName);
                if (canonicalSkill.isPresent()) {
                    skillId = canonicalSkill.get().getId();
                }
            }

            entity = UserLearningObjective.builder()
                    .userId(userId)
                    .skillId(skillId)
                    .skillName(capitalize(skillName))
                    .targetRole(targetRole)
                    .status(request.getStatus() != null ? request.getStatus() : LearningObjectiveStatus.PLANNED)
                    .priority(request.getPriority() != null ? request.getPriority() : SkillPriority.HIGH)
                    .notes(request.getNotes())
                    .targetCompletionDate(request.getTargetCompletionDate())
                    .build();
        }

        UserLearningObjective saved = learningObjectiveRepository.save(entity);
        cacheInvalidationService.invalidateSkillRecommendations(userId);
        return toLearningObjectiveDto(saved);
    }

    @Override
    @Transactional
    public UserLearningObjectiveDto updateLearningObjective(UserPrincipal principal, Long objectiveId, UserLearningObjectiveRequest request) {
        securityValidator.assertUserNotAdmin(principal);
        UserLearningObjective entity = learningObjectiveRepository.findById(objectiveId)
                .orElseThrow(() -> new ResourceNotFoundException("UserLearningObjective", "id", objectiveId));

        if (!entity.getUserId().equals(principal.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("Unauthorized to modify this learning objective");
        }

        if (request.getStatus() != null) {
            entity.setStatus(request.getStatus());
            if (request.getStatus() == LearningObjectiveStatus.COMPLETED) {
                entity.setCompletedAt(LocalDateTime.now());
            } else {
                entity.setCompletedAt(null);
            }
        }
        if (request.getPriority() != null) entity.setPriority(request.getPriority());
        if (request.getNotes() != null) entity.setNotes(request.getNotes());
        if (request.getTargetCompletionDate() != null) entity.setTargetCompletionDate(request.getTargetCompletionDate());

        UserLearningObjective saved = learningObjectiveRepository.save(entity);
        cacheInvalidationService.invalidateSkillRecommendations(principal.getId());
        return toLearningObjectiveDto(saved);
    }

    @Override
    @Transactional
    public void deleteLearningObjective(UserPrincipal principal, Long objectiveId) {
        securityValidator.assertUserNotAdmin(principal);
        UserLearningObjective entity = learningObjectiveRepository.findById(objectiveId)
                .orElseThrow(() -> new ResourceNotFoundException("UserLearningObjective", "id", objectiveId));

        if (!entity.getUserId().equals(principal.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("Unauthorized to delete this learning objective");
        }

        learningObjectiveRepository.delete(entity);
        cacheInvalidationService.invalidateSkillRecommendations(principal.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public LearningProgressSummaryDto getLearningProgressSummary(UserPrincipal principal) {
        securityValidator.assertUserNotAdmin(principal);
        Long userId = principal.getId();

        int planned = (int) learningObjectiveRepository.countByUserIdAndStatus(userId, LearningObjectiveStatus.PLANNED);
        int inProgress = (int) learningObjectiveRepository.countByUserIdAndStatus(userId, LearningObjectiveStatus.IN_PROGRESS);
        int completed = (int) learningObjectiveRepository.countByUserIdAndStatus(userId, LearningObjectiveStatus.COMPLETED);
        int dismissed = (int) learningObjectiveRepository.countByUserIdAndStatus(userId, LearningObjectiveStatus.DISMISSED);
        int total = planned + inProgress + completed + dismissed;

        double rate = (total - dismissed > 0)
                ? Math.round(((double) completed / (total - dismissed) * 100.0) * 10.0) / 10.0
                : 0.0;

        return LearningProgressSummaryDto.builder()
                .totalObjectives(total)
                .plannedCount(planned)
                .inProgressCount(inProgress)
                .completedCount(completed)
                .dismissedCount(dismissed)
                .completionRate(rate)
                .build();
    }

    // =========================================================================
    // HELPER METHODS
    // =========================================================================

    private List<String> resolveAvailableTargetRoles(Long userId) {
        Set<String> roles = new LinkedHashSet<>();

        // 1. Desired job titles
        Optional<UserJobPreference> jobPrefOpt = jobPreferenceRepository.findByUserId(userId);
        if (jobPrefOpt.isPresent() && jobPrefOpt.get().getDesiredJobTitles() != null) {
            for (String title : jobPrefOpt.get().getDesiredJobTitles()) {
                if (title != null && !title.trim().isEmpty()) {
                    roles.add(title.trim());
                }
            }
        }

        // 2. Active career goals
        List<UserCareerGoal> goals = careerGoalRepository.findByUserId(userId);
        for (UserCareerGoal g : goals) {
            if (g.getGoal() != null && !g.getGoal().trim().isEmpty()) {
                roles.add(g.getGoal().trim());
            }
        }

        // 3. User headline or position
        Optional<UserProfile> profileOpt = userProfileRepository.findByUserId(userId);
        if (profileOpt.isPresent() && profileOpt.get().getHeadline() != null) {
            String headline = profileOpt.get().getHeadline().trim();
            if (!headline.isEmpty() && headline.length() < 60) {
                roles.add(headline);
            }
        }

        if (roles.isEmpty()) {
            roles.add("Java Backend Engineer");
            roles.add("Full Stack Developer");
            roles.add("Cloud & DevOps Specialist");
        }

        return new ArrayList<>(roles);
    }

    private List<JobPosting> filterJobsForTargetRole(List<JobPosting> allJobs, String targetRole) {
        if (allJobs == null || allJobs.isEmpty() || targetRole == null || targetRole.isBlank()) {
            return Collections.emptyList();
        }

        String targetNorm = targetRole.toLowerCase();
        Set<String> keywords = Arrays.stream(targetNorm.split("\\s+"))
                .map(String::trim)
                .filter(w -> w.length() > 2 && !w.equals("and") && !w.equals("the") && !w.equals("for"))
                .collect(Collectors.toSet());

        return allJobs.stream()
                .filter(job -> {
                    String title = (job.getTitle() != null) ? job.getTitle().toLowerCase() : "";
                    String dept = (job.getDepartment() != null) ? job.getDepartment().toLowerCase() : "";
                    String desc = (job.getDescription() != null) ? job.getDescription().toLowerCase() : "";

                    if (title.contains(targetNorm) || dept.contains(targetNorm)) {
                        return true;
                    }
                    for (String kw : keywords) {
                        if (title.contains(kw)) return true;
                    }
                    return false;
                })
                .collect(Collectors.toList());
    }

    private Map<String, SkillMarketStats> extractJobSkillRequirements(List<JobPosting> jobs) {
        Map<String, Integer> skillCounts = new HashMap<>();
        Map<String, String> skillCategories = new HashMap<>();
        int total = jobs.size();

        for (JobPosting job : jobs) {
            if (job.getSkills() == null || job.getSkills().isBlank()) continue;
            String[] tokens = DELIMITER_PATTERN.split(job.getSkills());
            Set<String> seenInJob = new HashSet<>();
            for (String token : tokens) {
                String clean = token.trim();
                if (clean.length() < 2) continue;
                String norm = clean.toLowerCase();
                if (seenInJob.add(norm)) {
                    skillCounts.put(norm, skillCounts.getOrDefault(norm, 0) + 1);
                    skillCategories.putIfAbsent(norm, detectCategory(norm));
                }
            }
        }

        Map<String, SkillMarketStats> stats = new LinkedHashMap<>();
        // Sort by frequency descending
        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(skillCounts.entrySet());
        sorted.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));

        for (Map.Entry<String, Integer> entry : sorted) {
            String skill = entry.getKey();
            int count = entry.getValue();
            int demandScore = (int) Math.round(((double) count / Math.max(1, total)) * 100.0);
            demandScore = Math.min(100, Math.max(10, demandScore));

            boolean isRequired = count >= Math.max(1, Math.round(total * 0.35));
            stats.put(skill, new SkillMarketStats(count, demandScore, isRequired, skillCategories.get(skill)));
        }

        return stats;
    }

    private boolean hasRelatedSkill(String missingSkill, Set<String> userSkillNames) {
        Set<String> comps = COMPLEMENTARY_SKILLS.get(missingSkill);
        if (comps != null) {
            for (String comp : comps) {
                if (userSkillNames.contains(comp)) return true;
            }
        }
        for (String userSkill : userSkillNames) {
            Set<String> userComps = COMPLEMENTARY_SKILLS.get(userSkill);
            if (userComps != null && userComps.contains(missingSkill)) return true;
        }
        return false;
    }

    private double calculateTotalExperienceYears(List<UserExperience> experiences) {
        if (experiences == null || experiences.isEmpty()) return 0.0;
        int currentYear = LocalDateTime.now().getYear();
        double sum = 0.0;
        for (UserExperience exp : experiences) {
            if (exp.getStartYear() != null) {
                int end = (Boolean.TRUE.equals(exp.getCurrentlyWorking()) || exp.getEndYear() == null)
                        ? currentYear
                        : exp.getEndYear();
                double duration = Math.max(0.5, end - exp.getStartYear());
                sum += duration;
            }
        }
        return Math.round(sum * 10.0) / 10.0;
    }

    private double evaluateExperienceAlignmentScore(double userTenure, List<JobPosting> jobs) {
        if (userTenure >= 5.0) return 1.0;
        if (userTenure >= 3.0) return 0.85;
        if (userTenure >= 1.0) return 0.70;
        return 0.50;
    }

    private String detectCategory(String skill) {
        if (skill.contains("sql") || skill.contains("postgre") || skill.contains("mongo") || skill.contains("redis") || skill.contains("database")) return "Database & Storage";
        if (skill.contains("react") || skill.contains("angular") || skill.contains("vue") || skill.contains("html") || skill.contains("css") || skill.contains("javascript") || skill.contains("typescript") || skill.contains("frontend")) return "Frontend Engineering";
        if (skill.contains("docker") || skill.contains("kubernetes") || skill.contains("aws") || skill.contains("cloud") || skill.contains("ci/cd") || skill.contains("devops") || skill.contains("linux")) return "Cloud & DevOps";
        if (skill.contains("python") || skill.contains("machine learning") || skill.contains("data") || skill.contains("ai")) return "Data & AI";
        return "Backend & Core Engineering";
    }

    private String generateActionableAdvice(String skillName, SkillGapStatus status, int demandScore, String proficiency) {
        switch (status) {
            case STRONG_MATCH:
                return "Established competence. Maintain proficiency through production projects and leadership.";
            case PARTIAL_MATCH:
                return "Foundational skill declared (" + proficiency + "). Deepen with advanced patterns and test coverage.";
            case RELATED_MATCH:
                return "Adjacent competence recognized. Transition your existing knowledge into practical " + capitalize(skillName) + " deliverables.";
            case MISSING_SKILL:
                return "High-demand core requirement (" + demandScore + "% of target roles). Prioritize in your active learning plan.";
            case OPTIONAL_SKILL:
            default:
                return "Valuable secondary skill. Explore as an elective capability after mastering core requirements.";
        }
    }

    private List<SkillGapRecommendationDto> buildTopSkillRecommendations(List<SkillGapDetailDto> gapDetails, String targetRole, int limit) {
        List<SkillGapRecommendationDto> list = new ArrayList<>();
        int count = 0;

        for (SkillGapDetailDto detail : gapDetails) {
            if (detail.getGapStatus() == SkillGapStatus.STRONG_MATCH) continue;
            if (count >= limit) break;

            List<String> learningPaths = buildCurriculumLearningPaths(detail.getSkillName());
            List<String> prereqs = buildPrerequisites(detail.getSkillName());

            list.add(SkillGapRecommendationDto.builder()
                    .skillId(detail.getSkillId())
                    .skillName(detail.getSkillName())
                    .skillCategory(detail.getSkillCategory())
                    .marketDemandScore(detail.getMarketDemandScore())
                    .openJobsRequiringSkill(detail.getMatchingJobsCount() != null ? detail.getMatchingJobsCount().longValue() : 0L)
                    .skillGapDescription(detail.getActionableAdvice())
                    .targetRoleTitle(targetRole)
                    .priority(detail.getPriority())
                    .gapStatus(detail.getGapStatus())
                    .requirementType(detail.getRequirementType())
                    .userProficiency(detail.getUserProficiency())
                    .actionableAdvice(detail.getActionableAdvice())
                    .prerequisiteSkills(prereqs)
                    .recommendedLearningPaths(learningPaths)
                    .build());
            count++;
        }

        return list;
    }

    private List<CareerGrowthRecommendationDto> buildCareerGrowthActions(List<SkillGapDetailDto> gapDetails, String targetRole, double readinessScore) {
        List<CareerGrowthRecommendationDto> actions = new ArrayList<>();

        if (readinessScore >= 80.0) {
            actions.add(CareerGrowthRecommendationDto.builder()
                    .actionTitle("Target Role Application Readiness")
                    .actionType("JOB_APPLICATION")
                    .description("Your skills strongly match active requirements for " + targetRole + ". Begin tailored job applications and outreach.")
                    .expectedCareerImpact("High interview conversion probability")
                    .urgency("IMMEDIATE")
                    .targetTrack(targetRole)
                    .suggestedTimeline("1-2 weeks")
                    .build());
        } else {
            actions.add(CareerGrowthRecommendationDto.builder()
                    .actionTitle("Bridge Priority Skill Deficits")
                    .actionType("SKILL_ACQUISITION")
                    .description("Create dedicated learning milestones for critical missing requirements identified in your target career track.")
                    .expectedCareerImpact("Closes top 3 hiring requirement disqualifiers")
                    .urgency("HIGH")
                    .targetTrack(targetRole)
                    .suggestedTimeline("3-6 weeks")
                    .build());
        }

        actions.add(CareerGrowthRecommendationDto.builder()
                .actionTitle("Evidence-Backed Project Artifact")
                .actionType("PORTFOLIO_MILESTONE")
                .description("Build and publish a comprehensive GitHub portfolio project incorporating the top recommended technical competencies.")
                .expectedCareerImpact("Elevates declared skills to evidence-supported status")
                .urgency("MEDIUM")
                .targetTrack(targetRole)
                .suggestedTimeline("4 weeks")
                .build());

        return actions;
    }

    private List<String> buildCurriculumLearningPaths(String skillName) {
        String norm = skillName.toLowerCase();
        if (norm.contains("spring")) {
            return List.of("Master Dependency Injection, Spring Boot Auto-Configuration, and Actuator", "Build production REST APIs with Spring Data JPA and transactions", "Implement JWT Security and Redis Cache Layer");
        } else if (norm.contains("docker")) {
            return List.of("Container fundamentals, multi-stage Dockerfiles, and image minimization", "Docker Compose multi-service orchestration", "Volume persistence, network bridging, and container security");
        } else if (norm.contains("kubernetes")) {
            return List.of("Pod, ReplicaSet, and Deployment resource specifications", "ConfigMaps, Secrets, Ingress controllers, and Services", "Helm package management and CI/CD automated deployments");
        } else if (norm.contains("react") || norm.contains("typescript")) {
            return List.of("Component lifecycles, hooks architecture, and TypeScript generics", "State management with Context API and modern stores", "Performance profiling, code splitting, and unit testing");
        } else if (norm.contains("sql") || norm.contains("postgre")) {
            return List.of("Advanced relational modeling, normalization, and foreign key integrity", "Index optimization (B-tree, GIN), EXPLAIN ANALYZE execution plans", "ACID transactions, locking strategies, and connection pooling");
        } else if (norm.contains("aws") || norm.contains("cloud")) {
            return List.of("Core cloud architecture: VPC, EC2, RDS, and IAM security policies", "Serverless paradigms, S3 object storage, and CloudWatch telemetry", "Infrastructure as Code (IaC) with Terraform");
        }
        return List.of(
                "Study foundational syntax, paradigms, and design patterns for " + capitalize(skillName),
                "Complete a production-grade hands-on application demonstrating core capabilities",
                "Integrate automated unit tests and continuous deployment pipelines"
        );
    }

    private List<String> buildPrerequisites(String skillName) {
        String norm = skillName.toLowerCase();
        if (norm.contains("spring")) return List.of("Java Core", "OOP Principles", "Basic SQL");
        if (norm.contains("kubernetes")) return List.of("Docker Basics", "Linux Administration", "Networking");
        if (norm.contains("react")) return List.of("JavaScript ES6+", "HTML5 / CSS3", "DOM Architecture");
        if (norm.contains("typescript")) return List.of("JavaScript", "Type Systems");
        if (norm.contains("docker")) return List.of("Linux CLI", "Application Packaging");
        return List.of("Foundational Programming", "Git Version Control");
    }

    private String generateReadinessExplanation(String targetRole, double readinessScore, int matchedReq, int totalReq, int jobsAnalyzed) {
        return String.format(
                "You meet %d of %d required technical competencies for %s based on an analysis of %d active job postings. Overall career readiness is evaluated at %.1f%%.",
                matchedReq, totalReq, targetRole, jobsAnalyzed, readinessScore
        );
    }

    private SkillGapAnalysisResponseDto buildDisabledResponse(String message) {
        return SkillGapAnalysisResponseDto.builder()
                .targetRole("Not Configured")
                .readinessScore(0.0)
                .readinessLevel("INSUFFICIENT_DATA")
                .insufficientData(true)
                .explanation(message)
                .calculatedAt(LocalDateTime.now())
                .build();
    }

    private SkillGapAnalysisResponseDto buildInsufficientDataResponse(String targetRole, List<String> availableRoles, String message) {
        return SkillGapAnalysisResponseDto.builder()
                .targetRole(targetRole)
                .availableTargetRoles(availableRoles)
                .readinessScore(0.0)
                .readinessLevel("INSUFFICIENT_DATA")
                .insufficientData(true)
                .explanation(message)
                .calculatedAt(LocalDateTime.now())
                .build();
    }

    private UserLearningObjectiveDto toLearningObjectiveDto(UserLearningObjective entity) {
        return UserLearningObjectiveDto.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .skillId(entity.getSkillId())
                .skillName(entity.getSkillName())
                .targetRole(entity.getTargetRole())
                .status(entity.getStatus())
                .priority(entity.getPriority())
                .notes(entity.getNotes())
                .targetCompletionDate(entity.getTargetCompletionDate())
                .completedAt(entity.getCompletedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private String capitalize(String text) {
        if (text == null || text.isEmpty()) return "";
        String[] words = text.split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            if (w.isEmpty()) continue;
            if (sb.length() > 0) sb.append(" ");
            sb.append(Character.toUpperCase(w.charAt(0)));
            if (w.length() > 1) {
                sb.append(w.substring(1));
            }
        }
        return sb.toString();
    }

    private static class SkillMarketStats {
        final int jobCount;
        final int demandScore;
        final boolean isRequired;
        final String category;

        SkillMarketStats(int jobCount, int demandScore, boolean isRequired, String category) {
            this.jobCount = jobCount;
            this.demandScore = demandScore;
            this.isRequired = isRequired;
            this.category = category;
        }
    }
}
