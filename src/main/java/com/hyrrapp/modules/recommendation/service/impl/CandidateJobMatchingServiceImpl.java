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
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.response.CareerReadinessDimensionDto;
import com.hyrrapp.modules.recommendation.dto.response.JobCompatibilityResponseDto;
import com.hyrrapp.modules.recommendation.dto.response.JobSkillsGapResponseDto;
import com.hyrrapp.modules.recommendation.entity.CandidateJobMatch;
import com.hyrrapp.modules.recommendation.entity.UserRecommendationPreference;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.CandidateJobMatchRepository;
import com.hyrrapp.modules.recommendation.repository.UserRecommendationPreferenceRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.CandidateJobMatchingService;
import com.hyrrapp.modules.recommendation.service.RecommendationConfigService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Production implementation of Module 16: Candidate-to-Job Matching & Compatibility Scoring Engine.
 * Evaluates candidates against active job postings across 7 deterministic, explainable dimensions:
 * 1. Required Skill Alignment (35%)
 * 2. Preferred Skill Alignment (15%)
 * 3. Experience Alignment (15%)
 * 4. Role & Seniority Alignment (10%)
 * 5. Qualification Alignment (10%)
 * 6. Career Preference Alignment (10%)
 * 7. Location & Work-Arrangement Compatibility (5%)
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CandidateJobMatchingServiceImpl implements CandidateJobMatchingService {

    private final RecommendationSecurityValidator securityValidator;
    private final RecommendationConfigService configService;
    private final JobPostingRepository jobPostingRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserSkillRepository userSkillRepository;
    private final UserExperienceRepository userExperienceRepository;
    private final UserEducationRepository userEducationRepository;
    private final UserJobPreferenceRepository jobPreferenceRepository;
    private final UserCareerGoalRepository careerGoalRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final CandidateJobMatchRepository matchRepository;
    private final UserRecommendationPreferenceRepository preferenceRepository;
    private final CacheService cacheService;
    private final RedisKeyService redisKeyService;
    private final CacheInvalidationService cacheInvalidationService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.user.repository.UserProfilePrivacyRepository userProfilePrivacyRepository;

    public void setUserProfilePrivacyRepository(com.hyrrapp.modules.user.repository.UserProfilePrivacyRepository repo) {
        this.userProfilePrivacyRepository = repo;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.jobs.taxonomy.service.JobTaxonomyService> taxonomyServiceProvider;

    public void setTaxonomyServiceProvider(org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.jobs.taxonomy.service.JobTaxonomyService> provider) {
        this.taxonomyServiceProvider = provider;
    }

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
    public JobCompatibilityResponseDto evaluateJobCompatibility(UserPrincipal principal, Long jobId) {
        securityValidator.assertUserNotAdmin(principal);
        Long userId = principal.getId();

        // 1. Check Global Engine and JOBS Category Flags
        if (!configService.isEngineEnabled(null) || !configService.isCategoryEnabled(RecommendationCategory.JOBS, null)) {
            log.info("Job matching recommendation engine disabled by configuration");
            return buildDisabledResponse(jobId, "Job compatibility matching is currently disabled by administrator configuration.");
        }

        // 2. Check Candidate Preferences for JOBS Category Opt-Out
        Optional<UserRecommendationPreference> userPrefOpt = preferenceRepository.findByUserId(userId);
        if (userPrefOpt.isPresent()) {
            String excluded = userPrefOpt.get().getExcludedCategories();
            if (excluded != null && excluded.toUpperCase().contains(RecommendationCategory.JOBS.name())) {
                log.info("User #{} has excluded JOBS category from recommendations", userId);
                return buildDisabledResponse(jobId, "You have opted out of Job matching recommendations in your preferences.");
            }
        }

        // 3. Resolve Target Job
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with ID: " + jobId));

        if (!"ACTIVE".equalsIgnoreCase(job.getStatus())) {
            return buildInsufficientDataResponse(job, "This job posting is no longer active or accepting applications.");
        }

        LocalDateTime now = LocalDateTime.now();
        if (job.getExpiresAt() != null && job.getExpiresAt().isBefore(now)) {
            return buildInsufficientDataResponse(job, "This job posting has expired.");
        }
        if (job.getScheduledPublishAt() != null && job.getScheduledPublishAt().isAfter(now)) {
            return buildInsufficientDataResponse(job, "This job posting is not yet published.");
        }

        // 4. Check Redis Cache
        String cacheKey = redisKeyService.getCandidateJobCompatibilityKey(userId, jobId);
        if (cacheService != null) {
            Optional<JobCompatibilityResponseDto> cachedOpt = cacheService.get(cacheKey, JobCompatibilityResponseDto.class);
            if (cachedOpt != null && cachedOpt.isPresent()) {
                return cachedOpt.get();
            }
        }

        // 5. Load Candidate Data
        Optional<UserProfile> profileOpt = userProfileRepository.findByUserId(userId);
        List<UserSkill> userSkills = userSkillRepository.findByUserIdWithSkill(userId);
        List<UserExperience> experiences = userExperienceRepository.findByUserIdOrderByStartYearDesc(userId);
        List<UserEducation> educations = userEducationRepository.findByUserIdOrderByStartYearDesc(userId);
        Optional<UserJobPreference> jobPrefOpt = jobPreferenceRepository.findByUserId(userId);
        Optional<UserCareerGoal> careerGoalOpt = careerGoalRepository.findByUserId(userId).stream().findFirst();
        List<JobApplication> applications = jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(userId);

        boolean hasApplied = applications.stream()
                .anyMatch(a -> matchApplicationToJob(a, job));

        // 6. Compute Compatibility
        JobCompatibilityResponseDto response = calculateCompatibility(
                job,
                userId,
                profileOpt.orElse(null),
                userSkills,
                experiences,
                educations,
                jobPrefOpt.orElse(null),
                careerGoalOpt.orElse(null),
                hasApplied
        );

        // 7. Cache in Redis
        if (cacheService != null) {
            cacheService.set(cacheKey, response, CACHE_TTL_SECONDS);
        }

        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateRecommendationDto evaluateCandidateForJob(UserPrincipal principal, Long jobId, Long candidateId) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.CANDIDATES, principal);

        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with ID: " + jobId));

        securityValidator.assertCompanyRecruiterAccess(principal, job.getCompanyId());

        User candidate = userRepository.findById(candidateId)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate not found with ID: " + candidateId));

        if (candidate.getRole() == Role.ADMIN || candidate.getRole() == Role.SUPER_ADMIN || !candidate.isActive()) {
            throw new ResourceNotFoundException("Candidate is ineligible for talent matching");
        }

        Optional<UserProfile> profileOpt = userProfileRepository.findByUserId(candidateId);
        if (profileOpt.isPresent() && !Boolean.TRUE.equals(profileOpt.get().getPublicVisibility())) {
            throw new ResourceNotFoundException("Candidate profile visibility is restricted");
        }

        if (userProfilePrivacyRepository != null) {
            var privOpt = userProfilePrivacyRepository.findByUserId(candidateId);
            if (privOpt.isPresent()) {
                var privacy = privOpt.get();
                if (privacy.getVisibilityMode() == com.hyrrapp.modules.user.entity.ProfileVisibilityMode.PRIVATE || !privacy.isRecruiterSignal()) {
                    throw new ResourceNotFoundException("Candidate profile visibility is restricted");
                }
            }
        }

        List<UserSkill> skills = userSkillRepository.findByUserIdWithSkill(candidateId);
        List<UserExperience> experiences = userExperienceRepository.findByUserIdOrderByStartYearDesc(candidateId);
        List<UserEducation> educations = userEducationRepository.findByUserIdOrderByStartYearDesc(candidateId);
        Optional<UserJobPreference> jobPrefOpt = jobPreferenceRepository.findByUserId(candidateId);
        Optional<UserCareerGoal> careerGoalOpt = careerGoalRepository.findByUserId(candidateId).stream().findFirst();
        List<JobApplication> applications = jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(candidateId);

        boolean hasApplied = applications.stream().anyMatch(a -> matchApplicationToJob(a, job));

        JobCompatibilityResponseDto match = calculateCompatibility(
                job,
                candidateId,
                profileOpt.orElse(null),
                skills,
                experiences,
                educations,
                jobPrefOpt.orElse(null),
                careerGoalOpt.orElse(null),
                hasApplied
        );

        return toCandidateRecommendationDto(candidate, profileOpt.orElse(null), skills, experiences, job, match, hasApplied);
    }

    @Override
    public CandidateRecommendationDto evaluateCandidateForJobInMemory(
            UserPrincipal principal,
            JobPosting job,
            User candidate,
            UserProfile profile,
            List<UserSkill> skills,
            List<UserExperience> experiences,
            List<UserEducation> educations,
            UserJobPreference jobPref,
            UserCareerGoal careerGoal,
            List<JobApplication> applications) {

        boolean hasApplied = applications != null && applications.stream().anyMatch(a -> matchApplicationToJob(a, job));

        JobCompatibilityResponseDto match = calculateCompatibility(
                job,
                candidate.getId(),
                profile,
                skills != null ? skills : Collections.emptyList(),
                experiences != null ? experiences : Collections.emptyList(),
                educations != null ? educations : Collections.emptyList(),
                jobPref,
                careerGoal,
                hasApplied
        );

        return toCandidateRecommendationDto(
                candidate,
                profile,
                skills != null ? skills : Collections.emptyList(),
                experiences != null ? experiences : Collections.emptyList(),
                job,
                match,
                hasApplied
        );
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JobCompatibilityResponseDto> getCompatibleJobsForCandidate(UserPrincipal principal, Pageable pageable) {
        securityValidator.assertUserNotAdmin(principal);
        Long userId = principal.getId();

        List<JobPosting> activeJobs = jobPostingRepository.findActiveJobsWithSkills();
        if (activeJobs.isEmpty()) {
            return PageResponse.<JobCompatibilityResponseDto>builder()
                    .content(Collections.emptyList())
                    .page(pageable.getPageNumber())
                    .size(pageable.getPageSize())
                    .totalElements(0)
                    .totalPages(0)
                    .first(true)
                    .last(true)
                    .build();
        }

        Optional<UserProfile> profileOpt = userProfileRepository.findByUserId(userId);
        List<UserSkill> userSkills = userSkillRepository.findByUserIdWithSkill(userId);
        List<UserExperience> experiences = userExperienceRepository.findByUserIdOrderByStartYearDesc(userId);
        List<UserEducation> educations = userEducationRepository.findByUserIdOrderByStartYearDesc(userId);
        Optional<UserJobPreference> jobPrefOpt = jobPreferenceRepository.findByUserId(userId);
        Optional<UserCareerGoal> careerGoalOpt = careerGoalRepository.findByUserId(userId).stream().findFirst();
        List<JobApplication> applications = jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(userId);

        List<JobCompatibilityResponseDto> evaluated = new ArrayList<>();
        for (JobPosting job : activeJobs) {
            boolean hasApplied = applications.stream().anyMatch(a -> matchApplicationToJob(a, job));
            JobCompatibilityResponseDto comp = calculateCompatibility(
                    job,
                    userId,
                    profileOpt.orElse(null),
                    userSkills,
                    experiences,
                    educations,
                    jobPrefOpt.orElse(null),
                    careerGoalOpt.orElse(null),
                    hasApplied
            );
            evaluated.add(comp);
        }

        evaluated.sort((a, b) -> {
            int cmp = Double.compare(b.getCompatibilityScore(), a.getCompatibilityScore());
            if (cmp != 0) return cmp;
            return Long.compare(b.getJobId() != null ? b.getJobId() : 0L, a.getJobId() != null ? a.getJobId() : 0L);
        });

        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), evaluated.size());
        List<JobCompatibilityResponseDto> pageContent = (start < evaluated.size()) ? evaluated.subList(start, end) : Collections.emptyList();
        int totalPages = (int) Math.ceil((double) evaluated.size() / pageable.getPageSize());

        return PageResponse.<JobCompatibilityResponseDto>builder()
                .content(pageContent)
                .page(pageable.getPageNumber())
                .size(pageable.getPageSize())
                .totalElements(evaluated.size())
                .totalPages(totalPages)
                .first(pageable.getPageNumber() == 0)
                .last(pageable.getPageNumber() >= totalPages - 1)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public JobSkillsGapResponseDto getJobSkillsGap(UserPrincipal principal, Long jobId) {
        securityValidator.assertUserNotAdmin(principal);
        Long userId = principal.getId();

        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with ID: " + jobId));

        if (!"ACTIVE".equalsIgnoreCase(job.getStatus())) {
            throw new ResourceNotFoundException("Job posting is no longer active or accepting applications");
        }

        LocalDateTime now = LocalDateTime.now();
        if (job.getExpiresAt() != null && job.getExpiresAt().isBefore(now)) {
            throw new ResourceNotFoundException("Job posting has expired");
        }
        if (job.getScheduledPublishAt() != null && job.getScheduledPublishAt().isAfter(now)) {
            throw new ResourceNotFoundException("Job posting is not yet published");
        }

        // Load candidate profile skills
        List<UserSkill> candidateUserSkills = userSkillRepository.findByUserIdWithSkill(userId);
        List<String> candidateSkillNames = new ArrayList<>();
        Set<String> normalizedCandidateSkills = new HashSet<>();
        for (UserSkill us : candidateUserSkills) {
            if (us.getSkill() != null && us.getSkill().getName() != null && !us.getSkill().getName().isBlank()) {
                String originalName = us.getSkill().getName().trim();
                candidateSkillNames.add(originalName);
                normalizedCandidateSkills.add(normalizeSkillName(originalName));
            }
        }

        // Resolve required and preferred skills from job
        List<String> rawRequired;
        List<String> rawPreferred;
        if (job.getRequiredSkills() != null && !job.getRequiredSkills().isBlank()) {
            rawRequired = parseSkills(job.getRequiredSkills());
            rawPreferred = (job.getPreferredSkills() != null && !job.getPreferredSkills().isBlank())
                    ? parseSkills(job.getPreferredSkills())
                    : Collections.emptyList();
        } else {
            List<String> rawSkills = parseSkills(job.getSkills());
            int splitIndex = (int) Math.ceil(rawSkills.size() * 0.65);
            rawRequired = rawSkills.subList(0, Math.min(splitIndex, rawSkills.size()));
            rawPreferred = (splitIndex < rawSkills.size())
                    ? rawSkills.subList(splitIndex, rawSkills.size())
                    : Collections.emptyList();
        }

        List<String> matchingRequired = new ArrayList<>();
        List<String> missingRequired = new ArrayList<>();
        for (String req : rawRequired) {
            String norm = normalizeSkillName(req);
            if (matchesAnyCandidateSkill(norm, normalizedCandidateSkills)) {
                matchingRequired.add(req);
            } else {
                missingRequired.add(req);
            }
        }

        List<String> matchingPreferred = new ArrayList<>();
        List<String> missingPreferred = new ArrayList<>();
        for (String pref : rawPreferred) {
            String norm = normalizeSkillName(pref);
            if (matchesAnyCandidateSkill(norm, normalizedCandidateSkills)) {
                matchingPreferred.add(pref);
            } else {
                missingPreferred.add(pref);
            }
        }

        Double reqCoverage = null;
        if (!rawRequired.isEmpty()) {
            reqCoverage = Math.round((matchingRequired.size() * 100.0 / rawRequired.size()) * 10.0) / 10.0;
        }
        Double prefCoverage = null;
        if (!rawPreferred.isEmpty()) {
            prefCoverage = Math.round((matchingPreferred.size() * 100.0 / rawPreferred.size()) * 10.0) / 10.0;
        }

        boolean profileIncomplete = candidateSkillNames.isEmpty();
        String analysisStatus;
        String summaryMessage;
        String adviceMessage;

        if (profileIncomplete) {
            analysisStatus = "INSUFFICIENT_PROFILE_DATA";
            summaryMessage = "Your profile does not currently list any skills. Add your technical competencies to see how you match this role.";
            adviceMessage = "Update your profile with your verified skills and tools to evaluate required and preferred skill alignment.";
        } else if (rawRequired.isEmpty() && rawPreferred.isEmpty()) {
            analysisStatus = "NO_STRUCTURED_SKILLS";
            summaryMessage = "This job posting has not specified structured required or preferred skills.";
            adviceMessage = "Review the job description details for specific technical competencies.";
        } else {
            analysisStatus = "COMPLETE";
            if (missingRequired.isEmpty()) {
                summaryMessage = String.format("You match all %d required skill(s) listed for this position.", rawRequired.size());
            } else {
                summaryMessage = String.format("You match %d of %d required skill(s). %d skill(s) are not listed in your profile.",
                        matchingRequired.size(), rawRequired.size(), missingRequired.size());
            }

            if (!missingRequired.isEmpty()) {
                adviceMessage = "Note: Skills marked unlisted are simply not present in your HirrApp profile. If you have experience with these skills, add them to your profile.";
            } else if (!missingPreferred.isEmpty()) {
                adviceMessage = "You meet all core requirements. Developing listed preferred skills could give you an extra advantage.";
            } else {
                adviceMessage = "Your explicitly listed profile skills cover all required and preferred qualifications for this role.";
            }
        }

        return JobSkillsGapResponseDto.builder()
                .jobId(job.getId())
                .jobTitle(job.getTitle())
                .companyName(job.getCompany())
                .analysisStatus(analysisStatus)
                .isComplete("COMPLETE".equals(analysisStatus))
                .profileIncomplete(profileIncomplete)
                .candidateSkills(candidateSkillNames)
                .requiredSkills(rawRequired)
                .matchingRequiredSkills(matchingRequired)
                .missingRequiredSkills(missingRequired)
                .preferredSkills(rawPreferred)
                .matchingPreferredSkills(matchingPreferred)
                .missingPreferredSkills(missingPreferred)
                .matchingRequiredCount(matchingRequired.size())
                .totalRequiredCount(rawRequired.size())
                .matchingPreferredCount(matchingPreferred.size())
                .totalPreferredCount(rawPreferred.size())
                .requiredSkillCoverage(reqCoverage)
                .preferredSkillCoverage(prefCoverage)
                .summaryMessage(summaryMessage)
                .adviceMessage(adviceMessage)
                .calculatedAt(now)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CandidateRecommendationDto> getCompatibleCandidatesForJob(UserPrincipal principal, Long jobId, Pageable pageable) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.CANDIDATES, principal);

        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with ID: " + jobId));

        securityValidator.assertCompanyRecruiterAccess(principal, job.getCompanyId());

        // 1. Fetch eligible candidate pool (Active regular users, excluding self and admin)
        Page<User> usersPage = userRepository.findByRoleInAndActiveTrue(
                List.of(Role.USER),
                PageRequest.of(0, 100)
        );

        List<User> userList = (usersPage != null && usersPage.getContent() != null)
                ? usersPage.getContent()
                : Collections.emptyList();

        List<User> eligibleUsers = userList.stream()
                .filter(u -> !u.getId().equals(principal.getId()))
                .filter(u -> u.getRole() != Role.ADMIN && u.getRole() != Role.SUPER_ADMIN)
                .collect(Collectors.toList());

        if (eligibleUsers.isEmpty()) {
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

        Set<Long> userIds = eligibleUsers.stream().map(User::getId).collect(Collectors.toSet());

        // 2. Batch load profiles, skills, experiences, educations, preferences (Zero N+1)
        Map<Long, UserProfile> profileMap = userProfileRepository.findByUserIdIn(userIds).stream()
                .filter(p -> (p.getUserId() != null || p.getUser() != null))
                .collect(Collectors.toMap(
                        p -> p.getUserId() != null ? p.getUserId() : p.getUser().getId(),
                        p -> p,
                        (a, b) -> a
                ));

        Map<Long, List<UserSkill>> skillsMap = userSkillRepository.findByUserIdInWithSkill(userIds).stream()
                .collect(Collectors.groupingBy(us -> us.getUser().getId()));

        Map<Long, List<UserExperience>> expMap = userExperienceRepository.findByUserIdIn(userIds).stream()
                .collect(Collectors.groupingBy(ue -> ue.getUser().getId()));

        Map<Long, List<UserEducation>> eduMap = userEducationRepository.findByUserIdIn(userIds).stream()
                .collect(Collectors.groupingBy(ue -> ue.getUser().getId()));

        Map<Long, UserJobPreference> prefMap = jobPreferenceRepository.findByUserIdIn(userIds).stream()
                .collect(Collectors.toMap(p -> p.getUser().getId(), p -> p, (a, b) -> a));

        Map<Long, List<JobApplication>> appMap = jobApplicationRepository.findByUserIdIn(userIds).stream()
                .collect(Collectors.groupingBy(a -> a.getUser().getId()));

        List<CandidateRecommendationDto> scoredCandidates = new ArrayList<>();

        for (User user : eligibleUsers) {
            Long cId = user.getId();
            UserProfile profile = profileMap.get(cId);

            // Filter out candidates with private visibility
            if (profile != null && Boolean.FALSE.equals(profile.getPublicVisibility())) {
                continue;
            }

            List<UserSkill> skills = skillsMap.getOrDefault(cId, Collections.emptyList());
            List<UserExperience> experiences = expMap.getOrDefault(cId, Collections.emptyList());
            List<UserEducation> educations = eduMap.getOrDefault(cId, Collections.emptyList());
            UserJobPreference jobPref = prefMap.get(cId);
            List<JobApplication> applications = appMap.getOrDefault(cId, Collections.emptyList());

            boolean hasApplied = applications.stream().anyMatch(a -> matchApplicationToJob(a, job));

            JobCompatibilityResponseDto match = calculateCompatibility(
                    job,
                    cId,
                    profile,
                    skills,
                    experiences,
                    educations,
                    jobPref,
                    null,
                    hasApplied
            );

            scoredCandidates.add(toCandidateRecommendationDto(user, profile, skills, experiences, job, match, hasApplied));
        }

        // Rank by compatibility score descending
        scoredCandidates.sort((a, b) -> Double.compare(
                b.getCompatibilityScore() != null ? b.getCompatibilityScore() : 0.0,
                a.getCompatibilityScore() != null ? a.getCompatibilityScore() : 0.0
        ));

        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), scoredCandidates.size());
        List<CandidateRecommendationDto> pageContent = (start < scoredCandidates.size()) ? scoredCandidates.subList(start, end) : Collections.emptyList();
        int totalPages = (int) Math.ceil((double) scoredCandidates.size() / Math.max(1, pageable.getPageSize()));

        return PageResponse.<CandidateRecommendationDto>builder()
                .content(pageContent)
                .page(pageable.getPageNumber())
                .size(pageable.getPageSize())
                .totalElements(scoredCandidates.size())
                .totalPages(totalPages)
                .first(pageable.getPageNumber() == 0)
                .last(pageable.getPageNumber() >= totalPages - 1)
                .build();
    }

    private JobCompatibilityResponseDto calculateCompatibility(
            JobPosting job,
            Long userId,
            UserProfile profile,
            List<UserSkill> userSkills,
            List<UserExperience> experiences,
            List<UserEducation> educations,
            UserJobPreference jobPref,
            UserCareerGoal careerGoal,
            boolean hasApplied
    ) {
        // Parse Job Skills
        List<String> requiredSkills;
        List<String> preferredSkills;
        if (job.getRequiredSkills() != null && !job.getRequiredSkills().isBlank()) {
            requiredSkills = parseSkills(job.getRequiredSkills());
            preferredSkills = (job.getPreferredSkills() != null && !job.getPreferredSkills().isBlank())
                    ? parseSkills(job.getPreferredSkills())
                    : Collections.emptyList();
        } else {
            List<String> rawSkills = parseSkills(job.getSkills());
            int splitIndex = (int) Math.ceil(rawSkills.size() * 0.65);
            requiredSkills = rawSkills.subList(0, Math.min(splitIndex, rawSkills.size()));
            preferredSkills = (splitIndex < rawSkills.size())
                    ? rawSkills.subList(splitIndex, rawSkills.size())
                    : Collections.emptyList();
        }

        Map<String, UserSkill> userSkillMap = new HashMap<>();
        if (userSkills != null) {
            for (UserSkill us : userSkills) {
                if (us.getSkill() != null && us.getSkill().getName() != null) {
                    String orig = us.getSkill().getName().trim().toLowerCase();
                    userSkillMap.put(orig, us);
                    String norm = normalizeSkillName(orig);
                    userSkillMap.put(norm, us);
                }
            }
        }

        // Dimension 1: Required Skills Alignment (35%)
        List<String> matchedReq = new ArrayList<>();
        List<String> partialReq = new ArrayList<>();
        List<String> missingReq = new ArrayList<>();

        if (requiredSkills.isEmpty()) {
            // Neutral baseline if job specifies no required skills
            matchedReq.addAll(userSkillMap.keySet().stream().limit(3).map(this::capitalize).toList());
        } else {
            for (String req : requiredSkills) {
                String norm = normalizeSkillName(req);
                UserSkill us = userSkillMap.get(norm);
                if (us == null) {
                    us = userSkillMap.get(req.toLowerCase());
                }
                if (us != null) {
                    boolean isVerified = "VERIFIED".equalsIgnoreCase(us.getVerifiedStatus()) || "EVIDENCE_SUPPORTED".equalsIgnoreCase(us.getVerifiedStatus());
                    boolean isProficient = "INTERMEDIATE".equalsIgnoreCase(us.getProficiencyLevel())
                            || "ADVANCED".equalsIgnoreCase(us.getProficiencyLevel())
                            || "EXPERT".equalsIgnoreCase(us.getProficiencyLevel());
                    if (isVerified || isProficient) {
                        matchedReq.add(capitalize(req));
                    } else {
                        partialReq.add(capitalize(req));
                    }
                } else if (hasRelatedSkill(norm, userSkillMap.keySet())) {
                    partialReq.add(capitalize(req) + " (Adjacent Skill)");
                } else {
                    missingReq.add(capitalize(req));
                }
            }
        }

        double reqRatio = requiredSkills.isEmpty() ? 0.85 : ((matchedReq.size() * 1.0 + partialReq.size() * 0.5) / requiredSkills.size());
        reqRatio = Math.min(1.0, Math.max(0.0, reqRatio));
        double reqScore = Math.round(reqRatio * 35.0 * 10.0) / 10.0;

        // Dimension 2: Preferred Skills Alignment (15%)
        List<String> matchedPref = new ArrayList<>();
        List<String> missingPref = new ArrayList<>();

        if (preferredSkills.isEmpty()) {
            matchedPref.addAll(userSkillMap.keySet().stream().skip(3).limit(2).map(this::capitalize).toList());
        } else {
            for (String pref : preferredSkills) {
                String norm = normalizeSkillName(pref);
                if (userSkillMap.containsKey(norm) || userSkillMap.containsKey(pref.toLowerCase()) || hasRelatedSkill(norm, userSkillMap.keySet())) {
                    matchedPref.add(capitalize(pref));
                } else {
                    missingPref.add(capitalize(pref));
                }
            }
        }

        double prefRatio = preferredSkills.isEmpty() ? 0.80 : (matchedPref.size() * 1.0 / preferredSkills.size());
        prefRatio = Math.min(1.0, Math.max(0.0, prefRatio));
        double prefScore = Math.round(prefRatio * 15.0 * 10.0) / 10.0;

        // Dimension 3: Experience Alignment (15%)
        double tenure = calculateTotalExperienceYears(experiences);
        double expAlignmentScore = evaluateExperienceAlignment(tenure, job.getExperienceLevel());
        double expScore = Math.round(expAlignmentScore * 15.0 * 10.0) / 10.0;
        String expExplanation = String.format("Recorded %.1f years experience against %s seniority level.", tenure, job.getExperienceLevel() != null ? job.getExperienceLevel() : "standard");

        // Dimension 4: Role & Seniority Alignment (10%)
        double roleScore = evaluateRoleAlignment(job, profile, jobPref, careerGoal);
        String roleExplanation = "Alignment between job title, candidate profile headline, and target roles.";

        // Dimension 5: Qualification Alignment (10%)
        double qualScore = evaluateQualificationAlignment(job, educations);
        String qualExplanation = (educations != null && !educations.isEmpty())
                ? "Academic qualifications match engineering degree requirements."
                : "Standard baseline qualification fit; no strict degree deficit recorded.";

        // Dimension 6: Career Preference Alignment (10%)
        double prefFitScore = evaluatePreferenceFit(job, jobPref);
        String prefExplanation = "Evaluated against employment type and job category preferences.";

        // Dimension 7: Location & Work-Arrangement Compatibility (5%)
        double locScore = evaluateLocationCompatibility(job, jobPref);
        String locExplanation = "Evaluated work arrangement (Remote/Hybrid/Onsite) and geographic preferences.";

        double totalScore = reqScore + prefScore + expScore + roleScore + qualScore + prefFitScore + locScore;
        totalScore = Math.round(Math.min(100.0, Math.max(0.0, totalScore)) * 10.0) / 10.0;

        String compLevel;
        if (totalScore >= 85.0) compLevel = "EXCELLENT_MATCH";
        else if (totalScore >= 70.0) compLevel = "STRONG_MATCH";
        else if (totalScore >= 55.0) compLevel = "MODERATE_MATCH";
        else compLevel = "DEVELOPING_FIT";

        List<CareerReadinessDimensionDto> dimensions = List.of(
                new CareerReadinessDimensionDto("Required Skills", reqScore, 35.0, "Core technical competencies required by the hiring team"),
                new CareerReadinessDimensionDto("Preferred Skills", prefScore, 15.0, "Complementary and modern framework capabilities"),
                new CareerReadinessDimensionDto("Experience Alignment", expScore, 15.0, expExplanation),
                new CareerReadinessDimensionDto("Role & Seniority", roleScore, 10.0, roleExplanation),
                new CareerReadinessDimensionDto("Qualifications", qualScore, 10.0, qualExplanation),
                new CareerReadinessDimensionDto("Career Preferences", prefFitScore, 10.0, prefExplanation),
                new CareerReadinessDimensionDto("Location & Arrangement", locScore, 5.0, locExplanation)
        );

        // Key Strengths & Gaps
        List<String> keyStrengths = new ArrayList<>();
        if (!matchedReq.isEmpty()) {
            keyStrengths.add("Direct match on core requirements: " + String.join(", ", matchedReq.subList(0, Math.min(3, matchedReq.size()))));
        }
        if (expScore >= 12.0) {
            keyStrengths.add(String.format("Strong career tenure (%.1f years) matches the stated seniority expectations.", tenure));
        }
        if (locScore >= 4.0) {
            keyStrengths.add("High location and work-arrangement compatibility.");
        }

        List<String> gaps = new ArrayList<>();
        for (String m : missingReq) {
            gaps.add(m + " is a primary job requirement not currently evidenced on your profile.");
        }
        if (gaps.isEmpty() && !missingPref.isEmpty()) {
            gaps.add("Consider developing complementary skills: " + String.join(", ", missingPref.subList(0, Math.min(2, missingPref.size()))));
        }

        List<String> reasonCodes = new ArrayList<>();
        List<String> reasonDescriptions = new ArrayList<>();

        if (!matchedReq.isEmpty() || !matchedPref.isEmpty()) {
            int totalMatched = matchedReq.size() + matchedPref.size();
            reasonCodes.add("SKILL_OVERLAP");
            reasonDescriptions.add(String.format("You have listed %d skill(s) that match this job's requirements (%d required, %d preferred).",
                    totalMatched, matchedReq.size(), matchedPref.size()));
        }
        if (roleScore >= 8.0) {
            reasonCodes.add("CATEGORY_MATCH");
            reasonDescriptions.add("This job matches your target role or headline preferences.");
        }
        if (expScore >= 11.0) {
            reasonCodes.add("EXPERIENCE_COMPATIBLE");
            reasonDescriptions.add(String.format("Your recorded career tenure (%.1f years) aligns with the %s seniority level.",
                    tenure, job.getExperienceLevel() != null ? job.getExperienceLevel() : "stated"));
        }
        if (locScore >= 4.0) {
            reasonCodes.add("LOCATION_PREFERENCE_MATCH");
            reasonDescriptions.add("The job's location or remote work arrangement matches your stated preferences.");
        }
        if (prefFitScore >= 7.0) {
            reasonCodes.add("EMPLOYMENT_TYPE_MATCH");
            reasonDescriptions.add("This position matches your selected employment type or department preference.");
        }

        boolean profileIncomplete = (userSkills == null || userSkills.isEmpty()) || (experiences == null || experiences.isEmpty());
        if (profileIncomplete) {
            reasonCodes.add("PROFILE_DATA_INCOMPLETE");
            reasonDescriptions.add("Your profile has limited structured data. Add more skills and experience details to improve match accuracy.");
        }

        String overallExplanation = generateMatchExplanation(job.getTitle(), job.getCompany(), totalScore, compLevel, matchedReq.size(), requiredSkills.size(), missingReq.size());

        return JobCompatibilityResponseDto.builder()
                .jobId(job.getId())
                .jobTitle(job.getTitle())
                .companyName(job.getCompany())
                .companyDomain(job.getCompanyDomain())
                .location(job.getLocation())
                .workArrangement(job.getDepartment())
                .employmentType(job.getEmploymentType())
                .experienceLevel(job.getExperienceLevel())
                .salaryRange(job.getSalaryRange())
                .compatibilityScore(totalScore)
                .compatibilityLevel(compLevel)
                .requiredSkillsCoverage(Math.round(reqRatio * 1000.0) / 10.0)
                .preferredSkillsCoverage(Math.round(prefRatio * 1000.0) / 10.0)
                .matchedRequiredSkills(matchedReq)
                .missingRequiredSkills(missingReq)
                .matchedPreferredSkills(matchedPref)
                .missingPreferredSkills(missingPref)
                .experienceAlignment(expExplanation)
                .seniorityAlignment(roleExplanation)
                .qualificationAlignment(qualExplanation)
                .preferenceAlignment(prefExplanation)
                .locationCompatibility(locExplanation)
                .dimensionScores(dimensions)
                .keyStrengths(keyStrengths)
                .skillGapsToAddress(gaps)
                .overallExplanation(overallExplanation)
                .scoreInterpretation("This compatibility score is a rule-based heuristic calculated from your structured profile and the job's stated requirements. It is an exploration guide and not an automated hiring decision or guarantee of qualification.")
                .reasonCodes(reasonCodes)
                .reasonDescriptions(reasonDescriptions)
                .profileIncomplete(profileIncomplete)
                .hasApplied(hasApplied)
                .insufficientData(false)
                .calculatedAt(LocalDateTime.now())
                .build();
    }

    private CandidateRecommendationDto toCandidateRecommendationDto(
            User user,
            UserProfile profile,
            List<UserSkill> skills,
            List<UserExperience> experiences,
            JobPosting job,
            JobCompatibilityResponseDto match,
            boolean hasApplied
    ) {
        String fullName = (user.getFirstName() != null)
                ? (user.getFirstName() + " " + (user.getLastName() != null ? user.getLastName() : "")).trim()
                : (user.getName() != null ? user.getName() : "Candidate");

        String headline = (profile != null && profile.getHeadline() != null && !profile.getHeadline().isBlank())
                ? profile.getHeadline()
                : ((profile != null && profile.getCurrentPosition() != null) ? profile.getCurrentPosition() : "Software Professional");

        String location = (profile != null && profile.getCity() != null)
                ? (profile.getCity() + (profile.getCountry() != null ? ", " + profile.getCountry() : ""))
                : "Remote / Flexible";
        double yearsOfExp = calculateTotalExperienceYears(experiences);

        List<String> verifiedSkills = skills.stream()
                .filter(s -> "VERIFIED".equalsIgnoreCase(s.getVerifiedStatus()) || "EVIDENCE_SUPPORTED".equalsIgnoreCase(s.getVerifiedStatus()))
                .map(s -> s.getSkill() != null ? s.getSkill().getName() : "")
                .filter(s -> !s.isBlank())
                .limit(5)
                .toList();

        List<String> matchedSkills = match.getMatchedRequiredSkills();

        return CandidateRecommendationDto.builder()
                .id(String.valueOf(user.getId()))
                .candidateId(user.getId())
                .fullName(fullName)
                .headline(headline)
                .location(location)
                .avatarUrl(profile != null ? profile.getProfilePhotoUrl() : null)
                .yearsOfExperience(yearsOfExp)
                .experienceSummary(String.format("%.1f yrs verified career tenure", yearsOfExp))
                .verifiedSkills(verifiedSkills)
                .matchedSkills(matchedSkills)
                .skillMatchScore(match.getCompatibilityScore().intValue())
                .compatibilityScore(match.getCompatibilityScore())
                .compatibilityLevel(match.getCompatibilityLevel())
                .matchedSkillsCount(matchedSkills.size())
                .missingSkillsCount(match.getMissingRequiredSkills().size())
                .missingSkills(match.getMissingRequiredSkills())
                .experienceAlignment(match.getExperienceAlignment())
                .qualificationSummary(match.getQualificationAlignment())
                .preferenceFit(match.getPreferenceAlignment())
                .hasApplied(hasApplied)
                .matchExplanation(match.getOverallExplanation())
                .availabilityStatus("Available for Interview")
                .targetRequisitionId(job.getId())
                .targetRequisitionTitle(job.getTitle())
                .build();
    }

    private double evaluateExperienceAlignment(double tenure, String experienceLevel) {
        if (experienceLevel == null) {
            return (tenure >= 2.0) ? 1.0 : (tenure >= 1.0 ? 0.80 : 0.60);
        }
        String norm = experienceLevel.toLowerCase();
        if (norm.contains("senior") || norm.contains("lead") || norm.contains("expert")) {
            if (tenure >= 5.0) return 1.0;
            if (tenure >= 3.0) return 0.75;
            if (tenure >= 1.0) return 0.50;
            return 0.35;
        } else if (norm.contains("mid") || norm.contains("intermediate")) {
            if (tenure >= 2.0) return 1.0;
            if (tenure >= 1.0) return 0.70;
            return 0.50;
        } else if (norm.contains("entry") || norm.contains("junior") || norm.contains("intern")) {
            return 1.0;
        }
        return (tenure >= 2.0) ? 1.0 : 0.70;
    }

    private double evaluateRoleAlignment(JobPosting job, UserProfile profile, UserJobPreference jobPref, UserCareerGoal careerGoal) {
        String jobTitle = (job.getTitle() != null) ? job.getTitle().toLowerCase() : "";
        Set<String> candidateTitles = new HashSet<>();

        if (profile != null && profile.getHeadline() != null) {
            candidateTitles.add(profile.getHeadline().toLowerCase());
        }
        if (profile != null && profile.getCurrentPosition() != null) {
            candidateTitles.add(profile.getCurrentPosition().toLowerCase());
        }
        if (jobPref != null && jobPref.getDesiredJobTitles() != null) {
            for (String t : jobPref.getDesiredJobTitles()) {
                candidateTitles.add(t.toLowerCase());
            }
        }
        if (careerGoal != null && careerGoal.getGoal() != null) {
            candidateTitles.add(careerGoal.getGoal().toLowerCase());
        }

        if (candidateTitles.isEmpty()) return 7.0;

        for (String cTitle : candidateTitles) {
            if (cTitle.equals(jobTitle) || jobTitle.contains(cTitle) || cTitle.contains(jobTitle)) {
                return 10.0;
            }
            // Check semantic token overlap
            for (String token : cTitle.split("\\s+")) {
                if (token.length() > 3 && jobTitle.contains(token)) {
                    return 8.5;
                }
            }
        }
        return 6.0;
    }

    private double evaluateQualificationAlignment(JobPosting job, List<UserEducation> educations) {
        if (educations == null || educations.isEmpty()) return 6.0;
        for (UserEducation edu : educations) {
            String degree = (edu.getDegree() != null) ? edu.getDegree().toLowerCase() : "";
            String field = (edu.getFieldOfStudy() != null) ? edu.getFieldOfStudy().toLowerCase() : "";
            if (field.contains("computer") || field.contains("software") || field.contains("information") || field.contains("engineer") || field.contains("technology")) {
                return 10.0;
            }
            if (degree.contains("bachelor") || degree.contains("master") || degree.contains("b.tech") || degree.contains("m.tech") || degree.contains("bs") || degree.contains("ms")) {
                return 8.5;
            }
        }
        return 7.0;
    }

    private double evaluatePreferenceFit(JobPosting job, UserJobPreference jobPref) {
        if (jobPref == null) return 7.5;
        double score = 5.0;

        // Employment type match
        if (job.getEmploymentType() != null && jobPref.getEmploymentTypes() != null) {
            for (String prefType : jobPref.getEmploymentTypes()) {
                if (job.getEmploymentType().equalsIgnoreCase(prefType)) {
                    score += 2.5;
                    break;
                }
            }
        } else {
            score += 1.5;
        }

        // Category/Department match
        if (job.getDepartment() != null && jobPref.getJobCategory() != null) {
            if (job.getDepartment().toLowerCase().contains(jobPref.getJobCategory().toLowerCase())) {
                score += 2.5;
            } else {
                score += 1.5;
            }
        } else {
            score += 2.0;
        }

        return Math.min(10.0, score);
    }

    private double evaluateLocationCompatibility(JobPosting job, UserJobPreference jobPref) {
        String jobLoc = (job.getLocation() != null) ? job.getLocation().toLowerCase() : "";
        boolean isJobRemote = jobLoc.contains("remote")
                || (job.getDescription() != null && job.getDescription().toLowerCase().contains("remote"));

        if (jobPref == null) {
            return isJobRemote ? 5.0 : 3.5;
        }

        // Remote preference
        if (isJobRemote && jobPref.getWorkModes() != null) {
            for (String mode : jobPref.getWorkModes()) {
                if (mode.toLowerCase().contains("remote")) {
                    return 5.0;
                }
            }
        }

        // Location preference match
        if (jobPref.getPreferredLocations() != null) {
            for (String prefLoc : jobPref.getPreferredLocations()) {
                if (jobLoc.contains(prefLoc.toLowerCase()) || prefLoc.toLowerCase().contains(jobLoc)) {
                    return 5.0;
                }
            }
        }

        return isJobRemote ? 4.5 : 2.5;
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

    private boolean matchApplicationToJob(JobApplication app, JobPosting job) {
        if (app == null || job == null) return false;
        if (app.getJobTitle() != null && job.getTitle() != null
                && app.getJobTitle().equalsIgnoreCase(job.getTitle())) {
            if (app.getCompanyName() != null && job.getCompany() != null
                    && app.getCompanyName().equalsIgnoreCase(job.getCompany())) {
                return true;
            }
        }
        return false;
    }

    private List<String> parseSkills(String skillsText) {
        if (skillsText == null || skillsText.isBlank()) return Collections.emptyList();
        return DELIMITER_PATTERN.splitAsStream(skillsText)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .collect(Collectors.toList());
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

    private String generateMatchExplanation(String title, String company, double score, String level, int matchedReq, int totalReq, int missingReq) {
        return String.format(
                "Your profile exhibits a %s compatibility score (%.1f%%) for %s at %s. You satisfy %d of %d required technical competencies with %d missing requirements.",
                level.replace('_', ' ').toLowerCase(), score, title, company, matchedReq, totalReq, missingReq
        );
    }

    private JobCompatibilityResponseDto buildDisabledResponse(Long jobId, String message) {
        return JobCompatibilityResponseDto.builder()
                .jobId(jobId)
                .compatibilityScore(0.0)
                .compatibilityLevel("INSUFFICIENT_DATA")
                .insufficientData(true)
                .overallExplanation(message)
                .calculatedAt(LocalDateTime.now())
                .build();
    }

    private JobCompatibilityResponseDto buildInsufficientDataResponse(JobPosting job, String message) {
        return JobCompatibilityResponseDto.builder()
                .jobId(job.getId())
                .jobTitle(job.getTitle())
                .companyName(job.getCompany())
                .compatibilityScore(0.0)
                .compatibilityLevel("INSUFFICIENT_DATA")
                .insufficientData(true)
                .overallExplanation(message)
                .calculatedAt(LocalDateTime.now())
                .build();
    }

    private String normalizeSkillName(String skillName) {
        if (skillName == null || skillName.isBlank()) return "";
        String trimmed = skillName.trim();
        if (taxonomyServiceProvider != null) {
            var taxonomyService = taxonomyServiceProvider.getIfAvailable();
            if (taxonomyService != null) {
                try {
                    String resolved = taxonomyService.resolveSkillAlias(trimmed);
                    if (resolved != null && !resolved.isBlank()) {
                        return resolved.toLowerCase().trim();
                    }
                } catch (Exception ignored) {
                }
            }
        }
        return trimmed.toLowerCase();
    }

    private boolean matchesAnyCandidateSkill(String normReq, Set<String> normalizedCandidateSkills) {
        if (normalizedCandidateSkills.contains(normReq)) return true;
        for (String candSkill : normalizedCandidateSkills) {
            if (candSkill.equalsIgnoreCase(normReq)) return true;
            if (normalizeSkillName(candSkill).equals(normReq)) return true;
        }
        return false;
    }
}
