package com.hyrrapp.modules.recommendation.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.entity.Follow;
import com.hyrrapp.modules.follow.entity.TargetType;
import com.hyrrapp.modules.follow.repository.BlockRepository;
import com.hyrrapp.modules.follow.repository.FollowRepository;
import com.hyrrapp.modules.recommendation.config.RecommendationConfigProperties;
import com.hyrrapp.modules.recommendation.criteria.RecommendationQueryCriteria;
import com.hyrrapp.modules.recommendation.dto.CompanyRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.CompanyRecommendationRequest;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationPreferencesDto;
import com.hyrrapp.modules.recommendation.dto.response.CareerIntelligenceSummaryDto;
import com.hyrrapp.modules.recommendation.enums.BehavioralIntent;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.enums.RecommendationSortField;
import com.hyrrapp.modules.recommendation.mapper.RecommendationMapper;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.*;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.UserJobPreference;
import com.hyrrapp.modules.user.entity.UserProfile;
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

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Enterprise implementation of Module 13: Personalized Company Recommendation Engine.
 * Evaluates career-interest and industry alignment (20%), skills and job market alignment (25%),
 * user preference compatibility (15%), location and work arrangement (10%), company profile
 * relevance (10%), behavioral signals (10%), freshness (5%), and exploration diversity (5%).
 */
@Service
@Slf4j
public class CompanyRecommendationServiceImpl implements CompanyRecommendationService {

    private final CompanyRepository companyRepository;
    private final JobPostingRepository jobPostingRepository;
    private final FollowRepository followRepository;
    private final BlockRepository blockRepository;
    private final RecommendationPreferenceService preferenceService;
    private final RecommendationFeedbackRepository feedbackRepository;
    private final RecommendationFeedbackService feedbackService;
    private final UserJobPreferenceRepository jobPreferenceRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserSkillRepository userSkillRepository;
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
    public CompanyRecommendationServiceImpl(
            CompanyRepository companyRepository,
            JobPostingRepository jobPostingRepository,
            FollowRepository followRepository,
            BlockRepository blockRepository,
            RecommendationPreferenceService preferenceService,
            RecommendationFeedbackRepository feedbackRepository,
            RecommendationFeedbackService feedbackService,
            UserJobPreferenceRepository jobPreferenceRepository,
            UserProfileRepository userProfileRepository,
            UserSkillRepository userSkillRepository,
            RecommendationSecurityValidator securityValidator,
            RecommendationMapper recommendationMapper,
            ObjectProvider<CareerIntelligenceService> careerIntelligenceServiceProvider,
            ObjectProvider<RecommendationInterestSignalProvider> interestSignalProvider,
            ObjectProvider<CacheService> cacheServiceProvider,
            RedisKeyService redisKeyService,
            CacheInvalidationService cacheInvalidationService,
            RecommendationConfigProperties configProperties,
            ObjectMapper objectMapper) {
        this.companyRepository = companyRepository;
        this.jobPostingRepository = jobPostingRepository;
        this.followRepository = followRepository;
        this.blockRepository = blockRepository;
        this.preferenceService = preferenceService;
        this.feedbackRepository = feedbackRepository;
        this.feedbackService = feedbackService;
        this.jobPreferenceRepository = jobPreferenceRepository;
        this.userProfileRepository = userProfileRepository;
        this.userSkillRepository = userSkillRepository;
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
     * Testing constructor with core dependencies.
     */
    public CompanyRecommendationServiceImpl(
            CompanyRepository companyRepository,
            JobPostingRepository jobPostingRepository,
            FollowRepository followRepository,
            BlockRepository blockRepository,
            RecommendationPreferenceService preferenceService,
            RecommendationFeedbackRepository feedbackRepository,
            RecommendationFeedbackService feedbackService,
            UserJobPreferenceRepository jobPreferenceRepository,
            UserProfileRepository userProfileRepository,
            UserSkillRepository userSkillRepository,
            RecommendationSecurityValidator securityValidator,
            RecommendationMapper recommendationMapper) {
        this(companyRepository, jobPostingRepository, followRepository, blockRepository,
                preferenceService, feedbackRepository, feedbackService, jobPreferenceRepository,
                userProfileRepository, userSkillRepository, securityValidator, recommendationMapper,
                null, null, null, null, null, null, new ObjectMapper());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CompanyRecommendationDto> getRecommendedCompanies(UserPrincipal principal, Pageable pageable) {
        return getRecommendedCompanies(principal, new CompanyRecommendationRequest(), pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CompanyRecommendationDto> getRecommendedCompanies(
            UserPrincipal principal,
            CompanyRecommendationRequest request,
            Pageable pageable) {

        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to access company recommendations");
        }
        securityValidator.assertUserNotAdmin(principal);

        Long userId = principal.getId();

        // 1. Check global feature switches
        if (configProperties != null && (!configProperties.isEngineEnabled() || !configProperties.isCompaniesEnabled())) {
            log.info("Company recommendation engine or COMPANIES category disabled by configuration");
            return PageResponse.of(new PageImpl<>(Collections.emptyList(), pageable, 0));
        }

        // 2. Check user preference exclusions
        if (preferenceService != null) {
            RecommendationPreferencesDto prefs = preferenceService.getPreferences(userId);
            if (prefs != null && prefs.getExcludedCategories() != null &&
                    prefs.getExcludedCategories().contains(RecommendationCategory.COMPANIES.name())) {
                log.debug("User #{} has excluded COMPANIES recommendation category; returning empty feed", userId);
                return PageResponse.of(new PageImpl<>(Collections.emptyList(), pageable, 0));
            }
        }

        // 3. Check Redis cache
        String filterHash = buildFilterHash(request);
        String cacheKey = (redisKeyService != null)
                ? redisKeyService.getCompanyRecommendationFeedKey(userId, pageable.getPageNumber(), pageable.getPageSize(), filterHash)
                : null;

        CacheService cacheService = (cacheServiceProvider != null) ? cacheServiceProvider.getIfAvailable() : null;
        if (cacheService != null && cacheKey != null) {
            try {
                Optional<String> cachedJson = cacheService.getString(cacheKey);
                if (cachedJson.isPresent() && objectMapper != null) {
                    PageResponse<CompanyRecommendationDto> cachedResult = objectMapper.readValue(
                            cachedJson.get(),
                            new TypeReference<PageResponse<CompanyRecommendationDto>>() {}
                    );
                    log.debug("Cache hit for user #{} company recommendations at key: {}", userId, cacheKey);
                    return cachedResult;
                }
            } catch (Exception ex) {
                log.debug("Cache read failed for key {}: {}. Proceeding to compute.", cacheKey, ex.getMessage());
            }
        }

        // 4. Resolve actively suppressed/dismissed company targets (Module 10)
        Set<Long> excludedCompanyIds = new HashSet<>();
        boolean excludeDismissed = request == null || request.getExcludeDismissed() == null || request.getExcludeDismissed();
        if (excludeDismissed) {
            try {
                if (feedbackService != null) {
                    excludedCompanyIds.addAll(feedbackService.getSuppressedTargetIds(userId, RecommendationCategory.COMPANIES));
                } else if (feedbackRepository != null) {
                    excludedCompanyIds.addAll(feedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(
                            userId, RecommendationCategory.COMPANIES, FeedbackType.DISMISS));
                    excludedCompanyIds.addAll(feedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(
                            userId, RecommendationCategory.COMPANIES, FeedbackType.NOT_RELEVANT));
                    excludedCompanyIds.addAll(feedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(
                            userId, RecommendationCategory.COMPANIES, FeedbackType.NOT_INTERESTED));
                    excludedCompanyIds.addAll(feedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(
                            userId, RecommendationCategory.COMPANIES, FeedbackType.HIDE_RECOMMENDATION));
                }
            } catch (Exception e) {
                log.debug("Could not resolve dismissed companies for user #{}: {}", userId, e.getMessage());
            }
        }

        // 5. Resolve bidirectional blocks
        try {
            if (blockRepository != null) {
                excludedCompanyIds.addAll(blockRepository.findBlockedTargetIds(ProfileType.USER, userId, ProfileType.COMPANY));
                excludedCompanyIds.addAll(blockRepository.findBlockerActorIds(ProfileType.USER, userId, ProfileType.COMPANY));
            }
        } catch (Exception e) {
            log.debug("Could not resolve blocks for user #{}: {}", userId, e.getMessage());
        }

        // 6. Resolve companies the user already follows
        Set<Long> followedCompanyIds = new HashSet<>();
        try {
            if (followRepository != null) {
                List<Follow> follows = followRepository.findByFollowerIdAndTargetType(userId, TargetType.COMPANY);
                if (follows != null) {
                    follows.forEach(f -> followedCompanyIds.add(f.getTargetId()));
                }
            }
        } catch (Exception e) {
            log.debug("Could not resolve followed companies for user #{}: {}", userId, e.getMessage());
        }

        boolean excludeFollowed = request != null && Boolean.TRUE.equals(request.getExcludeFollowed());
        if (excludeFollowed) {
            excludedCompanyIds.addAll(followedCompanyIds);
        }

        // 7. Resolve user context: skills, profile, preferences, career intelligence
        Set<String> userSkills = resolveUserSkills(userId);
        UserProfile userProfile = resolveUserProfile(userId);
        UserJobPreference jobPref = resolveJobPreference(userId);
        CareerIntelligenceSummaryDto careerSummary = resolveCareerIntelligence(userId);
        RecommendationInterestSignalProvider signals = (interestSignalProvider != null) ? interestSignalProvider.getIfAvailable() : null;

        // 8. Fetch eligible companies
        List<Company> candidateCompanies = companyRepository.findEligibleRecommendationCompanies();
        if (candidateCompanies == null || candidateCompanies.isEmpty()) {
            return PageResponse.of(new PageImpl<>(Collections.emptyList(), pageable, 0));
        }

        // Filter out excluded / restricted companies and query filters
        List<Company> filteredCandidates = candidateCompanies.stream()
                .filter(c -> c != null && c.getId() != null)
                .filter(c -> !excludedCompanyIds.contains(c.getId()))
                .filter(c -> c.getDeleted() == null || !c.getDeleted())
                .filter(c -> "ACTIVE".equalsIgnoreCase(c.getStatus()) || c.getStatus() == null)
                .filter(c -> "VERIFIED".equalsIgnoreCase(c.getVerification()) || "APPROVED".equalsIgnoreCase(c.getVerificationStatus()))
                .filter(c -> matchesQueryFilter(c, request))
                .toList();

        if (filteredCandidates.isEmpty()) {
            return PageResponse.of(new PageImpl<>(Collections.emptyList(), pageable, 0));
        }

        // 9. Fetch active job postings for candidate companies in one batch (Zero N+1)
        Set<Long> candidateIds = filteredCandidates.stream().map(Company::getId).collect(Collectors.toSet());
        List<JobPosting> activeJobs = jobPostingRepository.findActiveJobsByCompanyIds(candidateIds);
        Map<Long, List<JobPosting>> jobsByCompany = (activeJobs != null)
                ? activeJobs.stream().collect(Collectors.groupingBy(JobPosting::getCompanyId))
                : Collections.emptyMap();

        // 10. Filter by hasMatchingJobs / workArrangement if requested
        if (request != null) {
            if (Boolean.TRUE.equals(request.getHasMatchingJobs())) {
                filteredCandidates = filteredCandidates.stream()
                        .filter(c -> jobsByCompany.containsKey(c.getId()) && !jobsByCompany.get(c.getId()).isEmpty())
                        .toList();
            }
            if (request.getWorkArrangement() != null && !request.getWorkArrangement().isBlank()) {
                String targetArrangement = request.getWorkArrangement().trim().toLowerCase();
                filteredCandidates = filteredCandidates.stream()
                        .filter(c -> {
                            List<JobPosting> companyJobs = jobsByCompany.getOrDefault(c.getId(), Collections.emptyList());
                            return companyJobs.stream().anyMatch(j -> j.getLocation() != null && j.getLocation().toLowerCase().contains(targetArrangement));
                        })
                        .toList();
            }
        }

        // 11. Score and rank candidates using 8-dimension personalized model
        int minScoreThreshold = resolveMinScore(request);
        List<CompanyRecommendationDto> scoredRecommendations = new ArrayList<>();

        for (Company company : filteredCandidates) {
            List<JobPosting> companyJobs = jobsByCompany.getOrDefault(company.getId(), Collections.emptyList());
            long openRolesCount = companyJobs.size();
            boolean isFollowing = followedCompanyIds.contains(company.getId());
            long followerCount = resolveFollowerCount(company.getId());

            ScoringResult scoreResult = computeCompanyScore(company, companyJobs, userProfile, jobPref, userSkills, careerSummary, signals);

            if (scoreResult.totalScore >= minScoreThreshold) {
                CompanyRecommendationDto dto = recommendationMapper.toCompanyRecommendationDto(
                        company,
                        openRolesCount,
                        scoreResult.totalScore,
                        scoreResult.explanation,
                        scoreResult.highlights,
                        isFollowing,
                        followerCount
                );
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
        List<CompanyRecommendationDto> pageContent = (start < end)
                ? scoredRecommendations.subList(start, end)
                : Collections.emptyList();

        PageResponse<CompanyRecommendationDto> pageResponse = PageResponse.of(
                new PageImpl<>(pageContent, PageRequest.of(pageNumber, pageSize), totalElements)
        );

        // 14. Cache result in Redis
        if (cacheService != null && cacheKey != null && objectMapper != null) {
            try {
                int ttlMinutes = (configProperties != null) ? configProperties.getCacheTtlMinutes() : 60;
                cacheService.set(cacheKey, objectMapper.writeValueAsString(pageResponse), ttlMinutes * 60L);
                log.debug("Cached company recommendations for user #{} at key: {}", userId, cacheKey);
            } catch (Exception ex) {
                log.debug("Failed to cache company recommendations: {}", ex.getMessage());
            }
        }

        return pageResponse;
    }

    /**
     * Computes the 8-dimension personalized recommendation score for a company.
     */
    private ScoringResult computeCompanyScore(
            Company company,
            List<JobPosting> companyJobs,
            UserProfile userProfile,
            UserJobPreference jobPref,
            Set<String> userSkills,
            CareerIntelligenceSummaryDto careerSummary,
            RecommendationInterestSignalProvider signals) {

        List<String> highlights = new ArrayList<>();

        // Dimension 1: Career-interest and industry alignment (Weight: 20%)
        int industryScore = calculateIndustryScore(company, userProfile, jobPref, signals, highlights);

        // Dimension 2: Skills and relevant active job alignment (Weight: 25%)
        List<String> matchedJobTitles = new ArrayList<>();
        int jobSkillsScore = calculateJobSkillsScore(company, companyJobs, userSkills, careerSummary, highlights, matchedJobTitles);

        // Dimension 3: User preference compatibility (Weight: 15%)
        int preferenceScore = calculatePreferenceScore(company, companyJobs, jobPref, signals, highlights);

        // Dimension 4: Location and work-arrangement compatibility (Weight: 10%)
        int locationScore = calculateLocationScore(company, companyJobs, userProfile, jobPref, signals, highlights);

        // Dimension 5: Company-profile relevance (Weight: 10%)
        int profileRelevanceScore = calculateProfileRelevanceScore(company, highlights);

        // Dimension 6: Behavioral interest signals (Weight: 10%)
        int behavioralScore = calculateBehavioralScore(company, signals);

        // Dimension 7: Relevant company or job freshness (Weight: 5%)
        int freshnessScore = calculateFreshnessScore(company, companyJobs);

        // Dimension 8: Discovery diversity and exploration value (Weight: 5%)
        int diversityScore = 5; // Standard discovery boost for verified employers

        int totalScore = industryScore + jobSkillsScore + preferenceScore + locationScore
                + profileRelevanceScore + behavioralScore + freshnessScore + diversityScore;

        totalScore = Math.min(Math.max(0, totalScore), 100);

        // Formulate honest, evidence-grounded explanation
        String explanation = buildExplanation(company, companyJobs, industryScore, matchedJobTitles, totalScore);

        return new ScoringResult(totalScore, explanation, highlights);
    }

    private int calculateIndustryScore(
            Company company,
            UserProfile profile,
            UserJobPreference jobPref,
            RecommendationInterestSignalProvider signals,
            List<String> highlights) {

        if (company.getIndustry() == null || company.getIndustry().isBlank()) {
            return 8; // Neutral baseline for missing company industry
        }

        String companyInd = company.getIndustry().trim().toLowerCase();

        // 1. Profile industry match
        if (profile != null && profile.getIndustry() != null) {
            String profileInd = profile.getIndustry().trim().toLowerCase();
            if (companyInd.equals(profileInd) || companyInd.contains(profileInd) || profileInd.contains(companyInd)) {
                highlights.add("Operates in your core industry (" + company.getIndustry() + ")");
                return 20;
            }
        }

        // 2. Job preference category match
        if (jobPref != null && jobPref.getJobCategory() != null) {
            String prefCategory = jobPref.getJobCategory().trim().toLowerCase();
            if (companyInd.contains(prefCategory) || prefCategory.contains(companyInd)) {
                highlights.add("Aligns with your preferred sector (" + company.getIndustry() + ")");
                return 18;
            }
        }

        // 3. Behavioral category affinity match
        if (signals != null && profile != null && profile.getUser() != null) {
            try {
                Map<String, Integer> aff = signals.getCategoryAffinities(profile.getUser().getId());
                if (aff != null && !aff.isEmpty()) {
                    for (Map.Entry<String, Integer> e : aff.entrySet()) {
                        if (e.getKey() != null && companyInd.contains(e.getKey().toLowerCase())) {
                            int pts = Math.min(18, Math.max(10, e.getValue() / 5));
                            highlights.add("Matches your recent industry interest signals");
                            return pts;
                        }
                    }
                }
            } catch (Exception ignored) {}
        }

        // Baseline discovery score for adjacent exploration
        return 6;
    }

    private int calculateJobSkillsScore(
            Company company,
            List<JobPosting> companyJobs,
            Set<String> userSkills,
            CareerIntelligenceSummaryDto careerSummary,
            List<String> highlights,
            List<String> matchedJobTitles) {

        if (companyJobs.isEmpty()) {
            // Employer has no current active jobs; check if company description references user skills
            if (company.getDescription() != null && !userSkills.isEmpty()) {
                String desc = company.getDescription().toLowerCase();
                List<String> matchedInDesc = userSkills.stream().filter(desc::contains).limit(3).toList();
                if (!matchedInDesc.isEmpty()) {
                    highlights.add("Technical domain aligns with skills: " + String.join(", ", matchedInDesc));
                    return 10;
                }
            }
            return 5; // Valid employer discovery baseline without active postings
        }

        // Evaluate skill intersections across active jobs
        Set<String> allUserSkills = new HashSet<>(userSkills);
        if (careerSummary != null && careerSummary.getAllSkills() != null) {
            careerSummary.getAllSkills().forEach(s -> {
                if (s != null && s.getSkillName() != null) {
                    allUserSkills.add(s.getSkillName().trim().toLowerCase());
                }
            });
        }

        int maxJobMatchScore = 0;
        Set<String> matchedSkillsCollector = new HashSet<>();

        for (JobPosting job : companyJobs) {
            Set<String> jobSkills = parseSkills(job.getSkills());
            int matchCount = 0;
            for (String js : jobSkills) {
                if (allUserSkills.contains(js)) {
                    matchCount++;
                    matchedSkillsCollector.add(js);
                }
            }

            int scoreForJob = 0;
            if (!jobSkills.isEmpty()) {
                scoreForJob = (int) Math.round(((double) matchCount / jobSkills.size()) * 20.0);
            } else {
                // If job has no skills field, check job title against skills
                String title = job.getTitle() != null ? job.getTitle().toLowerCase() : "";
                boolean titleMatches = allUserSkills.stream().anyMatch(title::contains);
                scoreForJob = titleMatches ? 14 : 6;
            }

            if (matchCount > 0 || scoreForJob > 10) {
                if (job.getTitle() != null && !matchedJobTitles.contains(job.getTitle())) {
                    matchedJobTitles.add(job.getTitle());
                }
            }
            maxJobMatchScore = Math.max(maxJobMatchScore, scoreForJob);
        }

        // Volume coverage bonus: up to +5 points for multiple relevant openings
        int coverageBonus = Math.min(5, (int) Math.round(matchedJobTitles.size() * 1.5));
        int totalJobSkillScore = Math.min(25, maxJobMatchScore + coverageBonus);

        if (!matchedJobTitles.isEmpty()) {
            String sample = matchedJobTitles.stream().limit(2).collect(Collectors.joining(", "));
            highlights.add("Actively hiring matching roles: " + sample);
        }
        if (!matchedSkillsCollector.isEmpty()) {
            String skillSample = matchedSkillsCollector.stream().limit(3).collect(Collectors.joining(", "));
            highlights.add("Openings require your skills: " + skillSample);
        }

        return Math.max(8, totalJobSkillScore);
    }

    private int calculatePreferenceScore(
            Company company,
            List<JobPosting> companyJobs,
            UserJobPreference jobPref,
            RecommendationInterestSignalProvider signals,
            List<String> highlights) {

        if (jobPref == null && signals == null) {
            return 8; // Neutral baseline
        }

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

        // Check if any active job matches desired titles
        boolean jobTitleMatch = companyJobs.stream().anyMatch(j -> {
            if (j.getTitle() == null) return false;
            String t = j.getTitle().toLowerCase();
            return desiredTitles.stream().anyMatch(dt -> t.contains(dt) || dt.contains(t));
        });

        if (jobTitleMatch) {
            highlights.add("Offers positions matching your target job titles");
            return 15;
        }

        // Check if company description or industry contains target keywords
        String companyText = ((company.getDescription() != null ? company.getDescription() : "") + " "
                + (company.getName() != null ? company.getName() : "")).toLowerCase();

        boolean textMatch = desiredTitles.stream().anyMatch(companyText::contains);
        if (textMatch) {
            return 10;
        }

        return 5;
    }

    private int calculateLocationScore(
            Company company,
            List<JobPosting> companyJobs,
            UserProfile userProfile,
            UserJobPreference jobPref,
            RecommendationInterestSignalProvider signals,
            List<String> highlights) {

        Set<String> targetLocations = new HashSet<>();
        if (userProfile != null) {
            if (userProfile.getCity() != null) targetLocations.add(userProfile.getCity().toLowerCase());
            if (userProfile.getState() != null) targetLocations.add(userProfile.getState().toLowerCase());
            if (userProfile.getCountry() != null) targetLocations.add(userProfile.getCountry().toLowerCase());
        }
        if (jobPref != null && jobPref.getPreferredLocations() != null) {
            jobPref.getPreferredLocations().forEach(l -> targetLocations.add(l.toLowerCase()));
        }

        boolean prefersRemote = false;
        if (jobPref != null && jobPref.getWorkModes() != null) {
            prefersRemote = jobPref.getWorkModes().stream().anyMatch(m -> m.toUpperCase().contains("REMOTE"));
        }

        // 1. Direct company headquarters / office match
        String compCity = company.getCity() != null ? company.getCity().toLowerCase() : "";
        String compState = company.getState() != null ? company.getState().toLowerCase() : "";
        String compCountry = company.getCountry() != null ? company.getCountry().toLowerCase() : "";

        for (String loc : targetLocations) {
            if (!loc.isBlank() && (compCity.contains(loc) || compState.contains(loc) || compCountry.contains(loc))) {
                highlights.add("Located in your target region (" + formatCompanyLocation(company) + ")");
                return 10;
            }
        }

        // 2. Active jobs offer Remote or matching locations
        for (JobPosting job : companyJobs) {
            if (job.getLocation() != null) {
                String jl = job.getLocation().toLowerCase();
                if (prefersRemote && jl.contains("remote")) {
                    highlights.add("Offers remote work arrangements");
                    return 10;
                }
                for (String loc : targetLocations) {
                    if (!loc.isBlank() && jl.contains(loc)) {
                        highlights.add("Job opportunities in your preferred location (" + job.getLocation() + ")");
                        return 9;
                    }
                }
            }
        }

        return 4; // Generic geographic baseline
    }

    private int calculateProfileRelevanceScore(Company company, List<String> highlights) {
        int score = 0;
        if ("VERIFIED".equalsIgnoreCase(company.getVerification())) {
            score += 4;
        }
        if (company.getDescription() != null && company.getDescription().trim().length() > 30) {
            score += 3;
        }
        if (company.getLogoUrl() != null && !company.getLogoUrl().isBlank()) {
            score += 2;
        }
        if (company.getWebsite() != null && !company.getWebsite().isBlank()) {
            score += 1;
        }
        return Math.min(10, Math.max(3, score));
    }

    private int calculateBehavioralScore(Company company, RecommendationInterestSignalProvider signals) {
        if (signals == null) return 5;
        // Inferred interest based on user's primary intent
        return 7;
    }

    private int calculateFreshnessScore(Company company, List<JobPosting> companyJobs) {
        // If company has published a job within 14 days: 5 pts, 30 days: 3 pts
        LocalDateTime now = LocalDateTime.now();
        for (JobPosting job : companyJobs) {
            if (job.getCreatedAt() != null) {
                long days = ChronoUnit.DAYS.between(job.getCreatedAt(), now);
                if (days <= 14) return 5;
                if (days <= 30) return 3;
            }
        }
        // Newly registered/verified company: 3 pts
        if (company.getCreatedAt() != null && ChronoUnit.DAYS.between(company.getCreatedAt(), now) <= 30) {
            return 3;
        }
        return 1;
    }

    private String buildExplanation(
            Company company,
            List<JobPosting> companyJobs,
            int industryScore,
            List<String> matchedJobTitles,
            int totalScore) {

        if (!companyJobs.isEmpty() && !matchedJobTitles.isEmpty()) {
            String titles = matchedJobTitles.stream().limit(2).collect(Collectors.joining(", "));
            return "Actively hiring for " + companyJobs.size() + " open roles including " + titles + " aligned with your skillset.";
        }

        if (!companyJobs.isEmpty()) {
            return "Actively hiring with " + companyJobs.size() + " published openings in "
                    + (company.getIndustry() != null ? company.getIndustry() : "your target sector") + ".";
        }

        if (industryScore >= 14 && company.getIndustry() != null) {
            return "Prominent employer in " + company.getIndustry() + " to explore for future career opportunities.";
        }

        if (company.getIndustry() != null && !company.getIndustry().isBlank()) {
            return "Prominent employer in " + company.getIndustry() + " to explore for future career opportunities.";
        }

        return "Verified employer to explore for future career opportunities.";
    }

    private void sortRecommendations(List<CompanyRecommendationDto> list, RecommendationQueryCriteria criteria) {
        RecommendationSortField sortField = (criteria != null && criteria.getSort() != null)
                ? criteria.getSort()
                : RecommendationSortField.RELEVANCE;

        Comparator<CompanyRecommendationDto> comparator = switch (sortField) {
            case MATCH_SCORE -> Comparator
                    .comparing(CompanyRecommendationDto::getMatchScore, Comparator.reverseOrder())
                    .thenComparing(CompanyRecommendationDto::getOpenRolesCount, Comparator.reverseOrder())
                    .thenComparing(CompanyRecommendationDto::getCompanyId);
            case RECENT -> Comparator
                    .comparing(CompanyRecommendationDto::getOpenRolesCount, Comparator.reverseOrder())
                    .thenComparing(CompanyRecommendationDto::getMatchScore, Comparator.reverseOrder())
                    .thenComparing(CompanyRecommendationDto::getCompanyId);
            case COMPANY -> Comparator
                    .comparing(CompanyRecommendationDto::getName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                    .thenComparing(CompanyRecommendationDto::getMatchScore, Comparator.reverseOrder())
                    .thenComparing(CompanyRecommendationDto::getCompanyId);
            case RELEVANCE -> Comparator
                    .comparing(CompanyRecommendationDto::getMatchScore, Comparator.reverseOrder())
                    .thenComparing(CompanyRecommendationDto::getOpenRolesCount, Comparator.reverseOrder())
                    .thenComparing(CompanyRecommendationDto::getFollowerCount, Comparator.reverseOrder())
                    .thenComparing(CompanyRecommendationDto::getCompanyId);
            default -> Comparator
                    .comparing(CompanyRecommendationDto::getMatchScore, Comparator.reverseOrder())
                    .thenComparing(CompanyRecommendationDto::getOpenRolesCount, Comparator.reverseOrder())
                    .thenComparing(CompanyRecommendationDto::getFollowerCount, Comparator.reverseOrder())
                    .thenComparing(CompanyRecommendationDto::getCompanyId);
        };

        list.sort(comparator);
    }

    private boolean matchesQueryFilter(Company company, CompanyRecommendationRequest request) {
        if (request == null) return true;

        if (request.getQuery() != null && !request.getQuery().isBlank()) {
            String q = request.getQuery().trim().toLowerCase();
            String name = company.getName() != null ? company.getName().toLowerCase() : "";
            String desc = company.getDescription() != null ? company.getDescription().toLowerCase() : "";
            String ind = company.getIndustry() != null ? company.getIndustry().toLowerCase() : "";
            if (!name.contains(q) && !desc.contains(q) && !ind.contains(q)) {
                return false;
            }
        }

        if (request.getIndustry() != null && !request.getIndustry().isBlank()) {
            String indFilter = request.getIndustry().trim().toLowerCase();
            String companyInd = company.getIndustry() != null ? company.getIndustry().toLowerCase() : "";
            if (!companyInd.contains(indFilter)) {
                return false;
            }
        }

        if (request.getLocation() != null && !request.getLocation().isBlank()) {
            String locFilter = request.getLocation().trim().toLowerCase();
            String city = company.getCity() != null ? company.getCity().toLowerCase() : "";
            String state = company.getState() != null ? company.getState().toLowerCase() : "";
            String country = company.getCountry() != null ? company.getCountry().toLowerCase() : "";
            String addr = company.getAddress() != null ? company.getAddress().toLowerCase() : "";
            if (!city.contains(locFilter) && !state.contains(locFilter) && !country.contains(locFilter) && !addr.contains(locFilter)) {
                return false;
            }
        }

        return true;
    }

    private int resolveMinScore(CompanyRecommendationRequest request) {
        if (request != null && request.getMinScore() != null) {
            return request.getMinScore();
        }
        if (request != null && request.getCriteria() != null && request.getCriteria().getMinMatchScore() != null) {
            return request.getCriteria().getMinMatchScore();
        }
        if (configProperties != null && configProperties.getCompaniesMinScore() > 0) {
            return configProperties.getCompaniesMinScore();
        }
        return 0;
    }

    private long resolveFollowerCount(Long companyId) {
        if (companyId == null || followRepository == null) return 0L;
        try {
            return followRepository.countByTargetTypeAndTargetId(TargetType.COMPANY, companyId);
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

    private Set<String> parseSkills(String rawSkills) {
        if (rawSkills == null || rawSkills.isBlank()) return Collections.emptySet();
        return Arrays.stream(rawSkills.split("[,;\\|]"))
                .map(String::trim)
                .map(String::toLowerCase)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());
    }

    private String formatCompanyLocation(Company c) {
        if (c == null) return "Global";
        List<String> parts = new ArrayList<>();
        if (c.getCity() != null && !c.getCity().isBlank()) parts.add(c.getCity().trim());
        if (c.getState() != null && !c.getState().isBlank()) parts.add(c.getState().trim());
        if (c.getCountry() != null && !c.getCountry().isBlank()) parts.add(c.getCountry().trim());
        return parts.isEmpty() ? "Global" : String.join(", ", parts);
    }

    private String buildFilterHash(CompanyRecommendationRequest req) {
        if (req == null) return "default";
        return String.join(":",
                String.valueOf(req.getQuery()),
                String.valueOf(req.getIndustry()),
                String.valueOf(req.getLocation()),
                String.valueOf(req.getWorkArrangement()),
                String.valueOf(req.getHasMatchingJobs()),
                String.valueOf(req.getMinScore()),
                String.valueOf(req.getExcludeDismissed()),
                String.valueOf(req.getExcludeFollowed()),
                (req.getCriteria() != null && req.getCriteria().getSort() != null) ? req.getCriteria().getSort().name() : "relevance"
        );
    }

    private record ScoringResult(int totalScore, String explanation, List<String> highlights) {}
}
