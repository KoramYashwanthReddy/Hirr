package com.hyrrapp.modules.recommendation.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.config.RecommendationConfigProperties;
import com.hyrrapp.modules.recommendation.dto.JobRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.JobRecommendationRequest;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationPreferencesDto;
import com.hyrrapp.modules.recommendation.dto.response.CareerIntelligenceSummaryDto;
import com.hyrrapp.modules.recommendation.enums.BehavioralIntent;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.mapper.RecommendationMapper;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.repository.UserSavedJobRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.CareerIntelligenceService;
import com.hyrrapp.modules.recommendation.service.JobRecommendationService;
import com.hyrrapp.modules.recommendation.service.RecommendationFeedbackService;
import com.hyrrapp.modules.recommendation.service.RecommendationInterestSignalProvider;
import com.hyrrapp.modules.recommendation.service.RecommendationPreferenceService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.UserJobPreference;
import com.hyrrapp.modules.user.repository.UserJobPreferencesJsonStore;
import com.hyrrapp.modules.user.repository.UserSkillRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import com.hyrrapp.modules.recommendation.enums.RecommendationSortField;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Enterprise implementation of Module 11: Personalized Job Recommendation Engine.
 * Evaluates candidate skills, job title intent, experience levels, location/work arrangements,
 * salary range expectations, behavioral activity vectors, and active feedback/dismissals.
 */
@Service
@Slf4j
public class JobRecommendationServiceImpl implements JobRecommendationService {

    private final JobPostingRepository jobPostingRepository;
    private final RecommendationPreferenceService preferenceService;
    private final RecommendationFeedbackRepository feedbackRepository;
    private final UserJobPreferencesJsonStore jobPreferenceRepository;
    private final UserSkillRepository userSkillRepository;
    private final UserSavedJobRepository savedJobRepository;
    private final RecommendationSecurityValidator securityValidator;
    private final RecommendationMapper recommendationMapper;
    private final RecommendationFeedbackService feedbackService;
    private final JobApplicationRepository jobApplicationRepository;
    private final ObjectProvider<CareerIntelligenceService> careerIntelligenceServiceProvider;
    private final ObjectProvider<RecommendationInterestSignalProvider> interestSignalProvider;
    private final ObjectProvider<CacheService> cacheServiceProvider;
    private final RedisKeyService redisKeyService;
    private final CacheInvalidationService cacheInvalidationService;
    private final RecommendationConfigProperties configProperties;
    private final ObjectMapper objectMapper;

    @Autowired
    public JobRecommendationServiceImpl(
            JobPostingRepository jobPostingRepository,
            RecommendationPreferenceService preferenceService,
            RecommendationFeedbackRepository feedbackRepository,
            UserJobPreferencesJsonStore jobPreferenceRepository,
            UserSkillRepository userSkillRepository,
            UserSavedJobRepository savedJobRepository,
            RecommendationSecurityValidator securityValidator,
            RecommendationMapper recommendationMapper,
            RecommendationFeedbackService feedbackService,
            JobApplicationRepository jobApplicationRepository,
            ObjectProvider<CareerIntelligenceService> careerIntelligenceServiceProvider,
            ObjectProvider<RecommendationInterestSignalProvider> interestSignalProvider,
            ObjectProvider<CacheService> cacheServiceProvider,
            RedisKeyService redisKeyService,
            CacheInvalidationService cacheInvalidationService,
            RecommendationConfigProperties configProperties,
            ObjectMapper objectMapper) {
        this.jobPostingRepository = jobPostingRepository;
        this.preferenceService = preferenceService;
        this.feedbackRepository = feedbackRepository;
        this.jobPreferenceRepository = jobPreferenceRepository;
        this.userSkillRepository = userSkillRepository;
        this.savedJobRepository = savedJobRepository;
        this.securityValidator = securityValidator;
        this.recommendationMapper = recommendationMapper;
        this.feedbackService = feedbackService;
        this.jobApplicationRepository = jobApplicationRepository;
        this.careerIntelligenceServiceProvider = careerIntelligenceServiceProvider;
        this.interestSignalProvider = interestSignalProvider;
        this.cacheServiceProvider = cacheServiceProvider;
        this.redisKeyService = redisKeyService;
        this.cacheInvalidationService = cacheInvalidationService;
        this.configProperties = configProperties;
        this.objectMapper = objectMapper;
    }

    public JobRecommendationServiceImpl(
            JobPostingRepository jobPostingRepository,
            RecommendationPreferenceService preferenceService,
            RecommendationFeedbackRepository feedbackRepository,
            UserJobPreferencesJsonStore jobPreferenceRepository,
            UserSkillRepository userSkillRepository,
            UserSavedJobRepository savedJobRepository,
            RecommendationSecurityValidator securityValidator,
            RecommendationMapper recommendationMapper,
            RecommendationFeedbackService feedbackService) {
        this(jobPostingRepository, preferenceService, feedbackRepository,
                jobPreferenceRepository, userSkillRepository, savedJobRepository,
                securityValidator, recommendationMapper, feedbackService, null,
                null, null, null, null, null, null, new ObjectMapper());
    }

    public JobRecommendationServiceImpl(
            JobPostingRepository jobPostingRepository,
            RecommendationPreferenceService preferenceService,
            RecommendationFeedbackRepository feedbackRepository,
            UserJobPreferencesJsonStore jobPreferenceRepository,
            UserSkillRepository userSkillRepository,
            UserSavedJobRepository savedJobRepository,
            RecommendationSecurityValidator securityValidator,
            RecommendationMapper recommendationMapper) {
        this(jobPostingRepository, preferenceService, feedbackRepository,
                jobPreferenceRepository, userSkillRepository, savedJobRepository,
                securityValidator, recommendationMapper, null);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JobRecommendationDto> getRecommendedJobs(UserPrincipal principal, Pageable pageable) {
        return getRecommendedJobs(principal, new JobRecommendationRequest(), pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JobRecommendationDto> getRecommendedJobs(
            UserPrincipal principal,
            JobRecommendationRequest request,
            Pageable pageable) {

        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to access job recommendations");
        }
        securityValidator.assertUserNotAdmin(principal);

        Long userId = principal.getId();

        // 1. Check global feature switches
        if (configProperties != null && (!configProperties.isEngineEnabled() || !configProperties.isJobsEnabled())) {
            log.info("Job recommendation engine or JOBS category disabled by configuration");
            return PageResponse.of(new PageImpl<>(Collections.emptyList(), pageable, 0));
        }

        // 2. Check user preference exclusions
        RecommendationPreferencesDto prefs = preferenceService.getPreferences(userId);
        if (prefs != null && prefs.getExcludedCategories() != null &&
                prefs.getExcludedCategories().contains(RecommendationCategory.JOBS.name())) {
            log.debug("User #{} has excluded JOBS recommendation category; returning empty feed", userId);
            return PageResponse.of(new PageImpl<>(Collections.emptyList(), pageable, 0));
        }

        // 3. Check Redis cache
        String filterHash = buildFilterHash(request);
        String cacheKey = (redisKeyService != null)
                ? redisKeyService.getJobRecommendationFeedKey(userId, pageable.getPageNumber(), pageable.getPageSize(), filterHash)
                : null;

        CacheService cacheService = (cacheServiceProvider != null) ? cacheServiceProvider.getIfAvailable() : null;
        if (cacheService != null && cacheKey != null) {
            try {
                Optional<String> cachedJson = cacheService.getString(cacheKey);
                if (cachedJson.isPresent() && objectMapper != null) {
                    PageResponse<JobRecommendationDto> cachedResult = objectMapper.readValue(
                            cachedJson.get(),
                            new TypeReference<PageResponse<JobRecommendationDto>>() {}
                    );
                    log.debug("Cache hit for user #{} job recommendations at key: {}", userId, cacheKey);
                    return cachedResult;
                }
            } catch (Exception ex) {
                log.debug("Cache read failed for key {}: {}. Proceeding to compute.", cacheKey, ex.getMessage());
            }
        }

        // 4. Resolve actively suppressed/dismissed job targets (Module 10)
        Set<Long> excludedJobIds = new HashSet<>();
        boolean excludeDismissed = request == null || request.getExcludeDismissed() == null || request.getExcludeDismissed();
        if (excludeDismissed) {
            try {
                if (feedbackService != null) {
                    excludedJobIds.addAll(feedbackService.getSuppressedTargetIds(userId, RecommendationCategory.JOBS));
                } else if (feedbackRepository != null) {
                    excludedJobIds.addAll(feedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(
                            userId, RecommendationCategory.JOBS, FeedbackType.DISMISS));
                    excludedJobIds.addAll(feedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(
                            userId, RecommendationCategory.JOBS, FeedbackType.NOT_RELEVANT));
                    excludedJobIds.addAll(feedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(
                            userId, RecommendationCategory.JOBS, FeedbackType.NOT_INTERESTED));
                    excludedJobIds.addAll(feedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(
                            userId, RecommendationCategory.JOBS, FeedbackType.HIDE_RECOMMENDATION));
                }
            } catch (Exception e) {
                log.debug("Could not resolve dismissed jobs for user #{}: {}", userId, e.getMessage());
            }
        }

        // 5. Resolve applied jobs (authoritative application tracking)
        Set<Long> appliedJobIds = new HashSet<>();
        Set<String> appliedCompanyAndTitles = new HashSet<>();
        try {
            if (jobApplicationRepository != null) {
                List<JobApplication> apps = jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(userId);
                for (JobApplication app : apps) {
                    if (app.getCompanyName() != null && app.getJobTitle() != null) {
                        appliedCompanyAndTitles.add(normalizeKey(app.getCompanyName()) + "::" + normalizeKey(app.getJobTitle()));
                    }
                    if (app.getJobUrl() != null) {
                        Long parsedId = extractJobIdFromUrl(app.getJobUrl());
                        if (parsedId != null) {
                            appliedJobIds.add(parsedId);
                        }
                    }
                }
            }
            if (feedbackRepository != null) {
                appliedJobIds.addAll(feedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(
                        userId, RecommendationCategory.JOBS, FeedbackType.ALREADY_APPLIED));
            }
        } catch (Exception e) {
            log.debug("Could not resolve applied jobs for user #{}: {}", userId, e.getMessage());
        }

        boolean excludeApplied = request == null || request.getExcludeApplied() == null || request.getExcludeApplied();
        if (excludeApplied) {
            excludedJobIds.addAll(appliedJobIds);
        }

        // 6. Resolve user skills
        Set<String> userSkills = new HashSet<>();
        try {
            if (userSkillRepository != null) {
                userSkillRepository.findByUserIdWithSkill(userId).forEach(us -> {
                    if (us.getSkill() != null && us.getSkill().getName() != null) {
                        userSkills.add(us.getSkill().getName().trim().toLowerCase());
                    }
                });
            }
        } catch (Exception e) {
            log.debug("Could not resolve user skills for user #{}: {}", userId, e.getMessage());
        }

        // 7. Resolve saved jobs
        Set<Long> savedJobIds = new HashSet<>();
        try {
            if (savedJobRepository != null) {
                savedJobIds.addAll(savedJobRepository.findJobIdsByUserId(userId));
            }
        } catch (Exception e) {
            log.debug("Could not resolve saved jobs for user #{}: {}", userId, e.getMessage());
        }

        // 8. Resolve user job preferences (Module 06)
        Optional<UserJobPreference> jobPrefOpt = Optional.empty();
        try {
            if (jobPreferenceRepository != null) {
                jobPrefOpt = jobPreferenceRepository.findByUserId(userId);
            }
        } catch (Exception e) {
            log.debug("Could not resolve job preference for user #{}: {}", userId, e.getMessage());
        }
        UserJobPreference ujp = jobPrefOpt.orElse(null);

        // 9. Resolve Career Intelligence summary (Module 09)
        CareerIntelligenceSummaryDto careerSummary = null;
        try {
            CareerIntelligenceService cis = (careerIntelligenceServiceProvider != null)
                    ? careerIntelligenceServiceProvider.getIfAvailable() : null;
            if (cis != null) {
                careerSummary = cis.getCareerIntelligenceSummary(userId);
            }
        } catch (Exception e) {
            log.debug("Could not resolve career intelligence for user #{}: {}", userId, e.getMessage());
        }

        // 10. Resolve Behavioral Intent & Signals (Module 07 & 08)
        RecommendationInterestSignalProvider interestProvider = (interestSignalProvider != null)
                ? interestSignalProvider.getIfAvailable() : null;
        BehavioralIntent primaryIntent = null;
        Map<String, Integer> skillAffinities = Collections.emptyMap();
        try {
            if (interestProvider != null) {
                primaryIntent = interestProvider.getPrimaryIntent(userId);
                skillAffinities = interestProvider.getSkillAffinities(userId);
            } else if (careerSummary != null) {
                primaryIntent = careerSummary.getPrimaryBehavioralIntent();
            }
        } catch (Exception e) {
            log.debug("Could not resolve behavioral signals for user #{}: {}", userId, e.getMessage());
        }

        // 11. Fetch candidates from repository and filter by eligibility
        List<JobPosting> allJobs = jobPostingRepository.findActiveJobs();
        if (allJobs == null || allJobs.isEmpty()) {
            allJobs = jobPostingRepository.findAll();
        }
        List<JobPosting> eligibleJobs = allJobs.stream()
                .filter(j -> j.getStatus() != null && "ACTIVE".equalsIgnoreCase(j.getStatus()))
                .filter(j -> !excludedJobIds.contains(j.getId()))
                .filter(j -> !isApplicationDeadlinePassed(j.getApplicationDeadline()))
                .filter(j -> !excludeApplied || !isJobApplied(j, appliedJobIds, appliedCompanyAndTitles))
                .filter(j -> matchesQueryFilter(j, request != null ? request.getQuery() : null))
                .filter(j -> matchesLocationFilter(j, request != null ? request.getLocation() : null))
                .filter(j -> matchesEmploymentTypeFilter(j, request != null ? request.getEmploymentType() : null))
                .filter(j -> matchesWorkModesFilter(j, request != null ? request.getWorkModes() : null))
                .filter(j -> matchesSalaryFilter(j, request != null ? request.getMinSalary() : null, request != null ? request.getMaxSalary() : null))
                .collect(Collectors.toList());

        // 12. Score and rank eligible opportunities
        List<ScoredJob> scoredList = new ArrayList<>();
        int defaultThreshold = (prefs != null && prefs.getMinMatchScoreThreshold() != null)
                ? prefs.getMinMatchScoreThreshold() : 70;
        int minScoreThreshold = (request != null && request.getCriteria() != null && request.getCriteria().getMinMatchScore() != null)
                ? request.getCriteria().getMinMatchScore() : defaultThreshold;

        for (JobPosting job : eligibleJobs) {
            int score = 65; // Baseline compatibility score
            List<String> matchHighlights = new ArrayList<>();
            List<String> matchedSkills = new ArrayList<>();

            // A. Skill Relevance
            List<String> requiredSkills = parseSkills(job.getSkills());
            for (String reqSkill : requiredSkills) {
                String normalized = reqSkill.toLowerCase();
                if (userSkills.contains(normalized)) {
                    matchedSkills.add(reqSkill);
                }
            }
            if (!matchedSkills.isEmpty()) {
                int skillBoost = Math.min(20, matchedSkills.size() * 5);
                score += skillBoost;
                matchHighlights.add(matchedSkills.size() + " matching skill" + (matchedSkills.size() == 1 ? "" : "s"));
            }

            // B. Preferred Employment Types
            boolean jobTypeMatched = false;
            if (prefs != null && prefs.getPreferredJobTypes() != null && job.getEmploymentType() != null) {
                for (String pjt : prefs.getPreferredJobTypes()) {
                    if (job.getEmploymentType().equalsIgnoreCase(pjt) || job.getEmploymentType().toLowerCase().contains(pjt.toLowerCase())) {
                        score += 10;
                        matchHighlights.add("Matches " + job.getEmploymentType());
                        jobTypeMatched = true;
                        break;
                    }
                }
            }
            if (!jobTypeMatched && ujp != null && ujp.getEmploymentTypes() != null && job.getEmploymentType() != null) {
                for (String uet : ujp.getEmploymentTypes()) {
                    if (job.getEmploymentType().equalsIgnoreCase(uet) || job.getEmploymentType().toLowerCase().contains(uet.toLowerCase())) {
                        score += 10;
                        matchHighlights.add("Matches " + job.getEmploymentType());
                        break;
                    }
                }
            }

            // C. Preferred Locations
            boolean locationMatched = false;
            if (prefs != null && prefs.getPreferredLocations() != null && job.getLocation() != null) {
                for (String pl : prefs.getPreferredLocations()) {
                    if (!pl.isBlank() && job.getLocation().toLowerCase().contains(pl.toLowerCase())) {
                        score += 15;
                        matchHighlights.add("Preferred Location");
                        locationMatched = true;
                        break;
                    }
                }
            }
            if (!locationMatched && ujp != null && ujp.getPreferredLocations() != null && job.getLocation() != null) {
                for (String upl : ujp.getPreferredLocations()) {
                    if (!upl.isBlank() && job.getLocation().toLowerCase().contains(upl.toLowerCase())) {
                        score += 15;
                        matchHighlights.add("Preferred Location");
                        break;
                    }
                }
            }

            // D. Desired Job Title / Headline Alignment
            boolean titleMatched = false;
            if (ujp != null && ujp.getDesiredJobTitles() != null) {
                for (String desiredTitle : ujp.getDesiredJobTitles()) {
                    if (job.getTitle() != null && job.getTitle().toLowerCase().contains(desiredTitle.toLowerCase())) {
                        score += 15;
                        matchHighlights.add("Matches target title");
                        titleMatched = true;
                        break;
                    }
                }
            }
            if (!titleMatched && careerSummary != null && careerSummary.getDesiredJobTitles() != null) {
                for (String dt : careerSummary.getDesiredJobTitles()) {
                    if (job.getTitle() != null && job.getTitle().toLowerCase().contains(dt.toLowerCase())) {
                        score += 15;
                        matchHighlights.add("Matches target title");
                        titleMatched = true;
                        break;
                    }
                }
            }

            // E. Experience Level Alignment
            if (careerSummary != null && careerSummary.getCareerLevel() != null && job.getExperienceLevel() != null) {
                String expStr = job.getExperienceLevel().toLowerCase();
                String userLevelStr = careerSummary.getCareerLevel().name().toLowerCase();
                if (expStr.contains(userLevelStr) || (userLevelStr.contains("senior") && expStr.contains("senior"))) {
                    score += 8;
                    matchHighlights.add("Aligned with your " + careerSummary.getCareerLevel().name().replace("_", " ") + " level");
                }
            }

            // F. Work Mode Matching
            if (ujp != null && ujp.getWorkModes() != null && !ujp.getWorkModes().isEmpty()) {
                for (String wm : ujp.getWorkModes()) {
                    String normWm = wm.toLowerCase().replace("_", "-");
                    if (job.getLocation() != null && job.getLocation().toLowerCase().contains(normWm)) {
                        score += 5;
                        matchHighlights.add("Matches " + wm.replace("_", " ") + " preference");
                        break;
                    }
                }
            }

            // G. Saved Job & Behavioral Intent Alignment
            boolean isSaved = savedJobIds.contains(job.getId());
            if (isSaved) {
                score += 5;
                matchHighlights.add("Saved by you");
            }
            if (primaryIntent == BehavioralIntent.ACTIVELY_JOB_SEEKING) {
                score += 2;
            }

            // H. Job Freshness (Bonus for recently posted roles)
            if (job.getCreatedAt() != null) {
                if (job.getCreatedAt().isAfter(LocalDateTime.now().minusDays(3))) {
                    score += 3;
                    matchHighlights.add("Recently posted");
                } else if (job.getCreatedAt().isAfter(LocalDateTime.now().minusDays(7))) {
                    score += 2;
                }
            }

            // Clamp and filter by threshold
            int finalScore = Math.min(99, Math.max(50, score));
            if (finalScore < minScoreThreshold) {
                continue;
            }

            String explanation = !matchHighlights.isEmpty()
                    ? "Recommended based on " + String.join(", ", matchHighlights)
                    : "Matches your career profile";

            boolean hasApplied = isJobApplied(job, appliedJobIds, appliedCompanyAndTitles);

            scoredList.add(new ScoredJob(job, finalScore, explanation, matchHighlights, matchedSkills, isSaved, hasApplied));
        }

        // 13. Multi-dimensional sorting: Primary sort by requested dimension, secondary by relevance score, tie-break by job ID descending
        RecommendationSortField sortField = (request != null && request.getCriteria() != null && request.getCriteria().getSort() != null)
                ? request.getCriteria().getSort()
                : RecommendationSortField.RELEVANCE;
        Sort.Direction direction = (request != null && request.getCriteria() != null && request.getCriteria().getDirection() != null)
                ? request.getCriteria().getDirection()
                : Sort.Direction.DESC;

        scoredList.sort((a, b) -> {
            int primaryCmp = 0;
            switch (sortField) {
                case RECENT:
                    LocalDateTime aCreated = a.job.getCreatedAt() != null ? a.job.getCreatedAt() : LocalDateTime.MIN;
                    LocalDateTime bCreated = b.job.getCreatedAt() != null ? b.job.getCreatedAt() : LocalDateTime.MIN;
                    primaryCmp = (direction == Sort.Direction.ASC) ? aCreated.compareTo(bCreated) : bCreated.compareTo(aCreated);
                    break;
                case SALARY_DESC:
                    BigDecimal aSalDesc = extractSalaryRepresentative(a.job);
                    BigDecimal bSalDesc = extractSalaryRepresentative(b.job);
                    if (aSalDesc != null && bSalDesc != null) {
                        primaryCmp = bSalDesc.compareTo(aSalDesc);
                    } else if (aSalDesc != null) {
                        primaryCmp = -1;
                    } else if (bSalDesc != null) {
                        primaryCmp = 1;
                    }
                    break;
                case SALARY_ASC:
                    BigDecimal aSalAsc = extractSalaryRepresentative(a.job);
                    BigDecimal bSalAsc = extractSalaryRepresentative(b.job);
                    if (aSalAsc != null && bSalAsc != null) {
                        primaryCmp = aSalAsc.compareTo(bSalAsc);
                    } else if (aSalAsc != null) {
                        primaryCmp = -1;
                    } else if (bSalAsc != null) {
                        primaryCmp = 1;
                    }
                    break;
                case COMPANY:
                    String aComp = a.job.getCompany() != null ? a.job.getCompany().toLowerCase() : "";
                    String bComp = b.job.getCompany() != null ? b.job.getCompany().toLowerCase() : "";
                    primaryCmp = (direction == Sort.Direction.ASC) ? aComp.compareTo(bComp) : bComp.compareTo(aComp);
                    break;
                case TITLE:
                    String aTitle = a.job.getTitle() != null ? a.job.getTitle().toLowerCase() : "";
                    String bTitle = b.job.getTitle() != null ? b.job.getTitle().toLowerCase() : "";
                    primaryCmp = (direction == Sort.Direction.ASC) ? aTitle.compareTo(bTitle) : bTitle.compareTo(aTitle);
                    break;
                case EXPERIENCE:
                    String aExp = a.job.getExperienceLevel() != null ? a.job.getExperienceLevel().toLowerCase() : "";
                    String bExp = b.job.getExperienceLevel() != null ? b.job.getExperienceLevel().toLowerCase() : "";
                    primaryCmp = (direction == Sort.Direction.ASC) ? aExp.compareTo(bExp) : bExp.compareTo(aExp);
                    break;
                case MATCH_SCORE:
                case RELEVANCE:
                default:
                    primaryCmp = (direction == Sort.Direction.ASC)
                            ? Integer.compare(a.score, b.score)
                            : Integer.compare(b.score, a.score);
                    break;
            }

            if (primaryCmp != 0) {
                return primaryCmp;
            }

            // Secondary comparator: always preserve recommendation relevance score descending!
            int scoreCmp = Integer.compare(b.score, a.score);
            if (scoreCmp != 0) {
                return scoreCmp;
            }

            // Deterministic final tie-breaker: job ID descending
            return Long.compare(b.job.getId(), a.job.getId());
        });

        int totalElements = scoredList.size();
        int pageSize = Math.min(Math.max(1, pageable.getPageSize()), 50);
        int offset = (int) pageable.getOffset();

        if (offset >= totalElements) {
            PageResponse<JobRecommendationDto> emptyResponse = PageResponse.of(
                    new PageImpl<>(Collections.emptyList(), pageable, totalElements));
            saveToCacheIfAvailable(cacheService, cacheKey, emptyResponse);
            return emptyResponse;
        }

        int toIndex = Math.min(offset + pageSize, totalElements);
        List<ScoredJob> pagedScored = scoredList.subList(offset, toIndex);

        List<JobRecommendationDto> dtoList = pagedScored.stream()
                .map(sj -> recommendationMapper.toJobRecommendationDto(
                        sj.job,
                        sj.score,
                        sj.explanation,
                        sj.matchHighlights,
                        sj.matchedSkills,
                        sj.isSaved,
                        sj.hasApplied
                ))
                .collect(Collectors.toList());

        PageResponse<JobRecommendationDto> finalResponse = PageResponse.of(
                new PageImpl<>(dtoList, pageable, totalElements));

        // 14. Save to Redis Cache (30 min TTL)
        saveToCacheIfAvailable(cacheService, cacheKey, finalResponse);

        return finalResponse;
    }

    private void saveToCacheIfAvailable(CacheService cacheService, String cacheKey, Object response) {
        if (cacheService == null || cacheKey == null || objectMapper == null) return;
        try {
            int ttlMinutes = (configProperties != null) ? configProperties.getCacheTtlMinutes() : 30;
            String json = objectMapper.writeValueAsString(response);
            cacheService.setString(cacheKey, json, (long) ttlMinutes * 60);
            log.debug("Persisted job recommendation feed to cache at key: {}", cacheKey);
        } catch (Exception ex) {
            log.debug("Non-fatal: failed to persist recommendation feed to cache: {}", ex.getMessage());
        }
    }

    private String buildFilterHash(JobRecommendationRequest request) {
        if (request == null) return "default";
        String sortStr = (request.getCriteria() != null && request.getCriteria().getSort() != null)
                ? request.getCriteria().getSort().name() : "RELEVANCE";
        String dirStr = (request.getCriteria() != null && request.getCriteria().getDirection() != null)
                ? request.getCriteria().getDirection().name() : "DESC";
        return String.format("%s|%s|%s|%s|%s|%s|%s|%s|%s|%s|%s",
                request.getQuery() != null ? request.getQuery().trim().toLowerCase() : "",
                request.getLocation() != null ? request.getLocation().trim().toLowerCase() : "",
                request.getEmploymentType() != null ? request.getEmploymentType().trim().toLowerCase() : "",
                request.getWorkModes() != null ? request.getWorkModes().toString() : "",
                request.getMinSalary() != null ? request.getMinSalary().toPlainString() : "",
                request.getMaxSalary() != null ? request.getMaxSalary().toPlainString() : "",
                (request.getCriteria() != null && request.getCriteria().getMinMatchScore() != null)
                        ? request.getCriteria().getMinMatchScore().toString() : "",
                request.getExcludeApplied(),
                request.getExcludeDismissed(),
                sortStr,
                dirStr
        );
    }

    private BigDecimal extractSalaryRepresentative(JobPosting job) {
        if (job == null || job.getSalaryRange() == null || job.getSalaryRange().isBlank()) return null;
        try {
            Matcher matcher = Pattern.compile("(\\d[\\d,.]*)").matcher(job.getSalaryRange());
            List<BigDecimal> numbers = new ArrayList<>();
            while (matcher.find()) {
                String clean = matcher.group(1).replace(",", "");
                numbers.add(new BigDecimal(clean));
            }
            if (numbers.isEmpty()) return null;
            if (numbers.size() == 1) return numbers.get(0);
            return numbers.get(0).add(numbers.get(1)).divide(BigDecimal.valueOf(2), java.math.RoundingMode.HALF_UP);
        } catch (Exception ignored) {
            return null;
        }
    }

    private boolean isJobApplied(JobPosting job, Set<Long> appliedIds, Set<String> appliedCompanyTitles) {
        if (job == null) return false;
        if (appliedIds.contains(job.getId())) return true;
        if (job.getCompany() != null && job.getTitle() != null) {
            String key = normalizeKey(job.getCompany()) + "::" + normalizeKey(job.getTitle());
            return appliedCompanyTitles.contains(key);
        }
        return false;
    }

    private boolean isApplicationDeadlinePassed(String deadline) {
        if (deadline == null || deadline.isBlank()) return false;
        try {
            // Support standard YYYY-MM-DD format
            if (deadline.matches("^\\d{4}-\\d{2}-\\d{2}.*")) {
                String datePart = deadline.substring(0, 10);
                return java.time.LocalDate.parse(datePart).isBefore(java.time.LocalDate.now());
            }
        } catch (Exception ignored) {}
        return false;
    }

    private boolean matchesQueryFilter(JobPosting job, String query) {
        if (query == null || query.isBlank()) return true;
        String q = query.toLowerCase().trim();
        boolean inTitle = job.getTitle() != null && job.getTitle().toLowerCase().contains(q);
        boolean inComp = job.getCompany() != null && job.getCompany().toLowerCase().contains(q);
        boolean inSkills = job.getSkills() != null && job.getSkills().toLowerCase().contains(q);
        boolean inDesc = job.getDescription() != null && job.getDescription().toLowerCase().contains(q);
        boolean inDept = job.getDepartment() != null && job.getDepartment().toLowerCase().contains(q);
        return inTitle || inComp || inSkills || inDesc || inDept;
    }

    private boolean matchesLocationFilter(JobPosting job, String location) {
        if (location == null || location.isBlank()) return true;
        if (job.getLocation() == null) return false;
        return job.getLocation().toLowerCase().contains(location.toLowerCase().trim());
    }

    private boolean matchesEmploymentTypeFilter(JobPosting job, String employmentType) {
        if (employmentType == null || employmentType.isBlank()) return true;
        if (job.getEmploymentType() == null) return false;
        return job.getEmploymentType().equalsIgnoreCase(employmentType.trim());
    }

    private boolean matchesWorkModesFilter(JobPosting job, Set<String> workModes) {
        if (workModes == null || workModes.isEmpty()) return true;
        String location = (job.getLocation() != null) ? job.getLocation().toLowerCase() : "";
        for (String wm : workModes) {
            if (wm == null) continue;
            String clean = wm.toLowerCase().replace("_", "-");
            if (location.contains(clean)) return true;
        }
        return false;
    }

    private boolean matchesSalaryFilter(JobPosting job, BigDecimal minSalary, BigDecimal maxSalary) {
        if (minSalary == null && maxSalary == null) return true;
        if (job.getSalaryRange() == null || job.getSalaryRange().isBlank()) return true; // Missing salary shouldn't hard-exclude

        try {
            // Extract numeric tokens from salary range string like "$120,000 - $150,000"
            Matcher matcher = Pattern.compile("(\\d[\\d,.]*)").matcher(job.getSalaryRange());
            List<BigDecimal> numbers = new ArrayList<>();
            while (matcher.find()) {
                String clean = matcher.group(1).replace(",", "");
                numbers.add(new BigDecimal(clean));
            }
            if (numbers.isEmpty()) return true;
            BigDecimal jobMin = numbers.get(0);
            BigDecimal jobMax = numbers.size() > 1 ? numbers.get(1) : jobMin;

            if (minSalary != null && jobMax.compareTo(minSalary) < 0) {
                return false;
            }
            if (maxSalary != null && jobMin.compareTo(maxSalary) > 0) {
                return false;
            }
        } catch (Exception ignored) {}
        return true;
    }

    private Long extractJobIdFromUrl(String url) {
        if (url == null) return null;
        try {
            Matcher m = Pattern.compile("/(?:jobs|job-detail)/(\\d+)").matcher(url);
            if (m.find()) {
                return Long.parseLong(m.group(1));
            }
        } catch (Exception ignored) {}
        return null;
    }

    private String normalizeKey(String val) {
        if (val == null) return "";
        return val.trim().toLowerCase().replaceAll("[^a-z0-9]", "");
    }

    private List<String> parseSkills(String raw) {
        if (raw == null || raw.isBlank()) return Collections.emptyList();
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }

    private record ScoredJob(
            JobPosting job,
            int score,
            String explanation,
            List<String> matchHighlights,
            List<String> matchedSkills,
            boolean isSaved,
            boolean hasApplied
    ) {}
}
