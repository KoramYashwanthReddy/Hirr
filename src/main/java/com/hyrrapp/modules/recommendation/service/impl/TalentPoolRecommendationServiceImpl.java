package com.hyrrapp.modules.recommendation.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.SimilarCandidateDto;
import com.hyrrapp.modules.recommendation.dto.TalentPoolCandidateDto;
import com.hyrrapp.modules.recommendation.dto.TalentPoolSummaryDto;
import com.hyrrapp.modules.recommendation.dto.request.TalentPoolFilterRequest;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.CandidateJobMatchingService;
import com.hyrrapp.modules.recommendation.service.RecommendationConfigService;
import com.hyrrapp.modules.recommendation.service.SimilarCandidateService;
import com.hyrrapp.modules.recommendation.service.TalentPoolRecommendationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import lombok.RequiredArgsConstructor;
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
 * Production implementation of Module 18: Talent Pool Recommendation & Discovery.
 * Powers dynamic talent pool cohorts for recruiters across:
 * 1. Technical Archetype Pools (Java Backend, Frontend Modern, Cloud/DevOps, Full Stack, Data Engineering, Recent Applicants)
 * 2. Job-Anchored Talent Pools (delegating to Module 16 compatibility calculation)
 * 3. Reference-Candidate-Anchored Talent Pools (delegating to Module 18 candidate similarity)
 * 4. Custom Recruiter-Defined Talent Pools (multi-criteria matching)
 *
 * Enforces strict candidate eligibility, public visibility, tenant boundaries, and distinct score types.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TalentPoolRecommendationServiceImpl implements TalentPoolRecommendationService {

    private final RecommendationSecurityValidator securityValidator;
    private final RecommendationConfigService configService;
    private final CompanyMemberRepository companyMemberRepository;
    private final JobPostingRepository jobPostingRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserSkillRepository userSkillRepository;
    private final UserExperienceRepository userExperienceRepository;
    private final UserJobPreferenceRepository jobPreferenceRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final RecommendationFeedbackRepository feedbackRepository;
    private final CandidateJobMatchingService matchingService;
    private final SimilarCandidateService similarCandidateService;
    private final CacheService cacheService;
    private final RedisKeyService redisKeyService;
    private final CacheInvalidationService cacheInvalidationService;

    private static final long CACHE_TTL_SECONDS = 3600; // 60 minutes

    // Predefined dynamic archetype definitions grounded in canonical industry tracks
    private static final List<TalentPoolSummaryDto> ARCHETYPE_DEFINITIONS = List.of(
            TalentPoolSummaryDto.builder()
                    .poolId("java-backend")
                    .poolName("Java & Spring Enterprise Engineers")
                    .category("Backend Engineering")
                    .description("Specialists in Java, Spring Boot, Microservices, and scalable enterprise architecture.")
                    .primarySkills(List.of("Java", "Spring Boot", "Microservices", "PostgreSQL", "Docker"))
                    .icon("server")
                    .build(),
            TalentPoolSummaryDto.builder()
                    .poolId("frontend-modern")
                    .poolName("Modern Web & UI Engineers")
                    .category("Frontend Engineering")
                    .description("Engineers focused on high-performance web applications using React, TypeScript, and modern styling.")
                    .primarySkills(List.of("React", "TypeScript", "JavaScript", "Next.js", "CSS3"))
                    .icon("layout")
                    .build(),
            TalentPoolSummaryDto.builder()
                    .poolId("cloud-devops")
                    .poolName("Cloud Infrastructure & DevOps")
                    .category("Infrastructure & SRE")
                    .description("Platform professionals skilled in AWS, container orchestration, CI/CD, and Infrastructure as Code.")
                    .primarySkills(List.of("AWS", "Docker", "Kubernetes", "CI/CD", "Terraform"))
                    .icon("cloud")
                    .build(),
            TalentPoolSummaryDto.builder()
                    .poolId("fullstack")
                    .poolName("Full Stack Product Engineers")
                    .category("Full Stack")
                    .description("Versatile developers bridging frontend client experiences with backend enterprise APIs.")
                    .primarySkills(List.of("Java", "React", "TypeScript", "Spring Boot", "SQL"))
                    .icon("layers")
                    .build(),
            TalentPoolSummaryDto.builder()
                    .poolId("data-engineering")
                    .poolName("Data Platforms & Analytics")
                    .category("Data & AI")
                    .description("Engineers building data pipelines, streaming architectures, and analytics infrastructure.")
                    .primarySkills(List.of("Python", "SQL", "Kafka", "PostgreSQL", "AWS"))
                    .icon("database")
                    .build(),
            TalentPoolSummaryDto.builder()
                    .poolId("recent-applicants")
                    .poolName("Active Company In-Pipeline Talent")
                    .category("Application Pipeline")
                    .description("Engaged candidates who have submitted active applications to company requisitions.")
                    .primarySkills(List.of())
                    .icon("users")
                    .build()
    );

    @Override
    @Transactional(readOnly = true)
    public List<TalentPoolSummaryDto> getTalentPools(UserPrincipal principal) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.CANDIDATES, principal);

        if (!configService.isEngineEnabled(null) || !configService.isCategoryEnabled(RecommendationCategory.CANDIDATES, null)) {
            log.info("Talent pool recommendations disabled by system configuration");
            return Collections.emptyList();
        }

        Company company = resolveRecruiterCompany(principal, null);
        Long companyId = company != null ? company.getId() : null;

        // Redis cache lookup
        String cacheKey = redisKeyService.getTalentPoolArchetypesKey(companyId);
        if (cacheService != null) {
            Optional<List<TalentPoolSummaryDto>> cached = cacheService.get(cacheKey, (Class<List<TalentPoolSummaryDto>>) (Class<?>) List.class);
            if (cached != null && cached.isPresent()) {
                return cached.get();
            }
        }

        // Batch load eligible candidates
        List<User> eligibleCandidates = getEligibleCandidates(null);
        Set<Long> candidateIds = eligibleCandidates.stream().map(User::getId).collect(Collectors.toSet());
        Map<Long, List<UserSkill>> skillsByUser = batchLoadSkills(candidateIds);
        Map<Long, List<UserExperience>> expByUser = batchLoadExperiences(candidateIds);
        Set<Long> applicantUserIds = (company != null) ? getCompanyApplicantUserIds(company) : Collections.emptySet();

        List<TalentPoolSummaryDto> summaries = new ArrayList<>();

        for (TalentPoolSummaryDto archetype : ARCHETYPE_DEFINITIONS) {
            long count = 0;
            double totalExp = 0.0;
            long expCount = 0;
            long activeAppCount = 0;

            if ("recent-applicants".equalsIgnoreCase(archetype.getPoolId())) {
                for (User cand : eligibleCandidates) {
                    if (applicantUserIds.contains(cand.getId())) {
                        count++;
                        activeAppCount++;
                        double yrs = calculateExperienceYears(expByUser.getOrDefault(cand.getId(), Collections.emptyList()));
                        totalExp += yrs;
                        expCount++;
                    }
                }
            } else {
                Set<String> archetypeSkillSet = archetype.getPrimarySkills().stream()
                        .map(String::toLowerCase)
                        .collect(Collectors.toSet());

                for (User cand : eligibleCandidates) {
                    List<UserSkill> candSkills = skillsByUser.getOrDefault(cand.getId(), Collections.emptyList());
                    long matchedSkillCount = candSkills.stream()
                            .filter(s -> s.getSkill() != null && archetypeSkillSet.contains(s.getSkill().getName().toLowerCase()))
                            .count();

                    if (matchedSkillCount >= 1) {
                        count++;
                        double yrs = calculateExperienceYears(expByUser.getOrDefault(cand.getId(), Collections.emptyList()));
                        totalExp += yrs;
                        expCount++;
                        if (applicantUserIds.contains(cand.getId())) {
                            activeAppCount++;
                        }
                    }
                }
            }

            double avgExp = expCount > 0 ? Math.round((totalExp / expCount) * 10.0) / 10.0 : 0.0;

            summaries.add(TalentPoolSummaryDto.builder()
                    .poolId(archetype.getPoolId())
                    .poolName(archetype.getPoolName())
                    .category(archetype.getCategory())
                    .description(archetype.getDescription())
                    .primarySkills(archetype.getPrimarySkills())
                    .candidateCount(count)
                    .avgExperienceYears(avgExp)
                    .activeApplicantsCount(activeAppCount)
                    .icon(archetype.getIcon())
                    .build());
        }

        if (cacheService != null) {
            try {
                cacheService.set(cacheKey, summaries, CACHE_TTL_SECONDS);
            } catch (Exception ex) {
                log.warn("Failed caching talent pool archetypes: {}", ex.getMessage());
            }
        }
        return summaries;
    }

    @Override
    @Transactional(readOnly = true)
    public TalentPoolSummaryDto getTalentPoolDetail(UserPrincipal principal, String poolId) {
        List<TalentPoolSummaryDto> pools = getTalentPools(principal);
        return pools.stream()
                .filter(p -> p.getPoolId().equalsIgnoreCase(poolId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Talent pool not found with ID: " + poolId));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<TalentPoolCandidateDto> discoverTalentPoolCandidates(
            UserPrincipal principal,
            TalentPoolFilterRequest filter,
            Pageable pageable
    ) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.CANDIDATES, principal);

        final TalentPoolFilterRequest activeFilter = (filter != null) ? filter : new TalentPoolFilterRequest();

        if (!configService.isEngineEnabled(null) || !configService.isCategoryEnabled(RecommendationCategory.CANDIDATES, null)) {
            log.info("Talent pool discovery disabled by system configuration");
            return buildEmptyPage(pageable);
        }

        Company company = resolveRecruiterCompany(principal, activeFilter.getJobId());
        Long companyId = company != null ? company.getId() : null;

        // Redis cache lookup
        String cacheKey = redisKeyService.getTalentPoolCandidatesKey(
                principal.getId(),
                companyId,
                activeFilter.getPoolId(),
                pageable.getPageNumber(),
                pageable.getPageSize(),
                activeFilter.toFilterHash()
        );

        if (cacheService != null) {
            Optional<PageResponse<TalentPoolCandidateDto>> cached = cacheService.get(cacheKey, (Class<PageResponse<TalentPoolCandidateDto>>) (Class<?>) PageResponse.class);
            if (cached != null && cached.isPresent()) {
                return cached.get();
            }
        }

        // Branching Mode: Job Requisition Talent Pool
        if (activeFilter.getJobId() != null) {
            PageResponse<TalentPoolCandidateDto> jobPool = discoverJobRequisitionPoolCandidates(principal, company, activeFilter, pageable);
            if (cacheService != null) cacheService.set(cacheKey, jobPool, CACHE_TTL_SECONDS);
            return jobPool;
        }

        // Branching Mode: Reference Candidate Anchored Pool
        if (activeFilter.getReferenceCandidateId() != null) {
            PageResponse<TalentPoolCandidateDto> refPool = discoverReferenceCandidatePoolCandidates(principal, company, activeFilter, pageable);
            if (cacheService != null) cacheService.set(cacheKey, refPool, CACHE_TTL_SECONDS);
            return refPool;
        }

        // Standard Archetype or Custom Criteria Talent Pool
        PageResponse<TalentPoolCandidateDto> archetypePool = discoverArchetypeOrCriteriaPoolCandidates(principal, company, activeFilter, pageable);
        if (cacheService != null) cacheService.set(cacheKey, archetypePool, CACHE_TTL_SECONDS);
        return archetypePool;
    }

    private PageResponse<TalentPoolCandidateDto> discoverJobRequisitionPoolCandidates(
            UserPrincipal principal,
            Company company,
            TalentPoolFilterRequest filter,
            Pageable pageable
    ) {
        JobPosting job = jobPostingRepository.findById(filter.getJobId())
                .orElseThrow(() -> new ResourceNotFoundException("Job requisition not found with ID: " + filter.getJobId()));
        securityValidator.assertCompanyRecruiterAccess(principal, job.getCompanyId());

        List<String> requiredSkillNames = new ArrayList<>();
        if (job.getSkills() != null && !job.getSkills().isBlank()) {
            requiredSkillNames = Arrays.stream(job.getSkills().split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toList();
        }

        List<User> eligibleCandidates = getEligibleCandidates(null);
        Set<Long> dismissedCandidateIds = getDismissedCandidateIds(principal);
        eligibleCandidates = eligibleCandidates.stream()
                .filter(c -> !dismissedCandidateIds.contains(c.getId()))
                .toList();

        Set<Long> candidateIds = eligibleCandidates.stream().map(User::getId).collect(Collectors.toSet());
        Map<Long, UserProfile> profileMap = batchLoadProfiles(candidateIds);
        Map<Long, List<UserSkill>> skillsMap = batchLoadSkills(candidateIds);
        Map<Long, List<UserExperience>> expMap = batchLoadExperiences(candidateIds);
        Map<Long, UserJobPreference> prefMap = batchLoadPreferences(candidateIds);
        Set<Long> appliedCandidateIds = (company != null) ? getCompanyApplicantUserIds(company) : Collections.emptySet();

        List<TalentPoolCandidateDto> scoredCandidates = new ArrayList<>();

        for (User candidate : eligibleCandidates) {
            UserProfile profile = profileMap.get(candidate.getId());
            List<UserSkill> candSkills = skillsMap.getOrDefault(candidate.getId(), Collections.emptyList());
            List<UserExperience> experiences = expMap.getOrDefault(candidate.getId(), Collections.emptyList());
            UserJobPreference pref = prefMap.get(candidate.getId());
            boolean hasApplied = appliedCandidateIds.contains(candidate.getId());

            // Delegate to Module 16 matching engine for candidate-job compatibility
            CandidateRecommendationDto compatibilityDto;
            try {
                compatibilityDto = matchingService.evaluateCandidateForJob(principal, job.getId(), candidate.getId());
            } catch (Exception e) {
                log.debug("Falling back on direct job skill matching for candidate #{}: {}", candidate.getId(), e.getMessage());
                compatibilityDto = null;
            }

            double relevanceScore;
            String explanation;
            List<String> matchedSkills = new ArrayList<>();
            List<String> missingSkills = new ArrayList<>();

            if (compatibilityDto != null && compatibilityDto.getCompatibilityScore() != null) {
                relevanceScore = compatibilityDto.getCompatibilityScore();
                explanation = "Matched based on requisition requirements for '" + job.getTitle() + "'. " +
                        (compatibilityDto.getMatchExplanation() != null ? compatibilityDto.getMatchExplanation() : "");
                if (compatibilityDto.getMatchedSkills() != null) {
                    matchedSkills.addAll(compatibilityDto.getMatchedSkills());
                }
                if (compatibilityDto.getMissingSkills() != null) {
                    missingSkills.addAll(compatibilityDto.getMissingSkills());
                }
            } else {
                Set<String> candSkillNames = candSkills.stream()
                        .map(s -> s.getSkill() != null ? s.getSkill().getName().toLowerCase() : "")
                        .collect(Collectors.toSet());
                for (String rSkill : requiredSkillNames) {
                    if (candSkillNames.contains(rSkill.toLowerCase())) {
                        matchedSkills.add(rSkill);
                    } else {
                        missingSkills.add(rSkill);
                    }
                }
                double ratio = requiredSkillNames.isEmpty() ? 0.5 : (double) matchedSkills.size() / requiredSkillNames.size();
                relevanceScore = Math.round(ratio * 100.0 * 10.0) / 10.0;
                explanation = "Shares " + matchedSkills.size() + " of " + requiredSkillNames.size() + " required skills for '" + job.getTitle() + "'.";
            }

            if (filter.getMinScore() != null && relevanceScore < filter.getMinScore()) {
                continue;
            }

            double expYears = calculateExperienceYears(experiences);
            if (!matchesFilterCriteria(candidate, profile, candSkills, experiences, pref, hasApplied, filter, expYears)) {
                continue;
            }

            String relevanceLevel = relevanceScore >= 75.0 ? "HIGH_RELEVANCE" : (relevanceScore >= 50.0 ? "MODERATE_RELEVANCE" : "EMERGING_FIT");
            String candidateName = (candidate.getFirstName() != null)
                    ? (candidate.getFirstName() + " " + (candidate.getLastName() != null ? candidate.getLastName() : "")).trim()
                    : (candidate.getName() != null ? candidate.getName() : "Candidate");

            String location = (profile != null && profile.getCity() != null)
                    ? (profile.getCity() + (profile.getCountry() != null ? ", " + profile.getCountry() : ""))
                    : "Remote / Flexible";

            scoredCandidates.add(TalentPoolCandidateDto.builder()
                    .id(UUID.randomUUID().toString())
                    .targetId(candidate.getId())
                    .candidateId(candidate.getId())
                    .fullName(candidateName)
                    .headline(profile != null && profile.getHeadline() != null ? profile.getHeadline() : "Software Professional")
                    .location(location)
                    .avatarUrl(profile != null ? profile.getProfilePhotoUrl() : null)
                    .yearsOfExperience(expYears)
                    .experienceSummary(summarizeExperience(experiences))
                    .relevanceScore(relevanceScore)
                    .relevanceLevel(relevanceLevel)
                    .scoreType("TALENT_POOL_RELEVANCE")
                    .poolId("job-" + job.getId())
                    .poolName(job.getTitle() + " Requisition Pool")
                    .poolType("JOB_REQUISITION")
                    .matchedSkills(matchedSkills)
                    .missingSkills(missingSkills)
                    .verifiedSkills(extractVerifiedSkills(candSkills))
                    .relevanceExplanation(explanation)
                    .hasApplied(hasApplied)
                    .targetJobId(job.getId())
                    .targetJobTitle(job.getTitle())
                    .currentStage(hasApplied ? "APPLICANT" : "DISCOVERED")
                    .build());
        }

        return rankAndPaginate(scoredCandidates, filter, pageable);
    }

    private PageResponse<TalentPoolCandidateDto> discoverReferenceCandidatePoolCandidates(
            UserPrincipal principal,
            Company company,
            TalentPoolFilterRequest filter,
            Pageable pageable
    ) {
        Long refId = filter.getReferenceCandidateId();
        User refUser = userRepository.findById(refId)
                .orElseThrow(() -> new ResourceNotFoundException("Reference candidate not found with ID: " + refId));

        // Delegate to Module 18 SimilarCandidateService
        PageResponse<SimilarCandidateDto> similarPage = similarCandidateService.getSimilarCandidates(
                principal,
                refId,
                PageRequest.of(0, 100)
        );

        List<TalentPoolCandidateDto> mapped = new ArrayList<>();
        Set<Long> appliedCandidateIds = (company != null) ? getCompanyApplicantUserIds(company) : Collections.emptySet();

        for (SimilarCandidateDto sim : similarPage.getContent()) {
            if (filter.getMinScore() != null && sim.getSimilarityScore() < filter.getMinScore()) {
                continue;
            }

            boolean hasApplied = appliedCandidateIds.contains(sim.getCandidateId());
            if (filter.getHasApplied() != null && filter.getHasApplied() != hasApplied) {
                continue;
            }

            if (filter.getLocation() != null && !filter.getLocation().isBlank()) {
                if (sim.getLocation() == null || !sim.getLocation().toLowerCase().contains(filter.getLocation().toLowerCase().trim())) {
                    continue;
                }
            }

            if (filter.getMinExperience() != null && sim.getYearsOfExperience() < filter.getMinExperience()) {
                continue;
            }
            if (filter.getMaxExperience() != null && sim.getYearsOfExperience() > filter.getMaxExperience()) {
                continue;
            }

            String refName = (refUser.getFirstName() != null)
                    ? (refUser.getFirstName() + " " + (refUser.getLastName() != null ? refUser.getLastName() : "")).trim()
                    : (refUser.getName() != null ? refUser.getName() : "Reference Candidate");

            String level = sim.getSimilarityScore() >= 75.0 ? "HIGH_RELEVANCE" : (sim.getSimilarityScore() >= 50.0 ? "MODERATE_RELEVANCE" : "EMERGING_FIT");

            mapped.add(TalentPoolCandidateDto.builder()
                    .id(sim.getId())
                    .targetId(sim.getCandidateId())
                    .candidateId(sim.getCandidateId())
                    .fullName(sim.getFullName())
                    .headline(sim.getHeadline())
                    .location(sim.getLocation())
                    .avatarUrl(sim.getAvatarUrl())
                    .yearsOfExperience(sim.getYearsOfExperience())
                    .experienceSummary(sim.getExperienceSummary())
                    .relevanceScore(sim.getSimilarityScore())
                    .relevanceLevel(level)
                    .scoreType("TALENT_POOL_RELEVANCE")
                    .poolId("ref-" + refId)
                    .poolName("Peers of " + refName)
                    .poolType("SIMILAR_CANDIDATE_POOL")
                    .matchedSkills(sim.getSharedSkills())
                    .missingSkills(Collections.emptyList())
                    .verifiedSkills(sim.getSharedSkills())
                    .relevanceExplanation("Surfaced via candidate similarity to reference peer " + refName + ". " + sim.getSimilarityExplanation())
                    .hasApplied(hasApplied)
                    .currentStage(hasApplied ? "APPLICANT" : "DISCOVERED")
                    .build());
        }

        return rankAndPaginate(mapped, filter, pageable);
    }

    private PageResponse<TalentPoolCandidateDto> discoverArchetypeOrCriteriaPoolCandidates(
            UserPrincipal principal,
            Company company,
            TalentPoolFilterRequest filter,
            Pageable pageable
    ) {
        String poolId = filter.getPoolId() != null ? filter.getPoolId().trim().toLowerCase() : "all";
        TalentPoolSummaryDto archetype = ARCHETYPE_DEFINITIONS.stream()
                .filter(a -> a.getPoolId().equalsIgnoreCase(poolId))
                .findFirst()
                .orElse(null);

        List<String> targetSkills = new ArrayList<>();
        if (filter.getSkills() != null && !filter.getSkills().isEmpty()) {
            targetSkills.addAll(filter.getSkills());
        } else if (archetype != null) {
            targetSkills.addAll(archetype.getPrimarySkills());
        }

        List<User> eligibleCandidates = getEligibleCandidates(null);
        Set<Long> dismissedCandidateIds = getDismissedCandidateIds(principal);
        eligibleCandidates = eligibleCandidates.stream()
                .filter(c -> !dismissedCandidateIds.contains(c.getId()))
                .toList();

        Set<Long> candidateIds = eligibleCandidates.stream().map(User::getId).collect(Collectors.toSet());
        Map<Long, UserProfile> profileMap = batchLoadProfiles(candidateIds);
        Map<Long, List<UserSkill>> skillsMap = batchLoadSkills(candidateIds);
        Map<Long, List<UserExperience>> expMap = batchLoadExperiences(candidateIds);
        Map<Long, UserJobPreference> prefMap = batchLoadPreferences(candidateIds);
        Set<Long> appliedCandidateIds = (company != null) ? getCompanyApplicantUserIds(company) : Collections.emptySet();

        List<TalentPoolCandidateDto> poolCandidates = new ArrayList<>();

        for (User candidate : eligibleCandidates) {
            UserProfile profile = profileMap.get(candidate.getId());
            List<UserSkill> candSkills = skillsMap.getOrDefault(candidate.getId(), Collections.emptyList());
            List<UserExperience> experiences = expMap.getOrDefault(candidate.getId(), Collections.emptyList());
            UserJobPreference pref = prefMap.get(candidate.getId());
            boolean hasApplied = appliedCandidateIds.contains(candidate.getId());
            double expYears = calculateExperienceYears(experiences);

            if (!matchesFilterCriteria(candidate, profile, candSkills, experiences, pref, hasApplied, filter, expYears)) {
                continue;
            }

            // Score candidate against target pool archetype or criteria
            PoolScoringResult scoreResult = calculateTalentPoolRelevance(
                    archetype,
                    targetSkills,
                    candidate,
                    profile,
                    candSkills,
                    experiences,
                    pref,
                    hasApplied
            );

            if (filter.getMinScore() != null && scoreResult.score < filter.getMinScore()) {
                continue;
            }

            // Require minimal relevance if no specific skills or pool was requested
            if (targetSkills.isEmpty() && archetype == null && scoreResult.score < 20.0) {
                continue;
            }

            String level = scoreResult.score >= 75.0 ? "HIGH_RELEVANCE" : (scoreResult.score >= 50.0 ? "MODERATE_RELEVANCE" : "EMERGING_FIT");
            String candidateName = (candidate.getFirstName() != null)
                    ? (candidate.getFirstName() + " " + (candidate.getLastName() != null ? candidate.getLastName() : "")).trim()
                    : (candidate.getName() != null ? candidate.getName() : "Candidate");

            String location = (profile != null && profile.getCity() != null)
                    ? (profile.getCity() + (profile.getCountry() != null ? ", " + profile.getCountry() : ""))
                    : "Remote / Flexible";

            poolCandidates.add(TalentPoolCandidateDto.builder()
                    .id(UUID.randomUUID().toString())
                    .targetId(candidate.getId())
                    .candidateId(candidate.getId())
                    .fullName(candidateName)
                    .headline(profile != null && profile.getHeadline() != null ? profile.getHeadline() : "Software Professional")
                    .location(location)
                    .avatarUrl(profile != null ? profile.getProfilePhotoUrl() : null)
                    .yearsOfExperience(expYears)
                    .experienceSummary(summarizeExperience(experiences))
                    .relevanceScore(scoreResult.score)
                    .relevanceLevel(level)
                    .scoreType("TALENT_POOL_RELEVANCE")
                    .poolId(archetype != null ? archetype.getPoolId() : "custom-criteria")
                    .poolName(archetype != null ? archetype.getPoolName() : "Custom Recruiter Talent Pool")
                    .poolType(archetype != null ? "ARCHETYPE_POOL" : "CUSTOM_FILTER_POOL")
                    .matchedSkills(scoreResult.matchedSkills)
                    .missingSkills(scoreResult.missingSkills)
                    .verifiedSkills(extractVerifiedSkills(candSkills))
                    .relevanceExplanation(scoreResult.explanation)
                    .hasApplied(hasApplied)
                    .currentStage(hasApplied ? "APPLICANT" : "DISCOVERED")
                    .build());
        }

        return rankAndPaginate(poolCandidates, filter, pageable);
    }

    private static class PoolScoringResult {
        double score;
        List<String> matchedSkills = new ArrayList<>();
        List<String> missingSkills = new ArrayList<>();
        String explanation;
    }

    private PoolScoringResult calculateTalentPoolRelevance(
            TalentPoolSummaryDto archetype,
            List<String> targetSkills,
            User candidate,
            UserProfile profile,
            List<UserSkill> candSkills,
            List<UserExperience> experiences,
            UserJobPreference pref,
            boolean hasApplied
    ) {
        PoolScoringResult result = new PoolScoringResult();

        Set<String> candSkillMap = candSkills.stream()
                .filter(s -> s.getSkill() != null)
                .map(s -> s.getSkill().getName().toLowerCase())
                .collect(Collectors.toSet());

        // 1. Skill Match Component (40%)
        double skillScore = 0.0;
        if (!targetSkills.isEmpty()) {
            for (String ts : targetSkills) {
                if (candSkillMap.contains(ts.toLowerCase())) {
                    result.matchedSkills.add(ts);
                } else {
                    result.missingSkills.add(ts);
                }
            }
            skillScore = (double) result.matchedSkills.size() / targetSkills.size();
        } else {
            skillScore = Math.min(1.0, candSkills.size() / 5.0);
        }

        // 2. Specialization / Headline Component (25%)
        double specScore = 0.0;
        String headline = profile != null && profile.getHeadline() != null ? profile.getHeadline().toLowerCase() : "";
        if (archetype != null) {
            String poolName = archetype.getPoolName().toLowerCase();
            String cat = archetype.getCategory().toLowerCase();
            if (headline.contains("backend") && (poolName.contains("backend") || cat.contains("backend"))) specScore = 1.0;
            else if (headline.contains("frontend") && (poolName.contains("frontend") || cat.contains("frontend"))) specScore = 1.0;
            else if (headline.contains("devops") || headline.contains("cloud") || headline.contains("sre")) specScore = 1.0;
            else if (headline.contains("full stack") || headline.contains("fullstack")) specScore = 1.0;
            else if (headline.contains("data") && (poolName.contains("data") || cat.contains("data"))) specScore = 1.0;
            else if (!headline.isBlank()) specScore = 0.4;
        } else {
            specScore = headline.isBlank() ? 0.3 : 0.7;
        }

        // 3. Experience & Tenure Component (15%)
        double expYears = calculateExperienceYears(experiences);
        double expScore = Math.min(1.0, expYears / 5.0);

        // 4. Activity & Pipeline Alignment (10%)
        double activityScore = hasApplied ? 1.0 : (pref != null ? 0.8 : 0.5);

        // 5. Verified Skills Credibility (10%)
        long verifiedCount = candSkills.stream().filter(s -> "VERIFIED".equalsIgnoreCase(s.getVerifiedStatus())).count();
        double verifiedScore = Math.min(1.0, verifiedCount / 3.0);

        double composite = (skillScore * 0.40) +
                (specScore * 0.25) +
                (expScore * 0.15) +
                (activityScore * 0.10) +
                (verifiedScore * 0.10);

        result.score = Math.round(composite * 100.0 * 10.0) / 10.0;

        StringBuilder sb = new StringBuilder();
        if (!result.matchedSkills.isEmpty()) {
            sb.append("Possesses ").append(result.matchedSkills.size()).append(" primary talent pool skills: ")
                    .append(String.join(", ", result.matchedSkills)).append(". ");
        }
        if (expYears > 0) {
            sb.append("Demonstrates ").append(Math.round(expYears * 10.0) / 10.0).append(" years of recorded experience. ");
        }
        if (hasApplied) {
            sb.append("Has active candidate engagement in your company requisition pipeline.");
        } else if (pref != null) {
            sb.append("Actively exploring new career opportunities.");
        }

        result.explanation = sb.toString().trim();
        return result;
    }

    private boolean matchesFilterCriteria(
            User candidate,
            UserProfile profile,
            List<UserSkill> candSkills,
            List<UserExperience> experiences,
            UserJobPreference pref,
            boolean hasApplied,
            TalentPoolFilterRequest filter,
            double expYears
    ) {
        if (filter.getHasApplied() != null && filter.getHasApplied() != hasApplied) {
            return false;
        }

        if (filter.getMinExperience() != null && expYears < filter.getMinExperience()) {
            return false;
        }
        if (filter.getMaxExperience() != null && expYears > filter.getMaxExperience()) {
            return false;
        }

        if (filter.getLocation() != null && !filter.getLocation().isBlank()) {
            String loc = (profile != null && profile.getCity() != null)
                    ? (profile.getCity() + (profile.getCountry() != null ? ", " + profile.getCountry() : ""))
                    : "";
            if (!loc.toLowerCase().contains(filter.getLocation().toLowerCase().trim())) {
                return false;
            }
        }

        if (filter.getSeniority() != null && !filter.getSeniority().isBlank()) {
            String reqSen = filter.getSeniority().trim().toUpperCase();
            String inferredSen = inferSeniority(expYears);
            if (!inferredSen.equalsIgnoreCase(reqSen)) {
                return false;
            }
        }

        if (filter.getSpecialization() != null && !filter.getSpecialization().isBlank()) {
            String spec = filter.getSpecialization().toLowerCase().trim();
            String headline = profile != null && profile.getHeadline() != null ? profile.getHeadline().toLowerCase() : "";
            boolean titleMatch = experiences.stream()
                    .anyMatch(e -> e.getTitle() != null && e.getTitle().toLowerCase().contains(spec));
            if (!headline.contains(spec) && !titleMatch) {
                return false;
            }
        }

        if (filter.getWorkMode() != null && !filter.getWorkMode().isBlank()) {
            String mode = filter.getWorkMode().trim().toLowerCase();
            boolean modeMatch = pref != null && pref.getWorkModes() != null && pref.getWorkModes().stream()
                    .anyMatch(wm -> wm.toLowerCase().contains(mode));
            if (!modeMatch) {
                return false;
            }
        }

        if (filter.getQuery() != null && !filter.getQuery().isBlank()) {
            String q = filter.getQuery().toLowerCase().trim();
            String fullName = ((candidate.getFirstName() != null ? candidate.getFirstName() : "") + " " +
                    (candidate.getLastName() != null ? candidate.getLastName() : "")).toLowerCase();
            String headline = profile != null && profile.getHeadline() != null ? profile.getHeadline().toLowerCase() : "";
            boolean skillHit = candSkills.stream()
                    .anyMatch(s -> s.getSkill() != null && s.getSkill().getName().toLowerCase().contains(q));
            if (!fullName.contains(q) && !headline.contains(q) && !skillHit) {
                return false;
            }
        }

        return true;
    }

    private PageResponse<TalentPoolCandidateDto> rankAndPaginate(
            List<TalentPoolCandidateDto> candidates,
            TalentPoolFilterRequest filter,
            Pageable pageable
    ) {
        String sortBy = filter.getSortBy() != null ? filter.getSortBy().trim().toUpperCase() : "RELEVANCE";
        boolean desc = !"ASC".equalsIgnoreCase(filter.getSortDirection());

        Comparator<TalentPoolCandidateDto> comparator;
        switch (sortBy) {
            case "EXPERIENCE" -> comparator = Comparator.comparing(
                    TalentPoolCandidateDto::getYearsOfExperience,
                    Comparator.nullsLast(Comparator.naturalOrder())
            );
            case "NAME" -> comparator = Comparator.comparing(
                    TalentPoolCandidateDto::getFullName,
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)
            );
            case "RELEVANCE" -> comparator = Comparator.comparing(
                    TalentPoolCandidateDto::getRelevanceScore,
                    Comparator.nullsLast(Comparator.naturalOrder())
            );
            default -> comparator = Comparator.comparing(
                    TalentPoolCandidateDto::getRelevanceScore,
                    Comparator.nullsLast(Comparator.naturalOrder())
            );
        }

        if (desc) {
            comparator = comparator.reversed();
        }

        // Deterministic secondary tie-breaker on candidate ID
        comparator = comparator.thenComparing(TalentPoolCandidateDto::getCandidateId);

        candidates.sort(comparator);

        int total = candidates.size();
        int pageNumber = pageable.getPageNumber();
        int pageSize = Math.max(1, Math.min(pageable.getPageSize(), 100));
        int fromIndex = Math.min(pageNumber * pageSize, total);
        int toIndex = Math.min(fromIndex + pageSize, total);

        List<TalentPoolCandidateDto> pagedContent = (fromIndex < total)
                ? candidates.subList(fromIndex, toIndex)
                : Collections.emptyList();
        int totalPages = (int) Math.ceil((double) total / pageSize);

        return PageResponse.<TalentPoolCandidateDto>builder()
                .content(pagedContent)
                .page(pageNumber)
                .size(pageSize)
                .totalElements(total)
                .totalPages(totalPages)
                .first(pageNumber == 0)
                .last(pageNumber >= totalPages - 1)
                .build();
    }

    private List<User> getEligibleCandidates(Long excludeCandidateId) {
        Page<User> usersPage = userRepository.findByRoleInAndActiveTrue(
                List.of(Role.USER),
                PageRequest.of(0, 150)
        );

        List<User> userList = (usersPage != null && usersPage.getContent() != null)
                ? usersPage.getContent()
                : Collections.emptyList();

        return userList.stream()
                .filter(u -> excludeCandidateId == null || !u.getId().equals(excludeCandidateId))
                .filter(u -> u.getRole() != Role.ADMIN && u.getRole() != Role.SUPER_ADMIN)
                .filter(this::isPubliclyVisible)
                .toList();
    }

    private boolean isPubliclyVisible(User user) {
        return userProfileRepository.findByUserId(user.getId())
                .map(p -> !Boolean.FALSE.equals(p.getPublicVisibility()))
                .orElse(true);
    }

    private Company resolveRecruiterCompany(UserPrincipal principal, Long targetJobId) {
        if (targetJobId != null) {
            JobPosting job = jobPostingRepository.findById(targetJobId).orElse(null);
            if (job != null && job.getCompanyId() != null) {
                securityValidator.assertCompanyRecruiterAccess(principal, job.getCompanyId());
            }
        }

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(principal.getId()).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .toList();

        if (memberships.isEmpty() && principal.getRole() != Role.SUPER_ADMIN) {
            throw new AccessDeniedException("You must be an active recruiter or company administrator to access talent pool recommendations");
        }

        return memberships.isEmpty() ? null : memberships.get(0).getCompany();
    }

    private Set<Long> getCompanyApplicantUserIds(Company company) {
        if (company == null || company.getName() == null) return Collections.emptySet();
        Page<JobApplication> appsPage = jobApplicationRepository.findByCompanyNameIgnoreCase(company.getName(), Pageable.unpaged());
        if (appsPage == null || appsPage.getContent() == null) return Collections.emptySet();
        Set<Long> applicantUserIds = new HashSet<>();
        for (JobApplication app : appsPage.getContent()) {
            if (app.getUser() != null) {
                applicantUserIds.add(app.getUser().getId());
            }
        }
        return applicantUserIds;
    }

    private Set<Long> getDismissedCandidateIds(UserPrincipal principal) {
        List<Long> suppressedIds = feedbackRepository.findActiveSuppressedTargetIds(
                principal.getId(),
                RecommendationCategory.CANDIDATES,
                Set.of(FeedbackType.DISMISS, FeedbackType.NOT_INTERESTED),
                LocalDateTime.now()
        );
        return (suppressedIds != null) ? new HashSet<>(suppressedIds) : Collections.emptySet();
    }

    private Map<Long, UserProfile> batchLoadProfiles(Collection<Long> candidateIds) {
        Map<Long, UserProfile> map = new HashMap<>();
        if (candidateIds.isEmpty()) return map;
        userProfileRepository.findByUserIdIn(candidateIds).forEach(p -> {
            Long uid = p.getUserId() != null ? p.getUserId() : (p.getUser() != null ? p.getUser().getId() : null);
            if (uid != null) map.put(uid, p);
        });
        return map;
    }

    private Map<Long, List<UserSkill>> batchLoadSkills(Collection<Long> candidateIds) {
        Map<Long, List<UserSkill>> map = new HashMap<>();
        if (candidateIds.isEmpty()) return map;
        userSkillRepository.findByUserIdInWithSkill(candidateIds).forEach(s -> {
            if (s.getUser() != null) {
                map.computeIfAbsent(s.getUser().getId(), k -> new ArrayList<>()).add(s);
            }
        });
        return map;
    }

    private Map<Long, List<UserExperience>> batchLoadExperiences(Collection<Long> candidateIds) {
        Map<Long, List<UserExperience>> map = new HashMap<>();
        if (candidateIds.isEmpty()) return map;
        userExperienceRepository.findByUserIdIn(candidateIds).forEach(e -> {
            if (e.getUser() != null) {
                map.computeIfAbsent(e.getUser().getId(), k -> new ArrayList<>()).add(e);
            }
        });
        return map;
    }

    private Map<Long, UserJobPreference> batchLoadPreferences(Collection<Long> candidateIds) {
        Map<Long, UserJobPreference> map = new HashMap<>();
        if (candidateIds.isEmpty()) return map;
        jobPreferenceRepository.findByUserIdIn(candidateIds).forEach(p -> {
            if (p.getUser() != null) {
                map.put(p.getUser().getId(), p);
            }
        });
        return map;
    }

    private double calculateExperienceYears(List<UserExperience> experiences) {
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

    private String inferSeniority(double years) {
        if (years >= 8.0) return "LEAD";
        if (years >= 5.0) return "SENIOR";
        if (years >= 2.0) return "MID";
        return "ENTRY";
    }

    private String summarizeExperience(List<UserExperience> experiences) {
        if (experiences == null || experiences.isEmpty()) return "Commercial software experience";
        UserExperience latest = experiences.get(0);
        return (latest.getTitle() != null ? latest.getTitle() : "Professional") +
                (latest.getCompanyName() != null ? " at " + latest.getCompanyName() : "");
    }

    private List<String> extractVerifiedSkills(List<UserSkill> skills) {
        if (skills == null) return Collections.emptyList();
        return skills.stream()
                .filter(s -> "VERIFIED".equalsIgnoreCase(s.getVerifiedStatus()))
                .map(s -> s.getSkill() != null ? s.getSkill().getName() : null)
                .filter(Objects::nonNull)
                .toList();
    }

    private PageResponse<TalentPoolCandidateDto> buildEmptyPage(Pageable pageable) {
        return PageResponse.<TalentPoolCandidateDto>builder()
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
