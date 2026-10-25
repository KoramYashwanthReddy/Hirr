package com.hyrrapp.modules.recommendation.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recommendation.dto.HiringActionOverviewDto;
import com.hyrrapp.modules.recommendation.dto.HiringActionRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.CreateRecruiterTaskRequest;
import com.hyrrapp.modules.recommendation.dto.request.HiringActionFilterRequest;
import com.hyrrapp.modules.recommendation.entity.RecommendationFeedback;
import com.hyrrapp.modules.recommendation.entity.RecruiterTask;
import com.hyrrapp.modules.recommendation.enums.*;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.repository.RecruiterTaskRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.HiringActionRecommendationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Production implementation of Module 19: Recruiter Productivity & Hiring Action Recommendation Engine.
 *
 * Discovers, prioritizes, and explains pending recruitment workflow obligations based strictly on:
 * - Real job applications awaiting review
 * - Completed interviews awaiting evaluation feedback
 * - Candidates progressing to Interview stage lacking scheduled rounds
 * - Post-interview hiring decisions
 * - Imminent interview events and closing deadlines
 * - Pipeline bottlenecks and low-volume job postings
 * - Recruiter workspace tasks
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class HiringActionRecommendationServiceImpl implements HiringActionRecommendationService {

    private final RecommendationSecurityValidator securityValidator;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserRepository userRepository;
    private final JobPostingRepository jobPostingRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final ApplicationRecruiterAuthorization applicationRecruiterAuthorization;
    private final InterviewRepository interviewRepository;
    private final InterviewEvaluationRepository interviewEvaluationRepository;
    private final RecruiterTaskRepository recruiterTaskRepository;
    private final RecommendationFeedbackRepository feedbackRepository;
    private final CacheService cacheService;
    private final RedisKeyService redisKeyService;
    private final CacheInvalidationService cacheInvalidationService;

    private static final long ACTIONS_CACHE_TTL_SECONDS = 900; // 15 minutes
    private static final long OVERVIEW_CACHE_TTL_SECONDS = 600; // 10 minutes

    @Override
    @Transactional(readOnly = true)
    public PageResponse<HiringActionRecommendationDto> getRecommendedHiringActions(
            UserPrincipal principal,
            HiringActionFilterRequest filter
    ) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.HIRING_ACTIONS, principal);
        Company company = resolveRecruiterCompany(principal);

        final HiringActionFilterRequest req = (filter != null) ? filter : HiringActionFilterRequest.builder().build();

        Long companyId = (company != null) ? company.getId() : null;
        String filterHash = req.generateFilterHash();
        String cacheKey = redisKeyService.getHiringActionsKey(principal.getId(), companyId, req.getPage(), req.getSize(), filterHash);

        try {
            Optional<PageResponse> cached = cacheService.get(cacheKey, PageResponse.class);
            if (cached.isPresent()) {
                log.debug("Cache hit for recruiter hiring actions: {}", cacheKey);
                return (PageResponse<HiringActionRecommendationDto>) cached.get();
            }
        } catch (Exception ex) {
            log.warn("Redis read failed for {}: {}", cacheKey, ex.getMessage());
        }

        List<HiringActionRecommendationDto> allActions = detectAllHiringActions(principal, company);

        // Apply filters
        List<HiringActionRecommendationDto> filtered = allActions.stream()
                .filter(action -> {
                    if (req.getPriority() != null && action.getPriority() != req.getPriority()) {
                        return false;
                    }
                    if (req.getActionCategory() != null && action.getActionCategory() != req.getActionCategory()) {
                        return false;
                    }
                    if (req.getStatus() != null && action.getStatus() != req.getStatus()) {
                        return false;
                    }
                    if (req.getJobId() != null && !req.getJobId().equals(action.getRequisitionId())) {
                        return false;
                    }
                    if (req.getCandidateId() != null && !req.getCandidateId().equals(action.getCandidateId())) {
                        return false;
                    }
                    if (req.getQuery() != null && !req.getQuery().isBlank()) {
                        String q = req.getQuery().trim().toLowerCase();
                        boolean matchTitle = action.getTitle() != null && action.getTitle().toLowerCase().contains(q);
                        boolean matchCand = action.getCandidateName() != null && action.getCandidateName().toLowerCase().contains(q);
                        boolean matchJob = action.getRequisitionTitle() != null && action.getRequisitionTitle().toLowerCase().contains(q);
                        return matchTitle || matchCand || matchJob;
                    }
                    return true;
                })
                .sorted(Comparator
                        .comparingInt((HiringActionRecommendationDto a) -> a.getPriority() != null ? a.getPriority().getWeight() : 0).reversed()
                        .thenComparing(Comparator.comparingInt((HiringActionRecommendationDto a) -> a.getMatchScore() != null ? a.getMatchScore() : 0).reversed())
                        .thenComparing(a -> a.getDeadline() != null ? a.getDeadline() : LocalDateTime.MAX)
                        .thenComparing(a -> a.getRecommendedAt() != null ? a.getRecommendedAt() : LocalDateTime.MIN, Comparator.reverseOrder())
                )
                .toList();

        int page = Math.max(0, filter.getPage());
        int size = Math.max(1, filter.getSize());
        int start = Math.min(page * size, filtered.size());
        int end = Math.min(start + size, filtered.size());

        List<HiringActionRecommendationDto> pagedContent = filtered.subList(start, end);
        PageImpl<HiringActionRecommendationDto> pageResult = new PageImpl<>(pagedContent, PageRequest.of(page, size), filtered.size());
        PageResponse<HiringActionRecommendationDto> response = PageResponse.of(pageResult);

        try {
            cacheService.set(cacheKey, response, ACTIONS_CACHE_TTL_SECONDS);
        } catch (Exception ex) {
            log.warn("Redis write failed for {}: {}", cacheKey, ex.getMessage());
        }

        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public HiringActionOverviewDto getHiringActionOverview(UserPrincipal principal) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.HIRING_ACTIONS, principal);
        Company company = resolveRecruiterCompany(principal);
        Long companyId = (company != null) ? company.getId() : null;

        String cacheKey = redisKeyService.getHiringActionOverviewKey(principal.getId(), companyId);
        try {
            Optional<HiringActionOverviewDto> cached = cacheService.get(cacheKey, HiringActionOverviewDto.class);
            if (cached.isPresent()) return cached.get();
        } catch (Exception ex) {
            log.warn("Redis read overview failed for {}: {}", cacheKey, ex.getMessage());
        }

        List<HiringActionRecommendationDto> actions = detectAllHiringActions(principal, company);

        long critical = actions.stream().filter(a -> a.getPriority() == HiringActionPriority.CRITICAL).count();
        long high = actions.stream().filter(a -> a.getPriority() == HiringActionPriority.HIGH).count();
        long medium = actions.stream().filter(a -> a.getPriority() == HiringActionPriority.MEDIUM).count();
        long low = actions.stream().filter(a -> a.getPriority() == HiringActionPriority.LOW).count();

        long pendingReviews = actions.stream().filter(a -> a.getActionCategory() == HiringActionCategory.APPLICATION_REVIEW).count();
        long pendingFeedback = actions.stream().filter(a -> a.getActionCategory() == HiringActionCategory.INTERVIEW_FEEDBACK).count();
        long pendingScheduling = actions.stream().filter(a -> a.getActionCategory() == HiringActionCategory.INTERVIEW_SCHEDULING).count();
        long pendingEvaluations = actions.stream().filter(a -> a.getActionCategory() == HiringActionCategory.CANDIDATE_EVALUATION).count();
        long upcomingDeadlines = actions.stream().filter(a -> a.getActionCategory() == HiringActionCategory.RECRUITMENT_DEADLINE).count();
        long blockedWorkflows = actions.stream().filter(a -> a.getActionCategory() == HiringActionCategory.WORKFLOW_BLOCKER).count();

        LocalDateTime startOfToday = LocalDateTime.now().truncatedTo(ChronoUnit.DAYS);
        long completedToday = 0;
        if (companyId != null) {
            completedToday = recruiterTaskRepository.countCompletedSince(companyId, HiringActionStatus.COMPLETED, startOfToday);
        }

        HiringActionOverviewDto overview = HiringActionOverviewDto.builder()
                .companyId(companyId)
                .companyName(company != null ? company.getName() : "All Organizations")
                .totalPending(actions.size())
                .criticalCount(critical)
                .highCount(high)
                .mediumCount(medium)
                .lowCount(low)
                .pendingReviewsCount(pendingReviews)
                .pendingFeedbackCount(pendingFeedback)
                .pendingSchedulingCount(pendingScheduling)
                .pendingEvaluationsCount(pendingEvaluations)
                .upcomingDeadlinesCount(upcomingDeadlines)
                .blockedWorkflowsCount(blockedWorkflows)
                .completedTodayCount(completedToday)
                .calculatedAt(LocalDateTime.now())
                .build();

        try {
            cacheService.set(cacheKey, overview, OVERVIEW_CACHE_TTL_SECONDS);
        } catch (Exception ex) {
            log.warn("Redis write overview failed for {}: {}", cacheKey, ex.getMessage());
        }

        return overview;
    }

    @Override
    @Transactional(readOnly = true)
    public HiringActionRecommendationDto getHiringActionDetail(UserPrincipal principal, String actionId) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.HIRING_ACTIONS, principal);
        Company company = resolveRecruiterCompany(principal);

        List<HiringActionRecommendationDto> allActions = detectAllHiringActions(principal, company);
        return allActions.stream()
                .filter(a -> a.getId().equalsIgnoreCase(actionId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Hiring action not found or no longer pending: " + actionId));
    }

    @Override
    @Transactional
    public void dismissHiringAction(UserPrincipal principal, String actionId, String reason) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.HIRING_ACTIONS, principal);
        Company company = resolveRecruiterCompany(principal);
        Long companyId = (company != null) ? company.getId() : null;

        Long targetId = extractTargetId(actionId);

        if (actionId.startsWith("task:")) {
            recruiterTaskRepository.findByIdAndCompanyId(targetId, companyId)
                    .ifPresent(task -> {
                        task.setStatus(HiringActionStatus.DISMISSED);
                        recruiterTaskRepository.save(task);
                    });
        }

        // Record feedback suppression
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Optional<RecommendationFeedback> existing = feedbackRepository.findByUserIdAndCategoryAndTargetId(
                user.getId(), RecommendationCategory.HIRING_ACTIONS, targetId);

        RecommendationFeedback feedback = existing.orElseGet(() -> RecommendationFeedback.builder()
                .userId(user.getId())
                .category(RecommendationCategory.HIRING_ACTIONS)
                .targetId(targetId)
                .companyId(companyId)
                .build());

        feedback.setFeedbackType(FeedbackType.DISMISS);
        feedback.setReason(reason != null ? reason : "Recruiter dismissed recommendation");
        feedback.setActive(true);
        feedback.setDismissedAt(LocalDateTime.now());
        feedback.setExpiresAt(LocalDateTime.now().plusDays(14)); // Suppress for 14 days
        feedbackRepository.save(feedback);

        cacheInvalidationService.invalidateHiringActions(principal.getId(), companyId);
        log.info("Recruiter #{} dismissed hiring action {} (targetId #{})", principal.getId(), actionId, targetId);
    }

    @Override
    @Transactional
    public HiringActionRecommendationDto startHiringAction(UserPrincipal principal, String actionId) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.HIRING_ACTIONS, principal);
        Company company = resolveRecruiterCompany(principal);
        Long companyId = (company != null) ? company.getId() : null;

        Long targetId = extractTargetId(actionId);
        if (actionId.startsWith("task:")) {
            recruiterTaskRepository.findByIdAndCompanyId(targetId, companyId)
                    .ifPresent(task -> {
                        task.setStatus(HiringActionStatus.IN_PROGRESS);
                        recruiterTaskRepository.save(task);
                    });
        }

        cacheInvalidationService.invalidateHiringActions(principal.getId(), companyId);
        return getHiringActionDetail(principal, actionId);
    }

    @Override
    @Transactional
    public RecruiterTask createRecruiterTask(UserPrincipal principal, CreateRecruiterTaskRequest request) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.HIRING_ACTIONS, principal);
        Company company = resolveRecruiterCompany(principal);
        if (company == null) {
            throw new AccessDeniedException("Active company affiliation required to create recruiter tasks");
        }

        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        JobPosting job = null;
        if (request.getJobId() != null) {
            job = jobPostingRepository.findById(request.getJobId())
                    .orElseThrow(() -> new ResourceNotFoundException("JobPosting", "id", request.getJobId()));
            if (job.getCompanyId() == null || !company.getId().equals(job.getCompanyId())) {
                throw new AccessDeniedException("Job does not belong to the recruiter's active company");
            }
        }

        if (request.getApplicationId() != null) {
            JobApplication application = jobApplicationRepository.findById(request.getApplicationId())
                    .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", request.getApplicationId()));
            Long applicationCompanyId = applicationRecruiterAuthorization.authorizeApplication(
                    application, principal.getUsername(), "CREATE_RECRUITER_TASK");
            if (!company.getId().equals(applicationCompanyId)) {
                throw new AccessDeniedException("Application does not belong to the recruiter's active company");
            }
            if (job != null && application.getJobId() != null && !job.getId().equals(application.getJobId())) {
                throw new AccessDeniedException("Task job does not match the linked application job");
            }
        }

        RecruiterTask task = RecruiterTask.builder()
                .company(company)
                .recruiter(user)
                .job(job)
                .applicationId(request.getApplicationId())
                .candidateName(request.getCandidateName())
                .title(request.getTitle())
                .priority(request.getPriority() != null ? request.getPriority() : HiringActionPriority.MEDIUM)
                .category(request.getCategory() != null ? request.getCategory() : HiringActionCategory.GENERAL_HIRING_TASK)
                .status(HiringActionStatus.RECOMMENDED)
                .dueDate(request.getDueDate())
                .notes(request.getNotes())
                .actionUrl(request.getApplicationId() != null ? "/app/recruiter/application-details/application-details.html?id=" + request.getApplicationId() : "/app/recruiter/tasks/tasks.html")
                .build();

        RecruiterTask saved = recruiterTaskRepository.save(task);
        cacheInvalidationService.invalidateHiringActions(principal.getId(), company.getId());
        log.info("Created recruiter task #{} for recruiter #{} in company #{}", saved.getId(), principal.getId(), company.getId());
        return saved;
    }

    @Override
    @Transactional
    public RecruiterTask toggleTaskComplete(UserPrincipal principal, Long taskId) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.HIRING_ACTIONS, principal);
        Company company = resolveRecruiterCompany(principal);
        Long companyId = (company != null) ? company.getId() : null;

        RecruiterTask task = recruiterTaskRepository.findByIdAndCompanyId(taskId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Recruiter task not found with ID: " + taskId));

        if (task.getStatus() == HiringActionStatus.COMPLETED) {
            task.setStatus(HiringActionStatus.IN_PROGRESS);
            task.setCompletedAt(null);
        } else {
            task.setStatus(HiringActionStatus.COMPLETED);
            task.setCompletedAt(LocalDateTime.now());
        }

        RecruiterTask updated = recruiterTaskRepository.save(task);
        cacheInvalidationService.invalidateHiringActions(principal.getId(), companyId);
        return updated;
    }

    @Override
    @Transactional
    public void deleteTask(UserPrincipal principal, Long taskId) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.HIRING_ACTIONS, principal);
        Company company = resolveRecruiterCompany(principal);
        Long companyId = (company != null) ? company.getId() : null;

        RecruiterTask task = recruiterTaskRepository.findByIdAndCompanyId(taskId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Recruiter task not found with ID: " + taskId));

        task.setStatus(HiringActionStatus.DISMISSED);
        recruiterTaskRepository.save(task);
        cacheInvalidationService.invalidateHiringActions(principal.getId(), companyId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<HiringActionRecommendationDto> getRecruiterTasks(UserPrincipal principal) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.HIRING_ACTIONS, principal);
        Company company = resolveRecruiterCompany(principal);
        Long companyId = (company != null) ? company.getId() : null;

        List<HiringActionRecommendationDto> actions = detectAllHiringActions(principal, company);
        return actions.stream()
                .filter(a -> a.getStatus() != HiringActionStatus.DISMISSED)
                .toList();
    }

    // =========================================================================
    // Core Action Detection Engine
    // =========================================================================

    private List<HiringActionRecommendationDto> detectAllHiringActions(UserPrincipal principal, Company company) {
        List<HiringActionRecommendationDto> detected = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        Set<Long> suppressedTargetIds = getSuppressedTargetIds(principal.getId());
        String compName = (company != null) ? company.getName() : null;
        Long compId = (company != null) ? company.getId() : null;

        if (compName == null || compName.isBlank()) {
            return detected;
        }

        // 1. Applications awaiting review or screening decision
        List<JobApplication> applications = jobApplicationRepository.findByCompanyId(compId);

        for (JobApplication app : applications) {
            if (app.getStatus() == null) continue;
            Long appId = app.getId();
            if (suppressedTargetIds.contains(appId)) continue;

            String candidateName = resolveCandidateName(app.getUser());
            String jobTitle = app.getJobTitle() != null ? app.getJobTitle() : "General Opening";

            if (app.getStatus() == ApplicationStatus.APPLIED) {
                long daysWaiting = ChronoUnit.DAYS.between(app.getCreatedAt() != null ? app.getCreatedAt() : now, now);
                HiringActionPriority priority;
                int score;
                if (daysWaiting >= 5) {
                    priority = HiringActionPriority.CRITICAL;
                    score = 95;
                } else if (daysWaiting >= 2) {
                    priority = HiringActionPriority.HIGH;
                    score = 82;
                } else {
                    priority = HiringActionPriority.MEDIUM;
                    score = 65;
                }

                Map<String, Object> evidence = new HashMap<>();
                evidence.put("appliedAt", app.getCreatedAt());
                evidence.put("daysWaiting", daysWaiting);
                evidence.put("currentStatus", app.getStatus().name());

                detected.add(HiringActionRecommendationDto.builder()
                        .id("app-rev:" + appId)
                        .targetId(appId)
                        .category(RecommendationCategory.HIRING_ACTIONS)
                        .actionCategory(HiringActionCategory.APPLICATION_REVIEW)
                        .actionType("REVIEW_CANDIDATE")
                        .title("Review application: " + candidateName)
                        .explanation("Application submitted " + (daysWaiting == 0 ? "today" : daysWaiting + " days ago") +
                                " for " + jobTitle + " has not yet been reviewed.")
                        .summary("Unreviewed candidate in APPLIED stage.")
                        .priority(priority)
                        .status(HiringActionStatus.RECOMMENDED)
                        .matchScore(score)
                        .scoreType("ACTION_PRIORITY")
                        .companyId(compId)
                        .companyName(compName)
                        .requisitionTitle(jobTitle)
                        .candidateId(app.getUser() != null ? app.getUser().getId() : null)
                        .candidateName(candidateName)
                        .candidateEmail(app.getUser() != null ? app.getUser().getEmail() : null)
                        .applicationId(appId)
                        .applicationStatus(app.getStatus().name())
                        .daysWaiting(daysWaiting)
                        .deepLinkUrl("/app/recruiter/application-details/application-details.html?id=" + appId)
                        .deadline(app.getCreatedAt() != null ? app.getCreatedAt().plusDays(3) : now.plusDays(1))
                        .recommendedAt(now)
                        .supportingEvidence(evidence)
                        .build());
            } else if (app.getStatus() == ApplicationStatus.SCREENING) {
                long daysWaiting = ChronoUnit.DAYS.between(app.getUpdatedAt() != null ? app.getUpdatedAt() : now, now);
                if (daysWaiting >= 2) {
                    HiringActionPriority priority = daysWaiting >= 4 ? HiringActionPriority.HIGH : HiringActionPriority.MEDIUM;
                    int score = daysWaiting >= 4 ? 78 : 62;

                    Map<String, Object> evidence = new HashMap<>();
                    evidence.put("inScreeningSince", app.getUpdatedAt());
                    evidence.put("daysWaiting", daysWaiting);

                    detected.add(HiringActionRecommendationDto.builder()
                            .id("app-screen:" + appId)
                            .targetId(appId)
                            .category(RecommendationCategory.HIRING_ACTIONS)
                            .actionCategory(HiringActionCategory.APPLICATION_REVIEW)
                            .actionType("SCREEN_CANDIDATE")
                            .title("Advance screening: " + candidateName)
                            .explanation("Candidate has been in Screening stage for " + daysWaiting + " days without progression.")
                            .summary("Screening follow-up required.")
                            .priority(priority)
                            .status(HiringActionStatus.RECOMMENDED)
                            .matchScore(score)
                            .scoreType("ACTION_PRIORITY")
                            .companyId(compId)
                            .companyName(compName)
                            .requisitionTitle(jobTitle)
                            .candidateId(app.getUser() != null ? app.getUser().getId() : null)
                            .candidateName(candidateName)
                            .applicationId(appId)
                            .applicationStatus(app.getStatus().name())
                            .daysWaiting(daysWaiting)
                            .deepLinkUrl("/app/recruiter/application-details/application-details.html?id=" + appId)
                            .recommendedAt(now)
                            .supportingEvidence(evidence)
                            .build());
                }
            } else if (app.getStatus() == ApplicationStatus.OFFER) {
                long daysWaiting = ChronoUnit.DAYS.between(app.getUpdatedAt() != null ? app.getUpdatedAt() : now, now);
                if (daysWaiting >= 2) {
                    Map<String, Object> evidence = new HashMap<>();
                    evidence.put("offerExtendedAt", app.getUpdatedAt());
                    evidence.put("daysPending", daysWaiting);

                    detected.add(HiringActionRecommendationDto.builder()
                            .id("app-offer:" + appId)
                            .targetId(appId)
                            .category(RecommendationCategory.HIRING_ACTIONS)
                            .actionCategory(HiringActionCategory.OFFER_FOLLOW_UP)
                            .actionType("EXTEND_OFFER")
                            .title("Follow up on offer: " + candidateName)
                            .explanation("Offer extended to " + candidateName + " has been pending response for " + daysWaiting + " days.")
                            .summary("Pending offer response follow-up.")
                            .priority(daysWaiting >= 5 ? HiringActionPriority.HIGH : HiringActionPriority.MEDIUM)
                            .status(HiringActionStatus.RECOMMENDED)
                            .matchScore(daysWaiting >= 5 ? 85 : 70)
                            .scoreType("ACTION_PRIORITY")
                            .companyId(compId)
                            .companyName(compName)
                            .requisitionTitle(jobTitle)
                            .candidateId(app.getUser() != null ? app.getUser().getId() : null)
                            .candidateName(candidateName)
                            .applicationId(appId)
                            .applicationStatus(app.getStatus().name())
                            .daysWaiting(daysWaiting)
                            .deepLinkUrl("/app/recruiter/offers/offers.html?tab=pending")
                            .recommendedAt(now)
                            .supportingEvidence(evidence)
                            .build());
                }
            }
        }

        // 2. Interviews: Pending feedback & Upcoming schedules
        List<Interview> interviews = interviewRepository.findByApplicationCompanyId(compId);

        Map<Long, List<Interview>> appInterviewsMap = new HashMap<>();
        for (Interview inv : interviews) {
            if (inv.getApplication() != null) {
                appInterviewsMap.computeIfAbsent(inv.getApplication().getId(), k -> new ArrayList<>()).add(inv);
            }
        }

        for (Interview inv : interviews) {
            Long invId = inv.getId();
            if (suppressedTargetIds.contains(invId)) continue;

            JobApplication app = inv.getApplication();
            String candidateName = (app != null && app.getUser() != null) ? resolveCandidateName(app.getUser()) : "Candidate";
            String jobTitle = (app != null && app.getJobTitle() != null) ? app.getJobTitle() : "General Role";

            LocalDateTime scheduledEnd = inv.getScheduledAt() != null
                    ? inv.getScheduledAt().plusMinutes(inv.getDurationMinutes() != null ? inv.getDurationMinutes() : 60)
                    : null;

            // Pending interview feedback check
            boolean isCompleted = inv.getStatus() == InterviewStatus.COMPLETED
                    || (inv.getStatus() == InterviewStatus.SCHEDULED && scheduledEnd != null && scheduledEnd.isBefore(now));

            if (isCompleted && inv.getStatus() != InterviewStatus.CANCELLED) {
                boolean hasEvaluation = !interviewEvaluationRepository.findByInterviewId(invId).isEmpty();
                if (!hasEvaluation) {
                    long hoursOverdue = (scheduledEnd != null) ? Math.max(0, ChronoUnit.HOURS.between(scheduledEnd, now)) : 1;
                    HiringActionPriority priority = hoursOverdue >= 48 ? HiringActionPriority.CRITICAL : HiringActionPriority.HIGH;
                    int score = hoursOverdue >= 48 ? 98 : (hoursOverdue >= 24 ? 86 : 75);

                    Map<String, Object> evidence = new HashMap<>();
                    evidence.put("interviewScheduledAt", inv.getScheduledAt());
                    evidence.put("interviewEndedAt", scheduledEnd);
                    evidence.put("hoursOverdue", hoursOverdue);
                    evidence.put("round", inv.getRound() != null ? inv.getRound().name() : "TECHNICAL");

                    detected.add(HiringActionRecommendationDto.builder()
                            .id("int-fb:" + invId)
                            .targetId(invId)
                            .category(RecommendationCategory.HIRING_ACTIONS)
                            .actionCategory(HiringActionCategory.INTERVIEW_FEEDBACK)
                            .actionType("SUBMIT_FEEDBACK")
                            .title("Submit interview feedback: " + candidateName)
                            .explanation("Completed " + (inv.getRound() != null ? inv.getRound() : "interview") +
                                    " with " + candidateName + " concluded " + hoursOverdue + "h ago. Evaluation scorecard has not been submitted.")
                            .summary("Pending scorecard feedback.")
                            .priority(priority)
                            .status(HiringActionStatus.RECOMMENDED)
                            .matchScore(score)
                            .scoreType("ACTION_PRIORITY")
                            .companyId(compId)
                            .companyName(compName)
                            .requisitionTitle(jobTitle)
                            .candidateId(app != null && app.getUser() != null ? app.getUser().getId() : null)
                            .candidateName(candidateName)
                            .applicationId(app != null ? app.getId() : null)
                            .interviewId(invId)
                            .interviewRound(inv.getRound() != null ? inv.getRound().name() : null)
                            .scheduledAt(inv.getScheduledAt())
                            .deadline(scheduledEnd != null ? scheduledEnd.plusHours(24) : now.plusHours(6))
                            .deepLinkUrl("/app/recruiter/feedback/feedback.html?tab=pending&interviewId=" + invId)
                            .recommendedAt(now)
                            .supportingEvidence(evidence)
                            .build());
                }
            }

            // Upcoming interview preparation & deadline (occurring within next 24 hours)
            if (inv.getStatus() == InterviewStatus.SCHEDULED && inv.getScheduledAt() != null) {
                if (inv.getScheduledAt().isAfter(now) && inv.getScheduledAt().isBefore(now.plusHours(24))) {
                    long hoursUntil = ChronoUnit.HOURS.between(now, inv.getScheduledAt());
                    HiringActionPriority priority = hoursUntil <= 2 ? HiringActionPriority.CRITICAL : HiringActionPriority.HIGH;
                    int score = hoursUntil <= 2 ? 99 : 85;

                    Map<String, Object> evidence = new HashMap<>();
                    evidence.put("scheduledTime", inv.getScheduledAt());
                    evidence.put("hoursUntil", hoursUntil);
                    evidence.put("meetingLink", inv.getMeetingLink());

                    String timeStr = inv.getScheduledAt().format(DateTimeFormatter.ofPattern("hh:mm a"));
                    detected.add(HiringActionRecommendationDto.builder()
                            .id("int-due:" + invId)
                            .targetId(invId)
                            .category(RecommendationCategory.HIRING_ACTIONS)
                            .actionCategory(HiringActionCategory.RECRUITMENT_DEADLINE)
                            .actionType("PREPARE_INTERVIEW")
                            .title("Upcoming interview in " + Math.max(1, hoursUntil) + "h: " + candidateName)
                            .explanation("Interview for " + jobTitle + " (" + inv.getRound() + ") begins at " +
                                    timeStr + ". Confirm meeting links and interview rubric.")
                            .summary("Imminent interview event.")
                            .priority(priority)
                            .status(HiringActionStatus.RECOMMENDED)
                            .matchScore(score)
                            .scoreType("ACTION_PRIORITY")
                            .companyId(compId)
                            .companyName(compName)
                            .requisitionTitle(jobTitle)
                            .candidateId(app != null && app.getUser() != null ? app.getUser().getId() : null)
                            .candidateName(candidateName)
                            .applicationId(app != null ? app.getId() : null)
                            .interviewId(invId)
                            .interviewRound(inv.getRound() != null ? inv.getRound().name() : null)
                            .scheduledAt(inv.getScheduledAt())
                            .deadline(inv.getScheduledAt())
                            .deepLinkUrl("/app/recruiter/interview-details/interview-details.html?id=" + invId)
                            .recommendedAt(now)
                            .supportingEvidence(evidence)
                            .build());
                }
            }
        }

        // 3. Applications in INTERVIEW stage needing scheduling or post-interview evaluation
        for (JobApplication app : applications) {
            if (app.getStatus() != ApplicationStatus.INTERVIEW) continue;
            Long appId = app.getId();
            if (suppressedTargetIds.contains(appId)) continue;

            String candidateName = resolveCandidateName(app.getUser());
            String jobTitle = app.getJobTitle() != null ? app.getJobTitle() : "General Role";

            List<Interview> appInvs = appInterviewsMap.getOrDefault(appId, Collections.emptyList());
            boolean hasUpcoming = appInvs.stream()
                    .anyMatch(i -> i.getStatus() == InterviewStatus.SCHEDULED && i.getScheduledAt() != null && i.getScheduledAt().isAfter(now));

            if (!hasUpcoming) {
                // If there are zero scheduled future interviews, check if they finished interviews or need new round
                boolean hasCompleted = appInvs.stream().anyMatch(i -> i.getStatus() == InterviewStatus.COMPLETED);
                if (hasCompleted) {
                    // All completed, check if evaluations submitted
                    boolean allEvaluated = appInvs.stream()
                            .filter(i -> i.getStatus() == InterviewStatus.COMPLETED)
                            .allMatch(i -> !interviewEvaluationRepository.findByInterviewId(i.getId()).isEmpty());

                    if (allEvaluated) {
                        // Candidate evaluation & stage progression decision needed
                        Map<String, Object> evidence = new HashMap<>();
                        evidence.put("completedRounds", appInvs.size());

                        detected.add(HiringActionRecommendationDto.builder()
                                .id("cand-eval:" + appId)
                                .targetId(appId)
                                .category(RecommendationCategory.HIRING_ACTIONS)
                                .actionCategory(HiringActionCategory.CANDIDATE_EVALUATION)
                                .actionType("MAKE_DECISION")
                                .title("Hiring decision pending: " + candidateName)
                                .explanation("All scheduled interview evaluations for " + candidateName +
                                        " are submitted. Advance to Offer or notify candidate.")
                                .summary("Hiring manager decision required.")
                                .priority(HiringActionPriority.HIGH)
                                .status(HiringActionStatus.RECOMMENDED)
                                .matchScore(88)
                                .scoreType("ACTION_PRIORITY")
                                .companyId(compId)
                                .companyName(compName)
                                .requisitionTitle(jobTitle)
                                .candidateId(app.getUser() != null ? app.getUser().getId() : null)
                                .candidateName(candidateName)
                                .applicationId(appId)
                                .applicationStatus(app.getStatus().name())
                                .deepLinkUrl("/app/recruiter/application-details/application-details.html?id=" + appId)
                                .recommendedAt(now)
                                .supportingEvidence(evidence)
                                .build());
                    }
                } else {
                    // In INTERVIEW stage with no interviews scheduled at all!
                    Map<String, Object> evidence = new HashMap<>();
                    evidence.put("currentStage", "INTERVIEW");
                    evidence.put("scheduledCount", appInvs.size());

                    detected.add(HiringActionRecommendationDto.builder()
                            .id("int-sched:" + appId)
                            .targetId(appId)
                            .category(RecommendationCategory.HIRING_ACTIONS)
                            .actionCategory(HiringActionCategory.INTERVIEW_SCHEDULING)
                            .actionType("RESCHEDULE_INTERVIEW")
                            .title("Schedule interview: " + candidateName)
                            .explanation("Candidate was moved to Interview stage for " + jobTitle +
                                    ", but no interview session is currently scheduled.")
                            .summary("Interview scheduling required.")
                            .priority(HiringActionPriority.HIGH)
                            .status(HiringActionStatus.RECOMMENDED)
                            .matchScore(84)
                            .scoreType("ACTION_PRIORITY")
                            .companyId(compId)
                            .companyName(compName)
                            .requisitionTitle(jobTitle)
                            .candidateId(app.getUser() != null ? app.getUser().getId() : null)
                            .candidateName(candidateName)
                            .applicationId(appId)
                            .applicationStatus(app.getStatus().name())
                            .deepLinkUrl("/app/recruiter/interview-scheduling/interview-scheduling.html?applicationId=" + appId)
                            .recommendedAt(now)
                            .supportingEvidence(evidence)
                            .build());
                }
            }
        }

        // 4. Job Requisition Attention (Low volume / Approaching deadline)
        if (compId != null) {
            List<JobPosting> companyJobs = jobPostingRepository.findByCompanyId(compId);
            for (JobPosting job : companyJobs) {
                if (!"ACTIVE".equalsIgnoreCase(job.getStatus())) continue;
                Long jobId = job.getId();
                if (suppressedTargetIds.contains(jobId)) continue;

                long daysActive = ChronoUnit.DAYS.between(job.getCreatedAt() != null ? job.getCreatedAt() : now, now);
                int appCount = (job.getApplicationsCount() != null) ? job.getApplicationsCount() : 0;

                if (appCount == 0 && daysActive >= 5) {
                    Map<String, Object> evidence = new HashMap<>();
                    evidence.put("daysActive", daysActive);
                    evidence.put("applicantCount", appCount);

                    detected.add(HiringActionRecommendationDto.builder()
                            .id("job-rev:" + jobId)
                            .targetId(jobId)
                            .category(RecommendationCategory.HIRING_ACTIONS)
                            .actionCategory(HiringActionCategory.JOB_POSTING_REVIEW)
                            .actionType("REVIEW_REQUISITION")
                            .title("Low applicant volume: " + job.getTitle())
                            .explanation("Requisition has been active for " + daysActive +
                                    " days with zero applicants. Review requirements or promote posting.")
                            .summary("Job posting health review.")
                            .priority(HiringActionPriority.MEDIUM)
                            .status(HiringActionStatus.RECOMMENDED)
                            .matchScore(60)
                            .scoreType("ACTION_PRIORITY")
                            .companyId(compId)
                            .companyName(compName)
                            .requisitionId(jobId)
                            .requisitionTitle(job.getTitle())
                            .deepLinkUrl("/app/recruiter/job-details/job-details.html?id=" + jobId)
                            .recommendedAt(now)
                            .supportingEvidence(evidence)
                            .build());
                }
            }
        }

        // 5. Recruiter Workspace Tasks
        if (compId != null) {
            List<RecruiterTask> tasks = recruiterTaskRepository.findByCompanyIdAndStatusIn(
                    compId, List.of(HiringActionStatus.RECOMMENDED, HiringActionStatus.IN_PROGRESS));

            for (RecruiterTask task : tasks) {
                Long taskId = task.getId();
                if (suppressedTargetIds.contains(taskId)) continue;

                Map<String, Object> evidence = new HashMap<>();
                if (task.getDueDate() != null) {
                    evidence.put("dueDate", task.getDueDate());
                }

                detected.add(HiringActionRecommendationDto.builder()
                        .id("task:" + taskId)
                        .targetId(taskId)
                        .category(RecommendationCategory.HIRING_ACTIONS)
                        .actionCategory(task.getCategory() != null ? task.getCategory() : HiringActionCategory.GENERAL_HIRING_TASK)
                        .actionType("RECRUITER_TASK")
                        .title(task.getTitle())
                        .explanation(task.getNotes() != null && !task.getNotes().isBlank() ? task.getNotes() : "Recruiter workspace task.")
                        .summary(task.getTitle())
                        .priority(task.getPriority() != null ? task.getPriority() : HiringActionPriority.MEDIUM)
                        .status(task.getStatus())
                        .matchScore(task.getPriority() == HiringActionPriority.CRITICAL ? 92 : (task.getPriority() == HiringActionPriority.HIGH ? 78 : 55))
                        .scoreType("ACTION_PRIORITY")
                        .companyId(compId)
                        .companyName(compName)
                        .candidateName(task.getCandidateName())
                        .requisitionId(task.getJob() != null ? task.getJob().getId() : null)
                        .requisitionTitle(task.getJob() != null ? task.getJob().getTitle() : null)
                        .applicationId(task.getApplicationId())
                        .deadline(task.getDueDate() != null ? task.getDueDate().atTime(18, 0) : null)
                        .deepLinkUrl(task.getActionUrl() != null ? task.getActionUrl() : "/app/recruiter/tasks/tasks.html")
                        .recommendedAt(task.getCreatedAt())
                        .supportingEvidence(evidence)
                        .build());
            }
        }

        return detected;
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private Company resolveRecruiterCompany(UserPrincipal principal) {
        if (principal.getRole() == Role.ADMIN || principal.getRole() == Role.SUPER_ADMIN) {
            // Platform admin may view platform-wide or first active company
            List<CompanyMember> memberships = companyMemberRepository.findByUserId(principal.getId());
            return memberships.isEmpty() ? null : memberships.get(0).getCompany();
        }

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(principal.getId()).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .toList();

        if (memberships.isEmpty()) {
            throw new AccessDeniedException("You must be an active recruiter or company member to access hiring action recommendations");
        }

        return memberships.get(0).getCompany();
    }

    private Set<Long> getSuppressedTargetIds(Long userId) {
        List<Long> suppressedIds = feedbackRepository.findActiveSuppressedTargetIds(
                userId,
                RecommendationCategory.HIRING_ACTIONS,
                Set.of(FeedbackType.DISMISS, FeedbackType.NOT_INTERESTED),
                LocalDateTime.now()
        );
        return (suppressedIds != null) ? new HashSet<>(suppressedIds) : Collections.emptySet();
    }

    private String resolveCandidateName(User user) {
        if (user == null) return "Candidate";
        if (user.getName() != null && !user.getName().isBlank()) {
            return user.getName().trim();
        }
        return "Candidate #" + user.getId();
    }

    private Long extractTargetId(String actionId) {
        if (actionId == null || !actionId.contains(":")) {
            throw new IllegalArgumentException("Invalid action recommendation ID format: " + actionId);
        }
        try {
            return Long.parseLong(actionId.substring(actionId.lastIndexOf(":") + 1));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Action ID contains non-numeric target identifier: " + actionId);
        }
    }
}
