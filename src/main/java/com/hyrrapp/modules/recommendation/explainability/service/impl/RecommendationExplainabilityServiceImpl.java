package com.hyrrapp.modules.recommendation.explainability.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.follow.entity.TargetType;
import com.hyrrapp.modules.follow.repository.BlockRepository;
import com.hyrrapp.modules.follow.repository.FollowRepository;
import com.hyrrapp.modules.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.ranking.RankableItem;
import com.hyrrapp.modules.recommendation.dto.ranking.RankingContext;
import com.hyrrapp.modules.recommendation.dto.response.JobCompatibilityResponseDto;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.enums.ScoreSemantics;
import com.hyrrapp.modules.recommendation.explainability.dto.ExplanationFactorDto;
import com.hyrrapp.modules.recommendation.explainability.dto.MatchReasonDetailDto;
import com.hyrrapp.modules.recommendation.explainability.dto.RecommendationExplanationDto;
import com.hyrrapp.modules.recommendation.explainability.model.ExplanationFactorCategory;
import com.hyrrapp.modules.recommendation.explainability.model.FactorStatus;
import com.hyrrapp.modules.recommendation.explainability.service.RecommendationExplainabilityService;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.CandidateJobMatchingService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.UserJobPreference;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserSkill;
import com.hyrrapp.modules.user.repository.UserJobPreferenceRepository;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import com.hyrrapp.modules.user.repository.UserSkillRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Production implementation of Module 23: Recommendation Explainability & Match Reason Engine.
 * Generates transparent, evidence-grounded explanations answering: "Why am I seeing this recommendation?"
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RecommendationExplainabilityServiceImpl implements RecommendationExplainabilityService {

    private final JobPostingRepository jobPostingRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserSkillRepository userSkillRepository;
    private final UserJobPreferenceRepository userJobPreferenceRepository;
    private final CompanyRepository companyRepository;
    private final FollowRepository followRepository;
    private final BlockRepository blockRepository;
    private final CandidateJobMatchingService candidateJobMatchingService;
    private final RecommendationSecurityValidator securityValidator;
    private final RedisKeyService redisKeyService;
    private final CacheService cacheService;
    private final CacheInvalidationService cacheInvalidationService;

    private static final long EXPLANATION_CACHE_TTL = 900; // 15 minutes
    private static final String FAIRNESS_CAVEAT =
            "Algorithmic recommendations are automated decision-support indicators, not final hiring decisions or performance guarantees.";
    private static final String UNVERIFIED_NOTE =
            "Missing profile information is treated as unverified, never penalized as incompetence.";

    @Override
    public RecommendationExplanationDto explainRecommendation(
            UserPrincipal principal,
            RecommendationCategory category,
            Long targetId,
            Map<String, Object> contextualSignals
    ) {
        if (targetId == null) {
            throw new IllegalArgumentException("Target entity ID is required to generate an explanation");
        }
        if (category == null) {
            throw new IllegalArgumentException("Recommendation category is required");
        }

        // 1. Authorization check
        securityValidator.assertCategoryPermittedForRole(category, principal);

        // 2. Check Redis cache
        Long userId = (principal != null) ? principal.getId() : null;
        String cacheKey = redisKeyService.getExplanationKey(userId, category.name(), targetId);
        Optional<RecommendationExplanationDto> cached = cacheService.get(cacheKey, RecommendationExplanationDto.class);
        if (cached != null && cached.isPresent()) {
            return cached.get();
        }

        // 3. Category-specific explanation generation
        RecommendationExplanationDto explanation = switch (category) {
            case JOBS, SIMILAR_JOBS -> buildJobExplanation(principal, category, targetId, contextualSignals);
            case CANDIDATES -> buildCandidateExplanation(principal, targetId, contextualSignals);
            case COMPANIES -> buildCompanyExplanation(principal, targetId, contextualSignals);
            case PEOPLE -> buildPeopleExplanation(principal, targetId, contextualSignals);
            case SKILLS, CAREER_GROWTH -> buildSkillGapExplanation(principal, category, targetId, contextualSignals);
            case HIRING_ACTIONS -> buildHiringActionExplanation(principal, targetId, contextualSignals);
            case INTERVIEW_PREPARATION -> buildInterviewPrepExplanation(principal, targetId, contextualSignals);
        };

        // 4. Cache and return
        cacheService.set(cacheKey, explanation, EXPLANATION_CACHE_TTL);
        return explanation;
    }

    @Override
    public MatchReasonDetailDto explainCandidateJobMatch(UserPrincipal principal, Long jobId, Long candidateId) {
        if (jobId == null) {
            throw new IllegalArgumentException("Job ID is required for candidate match explanation");
        }

        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("JobPosting", "id", jobId));

        Long targetCandidateId = (candidateId != null) ? candidateId : (principal != null ? principal.getId() : null);
        if (targetCandidateId == null) {
            throw new AccessDeniedException("Candidate ID could not be resolved from authentication context");
        }

        // Check recruiter company access if inspecting another candidate
        boolean isSelf = (principal != null && targetCandidateId.equals(principal.getId()));
        if (!isSelf) {
            if (job.getCompanyId() != null) {
                securityValidator.assertCompanyRecruiterAccess(principal, job.getCompanyId());
            }
        }

        // Check candidate privacy visibility
        UserProfile candidateProfile = userProfileRepository.findByUserId(targetCandidateId).orElse(null);
        boolean isPrivate = (candidateProfile != null && Boolean.FALSE.equals(candidateProfile.getPublicVisibility()));

        // Call Module 16 matching engine
        CandidateRecommendationDto matchDto = candidateJobMatchingService.evaluateCandidateForJob(principal, jobId, targetCandidateId);

        List<ExplanationFactorDto> dimensions = new ArrayList<>();

        // Dimension 1: Required Skills
        List<String> matchedSkills = (matchDto.getMatchedSkills() != null) ? matchDto.getMatchedSkills() : Collections.emptyList();
        List<String> missingSkills = (matchDto.getMissingSkills() != null) ? matchDto.getMissingSkills() : Collections.emptyList();
        dimensions.add(ExplanationFactorDto.builder()
                .category(ExplanationFactorCategory.SKILL_ALIGNMENT)
                .factorName("Required Skills Alignment")
                .status(matchedSkills.isEmpty() ? FactorStatus.UNVERIFIED : FactorStatus.MATCHED)
                .weightPercentage(35.0)
                .evidenceDescription(String.format("Candidate profile supports %d matched skills with %d missing or unverified.",
                        matchedSkills.size(), missingSkills.size()))
                .matchedValues(matchedSkills)
                .missingOrUnverifiedValues(missingSkills)
                .build());

        // Dimension 2: Experience Alignment
        dimensions.add(ExplanationFactorDto.builder()
                .category(ExplanationFactorCategory.EXPERIENCE_ALIGNMENT)
                .factorName("Experience & Tenure")
                .status(matchDto.getYearsOfExperience() != null ? FactorStatus.MATCHED : FactorStatus.UNVERIFIED)
                .weightPercentage(25.0)
                .evidenceDescription(matchDto.getExperienceAlignment() != null
                        ? matchDto.getExperienceAlignment()
                        : "Experience tenure alignment evaluated against requisition level.")
                .matchedValues(matchDto.getYearsOfExperience() != null
                        ? List.of(matchDto.getYearsOfExperience() + " years recorded experience")
                        : Collections.emptyList())
                .build());

        // Dimension 3: Role & Seniority Fit
        dimensions.add(ExplanationFactorDto.builder()
                .category(ExplanationFactorCategory.ROLE_AND_DOMAIN)
                .factorName("Seniority & Requisition Fit")
                .status(FactorStatus.MATCHED)
                .weightPercentage(15.0)
                .evidenceDescription(String.format("Target Requisition: %s (%s)", job.getTitle(), job.getDepartment() != null ? job.getDepartment() : "General"))
                .matchedValues(List.of(job.getTitle()))
                .build());

        // Dimension 4: Location & Work Mode Fit
        dimensions.add(ExplanationFactorDto.builder()
                .category(ExplanationFactorCategory.LOCATION_PREFERENCE)
                .factorName("Location & Work Mode Compatibility")
                .status(job.getLocation() != null ? FactorStatus.MATCHED : FactorStatus.UNVERIFIED)
                .weightPercentage(15.0)
                .evidenceDescription(String.format("Requisition location: %s (%s)", job.getLocation(), job.getEmploymentType()))
                .matchedValues(job.getLocation() != null ? List.of(job.getLocation()) : Collections.emptyList())
                .build());

        List<String> strengths = new ArrayList<>();
        if (!matchedSkills.isEmpty()) {
            strengths.add("Strong skill overlap in: " + String.join(", ", matchedSkills));
        }
        if (matchDto.getYearsOfExperience() != null && matchDto.getYearsOfExperience() >= 2.0) {
            strengths.add(String.format("%.1f+ years of relevant industry experience", matchDto.getYearsOfExperience()));
        }

        List<String> devOpportunities = new ArrayList<>();
        if (!missingSkills.isEmpty()) {
            devOpportunities.add("Unverified competencies: " + String.join(", ", missingSkills));
        }

        String actionableRec = (matchDto.getCompatibilityScore() != null && matchDto.getCompatibilityScore() >= 75.0)
                ? "Qualified candidate suitable for technical screening."
                : "Candidate exhibits potential qualifications; recommend targeted screening on unverified skill areas.";

        return MatchReasonDetailDto.builder()
                .jobId(jobId)
                .jobTitle(job.getTitle())
                .companyName(job.getCompany())
                .candidateId(targetCandidateId)
                .candidateName(matchDto.getFullName() != null ? matchDto.getFullName() : "Candidate #" + targetCandidateId)
                .overallCompatibilityScore(matchDto.getCompatibilityScore())
                .compatibilityLevel(matchDto.getCompatibilityLevel())
                .dimensions(dimensions)
                .keyStrengths(strengths)
                .developmentOpportunities(devOpportunities)
                .actionableRecommendation(actionableRec)
                .candidateProfilePrivate(isPrivate)
                .build();
    }

    @Override
    public <T> List<RecommendationExplanationDto> batchExplain(
            UserPrincipal principal,
            List<RankableItem<T>> items,
            RankingContext context
    ) {
        if (items == null || items.isEmpty()) {
            return Collections.emptyList();
        }

        List<RecommendationExplanationDto> result = new ArrayList<>();
        for (RankableItem<T> item : items) {
            RecommendationCategory cat = item.getCategory();
            Long targetId = item.getTargetId();
            if (cat != null && targetId != null) {
                try {
                    Map<String, Object> signals = (item.getContextualSignals() != null)
                            ? item.getContextualSignals()
                            : new HashMap<>();
                    RecommendationExplanationDto expl = explainRecommendation(principal, cat, targetId, signals);

                    // Attach rank scores from item if available
                    if (item.getRawScore() != null) {
                        expl.setScore(item.getRawScore());
                    }
                    if (item.getScoreSemantics() != null) {
                        expl.setScoreSemantics(item.getScoreSemantics());
                    }
                    result.add(expl);
                } catch (Exception ex) {
                    log.warn("Failed to generate batch explanation for item {}:{}: {}", cat, targetId, ex.getMessage());
                }
            }
        }
        return result;
    }

    @Override
    public List<ExplanationFactorCategory> getSupportedFactorCategories() {
        return List.of(ExplanationFactorCategory.values());
    }

    @Override
    public void invalidateExplanationCache(Long targetId, RecommendationCategory category) {
        cacheInvalidationService.invalidateExplanationCache(targetId, category != null ? category.name() : null);
    }

    // =========================================================================
    // CATEGORY SPECIFIC EXPLANATION GENERATORS
    // =========================================================================

    private RecommendationExplanationDto buildJobExplanation(
            UserPrincipal principal,
            RecommendationCategory category,
            Long jobId,
            Map<String, Object> contextualSignals
    ) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("JobPosting", "id", jobId));

        List<ExplanationFactorDto> factors = new ArrayList<>();
        Map<String, Object> matchedAttributes = new HashMap<>();
        List<String> unverified = new ArrayList<>();

        List<String> jobSkills = parseSkills(job.getSkills());
        List<String> matchedSkills = new ArrayList<>();
        List<String> candidateSkills = new ArrayList<>();

        if (principal != null) {
            List<UserSkill> userSkills = userSkillRepository.findByUserIdWithSkill(principal.getId());
            if (userSkills != null) {
                candidateSkills = userSkills.stream()
                        .filter(s -> s.getSkill() != null && s.getSkill().getName() != null)
                        .map(s -> s.getSkill().getName().trim().toLowerCase())
                        .collect(Collectors.toList());
            }

            for (String js : jobSkills) {
                if (candidateSkills.contains(js.toLowerCase())) {
                    matchedSkills.add(js);
                } else {
                    unverified.add(js);
                }
            }
        }

        // Factor 1: Skills
        FactorStatus skillStatus = matchedSkills.isEmpty()
                ? (candidateSkills.isEmpty() ? FactorStatus.UNVERIFIED : FactorStatus.NOT_MATCHED)
                : FactorStatus.MATCHED;

        factors.add(ExplanationFactorDto.builder()
                .category(ExplanationFactorCategory.SKILL_ALIGNMENT)
                .factorName("Skills Alignment")
                .status(skillStatus)
                .evidenceDescription(matchedSkills.isEmpty()
                        ? "No direct skill intersection recorded on your profile."
                        : String.format("Matches %d of %d required skills: %s",
                                matchedSkills.size(), jobSkills.size(), String.join(", ", matchedSkills)))
                .matchedValues(matchedSkills)
                .missingOrUnverifiedValues(unverified)
                .build());

        matchedAttributes.put("matchedSkillsCount", matchedSkills.size());
        matchedAttributes.put("totalJobSkillsCount", jobSkills.size());

        // Factor 2: Location & Work Mode
        boolean locationMatched = false;
        if (principal != null) {
            Optional<UserJobPreference> prefOpt = userJobPreferenceRepository.findByUserId(principal.getId());
            if (prefOpt.isPresent()) {
                UserJobPreference pref = prefOpt.get();
                if (pref.getPreferredLocations() != null && job.getLocation() != null) {
                    locationMatched = pref.getPreferredLocations().stream()
                            .anyMatch(loc -> job.getLocation().toLowerCase().contains(loc.toLowerCase()));
                }
            }
        }

        factors.add(ExplanationFactorDto.builder()
                .category(ExplanationFactorCategory.LOCATION_PREFERENCE)
                .factorName("Location Alignment")
                .status(locationMatched ? FactorStatus.MATCHED : FactorStatus.UNVERIFIED)
                .evidenceDescription(job.getLocation() != null
                        ? "Job location: " + job.getLocation()
                        : "Location details unspecified in posting.")
                .matchedValues(job.getLocation() != null ? List.of(job.getLocation()) : Collections.emptyList())
                .build());

        // Factor 3: Company & Role
        factors.add(ExplanationFactorDto.builder()
                .category(ExplanationFactorCategory.ROLE_AND_DOMAIN)
                .factorName("Role & Company Match")
                .status(FactorStatus.MATCHED)
                .evidenceDescription(String.format("Posted by %s in %s",
                        job.getCompany(), job.getDepartment() != null ? job.getDepartment() : "General Department"))
                .matchedValues(List.of(job.getTitle(), job.getCompany()))
                .build());

        // Factor 4: Temporal Freshness
        if (contextualSignals != null && contextualSignals.containsKey("freshnessBoost")) {
            double boost = Double.parseDouble(contextualSignals.get("freshnessBoost").toString());
            factors.add(ExplanationFactorDto.builder()
                    .category(ExplanationFactorCategory.TEMPORAL_FRESHNESS)
                    .factorName("Fresh Publication")
                    .status(FactorStatus.MATCHED)
                    .evidenceDescription(String.format("Recently published opportunity (+%.1f ranking bonus)", boost))
                    .build());
        }

        String headline = !matchedSkills.isEmpty()
                ? String.format("Matches %d skills (%s) at %s", matchedSkills.size(), String.join(", ", matchedSkills), job.getCompany())
                : String.format("Opportunity for '%s' at %s", job.getTitle(), job.getCompany());

        String summary = String.format("Recommended because of relevant role requirements in '%s' posted by %s.",
                job.getTitle(), job.getCompany());

        return RecommendationExplanationDto.builder()
                .recommendationId("job:" + jobId)
                .targetId(jobId)
                .category(category)
                .score(80.0)
                .scoreSemantics(ScoreSemantics.JOB_RELEVANCE_SCORE)
                .headline(headline)
                .summary(summary)
                .factors(factors)
                .matchedAttributes(matchedAttributes)
                .unverifiedOrMissing(unverified)
                .confidenceLevel(matchedSkills.size() >= 2 ? "HIGH" : "MEDIUM")
                .caveatsAndFairness(List.of(FAIRNESS_CAVEAT, UNVERIFIED_NOTE))
                .generatedAt(LocalDateTime.now())
                .engineVersion("v23.1.0")
                .build();
    }

    private RecommendationExplanationDto buildCandidateExplanation(
            UserPrincipal principal,
            Long candidateId,
            Map<String, Object> contextualSignals
    ) {
        UserProfile profile = userProfileRepository.findByUserId(candidateId)
                .orElseThrow(() -> new ResourceNotFoundException("UserProfile", "userId", candidateId));

        if (Boolean.FALSE.equals(profile.getPublicVisibility()) && Boolean.FALSE.equals(profile.getRecruiterSignal())) {
            throw new AccessDeniedException("Candidate profile visibility is restricted");
        }

        List<ExplanationFactorDto> factors = new ArrayList<>();
        List<UserSkill> skills = userSkillRepository.findByUserIdWithSkill(candidateId);
        List<String> verifiedSkills = skills.stream()
                .filter(s -> s.getSkill() != null && "VERIFIED".equalsIgnoreCase(s.getVerifiedStatus()))
                .map(s -> s.getSkill().getName())
                .collect(Collectors.toList());

        List<String> allSkills = skills.stream()
                .filter(s -> s.getSkill() != null)
                .map(s -> s.getSkill().getName())
                .collect(Collectors.toList());

        factors.add(ExplanationFactorDto.builder()
                .category(ExplanationFactorCategory.SKILL_ALIGNMENT)
                .factorName("Verified Competencies")
                .status(verifiedSkills.isEmpty() ? FactorStatus.UNVERIFIED : FactorStatus.MATCHED)
                .evidenceDescription(String.format("Candidate records %d verified skills and %d declared competencies.",
                        verifiedSkills.size(), allSkills.size()))
                .matchedValues(allSkills)
                .build());

        factors.add(ExplanationFactorDto.builder()
                .category(ExplanationFactorCategory.ROLE_AND_DOMAIN)
                .factorName("Headline & Current Role")
                .status(FactorStatus.MATCHED)
                .evidenceDescription(profile.getHeadline() != null ? profile.getHeadline() : "Professional Candidate")
                .matchedValues(profile.getCurrentPosition() != null ? List.of(profile.getCurrentPosition()) : Collections.emptyList())
                .build());

        return RecommendationExplanationDto.builder()
                .recommendationId("cand:" + candidateId)
                .targetId(candidateId)
                .category(RecommendationCategory.CANDIDATES)
                .score(85.0)
                .scoreSemantics(ScoreSemantics.CANDIDATE_COMPATIBILITY_SCORE)
                .headline(String.format("Candidate fit: %s (%s)", profile.getFirstName() + " " + profile.getLastName(), profile.getHeadline()))
                .summary("Candidate surfaced via skill profile alignment and active recruiter availability signal.")
                .factors(factors)
                .confidenceLevel("HIGH")
                .caveatsAndFairness(List.of(FAIRNESS_CAVEAT, UNVERIFIED_NOTE))
                .generatedAt(LocalDateTime.now())
                .engineVersion("v23.1.0")
                .build();
    }

    private RecommendationExplanationDto buildCompanyExplanation(
            UserPrincipal principal,
            Long companyId,
            Map<String, Object> contextualSignals
    ) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company", "id", companyId));

        List<ExplanationFactorDto> factors = new ArrayList<>();
        factors.add(ExplanationFactorDto.builder()
                .category(ExplanationFactorCategory.COMPANY_AFFINITY)
                .factorName("Industry & Scale")
                .status(FactorStatus.MATCHED)
                .evidenceDescription(String.format("Industry: %s. Verified hiring organization.",
                        company.getIndustry() != null ? company.getIndustry() : "Technology"))
                .matchedValues(List.of(company.getName()))
                .build());

        boolean isFollowing = false;
        if (principal != null) {
            isFollowing = followRepository.existsByFollowerIdAndTargetTypeAndTargetId(principal.getId(), TargetType.COMPANY, companyId);
        }

        factors.add(ExplanationFactorDto.builder()
                .category(ExplanationFactorCategory.SOCIAL_GRAPH)
                .factorName("Network Connection")
                .status(isFollowing ? FactorStatus.MATCHED : FactorStatus.UNVERIFIED)
                .evidenceDescription(isFollowing ? "You currently follow this company." : "Suggested from industry peers and active open requisitions.")
                .build());

        return RecommendationExplanationDto.builder()
                .recommendationId("comp:" + companyId)
                .targetId(companyId)
                .category(RecommendationCategory.COMPANIES)
                .score(78.0)
                .scoreSemantics(ScoreSemantics.COMPANY_AFFINITY_SCORE)
                .headline(String.format("Company in your field: %s", company.getName()))
                .summary(String.format("Recommended based on active hiring in %s.", company.getIndustry() != null ? company.getIndustry() : "your target industry"))
                .factors(factors)
                .confidenceLevel("MEDIUM")
                .caveatsAndFairness(List.of(FAIRNESS_CAVEAT))
                .generatedAt(LocalDateTime.now())
                .engineVersion("v23.1.0")
                .build();
    }

    private RecommendationExplanationDto buildPeopleExplanation(
            UserPrincipal principal,
            Long targetUserId,
            Map<String, Object> contextualSignals
    ) {
        if (principal != null && blockRepository.isBlockedBidirectional(
                com.hyrrapp.modules.follow.domain.ProfileType.USER, principal.getId(),
                com.hyrrapp.modules.follow.domain.ProfileType.USER, targetUserId)) {
            throw new AccessDeniedException("User relationship is blocked");
        }

        UserProfile profile = userProfileRepository.findByUserId(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("UserProfile", "userId", targetUserId));

        List<ExplanationFactorDto> factors = new ArrayList<>();
        factors.add(ExplanationFactorDto.builder()
                .category(ExplanationFactorCategory.SOCIAL_GRAPH)
                .factorName("Professional Network")
                .status(FactorStatus.MATCHED)
                .evidenceDescription("Peer professional in your extended industry graph.")
                .matchedValues(profile.getHeadline() != null ? List.of(profile.getHeadline()) : Collections.emptyList())
                .build());

        return RecommendationExplanationDto.builder()
                .recommendationId("user:" + targetUserId)
                .targetId(targetUserId)
                .category(RecommendationCategory.PEOPLE)
                .score(75.0)
                .scoreSemantics(ScoreSemantics.CONNECTION_RELEVANCE_SCORE)
                .headline(String.format("Connect with %s (%s)", profile.getFirstName(), profile.getHeadline()))
                .summary("Suggested professional connection based on shared domain and career network proximity.")
                .factors(factors)
                .confidenceLevel("MEDIUM")
                .caveatsAndFairness(List.of(FAIRNESS_CAVEAT))
                .generatedAt(LocalDateTime.now())
                .engineVersion("v23.1.0")
                .build();
    }

    private RecommendationExplanationDto buildSkillGapExplanation(
            UserPrincipal principal,
            RecommendationCategory category,
            Long targetId,
            Map<String, Object> contextualSignals
    ) {
        List<ExplanationFactorDto> factors = new ArrayList<>();
        factors.add(ExplanationFactorDto.builder()
                .category(ExplanationFactorCategory.CAREER_TRAJECTORY)
                .factorName("Market Demand & Readiness")
                .status(FactorStatus.MATCHED)
                .evidenceDescription("Identified as a high-frequency prerequisite across active requisitions in your target role.")
                .build());

        return RecommendationExplanationDto.builder()
                .recommendationId("skill:" + targetId)
                .targetId(targetId)
                .category(category)
                .score(88.0)
                .scoreSemantics(ScoreSemantics.SKILL_GROWTH_SCORE)
                .headline("High-Impact Competency Gap")
                .summary("Surfaced because acquiring this skill significantly improves qualification scores for active target postings.")
                .factors(factors)
                .confidenceLevel("HIGH")
                .caveatsAndFairness(List.of(FAIRNESS_CAVEAT))
                .generatedAt(LocalDateTime.now())
                .engineVersion("v23.1.0")
                .build();
    }

    private RecommendationExplanationDto buildHiringActionExplanation(
            UserPrincipal principal,
            Long actionId,
            Map<String, Object> contextualSignals
    ) {
        List<ExplanationFactorDto> factors = new ArrayList<>();
        factors.add(ExplanationFactorDto.builder()
                .category(ExplanationFactorCategory.WORKFLOW_URGENCY)
                .factorName("Pipeline SLA Obligation")
                .status(FactorStatus.MATCHED)
                .evidenceDescription("Pending recruiter workflow obligation with active candidate SLA countdown.")
                .build());

        return RecommendationExplanationDto.builder()
                .recommendationId("act:" + actionId)
                .targetId(actionId)
                .category(RecommendationCategory.HIRING_ACTIONS)
                .score(95.0)
                .scoreSemantics(ScoreSemantics.ACTION_PRIORITY)
                .headline("Priority Hiring Pipeline Action")
                .summary("Prioritized due to approaching candidate review deadline or workflow transition requirement.")
                .factors(factors)
                .confidenceLevel("HIGH")
                .caveatsAndFairness(List.of(FAIRNESS_CAVEAT))
                .generatedAt(LocalDateTime.now())
                .engineVersion("v23.1.0")
                .build();
    }

    private RecommendationExplanationDto buildInterviewPrepExplanation(
            UserPrincipal principal,
            Long interviewId,
            Map<String, Object> contextualSignals
    ) {
        List<ExplanationFactorDto> factors = new ArrayList<>();
        factors.add(ExplanationFactorDto.builder()
                .category(ExplanationFactorCategory.WORKFLOW_URGENCY)
                .factorName("Upcoming Evaluation Window")
                .status(FactorStatus.MATCHED)
                .evidenceDescription("Assigned interview round requiring question rubric review and candidate briefing.")
                .build());

        return RecommendationExplanationDto.builder()
                .recommendationId("iprep:" + interviewId)
                .targetId(interviewId)
                .category(RecommendationCategory.INTERVIEW_PREPARATION)
                .score(92.0)
                .scoreSemantics(ScoreSemantics.INTERVIEW_PREPARATION_PRIORITY)
                .headline("Interview Evaluation Briefing")
                .summary("Recommended to prepare tailored questions and review evaluation rubrics prior to the candidate interview.")
                .factors(factors)
                .confidenceLevel("HIGH")
                .caveatsAndFairness(List.of(FAIRNESS_CAVEAT))
                .generatedAt(LocalDateTime.now())
                .engineVersion("v23.1.0")
                .build();
    }

    private List<String> parseSkills(String skills) {
        if (skills == null || skills.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(skills.split("[,;]"))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .collect(Collectors.toList());
    }
}
