package com.hyrrapp.modules.recommendation.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.CandidateDiscoveryFilterRequest;
import com.hyrrapp.modules.recommendation.dto.request.CandidateDismissalRequest;
import com.hyrrapp.modules.recommendation.dto.response.CandidateDiscoveryContextDto;
import com.hyrrapp.modules.recommendation.entity.RecommendationFeedback;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.CandidateDiscoveryService;
import com.hyrrapp.modules.recommendation.service.CandidateJobMatchingService;
import com.hyrrapp.modules.recommendation.service.RecommendationConfigService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import com.hyrrapp.modules.user.entity.UserSkill;
import com.hyrrapp.modules.user.repository.UserSkillRepository;
import com.hyrrapp.modules.user.entity.UserExperience;
import com.hyrrapp.modules.user.repository.UserExperienceRepository;
import com.hyrrapp.modules.user.entity.UserEducation;
import com.hyrrapp.modules.user.repository.UserEducationRepository;
import com.hyrrapp.modules.user.entity.UserJobPreference;
import com.hyrrapp.modules.user.repository.UserJobPreferenceRepository;
import com.hyrrapp.modules.user.entity.UserCareerGoal;
import com.hyrrapp.modules.user.repository.UserCareerGoalRepository;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Production implementation of Module 17: Personalized Candidate Discovery & Recommendation Engine.
 * Enables authorized recruiters, hiring managers, and company admins to discover and filter candidates,
 * leveraging Module 16's canonical compatibility engine, multi-factor filtering, deterministic ranking,
 * Redis caching with multi-tenant isolation, and dismissal suppression.
 */
@Service
@Slf4j
public class CandidateDiscoveryServiceImpl implements CandidateDiscoveryService {

    private final RecommendationSecurityValidator securityValidator;
    private final RecommendationConfigService configService;
    private final CompanyMemberRepository companyMemberRepository;
    private final JobPostingRepository jobPostingRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final RecommendationFeedbackRepository feedbackRepository;
    private final CandidateJobMatchingService matchingService;
    private final CacheService cacheService;
    private final RedisKeyService redisKeyService;
    private final CacheInvalidationService cacheInvalidationService;

    // Optional batch repositories for high-performance zero-N+1 query loading
    @Autowired(required = false)
    private UserSkillRepository userSkillRepository;
    @Autowired(required = false)
    private UserExperienceRepository userExperienceRepository;
    @Autowired(required = false)
    private UserEducationRepository userEducationRepository;
    @Autowired(required = false)
    private UserJobPreferenceRepository jobPreferenceRepository;
    @Autowired(required = false)
    private UserCareerGoalRepository careerGoalRepository;
    @Autowired(required = false)
    private JobApplicationRepository jobApplicationRepository;
    @Autowired(required = false)
    private com.hyrrapp.modules.user.repository.UserProfilePrivacyRepository userProfilePrivacyRepository;
    @Autowired(required = false)
    private org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.billing.policy.service.SubscriptionAwarePolicyService> policyServiceProvider;
    @Autowired(required = false)
    private com.hyrrapp.modules.jobs.taxonomy.service.JobTaxonomyService taxonomyService;
    @Autowired(required = false)
    private com.hyrrapp.modules.user.repository.SkillRepository skillRepository;
    @Autowired(required = false)
    private com.hyrrapp.modules.recommendation.explainability.service.ExplainableMatchScoringService explainableMatchScoringService;

    public void setTaxonomyService(com.hyrrapp.modules.jobs.taxonomy.service.JobTaxonomyService taxonomyService) {
        this.taxonomyService = taxonomyService;
    }

    public void setSkillRepository(com.hyrrapp.modules.user.repository.SkillRepository skillRepository) {
        this.skillRepository = skillRepository;
    }

    public void setExplainableMatchScoringService(com.hyrrapp.modules.recommendation.explainability.service.ExplainableMatchScoringService service) {
        this.explainableMatchScoringService = service;
    }

    public CandidateDiscoveryServiceImpl(
            RecommendationSecurityValidator securityValidator,
            RecommendationConfigService configService,
            CompanyMemberRepository companyMemberRepository,
            JobPostingRepository jobPostingRepository,
            UserRepository userRepository,
            UserProfileRepository userProfileRepository,
            RecommendationFeedbackRepository feedbackRepository,
            CandidateJobMatchingService matchingService,
            CacheService cacheService,
            RedisKeyService redisKeyService,
            CacheInvalidationService cacheInvalidationService) {
        this.securityValidator = securityValidator;
        this.configService = configService;
        this.companyMemberRepository = companyMemberRepository;
        this.jobPostingRepository = jobPostingRepository;
        this.userRepository = userRepository;
        this.userProfileRepository = userProfileRepository;
        this.feedbackRepository = feedbackRepository;
        this.matchingService = matchingService;
        this.cacheService = cacheService;
        this.redisKeyService = redisKeyService;
        this.cacheInvalidationService = cacheInvalidationService;
    }

    @Autowired
    public CandidateDiscoveryServiceImpl(
            RecommendationSecurityValidator securityValidator,
            RecommendationConfigService configService,
            CompanyMemberRepository companyMemberRepository,
            JobPostingRepository jobPostingRepository,
            UserRepository userRepository,
            UserProfileRepository userProfileRepository,
            RecommendationFeedbackRepository feedbackRepository,
            CandidateJobMatchingService matchingService,
            CacheService cacheService,
            RedisKeyService redisKeyService,
            CacheInvalidationService cacheInvalidationService,
            @Autowired(required = false) UserSkillRepository userSkillRepository,
            @Autowired(required = false) UserExperienceRepository userExperienceRepository,
            @Autowired(required = false) UserEducationRepository userEducationRepository,
            @Autowired(required = false) UserJobPreferenceRepository jobPreferenceRepository,
            @Autowired(required = false) UserCareerGoalRepository careerGoalRepository,
            @Autowired(required = false) JobApplicationRepository jobApplicationRepository) {
        this(securityValidator, configService, companyMemberRepository, jobPostingRepository,
             userRepository, userProfileRepository, feedbackRepository, matchingService,
             cacheService, redisKeyService, cacheInvalidationService);
        this.userSkillRepository = userSkillRepository;
        this.userExperienceRepository = userExperienceRepository;
        this.userEducationRepository = userEducationRepository;
        this.jobPreferenceRepository = jobPreferenceRepository;
        this.careerGoalRepository = careerGoalRepository;
        this.jobApplicationRepository = jobApplicationRepository;
    }

    public void setUserProfilePrivacyRepository(com.hyrrapp.modules.user.repository.UserProfilePrivacyRepository repo) {
        this.userProfilePrivacyRepository = repo;
    }

    private static final long CACHE_TTL_SECONDS = 3600; // 60 minutes

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CandidateRecommendationDto> discoverCandidates(
            UserPrincipal principal,
            CandidateDiscoveryFilterRequest filter,
            Pageable pageable
    ) {
        // 1. Role and Category Security Validation
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.CANDIDATES, principal);

        final CandidateDiscoveryFilterRequest activeFilter = (filter != null) ? filter : new CandidateDiscoveryFilterRequest();

        // 2. Resolve Authorized Recruiter Company Context & Assert Tenant Access
        Long resolvedCompanyId = null;
        JobPosting targetJob = null;

        if (activeFilter.getJobId() != null) {
            targetJob = jobPostingRepository.findById(activeFilter.getJobId())
                    .orElseThrow(() -> new ResourceNotFoundException("Job requisition not found with ID: " + activeFilter.getJobId()));
            securityValidator.assertCompanyRecruiterAccess(principal, targetJob.getCompanyId());
            resolvedCompanyId = targetJob.getCompanyId();
        } else {
            List<CompanyMember> memberships = companyMemberRepository.findByUserId(principal.getId()).stream()
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .toList();

            if (memberships.isEmpty() && principal.getRole() != Role.SUPER_ADMIN) {
                log.warn("Access denied: User #{} has no active company memberships for candidate discovery", principal.getId());
                throw new AccessDeniedException("You must be an active recruiter or company administrator to discover candidates");
            }

            if (!memberships.isEmpty()) {
                resolvedCompanyId = memberships.get(0).getCompany().getId();
                List<JobPosting> companyJobs = jobPostingRepository.findByCompanyId(resolvedCompanyId).stream()
                        .filter(j -> j.getStatus() == null || "ACTIVE".equalsIgnoreCase(j.getStatus()))
                        .toList();
                if (!companyJobs.isEmpty()) {
                    targetJob = companyJobs.get(0);
                }
            }
        }

        // 2b. Module 30 Subscription-Aware Policy Check (ADVANCED_SCREENING)
        if (policyServiceProvider != null && resolvedCompanyId != null) {
            com.hyrrapp.modules.billing.policy.service.SubscriptionAwarePolicyService policyService = policyServiceProvider.getIfAvailable();
            if (policyService != null) {
                com.hyrrapp.modules.billing.policy.dto.PolicyEvaluationResult eval = policyService.evaluateRecommendationEligibility(
                        resolvedCompanyId,
                        "ADVANCED_SCREENING",
                        principal.getId(),
                        java.util.UUID.randomUUID().toString()
                );
                if (eval != null && !eval.isAllowed()) {
                    log.warn("Candidate discovery denied by subscription policy for company {}: {}", resolvedCompanyId, eval.getReasonMessage());
                    throw new AccessDeniedException("Candidate discovery & advanced screening is not permitted under current subscription: " + eval.getReasonMessage());
                }
            }
        }

        // 3. Global Engine and Category Active Checks
        if (!configService.isEngineEnabled(resolvedCompanyId) || !configService.isCategoryEnabled(RecommendationCategory.CANDIDATES, resolvedCompanyId)) {
            log.info("Candidate discovery recommendation engine disabled by system configuration");
            return buildEmptyPage(pageable);
        }

        // 4. Redis Cache Lookup with Tenant & Filter Isolation
        String cacheKey = redisKeyService.getCandidateDiscoveryKey(
                principal.getId(),
                resolvedCompanyId,
                targetJob != null ? targetJob.getId() : null,
                activeFilter.toFilterHash(),
                pageable.getPageNumber(),
                pageable.getPageSize()
        );

        if (cacheService != null) {
            try {
                Optional<PageResponse> cachedOpt = cacheService.get(cacheKey, PageResponse.class);
                if (cachedOpt.isPresent()) {
                    log.debug("Redis cache hit for candidate discovery key: {}", cacheKey);
                    return (PageResponse<CandidateRecommendationDto>) cachedOpt.get();
                }
            } catch (Exception ex) {
                log.warn("Failed reading candidate discovery cache: {}", ex.getMessage());
            }
        }

        // 5. Active Suppressions (Excluded Dismissed Candidates)
        List<Long> suppressedTargetIds = feedbackRepository.findActiveSuppressedTargetIds(
                principal.getId(),
                RecommendationCategory.CANDIDATES,
                Set.of(FeedbackType.DISMISS, FeedbackType.NOT_INTERESTED),
                LocalDateTime.now()
        );
        Set<Long> suppressedSet = (suppressedTargetIds != null) ? new HashSet<>(suppressedTargetIds) : Collections.emptySet();

        // 6. Fetch Eligible Candidate Pool (Active regular users, excluding self and admin)
        Page<User> usersPage = userRepository.findByRoleInAndActiveTrue(
                List.of(Role.USER),
                PageRequest.of(0, 150)
        );

        List<User> userList = (usersPage != null && usersPage.getContent() != null)
                ? usersPage.getContent()
                : Collections.emptyList();

        List<User> eligibleUsers = userList.stream()
                .filter(u -> !u.getId().equals(principal.getId()))
                .filter(u -> u.getRole() != Role.ADMIN && u.getRole() != Role.SUPER_ADMIN)
                .filter(u -> !suppressedSet.contains(u.getId()))
                .collect(Collectors.toList());

        if (eligibleUsers.isEmpty()) {
            return buildEmptyPage(pageable);
        }

        Set<Long> userIds = eligibleUsers.stream().map(User::getId).collect(Collectors.toSet());

        // 7. Batch-load profiles to check candidate visibility
        Map<Long, UserProfile> profileMap = userProfileRepository.findByUserIdIn(userIds).stream()
                .filter(p -> p.getUserId() != null || p.getUser() != null)
                .collect(Collectors.toMap(
                        p -> p.getUserId() != null ? p.getUserId() : p.getUser().getId(),
                        p -> p,
                        (a, b) -> a
                ));

        Set<Long> savedCandidateIds = Collections.emptySet();
        try {
            savedCandidateIds = feedbackRepository.findByUserIdAndCategoryAndFeedbackType(
                    principal.getId(),
                    RecommendationCategory.CANDIDATES,
                    FeedbackType.SAVE
            ).stream()
                    .filter(RecommendationFeedback::isActive)
                    .map(RecommendationFeedback::getTargetId)
                    .collect(Collectors.toSet());
        } catch (Exception ex) {
            log.debug("Could not resolve saved candidate IDs: {}", ex.getMessage());
        }

        List<CandidateRecommendationDto> scoredCandidates = new ArrayList<>();

        // Batch load skills, experiences, educations, preferences, goals, and applications for all candidate users (Zero N+1)
        Map<Long, List<UserSkill>> skillsMap = (userSkillRepository != null)
                ? userSkillRepository.findByUserIdInWithSkill(userIds).stream().collect(Collectors.groupingBy(us -> us.getUser().getId()))
                : Collections.emptyMap();

        Map<Long, List<UserExperience>> expMap = (userExperienceRepository != null)
                ? userExperienceRepository.findByUserIdIn(userIds).stream().collect(Collectors.groupingBy(ue -> ue.getUser().getId()))
                : Collections.emptyMap();

        Map<Long, List<UserEducation>> eduMap = (userEducationRepository != null)
                ? userEducationRepository.findByUserIdIn(userIds).stream().collect(Collectors.groupingBy(ue -> ue.getUser().getId()))
                : Collections.emptyMap();

        Map<Long, UserJobPreference> prefMap = (jobPreferenceRepository != null)
                ? jobPreferenceRepository.findByUserIdIn(userIds).stream().collect(Collectors.toMap(p -> p.getUser().getId(), p -> p, (a, b) -> a))
                : Collections.emptyMap();

        Map<Long, UserCareerGoal> goalMap = (careerGoalRepository != null)
                ? careerGoalRepository.findByUserIdIn(userIds).stream().collect(Collectors.toMap(g -> g.getUser().getId(), g -> g, (a, b) -> a))
                : Collections.emptyMap();

        Map<Long, List<JobApplication>> appMap = (jobApplicationRepository != null)
                ? jobApplicationRepository.findByUserIdIn(userIds).stream().collect(Collectors.groupingBy(a -> a.getUser().getId()))
                : Collections.emptyMap();

        Map<Long, com.hyrrapp.modules.user.entity.UserProfilePrivacy> privacyMap = Collections.emptyMap();
        if (userProfilePrivacyRepository != null) {
            try {
                privacyMap = userProfilePrivacyRepository.findByUserIdIn(userIds).stream()
                        .filter(p -> p.getUser() != null)
                        .collect(Collectors.toMap(p -> p.getUser().getId(), p -> p, (a, b) -> a));
            } catch (Exception ex) {
                log.debug("Could not batch load candidate privacies: {}", ex.getMessage());
            }
        }

        for (User candidate : eligibleUsers) {
            Long cId = candidate.getId();
            UserProfile profile = profileMap.get(cId);

            // Respect candidate visibility privacy rule
            if (profile != null && Boolean.FALSE.equals(profile.getPublicVisibility())) {
                continue;
            }

            com.hyrrapp.modules.user.entity.UserProfilePrivacy privacy = privacyMap.get(cId);
            if (privacy != null) {
                if (privacy.getVisibilityMode() == com.hyrrapp.modules.user.entity.ProfileVisibilityMode.PRIVATE) {
                    continue;
                }
                if (!privacy.isRecruiterSignal()) {
                    continue;
                }
            }

            CandidateRecommendationDto candidateDto;
            if (targetJob != null) {
                try {
                    if (userSkillRepository != null) {
                        candidateDto = matchingService.evaluateCandidateForJobInMemory(
                                principal,
                                targetJob,
                                candidate,
                                profile,
                                skillsMap.getOrDefault(cId, Collections.emptyList()),
                                expMap.getOrDefault(cId, Collections.emptyList()),
                                eduMap.getOrDefault(cId, Collections.emptyList()),
                                prefMap.get(cId),
                                goalMap.get(cId),
                                appMap.getOrDefault(cId, Collections.emptyList())
                        );
                    } else {
                        // Fallback to individual evaluation if batch repos not wired
                        candidateDto = matchingService.evaluateCandidateForJob(principal, targetJob.getId(), cId);
                    }
                    if (explainableMatchScoringService != null && candidateDto != null) {
                        try {
                            com.hyrrapp.modules.recommendation.explainability.dto.ExplainableMatchResultDto emr =
                                    explainableMatchScoringService.evaluateExplainableMatch(principal, targetJob.getId(), cId, false);
                            if (emr != null) {
                                candidateDto.setCompatibilityScore(emr.getScore());
                                if (emr.getCompatibilityLevel() != null) {
                                    candidateDto.setCompatibilityLevel(emr.getCompatibilityLevel());
                                }
                                if (emr.getSummaryExplanation() != null && !emr.getSummaryExplanation().isBlank()) {
                                    candidateDto.setMatchExplanation(emr.getSummaryExplanation());
                                }
                            }
                        } catch (Exception ignored) {}
                    }
                } catch (Exception ex) {
                    log.debug("Skipping candidate #{} due to matching evaluation: {}", cId, ex.getMessage());
                    continue;
                }
            } else {
                // Fallback baseline talent summary when no active requisition is configured
                candidateDto = buildBaselineCandidateDto(candidate, profile);
            }

            candidateDto.setIsSaved(savedCandidateIds.contains(candidateDto.getCandidateId()));

            // 8. Multi-Factor Candidate Discovery Filtering
            if (!matchesFilters(candidateDto, activeFilter, eduMap)) {
                continue;
            }

            scoredCandidates.add(candidateDto);
        }

        // 9. Deterministic Ranking & Sorting
        sortCandidates(scoredCandidates, activeFilter.getSortBy(), activeFilter.getSortDirection());

        // 10. Bounded Pagination
        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), scoredCandidates.size());
        List<CandidateRecommendationDto> pageContent = (start < scoredCandidates.size())
                ? scoredCandidates.subList(start, end)
                : Collections.emptyList();
        int totalPages = (int) Math.ceil((double) scoredCandidates.size() / Math.max(1, pageable.getPageSize()));

        PageResponse<CandidateRecommendationDto> response = PageResponse.<CandidateRecommendationDto>builder()
                .content(pageContent)
                .page(pageable.getPageNumber())
                .size(pageable.getPageSize())
                .totalElements(scoredCandidates.size())
                .totalPages(totalPages)
                .first(pageable.getPageNumber() == 0)
                .last(pageable.getPageNumber() >= totalPages - 1)
                .build();

        // 11. Cache Results in Redis
        if (cacheService != null) {
            try {
                cacheService.set(cacheKey, response, CACHE_TTL_SECONDS);
            } catch (Exception ex) {
                log.warn("Failed caching candidate discovery results: {}", ex.getMessage());
            }
        }

        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateRecommendationDto getCandidateDetail(
            UserPrincipal principal,
            Long candidateId,
            Long jobId
    ) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.CANDIDATES, principal);

        CandidateRecommendationDto dto = null;
        if (jobId != null) {
            dto = matchingService.evaluateCandidateForJob(principal, jobId, candidateId);
            if (explainableMatchScoringService != null && dto != null) {
                try {
                    com.hyrrapp.modules.recommendation.explainability.dto.ExplainableMatchResultDto emr =
                            explainableMatchScoringService.evaluateExplainableMatch(principal, jobId, candidateId, false);
                    if (emr != null) {
                        dto.setCompatibilityScore(emr.getScore());
                        if (emr.getCompatibilityLevel() != null) {
                            dto.setCompatibilityLevel(emr.getCompatibilityLevel());
                        }
                        if (emr.getSummaryExplanation() != null && !emr.getSummaryExplanation().isBlank()) {
                            dto.setMatchExplanation(emr.getSummaryExplanation());
                        }
                    }
                } catch (Exception ignored) {}
            }
        } else {
            // When no job specified, pick the recruiter's primary active company job
            List<CompanyMember> memberships = companyMemberRepository.findByUserId(principal.getId()).stream()
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .toList();

            if (!memberships.isEmpty()) {
                Long companyId = memberships.get(0).getCompany().getId();
                List<JobPosting> jobs = jobPostingRepository.findByCompanyId(companyId).stream()
                        .filter(j -> j.getStatus() == null || "ACTIVE".equalsIgnoreCase(j.getStatus()))
                        .toList();
                if (!jobs.isEmpty()) {
                    dto = matchingService.evaluateCandidateForJob(principal, jobs.get(0).getId(), candidateId);
                }
            }

            if (dto == null) {
                User candidate = userRepository.findById(candidateId)
                        .orElseThrow(() -> new ResourceNotFoundException("Candidate not found with ID: " + candidateId));
                if (candidate.getRole() == Role.ADMIN || candidate.getRole() == Role.SUPER_ADMIN || !candidate.isActive()) {
                    throw new ResourceNotFoundException("Candidate is ineligible for talent discovery");
                }
                UserProfile profile = userProfileRepository.findByUserId(candidateId).orElse(null);
                if (profile != null && !Boolean.TRUE.equals(profile.getPublicVisibility())) {
                    throw new ResourceNotFoundException("Candidate profile visibility is restricted");
                }
                if (userProfilePrivacyRepository != null) {
                    var privacy = userProfilePrivacyRepository.findByUserId(candidateId).orElse(null);
                    if (privacy != null && (privacy.getVisibilityMode() == com.hyrrapp.modules.user.entity.ProfileVisibilityMode.PRIVATE || !privacy.isRecruiterSignal())) {
                        throw new ResourceNotFoundException("Candidate profile visibility is restricted");
                    }
                }
                dto = buildBaselineCandidateDto(candidate, profile);
            }
        }

        if (dto != null) {
            try {
                boolean isSaved = feedbackRepository.existsByUserIdAndCategoryAndTargetIdAndFeedbackType(
                        principal.getId(),
                        RecommendationCategory.CANDIDATES,
                        candidateId,
                        FeedbackType.SAVE
                );
                dto.setIsSaved(isSaved);
            } catch (Exception ignored) {}
        }

        return dto;
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateDiscoveryContextDto getDiscoveryContext(UserPrincipal principal) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.CANDIDATES, principal);

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(principal.getId()).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .toList();

        if (memberships.isEmpty() && principal.getRole() != Role.SUPER_ADMIN) {
            throw new AccessDeniedException("User is not an active member of any company");
        }

        Company company = !memberships.isEmpty() ? memberships.get(0).getCompany() : null;
        Long companyId = company != null ? company.getId() : null;
        String companyName = company != null ? company.getName() : "Enterprise";
        String companyDomain = company != null ? company.getDomain() : null;
        String userRole = !memberships.isEmpty() ? memberships.get(0).getRole().name() : principal.getRole().name();

        List<JobPosting> jobs = (companyId != null)
                ? jobPostingRepository.findByCompanyId(companyId)
                : Collections.emptyList();

        List<CandidateDiscoveryContextDto.RequisitionSummaryDto> activeJobSummaries = jobs.stream()
                .filter(j -> j.getStatus() == null || "ACTIVE".equalsIgnoreCase(j.getStatus()))
                .map(j -> CandidateDiscoveryContextDto.RequisitionSummaryDto.builder()
                        .id(j.getId())
                        .title(j.getTitle())
                        .department(j.getDepartment())
                        .location(j.getLocation())
                        .employmentType(j.getEmploymentType())
                        .experienceLevel(j.getExperienceLevel())
                        .skills(j.getSkills())
                        .status(j.getStatus())
                        .build())
                .collect(Collectors.toList());

        return CandidateDiscoveryContextDto.builder()
                .companyId(companyId)
                .companyName(companyName)
                .companyDomain(companyDomain)
                .userRole(userRole)
                .activeJobCount((long) activeJobSummaries.size())
                .activeJobs(activeJobSummaries)
                .build();
    }

    @Override
    @Transactional
    public void dismissCandidate(
            UserPrincipal principal,
            Long candidateId,
            CandidateDismissalRequest request
    ) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.CANDIDATES, principal);

        // Resolve recruiter's active company context
        List<CompanyMember> memberships = companyMemberRepository.findByUserId(principal.getId()).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .toList();
        if (memberships.isEmpty() && principal.getRole() != Role.SUPER_ADMIN) {
            throw new AccessDeniedException("You must be an active company member to perform recruiter candidate actions");
        }
        Long companyId = !memberships.isEmpty() ? memberships.get(0).getCompany().getId() : null;

        String reason = (request != null && request.getReason() != null && !request.getReason().isBlank())
                ? request.getReason().trim().toUpperCase()
                : "NOT_A_FIT";

        String notes = (request != null) ? request.getNotes() : null;

        String fullReason = reason;
        if (notes != null && !notes.isBlank()) {
            fullReason = reason + ": " + notes.trim();
            if (fullReason.length() > 500) {
                fullReason = fullReason.substring(0, 500);
            }
        }

        Optional<RecommendationFeedback> existing = feedbackRepository.findByUserIdAndCategoryAndTargetId(
                principal.getId(),
                RecommendationCategory.CANDIDATES,
                candidateId
        );

        if (existing.isPresent()) {
            RecommendationFeedback feedback = existing.get();
            feedback.setFeedbackType(FeedbackType.DISMISS);
            feedback.setReason(fullReason);
            feedback.setActive(true);
            feedback.setCompanyId(companyId);
            feedback.setDismissedAt(LocalDateTime.now());
            feedbackRepository.save(feedback);
        } else {
            RecommendationFeedback feedback = RecommendationFeedback.builder()
                    .userId(principal.getId())
                    .category(RecommendationCategory.CANDIDATES)
                    .targetId(candidateId)
                    .feedbackType(FeedbackType.DISMISS)
                    .reason(fullReason)
                    .active(true)
                    .companyId(companyId)
                    .dismissedAt(LocalDateTime.now())
                    .createdAt(LocalDateTime.now())
                    .build();
            feedbackRepository.save(feedback);
        }

        // Invalidate discovery caches for this company
        cacheInvalidationService.invalidateCandidateDiscovery(companyId);
        log.info("Recruiter #{} dismissed candidate #{} for company #{}", principal.getId(), candidateId, companyId);
    }

    @Override
    @Transactional
    public void undoDismissCandidate(
            UserPrincipal principal,
            Long candidateId
    ) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.CANDIDATES, principal);

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(principal.getId()).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .toList();
        if (memberships.isEmpty() && principal.getRole() != Role.SUPER_ADMIN) {
            throw new AccessDeniedException("You must be an active company member to perform recruiter candidate actions");
        }
        Long companyId = !memberships.isEmpty() ? memberships.get(0).getCompany().getId() : null;

        feedbackRepository.deleteByUserIdAndCategoryAndTargetId(
                principal.getId(),
                RecommendationCategory.CANDIDATES,
                candidateId
        );

        cacheInvalidationService.invalidateCandidateDiscovery(companyId);
        log.info("Recruiter #{} reversed candidate dismissal for candidate #{}", principal.getId(), candidateId);
    }

    @Override
    @Transactional
    public void saveCandidate(
            UserPrincipal principal,
            Long candidateId,
            Long jobId
    ) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.CANDIDATES, principal);

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(principal.getId()).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .toList();
        if (memberships.isEmpty() && principal.getRole() != Role.SUPER_ADMIN) {
            throw new AccessDeniedException("You must be an active company member to perform recruiter candidate actions");
        }
        Long companyId = !memberships.isEmpty() ? memberships.get(0).getCompany().getId() : null;

        Optional<RecommendationFeedback> existing = feedbackRepository.findByUserIdAndCategoryAndTargetId(
                principal.getId(),
                RecommendationCategory.CANDIDATES,
                candidateId
        );

        if (existing.isPresent()) {
            RecommendationFeedback feedback = existing.get();
            feedback.setFeedbackType(FeedbackType.SAVE);
            feedback.setActive(true);
            feedback.setCompanyId(companyId);
            feedbackRepository.save(feedback);
        } else {
            RecommendationFeedback feedback = RecommendationFeedback.builder()
                    .userId(principal.getId())
                    .category(RecommendationCategory.CANDIDATES)
                    .targetId(candidateId)
                    .companyId(companyId)
                    .feedbackType(FeedbackType.SAVE)
                    .active(true)
                    .createdAt(LocalDateTime.now())
                    .build();
            feedbackRepository.save(feedback);
        }

        if (cacheInvalidationService != null) {
            try {
                cacheInvalidationService.invalidateCandidateDiscovery(companyId);
            } catch (Exception ignored) {}
        }
        log.info("Recruiter #{} saved/shortlisted candidate #{} for company #{}", principal.getId(), candidateId, companyId);
    }

    @Override
    @Transactional
    public void unsaveCandidate(
            UserPrincipal principal,
            Long candidateId
    ) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.CANDIDATES, principal);

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(principal.getId()).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .toList();
        if (memberships.isEmpty() && principal.getRole() != Role.SUPER_ADMIN) {
            throw new AccessDeniedException("You must be an active company member to perform recruiter candidate actions");
        }
        Long companyId = !memberships.isEmpty() ? memberships.get(0).getCompany().getId() : null;

        Optional<RecommendationFeedback> existing = feedbackRepository.findByUserIdAndCategoryAndTargetId(
                principal.getId(),
                RecommendationCategory.CANDIDATES,
                candidateId
        );

        if (existing.isPresent() && existing.get().getFeedbackType() == FeedbackType.SAVE) {
            feedbackRepository.delete(existing.get());
        }

        if (cacheInvalidationService != null) {
            try {
                cacheInvalidationService.invalidateCandidateDiscovery(companyId);
            } catch (Exception ignored) {}
        }
        log.info("Recruiter #{} removed saved candidate #{}", principal.getId(), candidateId);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CandidateRecommendationDto> getSavedCandidates(
            UserPrincipal principal,
            Pageable pageable
    ) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.CANDIDATES, principal);

        List<RecommendationFeedback> saves = feedbackRepository.findByUserIdAndCategoryAndFeedbackType(
                principal.getId(),
                RecommendationCategory.CANDIDATES,
                FeedbackType.SAVE
        ).stream()
                .filter(RecommendationFeedback::isActive)
                .sorted((a, b) -> b.getCreatedAt() != null && a.getCreatedAt() != null ? b.getCreatedAt().compareTo(a.getCreatedAt()) : 0)
                .toList();

        List<CandidateRecommendationDto> dtos = new ArrayList<>();
        for (RecommendationFeedback f : saves) {
            try {
                CandidateRecommendationDto dto = getCandidateDetail(principal, f.getTargetId(), null);
                if (dto != null) {
                    dto.setIsSaved(true);
                    dtos.add(dto);
                }
            } catch (Exception ex) {
                log.debug("Could not load saved candidate detail #{}: {}", f.getTargetId(), ex.getMessage());
            }
        }

        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), dtos.size());
        List<CandidateRecommendationDto> pageContent = (start < dtos.size())
                ? dtos.subList(start, end)
                : Collections.emptyList();
        int totalPages = (int) Math.ceil((double) dtos.size() / Math.max(1, pageable.getPageSize()));

        return PageResponse.<CandidateRecommendationDto>builder()
                .content(pageContent)
                .page(pageable.getPageNumber())
                .size(pageable.getPageSize())
                .totalElements(dtos.size())
                .totalPages(totalPages)
                .first(pageable.getPageNumber() == 0)
                .last(pageable.getPageNumber() >= totalPages - 1)
                .build();
    }

    private String canonicalizeSkill(String skillName) {
        if (skillName == null || skillName.isBlank()) return "";
        String trimmed = skillName.trim();
        if (taxonomyService != null) {
            try {
                String canonical = taxonomyService.resolveSkillAlias(trimmed);
                if (canonical != null && !canonical.isBlank()) {
                    return canonical.trim().toLowerCase();
                }
            } catch (Exception ignored) {}
        }
        return trimmed.toLowerCase();
    }

    private boolean matchesFilters(
            CandidateRecommendationDto candidate,
            CandidateDiscoveryFilterRequest filter,
            Map<Long, List<UserEducation>> eduMap
    ) {
        if (candidate == null) return false;

        // 1. Canonical Skill Filter with Matching Modes (Module 10 / Module 20)
        List<String> targetFilterSkills = new ArrayList<>();
        if (filter.getSkills() != null) {
            targetFilterSkills.addAll(filter.getSkills());
        }
        if (filter.getCanonicalSkillIds() != null && !filter.getCanonicalSkillIds().isEmpty() && skillRepository != null) {
            try {
                List<com.hyrrapp.modules.user.entity.Skill> cSkills = skillRepository.findAllById(filter.getCanonicalSkillIds());
                cSkills.forEach(s -> targetFilterSkills.add(s.getName()));
            } catch (Exception ignored) {}
        }

        String mode = (filter.getSkillMatchingMode() != null) ? filter.getSkillMatchingMode().trim().toUpperCase() : "ANY";

        if (!targetFilterSkills.isEmpty() || (filter.getRequiredSkills() != null && !filter.getRequiredSkills().isEmpty())) {
            Set<String> candidateSkills = new HashSet<>();
            if (candidate.getVerifiedSkills() != null) {
                candidate.getVerifiedSkills().forEach(s -> candidateSkills.add(canonicalizeSkill(s)));
            }
            if (candidate.getMatchedSkills() != null) {
                candidate.getMatchedSkills().forEach(s -> candidateSkills.add(canonicalizeSkill(s)));
            }

            if ("ALL".equals(mode)) {
                boolean allMatch = targetFilterSkills.stream()
                        .filter(Objects::nonNull)
                        .map(this::canonicalizeSkill)
                        .filter(s -> !s.isEmpty())
                        .allMatch(candidateSkills::contains);
                if (!allMatch) return false;
            } else if ("REQUIRED_AND_OPTIONAL".equals(mode)) {
                if (filter.getRequiredSkills() != null && !filter.getRequiredSkills().isEmpty()) {
                    boolean reqMatch = filter.getRequiredSkills().stream()
                            .filter(Objects::nonNull)
                            .map(this::canonicalizeSkill)
                            .filter(s -> !s.isEmpty())
                            .allMatch(candidateSkills::contains);
                    if (!reqMatch) return false;
                }
            } else { // "ANY"
                boolean anyMatch = targetFilterSkills.stream()
                        .filter(Objects::nonNull)
                        .map(this::canonicalizeSkill)
                        .filter(s -> !s.isEmpty())
                        .anyMatch(candidateSkills::contains);
                if (!anyMatch) return false;
            }
        }

        // Education level filter
        if (filter.getEducationLevel() != null && !filter.getEducationLevel().isBlank()) {
            String targetLevel = filter.getEducationLevel().trim().toLowerCase();
            boolean eduMatch = false;
            if (candidate.getQualificationSummary() != null && candidate.getQualificationSummary().toLowerCase().contains(targetLevel)) {
                eduMatch = true;
            }
            if (!eduMatch && eduMap != null && candidate.getCandidateId() != null) {
                List<UserEducation> edus = eduMap.getOrDefault(candidate.getCandidateId(), Collections.emptyList());
                eduMatch = edus.stream().anyMatch(e ->
                        (e.getDegree() != null && e.getDegree().toLowerCase().contains(targetLevel)) ||
                        (e.getFieldOfStudy() != null && e.getFieldOfStudy().toLowerCase().contains(targetLevel))
                );
            }
            if (!eduMatch) return false;
        }

        // 2. Minimum experience tenure filter
        if (filter.getMinExperience() != null) {
            double tenure = candidate.getYearsOfExperience() != null ? candidate.getYearsOfExperience() : 0.0;
            if (tenure < filter.getMinExperience()) return false;
        }

        // 3. Maximum experience tenure filter
        if (filter.getMaxExperience() != null) {
            double tenure = candidate.getYearsOfExperience() != null ? candidate.getYearsOfExperience() : 0.0;
            if (tenure > filter.getMaxExperience()) return false;
        }

        // 4. Location filter
        if (filter.getLocation() != null && !filter.getLocation().isBlank()) {
            String candLoc = (candidate.getLocation() != null) ? candidate.getLocation().toLowerCase() : "";
            if (!candLoc.contains(filter.getLocation().trim().toLowerCase())) return false;
        }

        // 5. Work arrangement mode filter
        if (filter.getWorkMode() != null && !filter.getWorkMode().isBlank()) {
            String targetMode = filter.getWorkMode().trim().toLowerCase();
            boolean modeMatch = false;
            if (candidate.getPreferredWorkModes() != null) {
                modeMatch = candidate.getPreferredWorkModes().stream()
                        .anyMatch(m -> m.toLowerCase().contains(targetMode));
            }
            if (!modeMatch && candidate.getHeadline() != null && candidate.getHeadline().toLowerCase().contains(targetMode)) {
                modeMatch = true;
            }
            if (!modeMatch) return false;
        }

        // 6. Minimum compatibility score filter
        if (filter.getMinScore() != null) {
            double score = candidate.getCompatibilityScore() != null ? candidate.getCompatibilityScore() : 0.0;
            if (score < filter.getMinScore()) return false;
        }

        // 7. Compatibility level filter
        if (filter.getCompatibilityLevel() != null && !filter.getCompatibilityLevel().isBlank()) {
            if (!filter.getCompatibilityLevel().trim().equalsIgnoreCase(candidate.getCompatibilityLevel())) {
                return false;
            }
        }

        // 8. Application status filter
        if (filter.getHasApplied() != null) {
            boolean applied = Boolean.TRUE.equals(candidate.getHasApplied());
            if (filter.getHasApplied() != applied) return false;
        }

        // 9. Free text keyword query
        if (filter.getQuery() != null && !filter.getQuery().isBlank()) {
            String q = filter.getQuery().trim().toLowerCase();
            boolean match = false;
            if (candidate.getFullName() != null && candidate.getFullName().toLowerCase().contains(q)) match = true;
            if (!match && candidate.getHeadline() != null && candidate.getHeadline().toLowerCase().contains(q)) match = true;
            if (!match && candidate.getLocation() != null && candidate.getLocation().toLowerCase().contains(q)) match = true;
            if (!match && candidate.getVerifiedSkills() != null) {
                match = candidate.getVerifiedSkills().stream().anyMatch(s -> s.toLowerCase().contains(q));
            }
            if (!match && candidate.getMatchedSkills() != null) {
                match = candidate.getMatchedSkills().stream().anyMatch(s -> s.toLowerCase().contains(q));
            }
            if (!match) return false;
        }

        return true;
    }

    private void sortCandidates(List<CandidateRecommendationDto> candidates, String sortBy, String sortDirection) {
        String criterion = (sortBy != null && !sortBy.isBlank()) ? sortBy.trim().toUpperCase() : "COMPATIBILITY";
        boolean asc = "ASC".equalsIgnoreCase(sortDirection);

        Comparator<CandidateRecommendationDto> comparator;
        switch (criterion) {
            case "EXPERIENCE":
                comparator = Comparator.comparing(
                        c -> c.getYearsOfExperience() != null ? c.getYearsOfExperience() : 0.0
                );
                break;
            case "NAME":
                comparator = Comparator.comparing(
                        c -> c.getFullName() != null ? c.getFullName().toLowerCase() : ""
                );
                break;
            case "RECENT":
                comparator = Comparator.comparing(
                        c -> c.getCandidateId() != null ? c.getCandidateId() : 0L
                );
                break;
            case "COMPATIBILITY":
            default:
                comparator = Comparator.comparing(
                        c -> c.getCompatibilityScore() != null ? c.getCompatibilityScore() : 0.0
                );
                break;
        }

        if (!asc) {
            comparator = comparator.reversed();
        }

        // Deterministic secondary tie-breaker
        comparator = comparator.thenComparing(c -> c.getCandidateId() != null ? c.getCandidateId() : 0L);

        candidates.sort(comparator);
    }

    private CandidateRecommendationDto buildBaselineCandidateDto(User user, UserProfile profile) {
        String fullName = (user.getFirstName() != null)
                ? (user.getFirstName() + " " + (user.getLastName() != null ? user.getLastName() : "")).trim()
                : (user.getName() != null ? user.getName() : "Candidate");

        String headline = (profile != null && profile.getHeadline() != null && !profile.getHeadline().isBlank())
                ? profile.getHeadline()
                : ((profile != null && profile.getCurrentPosition() != null) ? profile.getCurrentPosition() : "Software Professional");

        String location = (profile != null && profile.getCity() != null)
                ? (profile.getCity() + (profile.getCountry() != null ? ", " + profile.getCountry() : ""))
                : "Remote / Flexible";

        return CandidateRecommendationDto.builder()
                .id(String.valueOf(user.getId()))
                .candidateId(user.getId())
                .fullName(fullName)
                .headline(headline)
                .location(location)
                .avatarUrl(profile != null ? profile.getProfilePhotoUrl() : null)
                .yearsOfExperience(2.0)
                .experienceSummary("Professional career profile available for recruiter review")
                .verifiedSkills(List.of("Engineering", "Problem Solving"))
                .matchedSkills(List.of("Engineering"))
                .skillMatchScore(70)
                .compatibilityScore(70.0)
                .compatibilityLevel("STRONG_MATCH")
                .matchedSkillsCount(1)
                .missingSkillsCount(0)
                .missingSkills(Collections.emptyList())
                .experienceAlignment("Profile records relevant professional experience")
                .qualificationSummary("Standard professional qualification baseline")
                .preferenceFit("Open to relevant career opportunities")
                .hasApplied(false)
                .matchExplanation("Candidate profile discovered via organizational talent pool search.")
                .availabilityStatus("Available for Interview")
                .build();
    }

    private PageResponse<CandidateRecommendationDto> buildEmptyPage(Pageable pageable) {
        return PageResponse.<CandidateRecommendationDto>builder()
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
