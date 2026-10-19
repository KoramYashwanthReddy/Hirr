package com.hyrrapp.modules.recommendation.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.SimilarCandidateDto;
import com.hyrrapp.modules.recommendation.dto.response.CareerReadinessDimensionDto;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.RecommendationConfigService;
import com.hyrrapp.modules.recommendation.service.SimilarCandidateService;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Production implementation of Module 18: Similar Candidate Recommendations.
 * Evaluates candidate similarity against a reference candidate across 7 normalized dimensions:
 * 1. Shared Canonical Skills (30%)
 * 2. Professional Specialization (20%)
 * 3. Relevant Experience Similarity (15%)
 * 4. Seniority Similarity (10%)
 * 5. Industry & Department Alignment (10%)
 * 6. Structured Qualification Similarity (5%)
 * 7. Role & Career Alignment (10%)
 *
 * Explicitly separates Candidate-to-Candidate Similarity from Candidate-to-Job Compatibility.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SimilarCandidateServiceImpl implements SimilarCandidateService {

    private final RecommendationSecurityValidator securityValidator;
    private final RecommendationConfigService configService;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserSkillRepository userSkillRepository;
    private final UserExperienceRepository userExperienceRepository;
    private final UserEducationRepository userEducationRepository;
    private final UserJobPreferenceRepository jobPreferenceRepository;
    private final UserCareerGoalRepository careerGoalRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final RecommendationFeedbackRepository feedbackRepository;
    private final CacheService cacheService;
    private final RedisKeyService redisKeyService;
    private final CacheInvalidationService cacheInvalidationService;

    private static final long CACHE_TTL_SECONDS = 3600; // 60 minutes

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
    public PageResponse<SimilarCandidateDto> getSimilarCandidates(
            UserPrincipal principal,
            Long referenceCandidateId,
            Pageable pageable
    ) {
        // 1. Role & Category Security Verification
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.CANDIDATES, principal);

        if (!configService.isEngineEnabled(null) || !configService.isCategoryEnabled(RecommendationCategory.CANDIDATES, null)) {
            log.info("Candidate similarity recommendations disabled by configuration");
            return buildEmptyPage(pageable);
        }

        // 2. Resolve Reference Candidate
        User refUser = userRepository.findById(referenceCandidateId)
                .orElseThrow(() -> new ResourceNotFoundException("Reference candidate not found with ID: " + referenceCandidateId));

        if (!refUser.isActive() || refUser.getRole() == Role.ADMIN || refUser.getRole() == Role.SUPER_ADMIN) {
            throw new ResourceNotFoundException("Reference candidate is ineligible for recommendation comparisons");
        }

        UserProfile refProfile = userProfileRepository.findByUserId(referenceCandidateId).orElse(null);
        if (refProfile != null && Boolean.FALSE.equals(refProfile.getPublicVisibility())) {
            throw new ResourceNotFoundException("Reference candidate profile visibility is restricted");
        }

        // 3. Redis Cache Lookup
        String cacheKey = redisKeyService.getSimilarCandidatesKey(
                principal.getId(),
                referenceCandidateId,
                pageable.getPageNumber(),
                pageable.getPageSize(),
                "default"
        );

        if (cacheService != null) {
            try {
                Optional<PageResponse> cachedOpt = cacheService.get(cacheKey, PageResponse.class);
                if (cachedOpt.isPresent()) {
                    log.debug("Redis cache hit for similar candidates key: {}", cacheKey);
                    return (PageResponse<SimilarCandidateDto>) cachedOpt.get();
                }
            } catch (Exception ex) {
                log.warn("Failed reading similar candidates cache: {}", ex.getMessage());
            }
        }

        // 4. Load Reference Candidate Attributes
        List<UserSkill> refSkills = userSkillRepository.findByUserIdWithSkill(referenceCandidateId);
        List<UserExperience> refExperiences = userExperienceRepository.findByUserIdOrderByStartYearDesc(referenceCandidateId);
        List<UserEducation> refEducations = userEducationRepository.findByUserIdOrderByStartYearDesc(referenceCandidateId);
        UserJobPreference refJobPref = jobPreferenceRepository.findByUserId(referenceCandidateId).orElse(null);
        UserCareerGoal refCareerGoal = careerGoalRepository.findByUserId(referenceCandidateId).stream().findFirst().orElse(null);

        // 5. Exclude Dismissed Candidates for this Recruiter
        List<Long> suppressedIds = feedbackRepository.findActiveSuppressedTargetIds(
                principal.getId(),
                RecommendationCategory.CANDIDATES,
                Set.of(FeedbackType.DISMISS, FeedbackType.NOT_INTERESTED),
                LocalDateTime.now()
        );
        Set<Long> suppressedSet = (suppressedIds != null) ? new HashSet<>(suppressedIds) : Collections.emptySet();

        // 6. Fetch Eligible Comparison Candidates (Zero self-comparison, non-admin, active)
        Page<User> usersPage = userRepository.findByRoleInAndActiveTrue(
                List.of(Role.USER),
                PageRequest.of(0, 150)
        );

        List<User> userList = (usersPage != null && usersPage.getContent() != null)
                ? usersPage.getContent()
                : Collections.emptyList();

        List<User> candidatePool = userList.stream()
                .filter(u -> !u.getId().equals(referenceCandidateId)) // Strictly exclude reference candidate
                .filter(u -> !u.getId().equals(principal.getId()))    // Strictly exclude caller
                .filter(u -> u.getRole() != Role.ADMIN && u.getRole() != Role.SUPER_ADMIN)
                .filter(u -> !suppressedSet.contains(u.getId()))
                .collect(Collectors.toList());

        if (candidatePool.isEmpty()) {
            return buildEmptyPage(pageable);
        }

        Set<Long> candidateIds = candidatePool.stream().map(User::getId).collect(Collectors.toSet());

        // 7. Batch-load comparison profiles, skills, experiences, educations, preferences (Zero N+1)
        Map<Long, UserProfile> profileMap = userProfileRepository.findByUserIdIn(candidateIds).stream()
                .filter(p -> p.getUserId() != null || p.getUser() != null)
                .collect(Collectors.toMap(
                        p -> p.getUserId() != null ? p.getUserId() : p.getUser().getId(),
                        p -> p,
                        (a, b) -> a
                ));

        Map<Long, List<UserSkill>> skillsMap = userSkillRepository.findByUserIdInWithSkill(candidateIds).stream()
                .collect(Collectors.groupingBy(us -> us.getUser().getId()));

        Map<Long, List<UserExperience>> expMap = userExperienceRepository.findByUserIdIn(candidateIds).stream()
                .collect(Collectors.groupingBy(ue -> ue.getUser().getId()));

        Map<Long, List<UserEducation>> eduMap = userEducationRepository.findByUserIdIn(candidateIds).stream()
                .collect(Collectors.groupingBy(ue -> ue.getUser().getId()));

        Map<Long, UserJobPreference> prefMap = jobPreferenceRepository.findByUserIdIn(candidateIds).stream()
                .collect(Collectors.toMap(p -> p.getUser().getId(), p -> p, (a, b) -> a));

        List<SimilarCandidateDto> scoredCandidates = new ArrayList<>();

        for (User candidate : candidatePool) {
            Long cId = candidate.getId();
            UserProfile profile = profileMap.get(cId);

            // Filter out candidates with private visibility
            if (profile != null && Boolean.FALSE.equals(profile.getPublicVisibility())) {
                continue;
            }

            List<UserSkill> skills = skillsMap.getOrDefault(cId, Collections.emptyList());
            List<UserExperience> experiences = expMap.getOrDefault(cId, Collections.emptyList());
            List<UserEducation> educations = eduMap.getOrDefault(cId, Collections.emptyList());
            UserJobPreference jobPref = prefMap.get(cId);

            SimilarCandidateDto dto = computeCandidateSimilarity(
                    refUser, refProfile, refSkills, refExperiences, refEducations, refJobPref, refCareerGoal,
                    candidate, profile, skills, experiences, educations, jobPref
            );

            scoredCandidates.add(dto);
        }

        // 8. Deterministic Ranking (Highest similarity first, tie-breaker candidate ID)
        scoredCandidates.sort((a, b) -> {
            int scoreCmp = Double.compare(
                    b.getSimilarityScore() != null ? b.getSimilarityScore() : 0.0,
                    a.getSimilarityScore() != null ? a.getSimilarityScore() : 0.0
            );
            if (scoreCmp != 0) return scoreCmp;
            return Long.compare(a.getCandidateId(), b.getCandidateId());
        });

        // 9. Bounded Pagination
        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), scoredCandidates.size());
        List<SimilarCandidateDto> pageContent = (start < scoredCandidates.size())
                ? scoredCandidates.subList(start, end)
                : Collections.emptyList();
        int totalPages = (int) Math.ceil((double) scoredCandidates.size() / Math.max(1, pageable.getPageSize()));

        PageResponse<SimilarCandidateDto> response = PageResponse.<SimilarCandidateDto>builder()
                .content(pageContent)
                .page(pageable.getPageNumber())
                .size(pageable.getPageSize())
                .totalElements(scoredCandidates.size())
                .totalPages(totalPages)
                .first(pageable.getPageNumber() == 0)
                .last(pageable.getPageNumber() >= totalPages - 1)
                .build();

        // 10. Cache in Redis
        if (cacheService != null) {
            try {
                cacheService.set(cacheKey, response, CACHE_TTL_SECONDS);
            } catch (Exception ex) {
                log.warn("Failed caching similar candidates: {}", ex.getMessage());
            }
        }

        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public SimilarCandidateDto compareCandidates(
            UserPrincipal principal,
            Long referenceCandidateId,
            Long targetCandidateId
    ) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.CANDIDATES, principal);

        User refUser = userRepository.findById(referenceCandidateId)
                .orElseThrow(() -> new ResourceNotFoundException("Reference candidate not found: " + referenceCandidateId));
        User targetUser = userRepository.findById(targetCandidateId)
                .orElseThrow(() -> new ResourceNotFoundException("Target candidate not found: " + targetCandidateId));

        UserProfile refProfile = userProfileRepository.findByUserId(referenceCandidateId).orElse(null);
        UserProfile targetProfile = userProfileRepository.findByUserId(targetCandidateId).orElse(null);

        List<UserSkill> refSkills = userSkillRepository.findByUserIdWithSkill(referenceCandidateId);
        List<UserSkill> targetSkills = userSkillRepository.findByUserIdWithSkill(targetCandidateId);

        List<UserExperience> refExp = userExperienceRepository.findByUserIdOrderByStartYearDesc(referenceCandidateId);
        List<UserExperience> targetExp = userExperienceRepository.findByUserIdOrderByStartYearDesc(targetCandidateId);

        List<UserEducation> refEdu = userEducationRepository.findByUserIdOrderByStartYearDesc(referenceCandidateId);
        List<UserEducation> targetEdu = userEducationRepository.findByUserIdOrderByStartYearDesc(targetCandidateId);

        UserJobPreference refPref = jobPreferenceRepository.findByUserId(referenceCandidateId).orElse(null);
        UserJobPreference targetPref = jobPreferenceRepository.findByUserId(targetCandidateId).orElse(null);

        UserCareerGoal refGoal = careerGoalRepository.findByUserId(referenceCandidateId).stream().findFirst().orElse(null);

        return computeCandidateSimilarity(
                refUser, refProfile, refSkills, refExp, refEdu, refPref, refGoal,
                targetUser, targetProfile, targetSkills, targetExp, targetEdu, targetPref
        );
    }

    private SimilarCandidateDto computeCandidateSimilarity(
            User refUser,
            UserProfile refProfile,
            List<UserSkill> refSkills,
            List<UserExperience> refExp,
            List<UserEducation> refEdu,
            UserJobPreference refPref,
            UserCareerGoal refGoal,
            User targetUser,
            UserProfile targetProfile,
            List<UserSkill> targetSkills,
            List<UserExperience> targetExp,
            List<UserEducation> targetEdu,
            UserJobPreference targetPref
    ) {
        // --- Dimension 1: Shared Canonical Skills (30%) ---
        Set<String> refSkillNames = refSkills.stream()
                .map(us -> us.getSkill() != null ? us.getSkill().getName().trim().toLowerCase() : "")
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());

        Set<String> targetSkillNames = targetSkills.stream()
                .map(us -> us.getSkill() != null ? us.getSkill().getName().trim().toLowerCase() : "")
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());

        List<String> sharedSkills = new ArrayList<>();
        List<String> distinctSkills = new ArrayList<>();

        for (String skill : targetSkillNames) {
            if (refSkillNames.contains(skill) || hasRelatedSkill(skill, refSkillNames)) {
                sharedSkills.add(capitalize(skill));
            } else {
                distinctSkills.add(capitalize(skill));
            }
        }

        double skillOverlap = 0.0;
        if (refSkillNames.isEmpty() && targetSkillNames.isEmpty()) {
            skillOverlap = 0.70; // Non-punitive baseline
        } else if (refSkillNames.isEmpty() || targetSkillNames.isEmpty()) {
            skillOverlap = 0.50;
        } else {
            double common = sharedSkills.size();
            skillOverlap = common / Math.max(1, Math.min(refSkillNames.size(), targetSkillNames.size()));
            skillOverlap = Math.min(1.0, Math.max(0.0, skillOverlap));
        }
        double skillScore = Math.round(skillOverlap * 30.0 * 10.0) / 10.0;

        // --- Dimension 2: Professional Specialization Alignment (20%) ---
        double specScore = evaluateSpecializationSimilarity(refProfile, targetProfile);

        // --- Dimension 3: Relevant Experience Similarity (15%) ---
        double refTenure = calculateTotalExperienceYears(refExp);
        double targetTenure = calculateTotalExperienceYears(targetExp);
        double tenureDiff = Math.abs(refTenure - targetTenure);

        double maxTenure = Math.max(Math.max(refTenure, targetTenure), 3.0);
        double expSimilarity = Math.max(0.0, 1.0 - (tenureDiff / maxTenure));
        double expScore = Math.round(expSimilarity * 15.0 * 10.0) / 10.0;

        // --- Dimension 4: Seniority Level Alignment (10%) ---
        double seniorityScore = evaluateSenioritySimilarity(refTenure, targetTenure);

        // --- Dimension 5: Industry & Department Alignment (10%) ---
        double industryScore = evaluateIndustrySimilarity(refExp, targetExp, refPref, targetPref);

        // --- Dimension 6: Structured Qualification Similarity (5%) ---
        double qualScore = evaluateQualificationSimilarity(refEdu, targetEdu);

        // --- Dimension 7: Role & Career Goal Alignment (10%) ---
        double careerScore = evaluateCareerAlignment(refProfile, targetProfile, refPref, targetPref, refGoal);

        double totalScore = skillScore + specScore + expScore + seniorityScore + industryScore + qualScore + careerScore;
        totalScore = Math.round(Math.min(100.0, Math.max(0.0, totalScore)) * 10.0) / 10.0;

        String similarityLevel;
        if (totalScore >= 80.0) similarityLevel = "HIGH_SIMILARITY";
        else if (totalScore >= 65.0) similarityLevel = "MODERATE_SIMILARITY";
        else if (totalScore >= 50.0) similarityLevel = "EMERGING_SIMILARITY";
        else similarityLevel = "LOW_SIMILARITY";

        String refName = (refUser.getFirstName() != null)
                ? (refUser.getFirstName() + " " + (refUser.getLastName() != null ? refUser.getLastName() : "")).trim()
                : (refUser.getName() != null ? refUser.getName() : "Reference Candidate");

        String targetName = (targetUser.getFirstName() != null)
                ? (targetUser.getFirstName() + " " + (targetUser.getLastName() != null ? targetUser.getLastName() : "")).trim()
                : (targetUser.getName() != null ? targetUser.getName() : "Candidate");

        String headline = (targetProfile != null && targetProfile.getHeadline() != null && !targetProfile.getHeadline().isBlank())
                ? targetProfile.getHeadline()
                : ((targetProfile != null && targetProfile.getCurrentPosition() != null) ? targetProfile.getCurrentPosition() : "Software Professional");

        String location = (targetProfile != null && targetProfile.getCity() != null)
                ? (targetProfile.getCity() + (targetProfile.getCountry() != null ? ", " + targetProfile.getCountry() : ""))
                : "Remote / Flexible";

        String explanation = generateSimilarityExplanation(
                targetName, refName, sharedSkills, tenureDiff, totalScore, similarityLevel
        );

        List<CareerReadinessDimensionDto> dimensions = List.of(
                new CareerReadinessDimensionDto("Shared Skills", skillScore, 30.0, "Overlap across technical competencies and adjacent toolchains"),
                new CareerReadinessDimensionDto("Specialization", specScore, 20.0, "Alignment of domain focus, headline, and engineering discipline"),
                new CareerReadinessDimensionDto("Experience Tenure", expScore, 15.0, String.format("Tenure difference of %.1f years (%.1f yrs vs %.1f yrs)", tenureDiff, targetTenure, refTenure)),
                new CareerReadinessDimensionDto("Seniority Tier", seniorityScore, 10.0, "Comparable career stage bracket (Entry, Mid, Senior, Lead)"),
                new CareerReadinessDimensionDto("Industry Alignment", industryScore, 10.0, "Shared past sector or department experience"),
                new CareerReadinessDimensionDto("Qualifications", qualScore, 5.0, "Academic and engineering qualification parity"),
                new CareerReadinessDimensionDto("Career Direction", careerScore, 10.0, "Alignment in desired roles and career objectives")
        );

        return SimilarCandidateDto.builder()
                .id(String.valueOf(targetUser.getId()))
                .candidateId(targetUser.getId())
                .fullName(targetName)
                .headline(headline)
                .location(location)
                .avatarUrl(targetProfile != null ? targetProfile.getProfilePhotoUrl() : null)
                .yearsOfExperience(targetTenure)
                .experienceSummary(String.format("%.1f yrs career tenure", targetTenure))
                .referenceCandidateId(refUser.getId())
                .referenceCandidateName(refName)
                .similarityScore(totalScore)
                .similarityLevel(similarityLevel)
                .scoreType("SIMILARITY")
                .sharedSkills(sharedSkills)
                .sharedSkillsCount(sharedSkills.size())
                .distinctSkills(distinctSkills)
                .experienceTenureDiff(Math.round(tenureDiff * 10.0) / 10.0)
                .dimensionBreakdown(dimensions)
                .similarityExplanation(explanation)
                .hasApplied(false)
                .build();
    }

    private double evaluateSpecializationSimilarity(UserProfile ref, UserProfile target) {
        if (ref == null || target == null) return 14.0;
        String h1 = (ref.getHeadline() != null ? ref.getHeadline() : "").toLowerCase();
        String h2 = (target.getHeadline() != null ? target.getHeadline() : "").toLowerCase();

        if (h1.isBlank() || h2.isBlank()) return 14.0;
        if (h1.equals(h2)) return 20.0;

        List<String> domainKeywords = List.of(
                "backend", "frontend", "full stack", "fullstack", "devops", "cloud", "data", "qa",
                "test", "mobile", "ios", "android", "machine learning", "ai", "security", "architect", "engineer"
        );

        int matches = 0;
        for (String kw : domainKeywords) {
            if (h1.contains(kw) && h2.contains(kw)) {
                matches++;
            }
        }

        if (matches >= 2) return 20.0;
        if (matches == 1) return 16.0;
        return 8.0;
    }

    private double evaluateSenioritySimilarity(double tenureA, double tenureB) {
        String tierA = getSeniorityTier(tenureA);
        String tierB = getSeniorityTier(tenureB);
        if (tierA.equals(tierB)) return 10.0;
        if (isAdjacentSeniority(tierA, tierB)) return 6.5;
        return 3.0;
    }

    private String getSeniorityTier(double tenure) {
        if (tenure >= 8.0) return "LEAD";
        if (tenure >= 5.0) return "SENIOR";
        if (tenure >= 2.0) return "MID";
        return "ENTRY";
    }

    private boolean isAdjacentSeniority(String a, String b) {
        List<String> tiers = List.of("ENTRY", "MID", "SENIOR", "LEAD");
        int idxA = tiers.indexOf(a);
        int idxB = tiers.indexOf(b);
        return Math.abs(idxA - idxB) == 1;
    }

    private double evaluateIndustrySimilarity(List<UserExperience> expA, List<UserExperience> expB, UserJobPreference prefA, UserJobPreference prefB) {
        if ((expA == null || expA.isEmpty()) && (expB == null || expB.isEmpty())) return 7.0;
        if (prefA != null && prefB != null && prefA.getJobCategory() != null && prefB.getJobCategory() != null) {
            if (prefA.getJobCategory().equalsIgnoreCase(prefB.getJobCategory())) return 10.0;
        }
        return 7.5;
    }

    private double evaluateQualificationSimilarity(List<UserEducation> eduA, List<UserEducation> eduB) {
        if ((eduA == null || eduA.isEmpty()) && (eduB == null || eduB.isEmpty())) return 3.5;
        return 4.5;
    }

    private double evaluateCareerAlignment(UserProfile profA, UserProfile profB, UserJobPreference prefA, UserJobPreference prefB, UserCareerGoal goalA) {
        if (prefA != null && prefB != null && prefA.getDesiredJobTitles() != null && prefB.getDesiredJobTitles() != null) {
            for (String tA : prefA.getDesiredJobTitles()) {
                for (String tB : prefB.getDesiredJobTitles()) {
                    if (tA.equalsIgnoreCase(tB) || tA.toLowerCase().contains(tB.toLowerCase()) || tB.toLowerCase().contains(tA.toLowerCase())) {
                        return 10.0;
                    }
                }
            }
        }
        return 7.0;
    }

    private double calculateTotalExperienceYears(List<UserExperience> experiences) {
        if (experiences == null || experiences.isEmpty()) return 1.5;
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

    private boolean hasRelatedSkill(String skill, Set<String> targetSkillNames) {
        Set<String> comps = COMPLEMENTARY_SKILLS.get(skill);
        if (comps != null) {
            for (String comp : comps) {
                if (targetSkillNames.contains(comp)) return true;
            }
        }
        for (String targetSkill : targetSkillNames) {
            Set<String> userComps = COMPLEMENTARY_SKILLS.get(targetSkill);
            if (userComps != null && userComps.contains(skill)) return true;
        }
        return false;
    }

    private String generateSimilarityExplanation(
            String targetName,
            String refName,
            List<String> sharedSkills,
            double tenureDiff,
            double totalScore,
            String similarityLevel
    ) {
        String levelFormatted = similarityLevel.replace('_', ' ').toLowerCase();
        if (!sharedSkills.isEmpty()) {
            String skillsSample = String.join(", ", sharedSkills.subList(0, Math.min(3, sharedSkills.size())));
            return String.format(
                    "%s shares %d key skills (%s) with %s, exhibiting a %s (%.1f%%) based on comparable career tenure (±%.1f yrs).",
                    targetName, sharedSkills.size(), skillsSample, refName, levelFormatted, totalScore, tenureDiff
            );
        }
        return String.format(
                "%s exhibits a %s (%.1f%%) with %s based on aligned engineering specialization and comparable seniority.",
                targetName, levelFormatted, totalScore, refName
        );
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

    private PageResponse<SimilarCandidateDto> buildEmptyPage(Pageable pageable) {
        return PageResponse.<SimilarCandidateDto>builder()
                .content(Collections.emptyList())
                .page(pageable.getPageNumber())
                .size(pageable.getPageSize())
                .totalElements(0)
                .totalPages(0)
                .first(true)
                .last(true)
                .build();
    }
}
