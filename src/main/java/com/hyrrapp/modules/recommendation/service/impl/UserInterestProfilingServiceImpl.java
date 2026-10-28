package com.hyrrapp.modules.recommendation.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.DimensionScoreDto;
import com.hyrrapp.modules.recommendation.dto.response.BehavioralIntentSummaryDto;
import com.hyrrapp.modules.recommendation.dto.response.ProfileRebuildResponseDto;
import com.hyrrapp.modules.recommendation.dto.response.UserInterestProfileDto;
import com.hyrrapp.modules.recommendation.entity.RecommendationActivity;
import com.hyrrapp.modules.recommendation.entity.UserInterestDimension;
import com.hyrrapp.modules.recommendation.entity.UserInterestProfile;
import com.hyrrapp.modules.recommendation.entity.UserRecommendationPreference;
import com.hyrrapp.modules.recommendation.enums.BehavioralIntent;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.InterestDimension;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.RecommendationActivityRepository;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.repository.UserInterestDimensionRepository;
import com.hyrrapp.modules.recommendation.repository.UserInterestProfileRepository;
import com.hyrrapp.modules.recommendation.repository.UserRecommendationPreferenceRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.RecommendationActivitySignalService;
import com.hyrrapp.modules.recommendation.service.RecommendationInterestSignalProvider;
import com.hyrrapp.modules.recommendation.service.UserInterestProfilingService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.UserJobPreference;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserSkill;
import com.hyrrapp.modules.user.repository.UserJobPreferenceRepository;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import com.hyrrapp.modules.user.repository.UserSkillRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserInterestProfilingServiceImpl implements UserInterestProfilingService, RecommendationInterestSignalProvider {

    private final UserInterestProfileRepository profileRepository;
    private final UserInterestDimensionRepository dimensionRepository;
    private final RecommendationActivityRepository activityRepository;
    private final RecommendationFeedbackRepository feedbackRepository;
    private final RecommendationActivitySignalService signalService;
    private final RecommendationSecurityValidator securityValidator;

    private final ObjectProvider<UserJobPreferenceRepository> jobPreferenceRepoProvider;
    private final ObjectProvider<UserSkillRepository> userSkillRepoProvider;
    private final ObjectProvider<UserProfileRepository> userProfileRepoProvider;
    private final ObjectProvider<UserRecommendationPreferenceRepository> userRecPrefRepoProvider;
    private final ObjectProvider<JobPostingRepository> jobPostingRepoProvider;
    private final ObjectProvider<CacheService> cacheServiceProvider;

    private final RedisKeyService redisKeyService;
    private final CacheInvalidationService cacheInvalidationService;
    private final ObjectMapper objectMapper;

    private Clock clock = Clock.systemDefaultZone();

    @org.springframework.beans.factory.annotation.Autowired
    @org.springframework.context.annotation.Lazy
    private UserInterestProfilingService self;

    // Cache TTL in seconds (1 hour)
    private static final long PROFILE_CACHE_TTL_SECONDS = 3600L;
    // Calculation staleness threshold in hours (24 hours)
    private static final long PROFILE_STALENESS_HOURS = 24L;

    // Behavioral signal weight matrix
    public static final double EXPLICIT_PREFERENCE_WEIGHT = 10.0;
    public static final double PRIMARY_SKILL_WEIGHT = 12.0;
    public static final double SAVED_JOB_WEIGHT = 8.0;
    public static final double JOB_APPLIED_WEIGHT = 10.0;
    public static final double JOB_VIEWED_WEIGHT = 3.0;
    public static final double COMPANY_FOLLOW_WEIGHT = 7.0;
    public static final double SKILL_INTERACTION_WEIGHT = 4.0;
    public static final double CAREER_GROWTH_WEIGHT = 4.0;
    public static final double PEOPLE_INTERACTION_WEIGHT = 4.0;
    public static final double POSITIVE_FEEDBACK_WEIGHT = 6.0;
    public static final double DISMISSAL_WEIGHT = -5.0;
    public static final double NEGATIVE_FEEDBACK_WEIGHT = -7.0;
    public static final double UNSAVED_UNFOLLOW_WEIGHT = -6.0;

    // Safety caps
    private static final int MAX_EVIDENCE_COUNT_PER_KEY = 20;

    /**
     * Injects a custom Clock for deterministic time-based decay testing.
     */
    public void setClock(Clock clock) {
        if (clock != null) {
            this.clock = clock;
        }
    }

    public void setSelf(UserInterestProfilingService self) {
        this.self = self;
    }

    @Override
    @Transactional(readOnly = true)
    public UserInterestProfileDto getEffectiveProfile(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to access user interest profile");
        }
        securityValidator.assertUserNotAdmin(principal);
        return getEffectiveProfile(principal.getId());
    }

    @Override
    @Transactional
    public UserInterestProfileDto getEffectiveProfile(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }

        // 1. Check Redis Cache
        String cacheKey = redisKeyService.getUserInterestProfileKey(userId);
        try {
            CacheService cache = cacheServiceProvider.getIfAvailable();
            if (cache != null && cache.isAvailable()) {
                Optional<String> cachedJson = cache.getString(cacheKey);
                if (cachedJson.isPresent()) {
                    return objectMapper.readValue(cachedJson.get(), UserInterestProfileDto.class);
                }
            }
        } catch (Exception e) {
            log.debug("Redis cache miss or read error for profile #{}: {}", userId, e.getMessage());
        }

        // 2. Check PostgreSQL Persistence
        LocalDateTime now = LocalDateTime.now(clock);
        Optional<UserInterestProfile> existingOpt = profileRepository.findByUserIdWithDimensions(userId);

        if (existingOpt.isPresent()) {
            UserInterestProfile profile = existingOpt.get();
            Duration age = Duration.between(profile.getLastCalculatedAt(), now);
            if (age.toHours() < PROFILE_STALENESS_HOURS) {
                UserInterestProfileDto dto = toProfileDto(profile);
                cacheProfile(cacheKey, dto);
                return dto;
            }
        }

        // 3. Dynamically calculate fresh profile if missing or stale
        try {
            return (self != null ? self : this).calculateAndSaveProfile(userId);
        } catch (Exception e) {
            log.warn("Failed to calculate fresh profile for user #{}: {}", userId, e.getMessage());
            if (existingOpt.isPresent()) {
                return toProfileDto(existingOpt.get());
            }
            return buildDefaultProfile(userId);
        }
    }

    @Override
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public UserInterestProfileDto calculateAndSaveProfile(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }

        LocalDateTime now = LocalDateTime.now(clock);
        Map<InterestDimension, Map<String, ScoredDimensionAccumulator>> dimensionMap = new EnumMap<>(InterestDimension.class);
        for (InterestDimension dim : InterestDimension.values()) {
            dimensionMap.put(dim, new HashMap<>());
        }

        List<String> keyTriggerSignals = new ArrayList<>();

        // -------------------------------------------------------------
        // Step 1: Explicit Preferences (Never decay: decayFactor = 1.0)
        // -------------------------------------------------------------
        boolean hasExplicitPreferences = extractExplicitPreferences(userId, dimensionMap, keyTriggerSignals);

        // -------------------------------------------------------------
        // Step 2: Validated Behavioral Signals (with Recency Decay)
        // -------------------------------------------------------------
        LocalDateTime cutoff90Days = now.minusDays(90);
        List<RecommendationActivity> recentActivities = activityRepository.findByUserId(
                userId, PageRequest.of(0, 200)).getContent();

        int recentActivitiesLast30Days = 0;
        int jobAppliesCount = 0;
        int jobSavesCount = 0;
        int jobViewsCount = 0;
        int companyInteractionsCount = 0;
        int skillInteractionsCount = 0;
        int careerGrowthCount = 0;
        int peopleInteractionsCount = 0;

        // Cache jobs in bulk if referenced
        Map<Long, JobPosting> jobCache = loadReferencedJobs(recentActivities);

        for (RecommendationActivity act : recentActivities) {
            if (act.getCreatedAt().isBefore(cutoff90Days)) {
                continue;
            }

            double decayFactor = calculateDecayFactor(act.getCreatedAt(), now);
            boolean isLast30Days = act.getCreatedAt().isAfter(now.minusDays(30));
            if (isLast30Days) {
                recentActivitiesLast30Days++;
            }

            // Category interaction tracking
            if (act.getCategory() != null) {
                accumulate(dimensionMap, InterestDimension.RECOMMENDATION_CATEGORY,
                        act.getCategory().name(), 2.0 * decayFactor, act.getCreatedAt());
            }

            switch (act.getActivityType()) {
                case JOB_APPLIED:
                    jobAppliesCount++;
                    accumulateJobSignals(act, jobCache, dimensionMap, JOB_APPLIED_WEIGHT * decayFactor, act.getCreatedAt());
                    keyTriggerSignals.add("Recent job application");
                    break;

                case JOB_SAVED:
                    jobSavesCount++;
                    accumulateJobSignals(act, jobCache, dimensionMap, SAVED_JOB_WEIGHT * decayFactor, act.getCreatedAt());
                    keyTriggerSignals.add("Saved job bookmark");
                    break;

                case JOB_VIEWED:
                case JOB_RECOMMENDATION_CLICKED:
                    jobViewsCount++;
                    accumulateJobSignals(act, jobCache, dimensionMap, JOB_VIEWED_WEIGHT * decayFactor, act.getCreatedAt());
                    break;

                case JOB_DISMISSED:
                case RECOMMENDATION_DISMISSED:
                    accumulateJobSignals(act, jobCache, dimensionMap, DISMISSAL_WEIGHT, act.getCreatedAt());
                    break;

                case JOB_UNSAVED:
                    accumulateJobSignals(act, jobCache, dimensionMap, UNSAVED_UNFOLLOW_WEIGHT, act.getCreatedAt());
                    break;

                case COMPANY_FOLLOWED:
                    companyInteractionsCount += 2;
                    if (act.getTargetId() != null) {
                        accumulate(dimensionMap, InterestDimension.COMPANY, "company:" + act.getTargetId(),
                                COMPANY_FOLLOW_WEIGHT * decayFactor, act.getCreatedAt());
                    }
                    keyTriggerSignals.add("Followed corporate organization");
                    break;

                case COMPANY_UNFOLLOWED:
                    if (act.getTargetId() != null) {
                        accumulate(dimensionMap, InterestDimension.COMPANY, "company:" + act.getTargetId(),
                                UNSAVED_UNFOLLOW_WEIGHT, act.getCreatedAt());
                    }
                    break;

                case COMPANY_VIEWED:
                case COMPANY_RECOMMENDATION_CLICKED:
                    companyInteractionsCount++;
                    if (act.getTargetId() != null) {
                        accumulate(dimensionMap, InterestDimension.COMPANY, "company:" + act.getTargetId(),
                                3.0 * decayFactor, act.getCreatedAt());
                    }
                    break;

                case SKILL_RECOMMENDATION_CLICKED:
                    skillInteractionsCount++;
                    accumulate(dimensionMap, InterestDimension.RECOMMENDATION_CATEGORY,
                            RecommendationCategory.SKILLS.name(), SKILL_INTERACTION_WEIGHT * decayFactor, act.getCreatedAt());
                    keyTriggerSignals.add("Interacted with technical skill recommendation");
                    break;

                case CAREER_GROWTH_RECOMMENDATION_CLICKED:
                    careerGrowthCount++;
                    accumulate(dimensionMap, InterestDimension.RECOMMENDATION_CATEGORY,
                            RecommendationCategory.CAREER_GROWTH.name(), CAREER_GROWTH_WEIGHT * decayFactor, act.getCreatedAt());
                    keyTriggerSignals.add("Explored career progression pathways");
                    break;

                case PEOPLE_RECOMMENDATION_CLICKED:
                case PROFILE_VIEWED:
                case CONNECTION_REQUESTED:
                case CONNECTION_ACCEPTED:
                    peopleInteractionsCount++;
                    accumulate(dimensionMap, InterestDimension.RECOMMENDATION_CATEGORY,
                            RecommendationCategory.PEOPLE.name(), PEOPLE_INTERACTION_WEIGHT * decayFactor, act.getCreatedAt());
                    break;

                case RECOMMENDATION_HELPFUL:
                    if (act.getCategory() != null) {
                        accumulate(dimensionMap, InterestDimension.RECOMMENDATION_CATEGORY,
                                act.getCategory().name(), POSITIVE_FEEDBACK_WEIGHT * decayFactor, act.getCreatedAt());
                    }
                    break;

                case RECOMMENDATION_NOT_HELPFUL:
                    if (act.getCategory() != null) {
                        accumulate(dimensionMap, InterestDimension.RECOMMENDATION_CATEGORY,
                                act.getCategory().name(), NEGATIVE_FEEDBACK_WEIGHT, act.getCreatedAt());
                    }
                    break;

                default:
                    break;
            }
        }

        // -------------------------------------------------------------
        // Step 3: Explicit Feedback Pruning & Negative Suppressions
        // -------------------------------------------------------------
        applyNegativeFeedbackSuppressions(userId, dimensionMap);

        // -------------------------------------------------------------
        // Step 4: Classify Behavioral Intent
        // -------------------------------------------------------------
        IntentClassificationResult intentResult = classifyIntent(
                recentActivitiesLast30Days,
                jobAppliesCount,
                jobSavesCount,
                jobViewsCount,
                companyInteractionsCount,
                skillInteractionsCount,
                careerGrowthCount,
                peopleInteractionsCount,
                hasExplicitPreferences,
                recentActivities.size()
        );

        // -------------------------------------------------------------
        // Step 5: Normalize and Rank Dimension Scores
        // -------------------------------------------------------------
        Map<InterestDimension, List<DimensionScoreDto>> finalDimensionScores = new EnumMap<>(InterestDimension.class);
        for (InterestDimension dim : InterestDimension.values()) {
            List<DimensionScoreDto> scoredList = dimensionMap.get(dim).values().stream()
                    .map(ScoredDimensionAccumulator::toDto)
                    .filter(d -> d.getScore() > 0)
                    .sorted((a, b) -> Integer.compare(b.getScore(), a.getScore()))
                    .collect(Collectors.toList());
            finalDimensionScores.put(dim, scoredList);
        }

        List<DimensionScoreDto> topSkills = finalDimensionScores.getOrDefault(InterestDimension.SKILL, Collections.emptyList());
        List<DimensionScoreDto> topTitles = finalDimensionScores.getOrDefault(InterestDimension.JOB_TITLE, Collections.emptyList());
        List<DimensionScoreDto> topIndustries = finalDimensionScores.getOrDefault(InterestDimension.INDUSTRY, Collections.emptyList());
        List<DimensionScoreDto> topLocations = finalDimensionScores.getOrDefault(InterestDimension.LOCATION, Collections.emptyList());
        List<DimensionScoreDto> topCategories = finalDimensionScores.getOrDefault(InterestDimension.RECOMMENDATION_CATEGORY, Collections.emptyList());

        // -------------------------------------------------------------
        // Step 6: Persist UserInterestProfile in PostgreSQL
        // -------------------------------------------------------------
        UserInterestProfile profile = profileRepository.findByUserId(userId)
                .orElseGet(() -> UserInterestProfile.builder().userId(userId).build());

        profile.setPrimaryIntent(intentResult.primaryIntent);
        profile.setSecondaryIntent(intentResult.secondaryIntent);
        profile.setIntentConfidence(intentResult.confidence);
        profile.setIntentExplanation(intentResult.explanation);
        profile.setLastCalculatedAt(now);
        profile.setProfileVersion(profile.getProfileVersion() != null ? profile.getProfileVersion() + 1 : 1L);

        profile.setTopSkills(formatSummaryString(topSkills, 5));
        profile.setTopJobTitles(formatSummaryString(topTitles, 5));
        profile.setTopIndustries(formatSummaryString(topIndustries, 5));
        profile.setTopLocations(formatSummaryString(topLocations, 5));
        profile.setTopCategories(formatSummaryString(topCategories, 5));

        try {
            profile.setDimensionsJson(objectMapper.writeValueAsString(finalDimensionScores));
        } catch (Exception e) {
            log.warn("Failed to serialize dimension scores to JSON for user #{}: {}", userId, e.getMessage());
            profile.setDimensionsJson("{}");
        }

        UserInterestProfile savedProfile = profileRepository.save(profile);

        // Update child dimension table
        try {
            syncDimensions(savedProfile, finalDimensionScores);
        } catch (Exception e) {
            log.warn("Non-fatal: failed to synchronize user_interest_dimensions child rows for profile #{}: {}",
                    savedProfile.getId(), e.getMessage());
        }

        UserInterestProfileDto responseDto = UserInterestProfileDto.builder()
                .userId(userId)
                .primaryIntent(intentResult.primaryIntent)
                .secondaryIntent(intentResult.secondaryIntent)
                .intentConfidence(intentResult.confidence)
                .intentExplanation(intentResult.explanation)
                .topSkills(topSkills.stream().limit(10).collect(Collectors.toList()))
                .topJobTitles(topTitles.stream().limit(10).collect(Collectors.toList()))
                .topIndustries(topIndustries.stream().limit(10).collect(Collectors.toList()))
                .topLocations(topLocations.stream().limit(10).collect(Collectors.toList()))
                .topCategories(topCategories.stream().limit(10).collect(Collectors.toList()))
                .dimensionScores(finalDimensionScores)
                .profileVersion(savedProfile.getProfileVersion())
                .lastCalculatedAt(now)
                .build();

        // -------------------------------------------------------------
        // Step 7: Update Redis Cache
        // -------------------------------------------------------------
        String cacheKey = redisKeyService.getUserInterestProfileKey(userId);
        cacheProfile(cacheKey, responseDto);

        log.info("Calculated and persisted interest profile for user #{} with primary intent: {}",
                userId, intentResult.primaryIntent);
        return responseDto;
    }

    @Override
    @Transactional(readOnly = true)
    public BehavioralIntentSummaryDto getBehavioralIntent(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to access behavioral intent");
        }
        securityValidator.assertUserNotAdmin(principal);

        UserInterestProfileDto profile = getEffectiveProfile(principal.getId());

        List<String> signals = new ArrayList<>();
        if (!profile.getTopJobTitles().isEmpty()) {
            signals.add("Target titles: " + profile.getTopJobTitles().stream()
                    .limit(2).map(DimensionScoreDto::getKey).collect(Collectors.joining(", ")));
        }
        if (!profile.getTopSkills().isEmpty()) {
            signals.add("Key skills: " + profile.getTopSkills().stream()
                    .limit(3).map(DimensionScoreDto::getKey).collect(Collectors.joining(", ")));
        }
        if (!profile.getTopCategories().isEmpty()) {
            signals.add("Preferred category: " + profile.getTopCategories().get(0).getKey());
        }

        return BehavioralIntentSummaryDto.builder()
                .userId(principal.getId())
                .primaryIntent(profile.getPrimaryIntent())
                .secondaryIntent(profile.getSecondaryIntent())
                .confidence(profile.getIntentConfidence())
                .explanation(profile.getIntentExplanation())
                .keySignals(signals)
                .calculatedAt(profile.getLastCalculatedAt())
                .build();
    }

    @Override
    @Transactional
    public ProfileRebuildResponseDto rebuildProfile(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to rebuild interest profile");
        }
        securityValidator.assertUserNotAdmin(principal);

        invalidateProfileCache(principal.getId());
        UserInterestProfileDto rebuilt = (self != null ? self : this).calculateAndSaveProfile(principal.getId());

        int totalDimensions = rebuilt.getDimensionScores().values().stream()
                .mapToInt(List::size)
                .sum();

        return ProfileRebuildResponseDto.builder()
                .userId(principal.getId())
                .status("REBUILT_SUCCESSFULLY")
                .primaryIntent(rebuilt.getPrimaryIntent())
                .dimensionsComputed(totalDimensions)
                .rebuiltAt(rebuilt.getLastCalculatedAt())
                .build();
    }

    @Override
    public void invalidateProfileCache(Long userId) {
        if (userId != null) {
            try {
                cacheInvalidationService.invalidateUserInterestProfile(userId);
            } catch (Exception e) {
                log.warn("Failed to invalidate user interest profile cache for #{}: {}", userId, e.getMessage());
            }
        }
    }

    // =========================================================================
    // RecommendationInterestSignalProvider Implementation (Downstream Contract)
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public Map<String, Integer> getSkillAffinities(Long userId) {
        if (userId == null) return Collections.emptyMap();
        UserInterestProfileDto profile = getEffectiveProfile(userId);
        Map<String, Integer> map = new LinkedHashMap<>();
        for (DimensionScoreDto dto : profile.getTopSkills()) {
            map.put(dto.getKey(), dto.getScore());
        }
        return map;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Integer> getCategoryAffinities(Long userId) {
        if (userId == null) return Collections.emptyMap();
        UserInterestProfileDto profile = getEffectiveProfile(userId);
        Map<String, Integer> map = new LinkedHashMap<>();
        for (DimensionScoreDto dto : profile.getTopCategories()) {
            map.put(dto.getKey(), dto.getScore());
        }
        return map;
    }

    @Override
    @Transactional(readOnly = true)
    public Set<String> getPreferredJobTitles(Long userId) {
        if (userId == null) return Collections.emptySet();
        UserInterestProfileDto profile = getEffectiveProfile(userId);
        return profile.getTopJobTitles().stream()
                .map(DimensionScoreDto::getKey)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    @Override
    @Transactional(readOnly = true)
    public Set<String> getPreferredLocations(Long userId) {
        if (userId == null) return Collections.emptySet();
        UserInterestProfileDto profile = getEffectiveProfile(userId);
        return profile.getTopLocations().stream()
                .map(DimensionScoreDto::getKey)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    @Override
    @Transactional(readOnly = true)
    public Set<String> getPreferredWorkModes(Long userId) {
        if (userId == null) return Collections.emptySet();
        UserInterestProfileDto profile = getEffectiveProfile(userId);
        List<DimensionScoreDto> modes = profile.getDimensionScores().get(InterestDimension.WORK_MODE);
        if (modes == null) return Collections.emptySet();
        return modes.stream().map(DimensionScoreDto::getKey).collect(Collectors.toSet());
    }

    @Override
    @Transactional(readOnly = true)
    public BehavioralIntent getPrimaryIntent(Long userId) {
        if (userId == null) return BehavioralIntent.INSUFFICIENT_DATA;
        return getEffectiveProfile(userId).getPrimaryIntent();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isTargetSuppressed(Long userId, RecommendationCategory category, Long targetId) {
        if (userId == null || category == null || targetId == null) return false;
        List<Long> suppressed = signalService.getNegativeSignalTargetIds(userId, category, null);
        return suppressed.contains(targetId);
    }

    // =========================================================================
    // Helper & Algorithmic Methods
    // =========================================================================

    private boolean extractExplicitPreferences(Long userId,
                                               Map<InterestDimension, Map<String, ScoredDimensionAccumulator>> dimensionMap,
                                               List<String> keyTriggerSignals) {
        boolean hasData = false;

        // 1. UserJobPreference
        try {
            UserJobPreferenceRepository repo = jobPreferenceRepoProvider.getIfAvailable();
            if (repo != null) {
                Optional<UserJobPreference> ujpOpt = repo.findByUserId(userId);
                if (ujpOpt.isPresent()) {
                    hasData = true;
                    UserJobPreference ujp = ujpOpt.get();
                    if (ujp.getJobCategory() != null && !ujp.getJobCategory().isBlank()) {
                        accumulate(dimensionMap, InterestDimension.JOB_CATEGORY, ujp.getJobCategory(),
                                EXPLICIT_PREFERENCE_WEIGHT, null);
                    }
                    if (ujp.getDesiredJobTitles() != null) {
                        for (String title : ujp.getDesiredJobTitles()) {
                            accumulate(dimensionMap, InterestDimension.JOB_TITLE, title,
                                    EXPLICIT_PREFERENCE_WEIGHT, null);
                        }
                    }
                    if (ujp.getWorkModes() != null) {
                        for (String wm : ujp.getWorkModes()) {
                            accumulate(dimensionMap, InterestDimension.WORK_MODE, wm,
                                    EXPLICIT_PREFERENCE_WEIGHT, null);
                        }
                    }
                    if (ujp.getPreferredLocations() != null) {
                        for (String loc : ujp.getPreferredLocations()) {
                            accumulate(dimensionMap, InterestDimension.LOCATION, loc,
                                    EXPLICIT_PREFERENCE_WEIGHT, null);
                        }
                    }
                    if (ujp.getEmploymentTypes() != null) {
                        for (String et : ujp.getEmploymentTypes()) {
                            accumulate(dimensionMap, InterestDimension.EMPLOYMENT_TYPE, et,
                                    EXPLICIT_PREFERENCE_WEIGHT, null);
                        }
                    }
                    keyTriggerSignals.add("Configured career job preferences");
                }
            }
        } catch (Exception e) {
            log.debug("Could not read UserJobPreference for user #{}: {}", userId, e.getMessage());
        }

        // 2. UserSkills
        try {
            UserSkillRepository skillRepo = userSkillRepoProvider.getIfAvailable();
            if (skillRepo != null) {
                List<UserSkill> skills = skillRepo.findByUserIdWithSkill(userId);
                if (!skills.isEmpty()) {
                    hasData = true;
                    for (UserSkill us : skills) {
                        if (us.getSkill() != null && us.getSkill().getName() != null) {
                            double weight = us.isPrimary() ? PRIMARY_SKILL_WEIGHT : EXPLICIT_PREFERENCE_WEIGHT;
                            accumulate(dimensionMap, InterestDimension.SKILL, us.getSkill().getName(),
                                    weight, us.getCreatedAt());
                        }
                    }
                    keyTriggerSignals.add(skills.size() + " profile skills indexed");
                }
            }
        } catch (Exception e) {
            log.debug("Could not read UserSkills for user #{}: {}", userId, e.getMessage());
        }

        // 3. UserProfile (Industry, Title, Location)
        try {
            UserProfileRepository profRepo = userProfileRepoProvider.getIfAvailable();
            if (profRepo != null) {
                Optional<UserProfile> upOpt = profRepo.findByUserId(userId);
                if (upOpt.isPresent()) {
                    UserProfile up = upOpt.get();
                    if (up.getIndustry() != null && !up.getIndustry().isBlank()) {
                        hasData = true;
                        accumulate(dimensionMap, InterestDimension.INDUSTRY, up.getIndustry(),
                                EXPLICIT_PREFERENCE_WEIGHT, null);
                    }
                    if (up.getCurrentPosition() != null && !up.getCurrentPosition().isBlank()) {
                        hasData = true;
                        accumulate(dimensionMap, InterestDimension.JOB_TITLE, up.getCurrentPosition(),
                                8.0, null);
                    }
                    if (up.getCity() != null && !up.getCity().isBlank()) {
                        hasData = true;
                        accumulate(dimensionMap, InterestDimension.LOCATION, up.getCity(),
                                6.0, null);
                    }
                }
            }
        } catch (Exception e) {
            log.debug("Could not read UserProfile for user #{}: {}", userId, e.getMessage());
        }

        // 4. UserRecommendationPreference
        try {
            UserRecommendationPreferenceRepository recPrefRepo = userRecPrefRepoProvider.getIfAvailable();
            if (recPrefRepo != null) {
                Optional<UserRecommendationPreference> urpOpt = recPrefRepo.findByUserId(userId);
                if (urpOpt.isPresent()) {
                    UserRecommendationPreference urp = urpOpt.get();
                    if (urp.getPreferredJobTypes() != null && !urp.getPreferredJobTypes().isBlank()) {
                        for (String pjt : urp.getPreferredJobTypes().split(",")) {
                            accumulate(dimensionMap, InterestDimension.EMPLOYMENT_TYPE, pjt.trim(),
                                    EXPLICIT_PREFERENCE_WEIGHT, null);
                        }
                    }
                    if (urp.getPreferredLocations() != null && !urp.getPreferredLocations().isBlank()) {
                        for (String pl : urp.getPreferredLocations().split(",")) {
                            accumulate(dimensionMap, InterestDimension.LOCATION, pl.trim(),
                                    EXPLICIT_PREFERENCE_WEIGHT, null);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.debug("Could not read UserRecommendationPreference for user #{}: {}", userId, e.getMessage());
        }

        return hasData;
    }

    private void accumulateJobSignals(RecommendationActivity act,
                                      Map<Long, JobPosting> jobCache,
                                      Map<InterestDimension, Map<String, ScoredDimensionAccumulator>> dimensionMap,
                                      double weight,
                                      LocalDateTime eventTime) {
        if (act.getTargetId() == null) return;
        JobPosting job = jobCache.get(act.getTargetId());
        if (job == null) return;

        if (job.getDepartment() != null && !job.getDepartment().isBlank()) {
            accumulate(dimensionMap, InterestDimension.JOB_CATEGORY, job.getDepartment(), weight * 0.8, eventTime);
        }
        if (job.getTitle() != null && !job.getTitle().isBlank()) {
            accumulate(dimensionMap, InterestDimension.JOB_TITLE, job.getTitle(), weight, eventTime);
        }
        if (job.getCompany() != null && !job.getCompany().isBlank()) {
            accumulate(dimensionMap, InterestDimension.COMPANY, job.getCompany(), weight * 0.7, eventTime);
        }
        if (job.getLocation() != null && !job.getLocation().isBlank()) {
            accumulate(dimensionMap, InterestDimension.LOCATION, job.getLocation(), weight * 0.6, eventTime);
        }
        if (job.getEmploymentType() != null && !job.getEmploymentType().isBlank()) {
            accumulate(dimensionMap, InterestDimension.WORK_MODE, job.getEmploymentType(), weight * 0.5, eventTime);
        }
        if (job.getSkills() != null && !job.getSkills().isBlank()) {
            for (String sk : job.getSkills().split(",")) {
                String trimmed = sk.trim();
                if (!trimmed.isEmpty()) {
                    accumulate(dimensionMap, InterestDimension.SKILL, trimmed, weight * 0.6, eventTime);
                }
            }
        }
    }

    private void applyNegativeFeedbackSuppressions(Long userId,
                                                  Map<InterestDimension, Map<String, ScoredDimensionAccumulator>> dimensionMap) {
        try {
            List<FeedbackType> suppressTypes = Arrays.stream(FeedbackType.values())
                    .filter(FeedbackType::isSuppressTarget)
                    .toList();
            List<Long> dismissedJobs = feedbackRepository.findActiveSuppressedTargetIds(
                    userId, RecommendationCategory.JOBS, suppressTypes, LocalDateTime.now());

            if (!dismissedJobs.isEmpty()) {
                accumulate(dimensionMap, InterestDimension.RECOMMENDATION_CATEGORY,
                        RecommendationCategory.JOBS.name(), -5.0 * Math.min(5, dismissedJobs.size()), null);
            }
        } catch (Exception e) {
            log.debug("Non-fatal: could not evaluate feedback suppressions: {}", e.getMessage());
        }
    }

    private void accumulate(Map<InterestDimension, Map<String, ScoredDimensionAccumulator>> dimensionMap,
                            InterestDimension dimension,
                            String rawKey,
                            double deltaWeight,
                            LocalDateTime eventTime) {
        if (rawKey == null || rawKey.isBlank()) return;
        String cleanKey = rawKey.trim();
        String lookupKey = cleanKey.toLowerCase();

        Map<String, ScoredDimensionAccumulator> map = dimensionMap.get(dimension);
        ScoredDimensionAccumulator acc = map.computeIfAbsent(lookupKey, k -> new ScoredDimensionAccumulator(dimension, cleanKey));
        acc.addWeight(deltaWeight, eventTime);
    }

    private double calculateDecayFactor(LocalDateTime eventTime, LocalDateTime now) {
        if (eventTime == null) return 1.0;
        long daysOld = Duration.between(eventTime, now).toDays();
        if (daysOld <= 7) {
            return 1.0; // 100%
        } else if (daysOld <= 30) {
            return 0.75; // 75%
        } else if (daysOld <= 90) {
            return 0.50; // 50%
        } else {
            return 0.25; // 25%
        }
    }

    private IntentClassificationResult classifyIntent(int recentActivities30d,
                                                      int jobApplies,
                                                      int jobSaves,
                                                      int jobViews,
                                                      int companyInteractions,
                                                      int skillInteractions,
                                                      int careerInteractions,
                                                      int peopleInteractions,
                                                      boolean hasExplicitPreferences,
                                                      int totalLifetimeActivities) {
        // 1. INSUFFICIENT_DATA
        if (!hasExplicitPreferences && totalLifetimeActivities == 0) {
            return new IntentClassificationResult(
                    BehavioralIntent.INSUFFICIENT_DATA,
                    null,
                    30,
                    "Insufficient profile preferences and behavioral data; standard baseline recommendations will be provided."
            );
        }

        // 2. LOW_RECENT_ACTIVITY
        if (recentActivities30d == 0 && (hasExplicitPreferences || totalLifetimeActivities > 0)) {
            return new IntentClassificationResult(
                    BehavioralIntent.LOW_RECENT_ACTIVITY,
                    BehavioralIntent.EXPLORING_OPPORTUNITIES,
                    50,
                    "No interactions recorded within the last 30 days; recommendations are calibrated from explicit profile preferences."
            );
        }

        // 3. ACTIVELY_JOB_SEEKING
        if (jobApplies >= 1 || jobSaves >= 2 || (jobViews >= 5 && hasExplicitPreferences)) {
            int confidence = Math.min(95, 75 + (jobApplies * 5) + (jobSaves * 3));
            BehavioralIntent secondary = (skillInteractions >= 1) ? BehavioralIntent.SKILL_DEVELOPMENT
                    : (companyInteractions >= 1) ? BehavioralIntent.COMPANY_EXPLORATION
                    : BehavioralIntent.EXPLORING_OPPORTUNITIES;
            return new IntentClassificationResult(
                    BehavioralIntent.ACTIVELY_JOB_SEEKING,
                    secondary,
                    confidence,
                    "Active job search detected from recent applications, saved postings, and consistent job detail exploration."
            );
        }

        // 4. COMPANY_EXPLORATION
        if (companyInteractions >= 2 && companyInteractions >= (recentActivities30d * 0.3)) {
            return new IntentClassificationResult(
                    BehavioralIntent.COMPANY_EXPLORATION,
                    BehavioralIntent.EXPLORING_OPPORTUNITIES,
                    75,
                    "Focused research on target organizations, employer brands, and corporate networks."
            );
        }

        // 5. SKILL_DEVELOPMENT
        if (skillInteractions >= 2) {
            return new IntentClassificationResult(
                    BehavioralIntent.SKILL_DEVELOPMENT,
                    BehavioralIntent.CAREER_GROWTH,
                    75,
                    "Active engagement with skill gaps, technical proficiencies, and learning resources."
            );
        }

        // 6. CAREER_GROWTH
        if (careerInteractions >= 1) {
            return new IntentClassificationResult(
                    BehavioralIntent.CAREER_GROWTH,
                    BehavioralIntent.SKILL_DEVELOPMENT,
                    70,
                    "Interest in leadership pathways, career advancement trajectories, and promotional opportunities."
            );
        }

        // 7. PROFESSIONAL_DISCOVERY
        if (peopleInteractions >= 2) {
            return new IntentClassificationResult(
                    BehavioralIntent.PROFESSIONAL_DISCOVERY,
                    BehavioralIntent.EXPLORING_OPPORTUNITIES,
                    70,
                    "Active networking and discovery of peers, alumni, and recruiting contacts."
            );
        }

        // 8. EXPLORING_OPPORTUNITIES (default fallback)
        return new IntentClassificationResult(
                BehavioralIntent.EXPLORING_OPPORTUNITIES,
                null,
                65,
                "Broad career exploration across multiple job families and industry tracks."
        );
    }

    private Map<Long, JobPosting> loadReferencedJobs(List<RecommendationActivity> activities) {
        JobPostingRepository jobRepo = jobPostingRepoProvider.getIfAvailable();
        if (jobRepo == null) return Collections.emptyMap();

        Set<Long> jobIds = activities.stream()
                .filter(a -> a.getCategory() == RecommendationCategory.JOBS || a.getCategory() == RecommendationCategory.SIMILAR_JOBS)
                .map(RecommendationActivity::getTargetId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (jobIds.isEmpty()) return Collections.emptyMap();

        Map<Long, JobPosting> cache = new HashMap<>();
        jobRepo.findAllById(jobIds).forEach(j -> cache.put(j.getId(), j));
        return cache;
    }

    private void cacheProfile(String key, UserInterestProfileDto dto) {
        try {
            CacheService cache = cacheServiceProvider.getIfAvailable();
            if (cache != null && cache.isAvailable()) {
                String json = objectMapper.writeValueAsString(dto);
                cache.setString(key, json, PROFILE_CACHE_TTL_SECONDS);
            }
        } catch (Exception e) {
            log.debug("Non-fatal: could not cache profile in Redis: {}", e.getMessage());
        }
    }

    private UserInterestProfileDto toProfileDto(UserInterestProfile entity) {
        Map<InterestDimension, List<DimensionScoreDto>> dimensionScores = new HashMap<>();
        if (entity.getDimensionsJson() != null && !entity.getDimensionsJson().isBlank()) {
            try {
                dimensionScores = objectMapper.readValue(
                        entity.getDimensionsJson(),
                        new TypeReference<Map<InterestDimension, List<DimensionScoreDto>>>() {}
                );
            } catch (Exception e) {
                log.debug("Could not deserialize dimensionsJson for profile #{}: {}", entity.getId(), e.getMessage());
            }
        }

        return UserInterestProfileDto.builder()
                .userId(entity.getUserId())
                .primaryIntent(entity.getPrimaryIntent())
                .secondaryIntent(entity.getSecondaryIntent())
                .intentConfidence(entity.getIntentConfidence())
                .intentExplanation(entity.getIntentExplanation())
                .topSkills(dimensionScores.getOrDefault(InterestDimension.SKILL, Collections.emptyList()))
                .topJobTitles(dimensionScores.getOrDefault(InterestDimension.JOB_TITLE, Collections.emptyList()))
                .topIndustries(dimensionScores.getOrDefault(InterestDimension.INDUSTRY, Collections.emptyList()))
                .topLocations(dimensionScores.getOrDefault(InterestDimension.LOCATION, Collections.emptyList()))
                .topCategories(dimensionScores.getOrDefault(InterestDimension.RECOMMENDATION_CATEGORY, Collections.emptyList()))
                .dimensionScores(dimensionScores)
                .profileVersion(entity.getProfileVersion())
                .lastCalculatedAt(entity.getLastCalculatedAt())
                .build();
    }

    private String formatSummaryString(List<DimensionScoreDto> list, int limit) {
        if (list == null || list.isEmpty()) return "";
        return list.stream()
                .limit(limit)
                .map(d -> d.getKey() + ":" + d.getScore())
                .collect(Collectors.joining(", "));
    }

    private void syncDimensions(UserInterestProfile profile, Map<InterestDimension, List<DimensionScoreDto>> finalDimensionScores) {
        if (profile == null || profile.getId() == null || finalDimensionScores == null) {
            return;
        }

        List<UserInterestDimension> existingList = dimensionRepository.findByProfileId(profile.getId());
        if (existingList == null) {
            existingList = Collections.emptyList();
        }

        Map<String, UserInterestDimension> existingMap = new HashMap<>();
        for (UserInterestDimension d : existingList) {
            if (d.getDimension() != null && d.getDimensionKey() != null) {
                String compositeKey = d.getDimension().name() + ":" + d.getDimensionKey().trim();
                existingMap.put(compositeKey, d);
            }
        }

        List<UserInterestDimension> toSave = new ArrayList<>();
        Set<String> processedKeys = new HashSet<>();

        for (Map.Entry<InterestDimension, List<DimensionScoreDto>> entry : finalDimensionScores.entrySet()) {
            InterestDimension dim = entry.getKey();
            if (dim == null || entry.getValue() == null) {
                continue;
            }
            for (DimensionScoreDto dto : entry.getValue()) {
                if (dto == null || dto.getKey() == null || dto.getKey().isBlank()) {
                    continue;
                }
                String trimmedKey = dto.getKey().trim();
                if (trimmedKey.length() > 100) {
                    trimmedKey = trimmedKey.substring(0, 100);
                }
                String compositeKey = dim.name() + ":" + trimmedKey;
                if (!processedKeys.add(compositeKey)) {
                    continue;
                }

                UserInterestDimension dimEntity = existingMap.remove(compositeKey);
                if (dimEntity != null) {
                    dimEntity.setScore(dto.getScore() != null ? dto.getScore() : 0);
                    dimEntity.setEvidenceCount(dto.getEvidenceCount() != null ? dto.getEvidenceCount() : 1);
                    dimEntity.setLastInteractionAt(dto.getLastInteractionAt());
                    dimEntity.setUpdatedAt(LocalDateTime.now());
                    toSave.add(dimEntity);
                } else {
                    toSave.add(UserInterestDimension.builder()
                            .profile(profile)
                            .dimension(dim)
                            .dimensionKey(trimmedKey)
                            .score(dto.getScore() != null ? dto.getScore() : 0)
                            .evidenceCount(dto.getEvidenceCount() != null ? dto.getEvidenceCount() : 1)
                            .lastInteractionAt(dto.getLastInteractionAt())
                            .build());
                }
            }
        }

        // Delete obsolete dimensions first if any
        if (!existingMap.isEmpty()) {
            dimensionRepository.deleteAll(existingMap.values());
            dimensionRepository.flush();
        }

        // Save updated and newly inserted dimensions
        if (!toSave.isEmpty()) {
            dimensionRepository.saveAll(toSave);
        }
    }

    private UserInterestProfileDto buildDefaultProfile(Long userId) {
        return UserInterestProfileDto.builder()
                .userId(userId)
                .primaryIntent(BehavioralIntent.INSUFFICIENT_DATA)
                .secondaryIntent(null)
                .intentConfidence(0)
                .intentExplanation("Insufficient interaction data to form behavioral intent.")
                .topSkills(Collections.emptyList())
                .topJobTitles(Collections.emptyList())
                .topIndustries(Collections.emptyList())
                .topLocations(Collections.emptyList())
                .topCategories(Collections.emptyList())
                .dimensionScores(Collections.emptyMap())
                .profileVersion(1L)
                .lastCalculatedAt(LocalDateTime.now(clock))
                .build();
    }

    private static class ScoredDimensionAccumulator {
        private final InterestDimension dimension;
        private final String displayKey;
        private double totalWeight = 0.0;
        private int evidenceCount = 0;
        private LocalDateTime lastInteractionAt;

        public ScoredDimensionAccumulator(InterestDimension dimension, String displayKey) {
            this.dimension = dimension;
            this.displayKey = displayKey;
        }

        public void addWeight(double weight, LocalDateTime time) {
            if (evidenceCount < MAX_EVIDENCE_COUNT_PER_KEY) {
                this.totalWeight += weight;
                this.evidenceCount++;
            }
            if (time != null && (lastInteractionAt == null || time.isAfter(lastInteractionAt))) {
                this.lastInteractionAt = time;
            }
        }

        public DimensionScoreDto toDto() {
            // Baseline normalization: scale to 0 - 100
            int normalizedScore = Math.min(100, Math.max(0, (int) Math.round(totalWeight * 3.5)));
            return DimensionScoreDto.builder()
                    .dimension(dimension)
                    .key(displayKey)
                    .score(normalizedScore)
                    .evidenceCount(evidenceCount)
                    .lastInteractionAt(lastInteractionAt)
                    .build();
        }
    }

    private record IntentClassificationResult(
            BehavioralIntent primaryIntent,
            BehavioralIntent secondaryIntent,
            int confidence,
            String explanation
    ) {}
}
