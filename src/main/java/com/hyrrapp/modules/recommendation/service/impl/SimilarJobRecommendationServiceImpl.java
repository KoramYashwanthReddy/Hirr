package com.hyrrapp.modules.recommendation.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.config.RecommendationConfigProperties;
import com.hyrrapp.modules.recommendation.dto.JobRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.SimilarJobDto;
import com.hyrrapp.modules.recommendation.dto.response.CareerIntelligenceSummaryDto;
import com.hyrrapp.modules.recommendation.enums.CareerLevel;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.mapper.RecommendationMapper;
import com.hyrrapp.modules.recommendation.repository.UserSavedJobRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.CareerIntelligenceService;
import com.hyrrapp.modules.recommendation.service.RecommendationFeedbackService;
import com.hyrrapp.modules.recommendation.service.SimilarJobRecommendationService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.UserJobPreference;
import com.hyrrapp.modules.user.repository.UserJobPreferencesJsonStore;
import com.hyrrapp.modules.user.repository.UserSkillRepository;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Enterprise implementation of Module 12: Similar Jobs & Alternative Opportunity Recommendation Engine.
 * Dual-Mode Engine:
 * Mode A: Similar Jobs (Item-to-Item content-based similarity matching)
 * Mode B: Alternative Opportunities (Personalized intent recovery with candidate profile and preference alignment)
 */
@Service
@Slf4j
public class SimilarJobRecommendationServiceImpl implements SimilarJobRecommendationService {

    private final JobPostingRepository jobPostingRepository;
    private final UserSkillRepository userSkillRepository;
    private final UserJobPreferencesJsonStore jobPreferenceRepository;
    private final UserSavedJobRepository savedJobRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final RecommendationFeedbackService feedbackService;
    private final RecommendationSecurityValidator securityValidator;
    private final RecommendationMapper recommendationMapper;
    private final ObjectProvider<CareerIntelligenceService> careerIntelligenceServiceProvider;
    private final ObjectProvider<CacheService> cacheServiceProvider;
    private final RedisKeyService redisKeyService;
    private final CacheInvalidationService cacheInvalidationService;
    private final RecommendationConfigProperties configProperties;
    private final ObjectMapper objectMapper;

    private static final Set<String> STOP_WORDS = Set.of(
            "a", "an", "the", "in", "on", "at", "for", "to", "of", "and", "or", "with",
            "is", "as", "by", "from", "up", "about", "into", "over", "after"
    );

    @Autowired
    public SimilarJobRecommendationServiceImpl(
            JobPostingRepository jobPostingRepository,
            UserSkillRepository userSkillRepository,
            UserJobPreferencesJsonStore jobPreferenceRepository,
            UserSavedJobRepository savedJobRepository,
            JobApplicationRepository jobApplicationRepository,
            RecommendationFeedbackService feedbackService,
            RecommendationSecurityValidator securityValidator,
            RecommendationMapper recommendationMapper,
            ObjectProvider<CareerIntelligenceService> careerIntelligenceServiceProvider,
            ObjectProvider<CacheService> cacheServiceProvider,
            RedisKeyService redisKeyService,
            CacheInvalidationService cacheInvalidationService,
            RecommendationConfigProperties configProperties,
            ObjectMapper objectMapper) {
        this.jobPostingRepository = jobPostingRepository;
        this.userSkillRepository = userSkillRepository;
        this.jobPreferenceRepository = jobPreferenceRepository;
        this.savedJobRepository = savedJobRepository;
        this.jobApplicationRepository = jobApplicationRepository;
        this.feedbackService = feedbackService;
        this.securityValidator = securityValidator;
        this.recommendationMapper = recommendationMapper;
        this.careerIntelligenceServiceProvider = careerIntelligenceServiceProvider;
        this.cacheServiceProvider = cacheServiceProvider;
        this.redisKeyService = redisKeyService;
        this.cacheInvalidationService = cacheInvalidationService;
        this.configProperties = configProperties;
        this.objectMapper = objectMapper;
    }

    public SimilarJobRecommendationServiceImpl(
            JobPostingRepository jobPostingRepository,
            RecommendationSecurityValidator securityValidator,
            RecommendationMapper recommendationMapper) {
        this(jobPostingRepository, null, null, null, null, null,
                securityValidator, recommendationMapper, null, null, null, null,
                new RecommendationConfigProperties(), new ObjectMapper());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<SimilarJobDto> getSimilarJobs(Long jobId, UserPrincipal principal, Pageable pageable) {
        if (jobId == null) {
            throw new IllegalArgumentException("Reference job ID cannot be null");
        }

        // 1. Verify feature switches
        if (configProperties != null && (!configProperties.isEngineEnabled() || !configProperties.isSimilarJobsEnabled())) {
            log.info("Similar jobs recommendation engine disabled by configuration");
            return PageResponse.of(new PageImpl<>(Collections.emptyList(), pageable, 0));
        }

        // 2. Validate reference job
        JobPosting referenceJob = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with id: " + jobId));

        // 3. User security & dismissals check
        Set<Long> excludedJobIds = new HashSet<>();
        Long userId = null;
        if (principal != null && principal.getId() != null) {
            securityValidator.assertUserNotAdmin(principal);
            userId = principal.getId();
            try {
                if (feedbackService != null) {
                    excludedJobIds.addAll(feedbackService.getSuppressedTargetIds(userId, RecommendationCategory.JOBS));
                    excludedJobIds.addAll(feedbackService.getSuppressedTargetIds(userId, RecommendationCategory.SIMILAR_JOBS));
                }
            } catch (Exception e) {
                log.debug("Could not resolve feedback suppressions for user #{}: {}", userId, e.getMessage());
            }
        }

        // 4. Redis cache lookup
        String cacheKey = (redisKeyService != null)
                ? redisKeyService.getSimilarJobsKey(jobId, pageable.getPageNumber(), pageable.getPageSize())
                : null;
        CacheService cacheService = (cacheServiceProvider != null) ? cacheServiceProvider.getIfAvailable() : null;

        if (cacheService != null && cacheKey != null && excludedJobIds.isEmpty()) {
            try {
                Optional<String> cachedJson = cacheService.getString(cacheKey);
                if (cachedJson.isPresent() && objectMapper != null) {
                    PageResponse<SimilarJobDto> cachedResult = objectMapper.readValue(
                            cachedJson.get(),
                            new TypeReference<PageResponse<SimilarJobDto>>() {}
                    );
                    log.debug("Cache hit for similar jobs of job #{} at key: {}", jobId, cacheKey);
                    return cachedResult;
                }
            } catch (Exception ex) {
                log.debug("Cache read failed for key {}: {}. Proceeding to compute.", cacheKey, ex.getMessage());
            }
        }

        // 5. Candidate retrieval & eligibility filtering
        List<JobPosting> allJobs = jobPostingRepository.findActiveJobs();
        if (allJobs == null || allJobs.isEmpty()) {
            allJobs = jobPostingRepository.findAll();
        }
        List<JobPosting> eligibleCandidates = allJobs.stream()
                .filter(j -> !j.getId().equals(jobId)) // Exclude reference job itself
                .filter(j -> j.getStatus() != null && "ACTIVE".equalsIgnoreCase(j.getStatus()))
                .filter(j -> !isApplicationDeadlinePassed(j.getApplicationDeadline()))
                .filter(j -> !excludedJobIds.contains(j.getId()))
                .collect(Collectors.toList());

        // 6. Compute job-to-job similarity scores
        List<ScoredSimilarCandidate> scoredCandidates = new ArrayList<>();
        for (JobPosting candidate : eligibleCandidates) {
            SimilarityEvaluation eval = evaluateJobSimilarity(referenceJob, candidate);
            scoredCandidates.add(new ScoredSimilarCandidate(candidate, eval.score, eval.reason, eval.commonSkills));
        }

        // 7. Sort with documented deterministic tie-breaking:
        // Score DESC -> Openings / less applicants ASC -> CreatedAt DESC -> Id DESC
        scoredCandidates.sort(Comparator
                .comparingInt(ScoredSimilarCandidate::getScore).reversed()
                .thenComparing(c -> c.getJob().getApplicationsCount() != null ? c.getJob().getApplicationsCount() : 0)
                .thenComparing(c -> c.getJob().getCreatedAt() != null ? c.getJob().getCreatedAt() : LocalDateTime.MIN, Comparator.reverseOrder())
                .thenComparing(c -> c.getJob().getId(), Comparator.reverseOrder()));

        // 8. Pagination slice
        int totalElements = scoredCandidates.size();
        int fromIndex = (int) pageable.getOffset();
        List<SimilarJobDto> content;

        if (fromIndex >= totalElements) {
            content = Collections.emptyList();
        } else {
            int toIndex = Math.min(fromIndex + pageable.getPageSize(), totalElements);
            content = scoredCandidates.subList(fromIndex, toIndex).stream()
                    .map(sc -> recommendationMapper.toSimilarJobDto(
                            sc.getJob(),
                            sc.getScore(),
                            sc.getReason(),
                            sc.getCommonSkills()))
                    .collect(Collectors.toList());
        }

        PageResponse<SimilarJobDto> pageResponse = PageResponse.of(new PageImpl<>(content, pageable, totalElements));

        // 9. Cache in Redis
        if (cacheService != null && cacheKey != null && excludedJobIds.isEmpty() && objectMapper != null) {
            try {
                int ttlMinutes = configProperties != null ? configProperties.getCacheTtlMinutes() : 60;
                String json = objectMapper.writeValueAsString(pageResponse);
                cacheService.setString(cacheKey, json, ttlMinutes * 60L);
                log.debug("Cached similar jobs for job #{} under key: {}", jobId, cacheKey);
            } catch (Exception ex) {
                log.warn("Failed to serialize and cache similar jobs for key {}: {}", cacheKey, ex.getMessage());
            }
        }

        return pageResponse;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JobRecommendationDto> getAlternativeOpportunities(
            Long jobId, String reason, UserPrincipal principal, Pageable pageable) {

        if (principal == null || principal.getId() == null) {
            throw new org.springframework.security.access.AccessDeniedException("Authentication required for personalized alternative recommendations");
        }
        securityValidator.assertUserNotAdmin(principal);

        Long userId = principal.getId();

        // 1. Verify feature switches
        if (configProperties != null && (!configProperties.isEngineEnabled() || !configProperties.isSimilarJobsEnabled())) {
            log.info("Alternative recommendation engine disabled by configuration");
            return PageResponse.of(new PageImpl<>(Collections.emptyList(), pageable, 0));
        }

        // 2. Resolve reference job context if provided
        JobPosting referenceJob = null;
        if (jobId != null) {
            referenceJob = jobPostingRepository.findById(jobId).orElse(null);
        }

        // 3. Resolve user context
        // User skills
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

        // Saved jobs
        Set<Long> savedJobIds = new HashSet<>();
        try {
            if (savedJobRepository != null) {
                savedJobIds.addAll(savedJobRepository.findJobIdsByUserId(userId));
            }
        } catch (Exception e) {
            log.debug("Could not resolve saved jobs for user #{}: {}", userId, e.getMessage());
        }

        // Applied jobs
        Set<Long> appliedJobIds = new HashSet<>();
        try {
            if (jobApplicationRepository != null) {
                List<JobApplication> apps = jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(userId);
                for (JobApplication app : apps) {
                    if (app.getJobUrl() != null) {
                        Long parsedId = extractJobIdFromUrl(app.getJobUrl());
                        if (parsedId != null) appliedJobIds.add(parsedId);
                    }
                }
            }
        } catch (Exception e) {
            log.debug("Could not resolve applied jobs for user #{}: {}", userId, e.getMessage());
        }

        // Active dismissals
        Set<Long> suppressedJobIds = new HashSet<>();
        try {
            if (feedbackService != null) {
                suppressedJobIds.addAll(feedbackService.getSuppressedTargetIds(userId, RecommendationCategory.JOBS));
                suppressedJobIds.addAll(feedbackService.getSuppressedTargetIds(userId, RecommendationCategory.SIMILAR_JOBS));
            }
        } catch (Exception e) {
            log.debug("Could not resolve suppressed jobs for user #{}: {}", userId, e.getMessage());
        }

        // User job preferences
        UserJobPreference userPref = null;
        try {
            if (jobPreferenceRepository != null) {
                userPref = jobPreferenceRepository.findByUserId(userId).orElse(null);
            }
        } catch (Exception e) {
            log.debug("Could not resolve job preference for user #{}: {}", userId, e.getMessage());
        }

        // Career Intelligence summary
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

        // 4. Redis cache check
        String cacheKey = (redisKeyService != null)
                ? redisKeyService.getAlternativeOpportunitiesKey(jobId, userId, reason, pageable.getPageNumber(), pageable.getPageSize())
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
                    log.debug("Cache hit for alternative opportunities for user #{} at key: {}", userId, cacheKey);
                    return cachedResult;
                }
            } catch (Exception ex) {
                log.debug("Cache read failed for key {}: {}. Proceeding to compute.", cacheKey, ex.getMessage());
            }
        }

        // 5. Candidate retrieval & exclusions
        final Long refId = (referenceJob != null) ? referenceJob.getId() : jobId;
        List<JobPosting> allJobs = jobPostingRepository.findActiveJobs();
        if (allJobs == null || allJobs.isEmpty()) {
            allJobs = jobPostingRepository.findAll();
        }
        List<JobPosting> eligibleJobs = allJobs.stream()
                .filter(j -> refId == null || !j.getId().equals(refId)) // Exclude original job
                .filter(j -> j.getStatus() != null && "ACTIVE".equalsIgnoreCase(j.getStatus()))
                .filter(j -> !isApplicationDeadlinePassed(j.getApplicationDeadline()))
                .filter(j -> !suppressedJobIds.contains(j.getId()))
                .filter(j -> !appliedJobIds.contains(j.getId()))
                .collect(Collectors.toList());

        // 6. Score alternatives combining user profile, preferences, and original job intent
        List<ScoredAlternativeCandidate> scoredAlternatives = new ArrayList<>();
        for (JobPosting candidate : eligibleJobs) {
            AlternativeEvaluation eval = evaluateAlternativeOpportunity(
                    referenceJob, candidate, userSkills, userPref, careerSummary, reason);
            boolean isSaved = savedJobIds.contains(candidate.getId());
            boolean hasApplied = appliedJobIds.contains(candidate.getId());
            scoredAlternatives.add(new ScoredAlternativeCandidate(
                    candidate, eval.score, eval.explanation, eval.highlights, eval.matchedSkills, isSaved, hasApplied));
        }

        // 7. Sort: Score DESC -> Applications count ASC -> CreatedAt DESC -> Id DESC
        scoredAlternatives.sort(Comparator
                .comparingInt(ScoredAlternativeCandidate::getScore).reversed()
                .thenComparing(c -> c.getJob().getApplicationsCount() != null ? c.getJob().getApplicationsCount() : 0)
                .thenComparing(c -> c.getJob().getCreatedAt() != null ? c.getJob().getCreatedAt() : LocalDateTime.MIN, Comparator.reverseOrder())
                .thenComparing(c -> c.getJob().getId(), Comparator.reverseOrder()));

        // 8. Pagination slice
        int totalElements = scoredAlternatives.size();
        int fromIndex = (int) pageable.getOffset();
        List<JobRecommendationDto> content;

        if (fromIndex >= totalElements) {
            content = Collections.emptyList();
        } else {
            int toIndex = Math.min(fromIndex + pageable.getPageSize(), totalElements);
            content = scoredAlternatives.subList(fromIndex, toIndex).stream()
                    .map(sc -> recommendationMapper.toAlternativeJobRecommendationDto(
                            sc.getJob(),
                            sc.getScore(),
                            sc.getExplanation(),
                            sc.getHighlights(),
                            sc.getMatchedSkills(),
                            sc.isSaved(),
                            sc.isHasApplied()))
                    .collect(Collectors.toList());
        }

        PageResponse<JobRecommendationDto> pageResponse = PageResponse.of(new PageImpl<>(content, pageable, totalElements));

        // 9. Write to cache
        if (cacheService != null && cacheKey != null && objectMapper != null) {
            try {
                int ttlMinutes = configProperties != null ? configProperties.getCacheTtlMinutes() : 30;
                String json = objectMapper.writeValueAsString(pageResponse);
                cacheService.setString(cacheKey, json, ttlMinutes * 60L);
                log.debug("Cached alternative recommendations for user #{} under key: {}", userId, cacheKey);
            } catch (Exception ex) {
                log.warn("Failed to serialize and cache alternative recommendations for key {}: {}", cacheKey, ex.getMessage());
            }
        }

        return pageResponse;
    }

    // -------------------------------------------------------------------------------------------------
    // MODE A SIMILARITY SCORING (Job-to-Job)
    // -------------------------------------------------------------------------------------------------

    private SimilarityEvaluation evaluateJobSimilarity(JobPosting ref, JobPosting cand) {
        // Dimension 1: Canonical Skills Overlap (30%)
        List<String> refSkills = parseSkills(ref.getSkills());
        List<String> candSkills = parseSkills(cand.getSkills());
        List<String> commonSkills = new ArrayList<>();

        Set<String> candSkillSet = candSkills.stream().map(String::toLowerCase).collect(Collectors.toSet());
        for (String rSkill : refSkills) {
            if (candSkillSet.contains(rSkill.toLowerCase())) {
                commonSkills.add(rSkill);
            }
        }

        double skillScore;
        if (!refSkills.isEmpty() && !candSkills.isEmpty()) {
            skillScore = (2.0 * commonSkills.size()) / (refSkills.size() + candSkills.size()) * 100.0;
        } else if (refSkills.isEmpty() && candSkills.isEmpty()) {
            skillScore = 50.0;
        } else {
            skillScore = 25.0;
        }
        double p1 = Math.min(100.0, skillScore) * 0.30;

        // Dimension 2: Title and Role Similarity (20%)
        double titleScore = computeTitleSimilarity(ref.getTitle(), cand.getTitle());
        double p2 = titleScore * 0.20;

        // Dimension 3: Experience & Seniority Compatibility (15%)
        double expScore = computeExperienceCompatibility(ref.getExperienceLevel(), cand.getExperienceLevel());
        double p3 = expScore * 0.15;

        // Dimension 4: Department / Category & Responsibilities (10%)
        double deptScore = computeDepartmentSimilarity(ref, cand);
        double p4 = deptScore * 0.10;

        // Dimension 5: Work Arrangement and Location (10%)
        double locScore = computeLocationSimilarity(ref, cand);
        double p5 = locScore * 0.10;

        // Dimension 6: Employment Type (5%)
        double empScore = computeEmploymentTypeSimilarity(ref.getEmploymentType(), cand.getEmploymentType());
        double p6 = empScore * 0.05;

        // Dimension 7: Salary Range Compatibility (5%)
        double salScore = computeSalaryCompatibility(ref.getSalaryRange(), cand.getSalaryRange());
        double p7 = salScore * 0.05;

        // Dimension 8: Company and Industry Context (5%)
        double compScore = computeCompanyContextSimilarity(ref, cand);
        double p8 = compScore * 0.05;

        int finalScore = (int) Math.round(p1 + p2 + p3 + p4 + p5 + p6 + p7 + p8);
        finalScore = Math.min(100, Math.max(0, finalScore));

        // Generate evidence-based explanation
        String reason = buildSimilarJobReason(commonSkills, ref, cand, finalScore);

        return new SimilarityEvaluation(finalScore, reason, commonSkills);
    }

    private double computeTitleSimilarity(String titleA, String titleB) {
        if (titleA == null || titleB == null) return 40.0;
        String cleanA = titleA.trim().toLowerCase();
        String cleanB = titleB.trim().toLowerCase();
        if (cleanA.equals(cleanB)) return 100.0;

        Set<String> tokensA = extractRoleTokens(cleanA);
        Set<String> tokensB = extractRoleTokens(cleanB);

        if (tokensA.isEmpty() || tokensB.isEmpty()) return 40.0;

        Set<String> intersection = new HashSet<>(tokensA);
        intersection.retainAll(tokensB);

        Set<String> union = new HashSet<>(tokensA);
        union.addAll(tokensB);

        double jaccard = (double) intersection.size() / union.size();
        return Math.min(100.0, Math.round(jaccard * 100.0));
    }

    private Set<String> extractRoleTokens(String title) {
        String[] words = title.replaceAll("[^a-zA-Z0-9\\s]", " ").split("\\s+");
        Set<String> tokens = new HashSet<>();
        for (String w : words) {
            String clean = w.trim().toLowerCase();
            if (clean.length() <= 1 || STOP_WORDS.contains(clean)) continue;
            // Synonym canonicalization
            if (clean.equals("engineer") || clean.equals("programmer")) clean = "developer";
            if (clean.equals("backend") || clean.equals("server")) clean = "backend";
            if (clean.equals("frontend") || clean.equals("ui")) clean = "frontend";
            if (clean.equals("lead") || clean.equals("principal") || clean.equals("staff")) clean = "senior";
            tokens.add(clean);
        }
        return tokens;
    }

    private double computeExperienceCompatibility(String expA, String expB) {
        if (expA == null && expB == null) return 65.0;
        if (expA == null || expB == null) return 55.0;
        if (expA.equalsIgnoreCase(expB)) return 100.0;

        int tierA = mapExperienceTier(expA);
        int tierB = mapExperienceTier(expB);

        int diff = Math.abs(tierA - tierB);
        return switch (diff) {
            case 0 -> 100.0;
            case 1 -> 75.0;
            case 2 -> 45.0;
            default -> 20.0;
        };
    }

    private int mapExperienceTier(String exp) {
        if (exp == null) return 2;
        String lower = exp.toLowerCase();
        if (lower.contains("intern") || lower.contains("trainee")) return 0;
        if (lower.contains("entry") || lower.contains("junior") || lower.contains("associate") || lower.contains("0-2") || lower.contains("1-3")) return 1;
        if (lower.contains("mid") || lower.contains("intermediate") || lower.contains("3-5") || lower.contains("2-5")) return 2;
        if (lower.contains("senior") || lower.contains("sr") || lower.contains("5-8") || lower.contains("5-7")) return 3;
        if (lower.contains("lead") || lower.contains("staff") || lower.contains("principal") || lower.contains("8-12")) return 4;
        if (lower.contains("director") || lower.contains("vp") || lower.contains("head") || lower.contains("executive") || lower.contains("12+")) return 5;
        return 2;
    }

    private double computeDepartmentSimilarity(JobPosting ref, JobPosting cand) {
        double score = 40.0;
        if (ref.getDepartment() != null && cand.getDepartment() != null) {
            if (ref.getDepartment().equalsIgnoreCase(cand.getDepartment())) {
                score += 40.0;
            }
        }
        if (ref.getResponsibilities() != null && cand.getResponsibilities() != null) {
            Set<String> wordsA = extractRoleTokens(ref.getResponsibilities());
            Set<String> wordsB = extractRoleTokens(cand.getResponsibilities());
            wordsA.retainAll(wordsB);
            if (!wordsA.isEmpty()) {
                score += Math.min(20.0, wordsA.size() * 5.0);
            }
        }
        return Math.min(100.0, score);
    }

    private double computeLocationSimilarity(JobPosting ref, JobPosting cand) {
        String modeA = deriveWorkMode(ref.getLocation());
        String modeB = deriveWorkMode(cand.getLocation());

        if ("REMOTE".equals(modeA) && "REMOTE".equals(modeB)) return 100.0;

        String locA = ref.getLocation() != null ? ref.getLocation().toLowerCase() : "";
        String locB = cand.getLocation() != null ? cand.getLocation().toLowerCase() : "";

        if (!locA.isEmpty() && !locB.isEmpty()) {
            if (locA.equals(locB)) return 100.0;
            String[] partsA = locA.split("[,/]");
            for (String part : partsA) {
                String cleanPart = part.trim();
                if (cleanPart.length() > 2 && locB.contains(cleanPart)) {
                    return 90.0;
                }
            }
        }

        if ("REMOTE".equals(modeA) || "REMOTE".equals(modeB)) return 70.0;
        if (modeA.equals(modeB)) return 60.0;
        return 35.0;
    }

    private double computeEmploymentTypeSimilarity(String typeA, String typeB) {
        if (typeA == null || typeB == null) return 60.0;
        if (typeA.equalsIgnoreCase(typeB)) return 100.0;
        String cleanA = typeA.toLowerCase().replace("-", "").replace("_", "");
        String cleanB = typeB.toLowerCase().replace("-", "").replace("_", "");
        if (cleanA.equals(cleanB)) return 100.0;
        if (cleanA.contains("fulltime") && cleanB.contains("contract")) return 40.0;
        return 35.0;
    }

    private double computeSalaryCompatibility(String salA, String salB) {
        if (salA == null || salB == null) return 70.0;
        if (salA.equalsIgnoreCase(salB)) return 100.0;
        BigDecimal[] rangeA = parseSalaryMinMax(salA);
        BigDecimal[] rangeB = parseSalaryMinMax(salB);
        if (rangeA == null || rangeB == null) return 70.0;

        // Check range overlap
        BigDecimal minA = rangeA[0], maxA = rangeA[1];
        BigDecimal minB = rangeB[0], maxB = rangeB[1];
        if (minA.compareTo(maxB) <= 0 && minB.compareTo(maxA) <= 0) {
            return 100.0;
        }
        return 40.0;
    }

    private double computeCompanyContextSimilarity(JobPosting ref, JobPosting cand) {
        if (ref.getCompanyDomain() != null && cand.getCompanyDomain() != null &&
                ref.getCompanyDomain().equalsIgnoreCase(cand.getCompanyDomain())) {
            return 100.0;
        }
        if (ref.getCompany() != null && cand.getCompany() != null &&
                ref.getCompany().equalsIgnoreCase(cand.getCompany())) {
            return 85.0;
        }
        return 60.0;
    }

    private String buildSimilarJobReason(List<String> commonSkills, JobPosting ref, JobPosting cand, int score) {
        StringBuilder sb = new StringBuilder();
        if (!commonSkills.isEmpty()) {
            int displayCount = Math.min(3, commonSkills.size());
            String skillsStr = String.join(", ", commonSkills.subList(0, displayCount));
            sb.append("Shares required skills (").append(skillsStr).append(")");
        } else {
            sb.append("Comparable role in ").append(cand.getDepartment() != null ? cand.getDepartment() : "Engineering");
        }

        if (ref.getExperienceLevel() != null && cand.getExperienceLevel() != null &&
                ref.getExperienceLevel().equalsIgnoreCase(cand.getExperienceLevel())) {
            sb.append(" with matching ").append(cand.getExperienceLevel()).append(" seniority");
        } else if (cand.getLocation() != null && cand.getLocation().toLowerCase().contains("remote")) {
            sb.append(" with remote work flexibility");
        }
        return sb.toString();
    }

    // -------------------------------------------------------------------------------------------------
    // MODE B ALTERNATIVE OPPORTUNITIES SCORING (Candidate Personalization + Opportunity Intent)
    // -------------------------------------------------------------------------------------------------

    private AlternativeEvaluation evaluateAlternativeOpportunity(
            JobPosting referenceJob,
            JobPosting candidate,
            Set<String> userSkills,
            UserJobPreference userPref,
            CareerIntelligenceSummaryDto careerSummary,
            String reason) {

        List<String> highlights = new ArrayList<>();
        List<String> matchedSkills = new ArrayList<>();

        // Dimension 1: Candidate Skills Match (35%)
        List<String> requiredSkills = parseSkills(candidate.getSkills());
        for (String req : requiredSkills) {
            if (userSkills.contains(req.toLowerCase())) {
                matchedSkills.add(req);
            }
        }
        double skillRatio = requiredSkills.isEmpty() ? 0.5 : (double) matchedSkills.size() / requiredSkills.size();
        double p1 = Math.min(100.0, skillRatio * 100.0) * 0.35;
        if (!matchedSkills.isEmpty()) {
            highlights.add(matchedSkills.size() + " matching candidate skills");
        }

        // Dimension 2: Experience & Career Level Compatibility (20%)
        double expScore = 70.0;
        if (careerSummary != null && careerSummary.getCareerLevel() != null && candidate.getExperienceLevel() != null) {
            int candidateJobTier = mapExperienceTier(candidate.getExperienceLevel());
            int userTier = mapCareerLevelToTier(careerSummary.getCareerLevel());
            int diff = Math.abs(candidateJobTier - userTier);
            expScore = switch (diff) {
                case 0 -> 100.0;
                case 1 -> 80.0;
                case 2 -> 50.0;
                default -> 25.0;
            };
        }
        // If reason is EXPERIENCE_MISMATCH, weight candidate experience matching heavily
        if ("EXPERIENCE_MISMATCH".equalsIgnoreCase(reason)) {
            expScore = Math.min(100.0, expScore * 1.15);
            highlights.add("Better aligned with your experience level");
        }
        double p2 = expScore * 0.20;

        // Dimension 3: User Preferences Alignment (20%)
        double prefScore = 60.0;
        if (userPref != null) {
            String candWorkMode = deriveWorkMode(candidate.getLocation());
            if (userPref.getWorkModes() != null && userPref.getWorkModes().stream().anyMatch(m -> m.equalsIgnoreCase(candWorkMode))) {
                prefScore += 20.0;
                highlights.add("Matches preferred work arrangement (" + candWorkMode + ")");
            }
            if (userPref.getPreferredLocations() != null && candidate.getLocation() != null) {
                String candLoc = candidate.getLocation().toLowerCase();
                if (userPref.getPreferredLocations().stream().anyMatch(l -> candLoc.contains(l.toLowerCase()))) {
                    prefScore += 20.0;
                    highlights.add("Located in your preferred area");
                }
            }
        }
        if ("LOCATION_MISMATCH".equalsIgnoreCase(reason)) {
            prefScore = Math.min(100.0, prefScore * 1.20);
        }
        double p3 = Math.min(100.0, prefScore) * 0.20;

        // Dimension 4: Reference Job Intent Continuity (15%)
        double intentScore = 60.0;
        if (referenceJob != null) {
            double titleSim = computeTitleSimilarity(referenceJob.getTitle(), candidate.getTitle());
            intentScore = Math.max(50.0, titleSim);
            if (referenceJob.getDepartment() != null && referenceJob.getDepartment().equalsIgnoreCase(candidate.getDepartment())) {
                intentScore = Math.min(100.0, intentScore + 15.0);
            }
        }
        if ("CLOSED".equalsIgnoreCase(reason)) {
            intentScore = Math.min(100.0, intentScore + 20.0);
            highlights.add("Active opening replacing closed listing");
        }
        double p4 = intentScore * 0.15;

        // Dimension 5: Freshness & Active Openings (10%)
        double freshnessScore = 70.0;
        if (candidate.getCreatedAt() != null && candidate.getCreatedAt().isAfter(LocalDateTime.now().minusDays(14))) {
            freshnessScore = 100.0;
            highlights.add("Recently posted opportunity");
        }
        if (candidate.getOpeningsCount() != null && candidate.getOpeningsCount() > 1) {
            freshnessScore = Math.min(100.0, freshnessScore + 10.0);
        }
        double p5 = freshnessScore * 0.10;

        int finalScore = (int) Math.round(p1 + p2 + p3 + p4 + p5);
        finalScore = Math.min(100, Math.max(0, finalScore));

        String explanation = buildAlternativeReason(referenceJob, candidate, matchedSkills, reason);

        return new AlternativeEvaluation(finalScore, explanation, highlights, matchedSkills);
    }

    private int mapCareerLevelToTier(CareerLevel level) {
        if (level == null) return 2;
        return switch (level) {
            case ENTRY_LEVEL -> 1;
            case MID_LEVEL -> 2;
            case SENIOR -> 3;
            case LEAD_PRINCIPAL -> 4;
            case EXECUTIVE -> 5;
        };
    }

    private String buildAlternativeReason(JobPosting ref, JobPosting cand, List<String> matchedSkills, String reason) {
        String cleanReason = reason != null ? reason.toUpperCase() : "GENERAL";
        StringBuilder sb = new StringBuilder();

        switch (cleanReason) {
            case "CLOSED":
                sb.append("Active alternative position matching your ");
                if (!matchedSkills.isEmpty()) {
                    sb.append(String.join(", ", matchedSkills.subList(0, Math.min(2, matchedSkills.size())))).append(" skills");
                } else {
                    sb.append("technical background");
                }
                sb.append(" while the previous opportunity is closed.");
                break;

            case "EXPERIENCE_MISMATCH":
                sb.append("Alternative role tailored for your experience level in ").append(cand.getTitle()).append(".");
                break;

            case "LOCATION_MISMATCH":
                sb.append("Alternative opportunity offering ").append(deriveWorkMode(cand.getLocation()))
                        .append(" work arrangement matching your preferences.");
                break;

            case "ALREADY_APPLIED":
                sb.append("Related engineering opportunity at ").append(cand.getCompany())
                        .append(" while your prior application is under review.");
                break;

            case "NOT_INTERESTED":
            case "DISMISS":
                sb.append("Fresh alternative aligned with your core technical competencies and career preferences.");
                break;

            default:
                if (!matchedSkills.isEmpty()) {
                    sb.append("Alternative opportunity matching ").append(matchedSkills.size())
                            .append(" of your skills in ").append(cand.getTitle()).append(".");
                } else {
                    sb.append("Promising alternative opportunity in ").append(cand.getDepartment() != null ? cand.getDepartment() : "Engineering").append(".");
                }
                break;
        }

        return sb.toString();
    }

    // -------------------------------------------------------------------------------------------------
    // UTILITIES
    // -------------------------------------------------------------------------------------------------

    private List<String> parseSkills(String rawSkills) {
        if (rawSkills == null || rawSkills.isBlank()) return Collections.emptyList();
        return Arrays.stream(rawSkills.split("[,;\\|]"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }

    private String deriveWorkMode(String location) {
        if (location == null) return "ON_SITE";
        String lower = location.toLowerCase();
        if (lower.contains("remote")) return "REMOTE";
        if (lower.contains("hybrid")) return "HYBRID";
        return "ON_SITE";
    }

    private boolean isApplicationDeadlinePassed(String deadlineStr) {
        if (deadlineStr == null || deadlineStr.isBlank()) return false;
        try {
            LocalDate deadline = LocalDate.parse(deadlineStr.trim(), DateTimeFormatter.ISO_LOCAL_DATE);
            return deadline.isBefore(LocalDate.now());
        } catch (Exception e) {
            return false;
        }
    }

    private Long extractJobIdFromUrl(String url) {
        if (url == null || url.isBlank()) return null;
        try {
            Pattern pattern = Pattern.compile("(?i)(?:id=|/jobs/|/job/)(\\d+)");
            Matcher matcher = pattern.matcher(url);
            if (matcher.find()) {
                return Long.parseLong(matcher.group(1));
            }
        } catch (Exception ignored) {}
        return null;
    }

    private BigDecimal[] parseSalaryMinMax(String salaryRange) {
        if (salaryRange == null || salaryRange.isBlank()) return null;
        try {
            Pattern p = Pattern.compile("(\\d+[,\\d]*)");
            Matcher m = p.matcher(salaryRange.replace("$", "").replace("₹", "").replace("€", ""));
            List<BigDecimal> nums = new ArrayList<>();
            while (m.find()) {
                String clean = m.group(1).replace(",", "");
                nums.add(new BigDecimal(clean));
            }
            if (nums.size() >= 2) {
                return new BigDecimal[]{nums.get(0), nums.get(1)};
            } else if (nums.size() == 1) {
                return new BigDecimal[]{nums.get(0), nums.get(0)};
            }
        } catch (Exception ignored) {}
        return null;
    }

    // -------------------------------------------------------------------------------------------------
    // INNER HELPER DTOs
    // -------------------------------------------------------------------------------------------------

    private record SimilarityEvaluation(int score, String reason, List<String> commonSkills) {}

    private record AlternativeEvaluation(int score, String explanation, List<String> highlights, List<String> matchedSkills) {}

    @Getter
    private static class ScoredSimilarCandidate {
        private final JobPosting job;
        private final int score;
        private final String reason;
        private final List<String> commonSkills;

        public ScoredSimilarCandidate(JobPosting job, int score, String reason, List<String> commonSkills) {
            this.job = job;
            this.score = score;
            this.reason = reason;
            this.commonSkills = commonSkills;
        }
    }

    @Getter
    private static class ScoredAlternativeCandidate {
        private final JobPosting job;
        private final int score;
        private final String explanation;
        private final List<String> highlights;
        private final List<String> matchedSkills;
        private final boolean isSaved;
        private final boolean hasApplied;

        public ScoredAlternativeCandidate(JobPosting job, int score, String explanation,
                                         List<String> highlights, List<String> matchedSkills,
                                         boolean isSaved, boolean hasApplied) {
            this.job = job;
            this.score = score;
            this.explanation = explanation;
            this.highlights = highlights;
            this.matchedSkills = matchedSkills;
            this.isSaved = isSaved;
            this.hasApplied = hasApplied;
        }
    }
}
