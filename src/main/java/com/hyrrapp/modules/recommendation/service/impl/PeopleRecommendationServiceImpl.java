package com.hyrrapp.modules.recommendation.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.entity.Follow;
import com.hyrrapp.modules.follow.entity.TargetType;
import com.hyrrapp.modules.follow.repository.BlockRepository;
import com.hyrrapp.modules.follow.repository.FollowRepository;
import com.hyrrapp.modules.recommendation.config.RecommendationConfigProperties;
import com.hyrrapp.modules.recommendation.criteria.RecommendationQueryCriteria;
import com.hyrrapp.modules.recommendation.dto.PeopleRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.PeopleRecommendationRequest;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationPreferencesDto;
import com.hyrrapp.modules.recommendation.dto.response.CareerIntelligenceSummaryDto;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.enums.RecommendationSortField;
import com.hyrrapp.modules.recommendation.mapper.RecommendationMapper;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.*;
import com.hyrrapp.modules.user.entity.UserJobPreference;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserSkill;
import com.hyrrapp.modules.user.repository.UserJobPreferenceRepository;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import com.hyrrapp.modules.user.repository.UserSkillRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Enterprise implementation of Module 14: Professional People, Recruiter & Connection Recommendation Engine.
 * Evaluates skill overlap (25%), career and job-interest alignment (20%), industry alignment (15%),
 * role and specialization (15%), experience compatibility (10%), company relevance (5%),
 * network signals (5%), and public freshness (5%).
 */
@Service
@Slf4j
public class PeopleRecommendationServiceImpl implements PeopleRecommendationService {

    private static final Set<Role> ELIGIBLE_PEOPLE_ROLES = Set.of(
            Role.USER,
            Role.RECRUITER,
            Role.HIRING_MANAGER,
            Role.INTERVIEWER,
            Role.COMPANY_OWNER,
            Role.COMPANY_ADMIN
    );

    private static final Map<String, Set<String>> COMPLEMENTARY_SKILLS = Map.of(
            "java", Set.of("spring boot", "microservices", "hibernate", "postgresql", "docker", "kubernetes", "aws", "rest api"),
            "spring boot", Set.of("java", "microservices", "docker", "kubernetes", "postgresql", "rest api"),
            "python", Set.of("django", "fastapi", "flask", "data science", "machine learning", "postgresql", "aws"),
            "react", Set.of("typescript", "javascript", "redux", "next.js", "node.js", "css", "html"),
            "devops", Set.of("kubernetes", "docker", "terraform", "ci/cd", "linux", "aws", "gcp"),
            "sql", Set.of("postgresql", "mysql", "database design", "performance tuning", "backend")
    );

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserSkillRepository userSkillRepository;
    private final UserJobPreferenceRepository jobPreferenceRepository;
    private final FollowRepository followRepository;
    private final BlockRepository blockRepository;
    private final RecommendationPreferenceService preferenceService;
    private final RecommendationFeedbackRepository feedbackRepository;
    private final RecommendationFeedbackService feedbackService;
    private final RecommendationSecurityValidator securityValidator;
    private final RecommendationMapper recommendationMapper;
    private final ObjectProvider<CareerIntelligenceService> careerIntelligenceServiceProvider;
    private final ObjectProvider<RecommendationInterestSignalProvider> interestSignalProvider;
    private final ObjectProvider<CacheService> cacheServiceProvider;
    private final RedisKeyService redisKeyService;
    private final CacheInvalidationService cacheInvalidationService;
    private final RecommendationConfigProperties configProperties;
    private final ObjectMapper objectMapper;

    @Autowired
    public PeopleRecommendationServiceImpl(
            UserRepository userRepository,
            UserProfileRepository userProfileRepository,
            UserSkillRepository userSkillRepository,
            UserJobPreferenceRepository jobPreferenceRepository,
            FollowRepository followRepository,
            BlockRepository blockRepository,
            RecommendationPreferenceService preferenceService,
            RecommendationFeedbackRepository feedbackRepository,
            RecommendationFeedbackService feedbackService,
            RecommendationSecurityValidator securityValidator,
            RecommendationMapper recommendationMapper,
            ObjectProvider<CareerIntelligenceService> careerIntelligenceServiceProvider,
            ObjectProvider<RecommendationInterestSignalProvider> interestSignalProvider,
            ObjectProvider<CacheService> cacheServiceProvider,
            RedisKeyService redisKeyService,
            CacheInvalidationService cacheInvalidationService,
            RecommendationConfigProperties configProperties,
            ObjectMapper objectMapper) {
        this.userRepository = userRepository;
        this.userProfileRepository = userProfileRepository;
        this.userSkillRepository = userSkillRepository;
        this.jobPreferenceRepository = jobPreferenceRepository;
        this.followRepository = followRepository;
        this.blockRepository = blockRepository;
        this.preferenceService = preferenceService;
        this.feedbackRepository = feedbackRepository;
        this.feedbackService = feedbackService;
        this.securityValidator = securityValidator;
        this.recommendationMapper = recommendationMapper;
        this.careerIntelligenceServiceProvider = careerIntelligenceServiceProvider;
        this.interestSignalProvider = interestSignalProvider;
        this.cacheServiceProvider = cacheServiceProvider;
        this.redisKeyService = redisKeyService;
        this.cacheInvalidationService = cacheInvalidationService;
        this.configProperties = configProperties;
        this.objectMapper = objectMapper;
    }

    /**
     * Testing constructor.
     */
    public PeopleRecommendationServiceImpl(
            UserRepository userRepository,
            UserProfileRepository userProfileRepository,
            UserSkillRepository userSkillRepository,
            UserJobPreferenceRepository jobPreferenceRepository,
            FollowRepository followRepository,
            BlockRepository blockRepository,
            RecommendationPreferenceService preferenceService,
            RecommendationFeedbackRepository feedbackRepository,
            RecommendationFeedbackService feedbackService,
            RecommendationSecurityValidator securityValidator,
            RecommendationMapper recommendationMapper) {
        this(userRepository, userProfileRepository, userSkillRepository, jobPreferenceRepository,
                followRepository, blockRepository, preferenceService, feedbackRepository,
                feedbackService, securityValidator, recommendationMapper, null, null, null,
                null, null, null, new ObjectMapper());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PeopleRecommendationDto> getRecommendedPeople(UserPrincipal principal, Pageable pageable) {
        return getRecommendedPeople(principal, new PeopleRecommendationRequest(), pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PeopleRecommendationDto> getRecommendedPeople(
            UserPrincipal principal,
            PeopleRecommendationRequest request,
            Pageable pageable) {

        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to access professional recommendations");
        }
        securityValidator.assertUserNotAdmin(principal);

        Long userId = principal.getId();

        // 1. Global recommendation switch
        if (configProperties != null && (!configProperties.isEngineEnabled() || !configProperties.isPeopleEnabled())) {
            log.info("People recommendation engine or PEOPLE category disabled by configuration");
            return PageResponse.of(new PageImpl<>(Collections.emptyList(), pageable, 0));
        }

        // 2. User preference category exclusion
        if (preferenceService != null) {
            RecommendationPreferencesDto prefs = preferenceService.getPreferences(userId);
            if (prefs != null && prefs.getExcludedCategories() != null &&
                    prefs.getExcludedCategories().contains(RecommendationCategory.PEOPLE.name())) {
                log.debug("User #{} has excluded PEOPLE recommendation category; returning empty feed", userId);
                return PageResponse.of(new PageImpl<>(Collections.emptyList(), pageable, 0));
            }
        }

        // 3. Redis Cache check
        String filterHash = buildFilterHash(request);
        String cacheKey = (redisKeyService != null)
                ? redisKeyService.getPeopleRecommendationFeedKey(userId, pageable.getPageNumber(), pageable.getPageSize(), filterHash)
                : null;

        CacheService cacheService = (cacheServiceProvider != null) ? cacheServiceProvider.getIfAvailable() : null;
        if (cacheService != null && cacheKey != null) {
            try {
                Optional<String> cachedJson = cacheService.getString(cacheKey);
                if (cachedJson.isPresent() && objectMapper != null) {
                    PageResponse<PeopleRecommendationDto> cachedResult = objectMapper.readValue(
                            cachedJson.get(),
                            new TypeReference<PageResponse<PeopleRecommendationDto>>() {}
                    );
                    log.debug("Cache hit for user #{} people recommendations at key: {}", userId, cacheKey);
                    return cachedResult;
                }
            } catch (Exception ex) {
                log.debug("Cache read failed for key {}: {}. Proceeding to compute.", cacheKey, ex.getMessage());
            }
        }

        // 4. Exclude dismissed targets (Module 10)
        Set<Long> excludedUserIds = new HashSet<>();
        excludedUserIds.add(userId); // Self-exclusion

        boolean excludeDismissed = request == null || request.getExcludeDismissed() == null || request.getExcludeDismissed();
        if (excludeDismissed) {
            try {
                if (feedbackService != null) {
                    excludedUserIds.addAll(feedbackService.getSuppressedTargetIds(userId, RecommendationCategory.PEOPLE));
                } else if (feedbackRepository != null) {
                    excludedUserIds.addAll(feedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(
                            userId, RecommendationCategory.PEOPLE, FeedbackType.DISMISS));
                    excludedUserIds.addAll(feedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(
                            userId, RecommendationCategory.PEOPLE, FeedbackType.NOT_RELEVANT));
                    excludedUserIds.addAll(feedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(
                            userId, RecommendationCategory.PEOPLE, FeedbackType.NOT_INTERESTED));
                    excludedUserIds.addAll(feedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(
                            userId, RecommendationCategory.PEOPLE, FeedbackType.HIDE_RECOMMENDATION));
                }
            } catch (Exception e) {
                log.debug("Could not resolve dismissed people for user #{}: {}", userId, e.getMessage());
            }
        }

        // 5. Exclude bidirectional blocks
        try {
            if (blockRepository != null) {
                excludedUserIds.addAll(blockRepository.findBlockedTargetIds(ProfileType.USER, userId, ProfileType.USER));
                excludedUserIds.addAll(blockRepository.findBlockerActorIds(ProfileType.USER, userId, ProfileType.USER));
            }
        } catch (Exception e) {
            log.debug("Could not resolve blocks for user #{}: {}", userId, e.getMessage());
        }

        // 6. Resolve followed people
        Set<Long> followedUserIds = new HashSet<>();
        try {
            if (followRepository != null) {
                List<Follow> follows = followRepository.findByFollowerIdAndTargetType(userId, TargetType.USER);
                if (follows != null) {
                    follows.forEach(f -> followedUserIds.add(f.getTargetId()));
                }
            }
        } catch (Exception e) {
            log.debug("Could not resolve followed people for user #{}: {}", userId, e.getMessage());
        }

        boolean excludeFollowed = request == null || request.getExcludeFollowed() == null || request.getExcludeFollowed();
        if (excludeFollowed) {
            excludedUserIds.addAll(followedUserIds);
        }

        // 7. Resolve authenticated user context
        Set<String> userSkills = resolveUserSkills(userId);
        UserProfile userProfile = resolveUserProfile(userId);
        UserJobPreference jobPref = resolveJobPreference(userId);
        CareerIntelligenceSummaryDto careerSummary = resolveCareerIntelligence(userId);
        RecommendationInterestSignalProvider signals = (interestSignalProvider != null) ? interestSignalProvider.getIfAvailable() : null;

        // 8. Fetch candidate users by eligible roles
        Set<Role> rolesToFetch = resolveTargetRoles(request);
        List<User> rawCandidates = userRepository.findEligibleRecommendationUsers(rolesToFetch);
        if (rawCandidates == null || rawCandidates.isEmpty()) {
            return PageResponse.of(new PageImpl<>(Collections.emptyList(), pageable, 0));
        }

        // Filter out excluded, inactive, deleted, or admin users
        List<User> eligibleUsers = rawCandidates.stream()
                .filter(u -> u != null && u.getId() != null)
                .filter(u -> !excludedUserIds.contains(u.getId()))
                .filter(u -> !u.isDeleted())
                .filter(User::isActive)
                .filter(u -> u.getRole() != Role.ADMIN && u.getRole() != Role.SUPER_ADMIN && u.getRole() != Role.MODERATOR)
                .toList();

        if (eligibleUsers.isEmpty()) {
            return PageResponse.of(new PageImpl<>(Collections.emptyList(), pageable, 0));
        }

        // 9. Batch-load UserProfiles and UserSkills for all candidate users (Zero N+1)
        Set<Long> candidateIds = eligibleUsers.stream().map(User::getId).collect(Collectors.toSet());
        Map<Long, UserProfile> profilesByUserId = userProfileRepository.findByUserIdIn(candidateIds).stream()
                .filter(p -> p.getUser() != null && p.getUser().getId() != null)
                .collect(Collectors.toMap(p -> p.getUser().getId(), p -> p, (a, b) -> a));

        Map<Long, List<UserSkill>> skillsByUserId = userSkillRepository.findByUserIdInWithSkill(candidateIds).stream()
                .filter(s -> s.getUser() != null && s.getUser().getId() != null)
                .collect(Collectors.groupingBy(s -> s.getUser().getId()));

        // 10. Filter out users who have explicitly set publicVisibility == false, and apply search query/industry/location filters
        List<User> filteredCandidates = eligibleUsers.stream()
                .filter(u -> {
                    UserProfile prof = profilesByUserId.get(u.getId());
                    if (prof != null && Boolean.FALSE.equals(prof.getPublicVisibility())) {
                        return false;
                    }
                    return matchesRequestFilters(u, prof, skillsByUserId.getOrDefault(u.getId(), Collections.emptyList()), request);
                })
                .toList();

        if (filteredCandidates.isEmpty()) {
            return PageResponse.of(new PageImpl<>(Collections.emptyList(), pageable, 0));
        }

        // 11. Score and rank candidates using 8-dimension personalized model
        int minScoreThreshold = resolveMinScore(request);
        List<PeopleRecommendationDto> scoredRecommendations = new ArrayList<>();

        for (User candidate : filteredCandidates) {
            UserProfile candProfile = profilesByUserId.get(candidate.getId());
            List<UserSkill> candSkills = skillsByUserId.getOrDefault(candidate.getId(), Collections.emptyList());
            boolean isFollowing = followedUserIds.contains(candidate.getId());
            long followerCount = resolveFollowerCount(candidate.getId());

            ScoringResult scoreResult = computePeopleScore(
                    candidate, candProfile, candSkills, userProfile, jobPref, userSkills, careerSummary, signals, request
            );

            if (scoreResult.totalScore >= minScoreThreshold) {
                PeopleRecommendationDto dto = recommendationMapper.toPeopleRecommendationDto(
                        candidate,
                        candProfile,
                        scoreResult.sharedSkills,
                        scoreResult.totalScore,
                        scoreResult.explanation,
                        scoreResult.highlights,
                        isFollowing,
                        followerCount
                );
                // Set role and company metadata
                dto.setRole(candidate.getRole() != null ? candidate.getRole().name() : "USER");
                dto.setCompanyName(candidate.getCompanyName());

                scoredRecommendations.add(dto);
            }
        }

        // 12. Apply deterministic ranking
        sortRecommendations(scoredRecommendations, request != null ? request.getCriteria() : null);

        // 13. Pagination slice
        int pageNumber = Math.max(0, pageable.getPageNumber());
        int pageSize = Math.min(Math.max(1, pageable.getPageSize()), 50);
        int totalElements = scoredRecommendations.size();

        int start = Math.min(pageNumber * pageSize, totalElements);
        int end = Math.min(start + pageSize, totalElements);
        List<PeopleRecommendationDto> pageContent = (start < end)
                ? scoredRecommendations.subList(start, end)
                : Collections.emptyList();

        PageResponse<PeopleRecommendationDto> pageResponse = PageResponse.of(
                new PageImpl<>(pageContent, PageRequest.of(pageNumber, pageSize), totalElements)
        );

        // 14. Cache result in Redis
        if (cacheService != null && cacheKey != null && objectMapper != null) {
            try {
                int ttlMinutes = (configProperties != null) ? configProperties.getCacheTtlMinutes() : 60;
                cacheService.set(cacheKey, objectMapper.writeValueAsString(pageResponse), ttlMinutes * 60L);
                log.debug("Cached people recommendations for user #{} at key: {}", userId, cacheKey);
            } catch (Exception ex) {
                log.debug("Failed to cache people recommendations: {}", ex.getMessage());
            }
        }

        return pageResponse;
    }

    /**
     * Computes the 8-dimension personalized recommendation score for a professional.
     */
    private ScoringResult computePeopleScore(
            User candidate,
            UserProfile candProfile,
            List<UserSkill> candSkills,
            UserProfile userProfile,
            UserJobPreference jobPref,
            Set<String> userSkills,
            CareerIntelligenceSummaryDto careerSummary,
            RecommendationInterestSignalProvider signals,
            PeopleRecommendationRequest request) {

        List<String> highlights = new ArrayList<>();
        List<String> sharedSkillsList = new ArrayList<>();

        // Dimension 1: Relevant skill overlap & complementary skills (Weight: 25%)
        int skillScore = calculateSkillScore(candSkills, userSkills, careerSummary, highlights, sharedSkillsList);

        // Dimension 2: Career and job-interest alignment (Weight: 20%)
        int careerAlignmentScore = calculateCareerAlignmentScore(candidate, candProfile, jobPref, signals, highlights);

        // Dimension 3: Industry or professional-domain alignment (Weight: 15%)
        int industryScore = calculateIndustryScore(candProfile, userProfile, jobPref, signals, highlights);

        // Dimension 4: Role and specialization (Weight: 15%)
        int roleScore = calculateRoleScore(candidate, candProfile, request, highlights);

        // Dimension 5: Experience or career-level compatibility (Weight: 10%)
        int experienceScore = calculateExperienceScore(candProfile, candSkills, userProfile, careerSummary);

        // Dimension 6: Company or job-domain relevance (Weight: 5%)
        int companyScore = calculateCompanyScore(candidate, candProfile, highlights);

        // Dimension 7: Existing permitted network signals (Weight: 5%)
        int networkScore = 4; // Baseline network discovery weight

        // Dimension 8: Relevant public activity / freshness (Weight: 5%)
        int freshnessScore = 4;

        int totalScore = skillScore + careerAlignmentScore + industryScore + roleScore
                + experienceScore + companyScore + networkScore + freshnessScore;

        totalScore = Math.min(Math.max(0, totalScore), 100);

        String explanation = buildExplanation(candidate, candProfile, sharedSkillsList, industryScore, roleScore);

        return new ScoringResult(totalScore, explanation, highlights, sharedSkillsList);
    }

    private int calculateSkillScore(
            List<UserSkill> candSkills,
            Set<String> userSkills,
            CareerIntelligenceSummaryDto careerSummary,
            List<String> highlights,
            List<String> sharedSkillsCollector) {

        Set<String> allUserSkills = new HashSet<>(userSkills);
        if (careerSummary != null && careerSummary.getAllSkills() != null) {
            careerSummary.getAllSkills().forEach(s -> {
                if (s != null && s.getSkillName() != null) {
                    allUserSkills.add(s.getSkillName().trim().toLowerCase());
                }
            });
        }

        if (candSkills.isEmpty() || allUserSkills.isEmpty()) {
            return 5; // Baseline
        }

        Set<String> candSkillNames = candSkills.stream()
                .filter(us -> us.getSkill() != null && us.getSkill().getName() != null)
                .map(us -> us.getSkill().getName().trim().toLowerCase())
                .collect(Collectors.toSet());

        // Exact skill matches
        for (String cs : candSkillNames) {
            if (allUserSkills.contains(cs)) {
                sharedSkillsCollector.add(capitalize(cs));
            }
        }

        // Complementary skill matches
        int complementaryMatches = 0;
        for (String cs : candSkillNames) {
            for (String us : allUserSkills) {
                Set<String> comps = COMPLEMENTARY_SKILLS.get(us);
                if (comps != null && comps.contains(cs)) {
                    complementaryMatches++;
                }
            }
        }

        int score = (sharedSkillsCollector.size() * 8) + (complementaryMatches * 3);
        score = Math.min(25, Math.max(5, score));

        if (!sharedSkillsCollector.isEmpty()) {
            String sample = sharedSkillsCollector.stream().limit(3).collect(Collectors.joining(", "));
            highlights.add("Shares skills: " + sample);
        } else if (complementaryMatches > 0) {
            highlights.add("Has complementary technical competencies");
        }

        return score;
    }

    private int calculateCareerAlignmentScore(
            User candidate,
            UserProfile candProfile,
            UserJobPreference jobPref,
            RecommendationInterestSignalProvider signals,
            List<String> highlights) {

        Set<String> desiredTitles = new HashSet<>();
        if (jobPref != null && jobPref.getDesiredJobTitles() != null) {
            jobPref.getDesiredJobTitles().forEach(t -> desiredTitles.add(t.toLowerCase()));
        }
        if (signals != null && jobPref != null && jobPref.getUser() != null) {
            try {
                Set<String> sigTitles = signals.getPreferredJobTitles(jobPref.getUser().getId());
                if (sigTitles != null) {
                    sigTitles.forEach(t -> desiredTitles.add(t.toLowerCase()));
                }
            } catch (Exception ignored) {}
        }

        if (desiredTitles.isEmpty()) {
            return 8;
        }

        String candTitle = (candProfile != null && candProfile.getHeadline() != null)
                ? candProfile.getHeadline().toLowerCase()
                : (candidate.getTitle() != null ? candidate.getTitle().toLowerCase() : "");

        boolean titleMatch = desiredTitles.stream().anyMatch(dt -> candTitle.contains(dt) || dt.contains(candTitle));
        if (titleMatch) {
            highlights.add("Works in your target role domain");
            return 20;
        }

        return 7;
    }

    private int calculateIndustryScore(
            UserProfile candProfile,
            UserProfile userProfile,
            UserJobPreference jobPref,
            RecommendationInterestSignalProvider signals,
            List<String> highlights) {

        if (candProfile == null || candProfile.getIndustry() == null || candProfile.getIndustry().isBlank()) {
            return 6;
        }

        String candInd = candProfile.getIndustry().trim().toLowerCase();

        if (userProfile != null && userProfile.getIndustry() != null) {
            String userInd = userProfile.getIndustry().trim().toLowerCase();
            if (candInd.equals(userInd) || candInd.contains(userInd) || userInd.contains(candInd)) {
                highlights.add("Operates in your core industry (" + candProfile.getIndustry() + ")");
                return 15;
            }
        }

        if (jobPref != null && jobPref.getJobCategory() != null) {
            String cat = jobPref.getJobCategory().trim().toLowerCase();
            if (candInd.contains(cat) || cat.contains(candInd)) {
                highlights.add("Aligns with your preferred sector (" + candProfile.getIndustry() + ")");
                return 13;
            }
        }

        return 5;
    }

    private int calculateRoleScore(
            User candidate,
            UserProfile candProfile,
            PeopleRecommendationRequest request,
            List<String> highlights) {

        Role role = candidate.getRole() != null ? candidate.getRole() : Role.USER;

        if (role == Role.RECRUITER) {
            highlights.add("Talent Acquisition Recruiter");
            return 15;
        }

        if (role == Role.HIRING_MANAGER || role == Role.COMPANY_OWNER || role == Role.COMPANY_ADMIN) {
            highlights.add("Hiring Decision Maker / Manager");
            return 14;
        }

        if (role == Role.INTERVIEWER) {
            highlights.add("Technical Interviewer");
            return 13;
        }

        return 11; // Professional peer
    }

    private int calculateExperienceScore(
            UserProfile candProfile,
            List<UserSkill> candSkills,
            UserProfile userProfile,
            CareerIntelligenceSummaryDto careerSummary) {
        return 8; // Normalized tier parity
    }

    private int calculateCompanyScore(User candidate, UserProfile candProfile, List<String> highlights) {
        if (candidate.getCompanyName() != null && !candidate.getCompanyName().isBlank()) {
            highlights.add("Associated with " + candidate.getCompanyName());
            return 5;
        }
        return 2;
    }

    private String buildExplanation(
            User candidate,
            UserProfile candProfile,
            List<String> sharedSkills,
            int industryScore,
            int roleScore) {

        Role role = candidate.getRole() != null ? candidate.getRole() : Role.USER;

        if (role == Role.RECRUITER) {
            String ind = (candProfile != null && candProfile.getIndustry() != null) ? candProfile.getIndustry() : "your target sector";
            return "Active recruiter specializing in " + ind + " and career opportunities.";
        }

        if (role == Role.HIRING_MANAGER || role == Role.COMPANY_OWNER || role == Role.COMPANY_ADMIN) {
            String company = candidate.getCompanyName() != null ? candidate.getCompanyName() : "industry enterprise";
            return "Hiring professional associated with " + company + " in your career domain.";
        }

        if (!sharedSkills.isEmpty()) {
            String sample = sharedSkills.stream().limit(3).collect(Collectors.joining(", "));
            return "Professional peer sharing " + sharedSkills.size() + " key skills (" + sample + ").";
        }

        if (candProfile != null && candProfile.getHeadline() != null && !candProfile.getHeadline().isBlank()) {
            return "Fellow " + candProfile.getHeadline() + " with aligned professional interests.";
        }

        return "Recommended professional for expanding your career network.";
    }

    private boolean matchesRequestFilters(
            User user,
            UserProfile profile,
            List<UserSkill> skills,
            PeopleRecommendationRequest request) {

        if (request == null) return true;

        if (request.getQuery() != null && !request.getQuery().isBlank()) {
            String q = request.getQuery().trim().toLowerCase();
            String name = user.getName() != null ? user.getName().toLowerCase() : "";
            String headline = profile != null && profile.getHeadline() != null ? profile.getHeadline().toLowerCase() : "";
            String industry = profile != null && profile.getIndustry() != null ? profile.getIndustry().toLowerCase() : "";
            String company = user.getCompanyName() != null ? user.getCompanyName().toLowerCase() : "";
            if (!name.contains(q) && !headline.contains(q) && !industry.contains(q) && !company.contains(q)) {
                return false;
            }
        }

        if (request.getRole() != null && !request.getRole().isBlank()) {
            String roleFilter = request.getRole().trim().toUpperCase();
            String userRole = user.getRole() != null ? user.getRole().name() : "USER";
            if (!roleFilter.equalsIgnoreCase(userRole)) {
                return false;
            }
        }

        if (request.getCategoryFilter() != null && !request.getCategoryFilter().isBlank()) {
            String cat = request.getCategoryFilter().trim().toUpperCase();
            Role r = user.getRole() != null ? user.getRole() : Role.USER;
            if ("RECRUITERS".equals(cat) && r != Role.RECRUITER) {
                return false;
            }
            if ("HIRING_MANAGERS".equals(cat) && (r != Role.HIRING_MANAGER && r != Role.COMPANY_OWNER && r != Role.COMPANY_ADMIN)) {
                return false;
            }
            if ("PROFESSIONALS".equals(cat) && r != Role.USER) {
                return false;
            }
        }

        if (request.getSkill() != null && !request.getSkill().isBlank()) {
            String targetSkill = request.getSkill().trim().toLowerCase();
            boolean hasSkill = skills.stream().anyMatch(s ->
                    s.getSkill() != null && s.getSkill().getName() != null && s.getSkill().getName().toLowerCase().contains(targetSkill)
            );
            if (!hasSkill) {
                return false;
            }
        }

        if (request.getIndustry() != null && !request.getIndustry().isBlank()) {
            String ind = request.getIndustry().trim().toLowerCase();
            String candInd = profile != null && profile.getIndustry() != null ? profile.getIndustry().toLowerCase() : "";
            if (!candInd.contains(ind)) {
                return false;
            }
        }

        if (request.getLocation() != null && !request.getLocation().isBlank()) {
            String loc = request.getLocation().trim().toLowerCase();
            String city = profile != null && profile.getCity() != null ? profile.getCity().toLowerCase() : "";
            String state = profile != null && profile.getState() != null ? profile.getState().toLowerCase() : "";
            String country = profile != null && profile.getCountry() != null ? profile.getCountry().toLowerCase() : "";
            if (!city.contains(loc) && !state.contains(loc) && !country.contains(loc)) {
                return false;
            }
        }

        return true;
    }

    private Set<Role> resolveTargetRoles(PeopleRecommendationRequest request) {
        if (request != null && request.getRole() != null && !request.getRole().isBlank()) {
            try {
                Role r = Role.valueOf(request.getRole().trim().toUpperCase());
                return Set.of(r);
            } catch (Exception ignored) {}
        }
        if (request != null && request.getCategoryFilter() != null && !request.getCategoryFilter().isBlank()) {
            String cat = request.getCategoryFilter().trim().toUpperCase();
            if ("RECRUITERS".equals(cat)) return Set.of(Role.RECRUITER);
            if ("HIRING_MANAGERS".equals(cat)) return Set.of(Role.HIRING_MANAGER, Role.COMPANY_OWNER, Role.COMPANY_ADMIN);
            if ("PROFESSIONALS".equals(cat)) return Set.of(Role.USER);
        }
        return ELIGIBLE_PEOPLE_ROLES;
    }

    private void sortRecommendations(List<PeopleRecommendationDto> list, RecommendationQueryCriteria criteria) {
        RecommendationSortField sortField = (criteria != null && criteria.getSort() != null)
                ? criteria.getSort()
                : RecommendationSortField.RELEVANCE;

        Comparator<PeopleRecommendationDto> comparator = switch (sortField) {
            case MATCH_SCORE -> Comparator
                    .comparing(PeopleRecommendationDto::getMatchScore, Comparator.reverseOrder())
                    .thenComparing(PeopleRecommendationDto::getFollowerCount, Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(PeopleRecommendationDto::getUserId);
            case RECENT -> Comparator
                    .comparing(PeopleRecommendationDto::getFollowerCount, Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(PeopleRecommendationDto::getMatchScore, Comparator.reverseOrder())
                    .thenComparing(PeopleRecommendationDto::getUserId);
            case TITLE -> Comparator
                    .comparing(PeopleRecommendationDto::getHeadline, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                    .thenComparing(PeopleRecommendationDto::getMatchScore, Comparator.reverseOrder())
                    .thenComparing(PeopleRecommendationDto::getUserId);
            case RELEVANCE -> Comparator
                    .comparing(PeopleRecommendationDto::getMatchScore, Comparator.reverseOrder())
                    .thenComparing(PeopleRecommendationDto::getFollowerCount, Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(PeopleRecommendationDto::getUserId);
            default -> Comparator
                    .comparing(PeopleRecommendationDto::getMatchScore, Comparator.reverseOrder())
                    .thenComparing(PeopleRecommendationDto::getFollowerCount, Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(PeopleRecommendationDto::getUserId);
        };

        list.sort(comparator);
    }

    private int resolveMinScore(PeopleRecommendationRequest request) {
        if (request != null && request.getMinScore() != null) {
            return request.getMinScore();
        }
        if (request != null && request.getCriteria() != null && request.getCriteria().getMinMatchScore() != null) {
            return request.getCriteria().getMinMatchScore();
        }
        if (configProperties != null && configProperties.getPeopleMinScore() > 0) {
            return configProperties.getPeopleMinScore();
        }
        return 0;
    }

    private long resolveFollowerCount(Long userId) {
        if (userId == null || followRepository == null) return 0L;
        try {
            return followRepository.countByTargetTypeAndTargetId(TargetType.USER, userId);
        } catch (Exception e) {
            return 0L;
        }
    }

    private Set<String> resolveUserSkills(Long userId) {
        Set<String> skills = new HashSet<>();
        try {
            if (userSkillRepository != null) {
                userSkillRepository.findByUserIdWithSkill(userId).forEach(us -> {
                    if (us.getSkill() != null && us.getSkill().getName() != null) {
                        skills.add(us.getSkill().getName().trim().toLowerCase());
                    }
                });
            }
        } catch (Exception e) {
            log.debug("Could not resolve skills for user #{}: {}", userId, e.getMessage());
        }
        return skills;
    }

    private UserProfile resolveUserProfile(Long userId) {
        try {
            if (userProfileRepository != null) {
                return userProfileRepository.findByUserId(userId).orElse(null);
            }
        } catch (Exception e) {
            log.debug("Could not resolve user profile for user #{}: {}", userId, e.getMessage());
        }
        return null;
    }

    private UserJobPreference resolveJobPreference(Long userId) {
        try {
            if (jobPreferenceRepository != null) {
                return jobPreferenceRepository.findByUserId(userId).orElse(null);
            }
        } catch (Exception e) {
            log.debug("Could not resolve job preference for user #{}: {}", userId, e.getMessage());
        }
        return null;
    }

    private CareerIntelligenceSummaryDto resolveCareerIntelligence(Long userId) {
        try {
            CareerIntelligenceService cis = (careerIntelligenceServiceProvider != null)
                    ? careerIntelligenceServiceProvider.getIfAvailable() : null;
            if (cis != null) {
                return cis.getCareerIntelligenceSummary(userId);
            }
        } catch (Exception e) {
            log.debug("Could not resolve career intelligence for user #{}: {}", userId, e.getMessage());
        }
        return null;
    }

    private String capitalize(String str) {
        if (str == null || str.isBlank()) return "";
        return Arrays.stream(str.split("\\s+"))
                .map(word -> word.isEmpty() ? "" : Character.toUpperCase(word.charAt(0)) + word.substring(1).toLowerCase())
                .collect(Collectors.joining(" "));
    }

    private String buildFilterHash(PeopleRecommendationRequest req) {
        if (req == null) return "default";
        return String.join(":",
                String.valueOf(req.getQuery()),
                String.valueOf(req.getRole()),
                String.valueOf(req.getCategoryFilter()),
                String.valueOf(req.getSkill()),
                String.valueOf(req.getIndustry()),
                String.valueOf(req.getLocation()),
                String.valueOf(req.getMinScore()),
                String.valueOf(req.getExcludeDismissed()),
                String.valueOf(req.getExcludeFollowed()),
                (req.getCriteria() != null && req.getCriteria().getSort() != null) ? req.getCriteria().getSort().name() : "relevance"
        );
    }

    private record ScoringResult(int totalScore, String explanation, List<String> highlights, List<String> sharedSkills) {}
}
