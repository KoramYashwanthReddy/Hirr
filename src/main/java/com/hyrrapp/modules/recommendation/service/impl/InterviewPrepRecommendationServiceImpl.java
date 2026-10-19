package com.hyrrapp.modules.recommendation.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.entity.*;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository;
import com.hyrrapp.modules.interview.repository.InterviewPrepChecklistRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recommendation.dto.InterviewPrepOverviewDto;
import com.hyrrapp.modules.recommendation.dto.InterviewPrepRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.InterviewPreparationDossierDto;
import com.hyrrapp.modules.recommendation.dto.request.InterviewPrepFilterRequest;
import com.hyrrapp.modules.recommendation.dto.request.UpdatePrepChecklistRequest;
import com.hyrrapp.modules.recommendation.entity.RecommendationFeedback;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.HiringActionPriority;
import com.hyrrapp.modules.recommendation.enums.HiringActionStatus;
import com.hyrrapp.modules.recommendation.enums.InterviewPrepCategory;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.InterviewPrepRecommendationService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.UserExperience;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserSkill;
import com.hyrrapp.modules.user.repository.UserExperienceRepository;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import com.hyrrapp.modules.user.repository.UserSkillRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Production implementation of Module 20:
 * Hiring Manager, Interview & Interview Preparation Recommendation Engine.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class InterviewPrepRecommendationServiceImpl implements InterviewPrepRecommendationService {

    private final InterviewRepository interviewRepository;
    private final InterviewEvaluationRepository interviewEvaluationRepository;
    private final InterviewPrepChecklistRepository prepChecklistRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final JobPostingRepository jobPostingRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserSkillRepository userSkillRepository;
    private final UserExperienceRepository userExperienceRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final RecommendationFeedbackRepository feedbackRepository;
    private final RecommendationSecurityValidator securityValidator;
    private final RedisKeyService redisKeyService;
    private final CacheService cacheService;
    private final CacheInvalidationService cacheInvalidationService;

    private static final long CACHE_TTL_SECONDS = 900; // 15 minutes

    @Override
    @Transactional(readOnly = true)
    public PageResponse<InterviewPrepRecommendationDto> getInterviewPrepRecommendations(UserPrincipal principal, InterviewPrepFilterRequest request) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.INTERVIEW_PREPARATION, principal);

        Long userId = principal.getId();
        Long companyId = resolveCompanyId(principal);

        String filterHash = (request.getCategory() != null ? request.getCategory() : "all") + ":" +
                (request.getPriority() != null ? request.getPriority() : "all") + ":" +
                (request.getStatus() != null ? request.getStatus() : "all");

        String cacheKey = redisKeyService.getInterviewPrepRecommendationsKey(userId, companyId, request.getPage(), request.getSize(), filterHash);
        Optional<PageResponse> cached = cacheService.get(cacheKey, PageResponse.class);
        if (cached != null && cached.isPresent()) {
            return (PageResponse<InterviewPrepRecommendationDto>) cached.get();
        }

        List<InterviewPrepRecommendationDto> allRecommendations = detectRecommendations(principal, companyId);

        // Filter suppressed/dismissed recommendations
        Set<String> suppressedIds = getSuppressedRecommendationIds(userId);
        List<InterviewPrepRecommendationDto> filtered = allRecommendations.stream()
                .filter(rec -> !suppressedIds.contains(rec.getRecommendationId()))
                .filter(rec -> {
                    if (request.getCategory() != null && !request.getCategory().isBlank()) {
                        return rec.getPrepCategory() != null && rec.getPrepCategory().name().equalsIgnoreCase(request.getCategory().trim());
                    }
                    return true;
                })
                .filter(rec -> {
                    if (request.getPriority() != null && !request.getPriority().isBlank()) {
                        return rec.getPriority() != null && rec.getPriority().name().equalsIgnoreCase(request.getPriority().trim());
                    }
                    return true;
                })
                .filter(rec -> {
                    if (request.getStatus() != null && !request.getStatus().isBlank()) {
                        return rec.getStatus() != null && rec.getStatus().name().equalsIgnoreCase(request.getStatus().trim());
                    }
                    return true;
                })
                .sorted(Comparator.comparing(InterviewPrepRecommendationDto::getPriorityWeight).reversed()
                        .thenComparing(rec -> rec.getDeadline() != null ? rec.getDeadline() : LocalDateTime.MAX)
                        .thenComparing(InterviewPrepRecommendationDto::getRecommendationId))
                .toList();

        int start = Math.min(request.getPage() * request.getSize(), filtered.size());
        int end = Math.min(start + request.getSize(), filtered.size());
        List<InterviewPrepRecommendationDto> pageContent = filtered.subList(start, end);

        PageImpl<InterviewPrepRecommendationDto> pageResult = new PageImpl<>(pageContent,
                PageRequest.of(request.getPage(), request.getSize()), filtered.size());
        PageResponse<InterviewPrepRecommendationDto> response = PageResponse.of(pageResult);

        cacheService.set(cacheKey, response, CACHE_TTL_SECONDS);
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewPreparationDossierDto getInterviewPreparationDossier(UserPrincipal principal, Long interviewId) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.INTERVIEW_PREPARATION, principal);

        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found with id: " + interviewId));

        verifyInterviewAccess(principal, interview);
        Long companyId = resolveCompanyId(principal);

        String cacheKey = redisKeyService.getInterviewPreparationDossierKey(interviewId, principal.getId());
        Optional<InterviewPreparationDossierDto> cached = cacheService.get(cacheKey, InterviewPreparationDossierDto.class);
        if (cached != null && cached.isPresent()) {
            return cached.get();
        }

        JobApplication application = interview.getApplication();
        User candidate = application != null ? application.getUser() : null;
        Long candidateId = candidate != null ? candidate.getId() : null;

        // Candidate Briefing
        String candidateName = candidate != null ? candidate.getName() : "Candidate";
        String candidateHeadline = "Professional Candidate";
        String candidateBio = null;
        Double yearsOfExp = 2.0;
        List<String> candidateSkills = new ArrayList<>();
        List<InterviewPreparationDossierDto.CandidateExperienceBrief> pastExp = new ArrayList<>();

        if (candidateId != null) {
            Optional<UserProfile> profileOpt = userProfileRepository.findByUserId(candidateId);
            if (profileOpt.isPresent()) {
                UserProfile profile = profileOpt.get();
                candidateHeadline = profile.getHeadline() != null ? profile.getHeadline() : candidateHeadline;
                candidateBio = profile.getAboutSummary();
                yearsOfExp = 3.0;
            }

            List<UserSkill> skills = userSkillRepository.findByUserIdWithSkill(candidateId);
            candidateSkills = skills.stream()
                    .map(us -> us.getSkill() != null ? us.getSkill().getName() : null)
                    .filter(Objects::nonNull)
                    .distinct()
                    .toList();

            List<UserExperience> experiences = userExperienceRepository.findByUserIdOrderByStartYearDesc(candidateId);
            pastExp = experiences.stream().map(e -> InterviewPreparationDossierDto.CandidateExperienceBrief.builder()
                    .title(e.getTitle())
                    .company(e.getCompanyName())
                    .duration((e.getStartYear() != null ? e.getStartYear() : "Past") + " – " +
                              (e.getEndYear() != null ? e.getEndYear() : (Boolean.TRUE.equals(e.getCurrentlyWorking()) ? "Present" : "Past")))
                    .description(e.getDescription())
                    .build()).toList();
        }

        // Job context
        String jobTitle = application != null && application.getJobTitle() != null ? application.getJobTitle() : "Software Engineer";
        String companyName = application != null && application.getCompanyName() != null ? application.getCompanyName() : "HirrApp Partner";
        String jobDesc = "Responsible for contributing to engineering milestones and collaborating across cross-functional teams.";
        List<String> requiredSkills = new ArrayList<>();
        List<String> keyFocus = new ArrayList<>();

        if (application != null && companyId != null) {
            List<JobPosting> jobs = jobPostingRepository.findByCompanyId(companyId);
            if (!jobs.isEmpty()) {
                JobPosting job = jobs.get(0);
                jobDesc = job.getDescription() != null ? job.getDescription() : jobDesc;
                if (job.getSkills() != null && !job.getSkills().isBlank()) {
                    requiredSkills = Arrays.stream(job.getSkills().split(","))
                            .map(String::trim)
                            .filter(s -> !s.isBlank())
                            .toList();
                }
            }
        }
        if (requiredSkills.isEmpty()) {
            requiredSkills = List.of("Java", "Spring Boot", "Microservices", "REST APIs", "SQL");
        }

        if (interview.getKeyFocusAreas() != null && !interview.getKeyFocusAreas().isBlank()) {
            keyFocus = Arrays.stream(interview.getKeyFocusAreas().split(","))
                    .map(String::trim)
                    .filter(s -> !s.isBlank())
                    .toList();
        } else {
            keyFocus = List.of("Core architecture & design patterns", "Code quality & problem solving", "System resiliency & scalability");
        }

        // Preparation checklist
        InterviewPrepChecklist checklist = prepChecklistRepository
                .findByInterviewIdAndInterviewerId(interviewId, principal.getId())
                .orElse(null);

        boolean checklistDone = checklist != null && checklist.isCompleted();
        boolean revProfile = checklist != null && checklist.isReviewedCandidateProfile();
        boolean revJob = checklist != null && checklist.isReviewedJobRequirements();
        boolean revQuestions = checklist != null && checklist.isReviewedQuestions();
        boolean revRubric = checklist != null && checklist.isReviewedRubric();
        String notes = checklist != null ? checklist.getNotes() : "";

        // Question bank & rubric
        List<InterviewPreparationDossierDto.InterviewQuestionPrompt> questions = buildTailoredQuestions(interview.getRound(), requiredSkills, candidateSkills);
        List<InterviewPreparationDossierDto.RubricDimension> rubric = buildStandardRubric(interview.getRound());

        boolean evalDone = interviewEvaluationRepository.existsByInterviewIdAndInterviewerId(interviewId, principal.getId());

        InterviewPreparationDossierDto dossier = InterviewPreparationDossierDto.builder()
                .interviewId(interview.getId())
                .applicationId(application != null ? application.getId() : null)
                .candidateId(candidateId)
                .roundType(interview.getRound() != null ? interview.getRound().name() : "TECHNICAL")
                .interviewType(interview.getInterviewType() != null ? interview.getInterviewType().name() : "VIDEO")
                .status(interview.getStatus() != null ? interview.getStatus().name() : "SCHEDULED")
                .scheduledAt(interview.getScheduledAt())
                .durationMinutes(interview.getDurationMinutes())
                .meetingLink(interview.getMeetingLink())
                .meetingInstructions(interview.getMeetingInstructions())
                .location(interview.getLocation())
                .interviewerName(interview.getInterviewer() != null ? interview.getInterviewer().getName() : interview.getInterviewerName())
                .candidateName(candidateName)
                .candidateHeadline(candidateHeadline)
                .candidateBio(candidateBio)
                .yearsOfExperience(yearsOfExp)
                .candidateSkills(candidateSkills)
                .pastExperience(pastExp)
                .jobTitle(jobTitle)
                .companyName(companyName)
                .jobDescription(jobDesc)
                .requiredSkills(requiredSkills)
                .keyFocusAreas(keyFocus)
                .checklistCompleted(checklistDone)
                .reviewedCandidateProfile(revProfile)
                .reviewedJobRequirements(revJob)
                .reviewedQuestions(revQuestions)
                .reviewedRubric(revRubric)
                .checklistNotes(notes)
                .questionPrompts(questions)
                .rubricDimensions(rubric)
                .evaluationGuidance("Conduct the interview in a structured, objective manner. Calibrate scores against demonstrated competency rather than personality rapport.")
                .evaluationSubmitted(evalDone)
                .build();

        cacheService.set(cacheKey, dossier, CACHE_TTL_SECONDS);
        return dossier;
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewPrepOverviewDto getInterviewPrepOverview(UserPrincipal principal) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.INTERVIEW_PREPARATION, principal);

        Long userId = principal.getId();
        Long companyId = resolveCompanyId(principal);

        String cacheKey = redisKeyService.getInterviewPrepOverviewKey(userId, companyId);
        Optional<InterviewPrepOverviewDto> cached = cacheService.get(cacheKey, InterviewPrepOverviewDto.class);
        if (cached != null && cached.isPresent()) {
            return cached.get();
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime endOfToday = now.toLocalDate().atTime(23, 59, 59);

        List<Interview> assignedInterviews = interviewRepository.findByInterviewerId(userId);

        long upcomingCount = assignedInterviews.stream()
                .filter(i -> i.getStatus() == InterviewStatus.SCHEDULED && i.getScheduledAt().isAfter(now.minusHours(1)))
                .count();

        long todayCount = assignedInterviews.stream()
                .filter(i -> i.getStatus() == InterviewStatus.SCHEDULED &&
                        !i.getScheduledAt().isBefore(now.minusHours(1)) &&
                        !i.getScheduledAt().isAfter(endOfToday))
                .count();

        long pendingEvalCount = assignedInterviews.stream()
                .filter(i -> (i.getStatus() == InterviewStatus.COMPLETED || i.getScheduledAt().isBefore(now)) &&
                        !interviewEvaluationRepository.existsByInterviewIdAndInterviewerId(i.getId(), userId))
                .count();

        long overdueEvalCount = assignedInterviews.stream()
                .filter(i -> (i.getStatus() == InterviewStatus.COMPLETED || i.getScheduledAt().isBefore(now)) &&
                        i.getScheduledAt().isBefore(now.minusHours(24)) &&
                        !interviewEvaluationRepository.existsByInterviewIdAndInterviewerId(i.getId(), userId))
                .count();

        long completedCount = assignedInterviews.stream()
                .filter(i -> i.getStatus() == InterviewStatus.COMPLETED &&
                        interviewEvaluationRepository.existsByInterviewIdAndInterviewerId(i.getId(), userId))
                .count();

        long prepNeeded = assignedInterviews.stream()
                .filter(i -> i.getStatus() == InterviewStatus.SCHEDULED && i.getScheduledAt().isAfter(now) &&
                        !prepChecklistRepository.existsByInterviewIdAndInterviewerIdAndCompletedTrue(i.getId(), userId))
                .count();

        long hiringDecisionsCount = 0;
        if (isHiringManagerOrAdmin(principal)) {
            hiringDecisionsCount = countPendingHiringDecisions(companyId);
        }

        // Find next upcoming interview
        InterviewPrepRecommendationDto nextInterviewDto = null;
        Optional<Interview> nextOpt = assignedInterviews.stream()
                .filter(i -> i.getStatus() == InterviewStatus.SCHEDULED && i.getScheduledAt().isAfter(now))
                .min(Comparator.comparing(Interview::getScheduledAt));

        if (nextOpt.isPresent()) {
            Interview next = nextOpt.get();
            JobApplication app = next.getApplication();
            String candidateName = (app != null && app.getUser() != null) ? app.getUser().getName() : "Candidate";
            String title = (app != null && app.getJobTitle() != null) ? app.getJobTitle() : "Software Engineer";
            long hours = Duration.between(now, next.getScheduledAt()).toHours();

            nextInterviewDto = InterviewPrepRecommendationDto.builder()
                    .recommendationId("next:interview:" + next.getId())
                    .interviewId(next.getId())
                    .applicationId(app != null ? app.getId() : null)
                    .candidateName(candidateName)
                    .jobTitle(title)
                    .roundType(next.getRound() != null ? next.getRound().name() : "TECHNICAL")
                    .scheduledAt(next.getScheduledAt())
                    .durationMinutes(next.getDurationMinutes())
                    .hoursUntilInterview(hours)
                    .locationOrLink(next.getMeetingLink())
                    .actionUrl("/app/interviewer/interview-details/?id=" + next.getId())
                    .actionButtonText("Open Preparation Dossier")
                    .build();
        }

        InterviewPrepOverviewDto overview = InterviewPrepOverviewDto.builder()
                .upcomingInterviews(upcomingCount)
                .todayInterviews(todayCount)
                .pendingEvaluations(pendingEvalCount)
                .overdueEvaluations(overdueEvalCount)
                .prepNeeded(prepNeeded)
                .hiringDecisionsPending(hiringDecisionsCount)
                .completedInterviews(completedCount)
                .nextUpcomingInterview(nextInterviewDto)
                .build();

        cacheService.set(cacheKey, overview, CACHE_TTL_SECONDS);
        return overview;
    }

    @Override
    @Transactional
    public InterviewPreparationDossierDto updatePrepChecklist(UserPrincipal principal, Long interviewId, UpdatePrepChecklistRequest request) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.INTERVIEW_PREPARATION, principal);

        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found with id: " + interviewId));

        verifyInterviewAccess(principal, interview);

        User currentUser = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        InterviewPrepChecklist checklist = prepChecklistRepository
                .findByInterviewIdAndInterviewerId(interviewId, principal.getId())
                .orElseGet(() -> InterviewPrepChecklist.builder()
                        .interview(interview)
                        .interviewer(currentUser)
                        .build());

        if (request.getReviewedCandidateProfile() != null) {
            checklist.setReviewedCandidateProfile(request.getReviewedCandidateProfile());
        }
        if (request.getReviewedJobRequirements() != null) {
            checklist.setReviewedJobRequirements(request.getReviewedJobRequirements());
        }
        if (request.getReviewedQuestions() != null) {
            checklist.setReviewedQuestions(request.getReviewedQuestions());
        }
        if (request.getReviewedRubric() != null) {
            checklist.setReviewedRubric(request.getReviewedRubric());
        }
        if (request.getNotes() != null) {
            checklist.setNotes(request.getNotes().trim());
        }

        boolean allChecked = checklist.isReviewedCandidateProfile() &&
                checklist.isReviewedJobRequirements() &&
                checklist.isReviewedQuestions() &&
                checklist.isReviewedRubric();

        boolean shouldComplete = (request.getMarkCompleted() != null && request.getMarkCompleted()) || allChecked;
        checklist.setCompleted(shouldComplete);
        if (shouldComplete && checklist.getCompletedAt() == null) {
            checklist.setCompletedAt(LocalDateTime.now());
        }

        prepChecklistRepository.save(checklist);
        log.info("Updated interview preparation checklist #{} for interview #{} by user #{}", checklist.getId(), interviewId, principal.getId());

        Long companyId = resolveCompanyId(principal);
        cacheInvalidationService.invalidateInterviewPrep(principal.getId(), companyId);
        cacheInvalidationService.invalidateInterviewDossier(interviewId);

        return getInterviewPreparationDossier(principal, interviewId);
    }

    @Override
    @Transactional
    public void dismissRecommendation(UserPrincipal principal, String recommendationId, String reason) {
        securityValidator.assertCategoryPermittedForRole(RecommendationCategory.INTERVIEW_PREPARATION, principal);

        Long targetId = extractTargetId(recommendationId);
        RecommendationFeedback feedback = RecommendationFeedback.builder()
                .userId(principal.getId())
                .category(RecommendationCategory.INTERVIEW_PREPARATION)
                .targetId(targetId)
                .feedbackType(FeedbackType.DISMISS)
                .reason(reason != null ? reason.trim() : "Dismissed by interviewer")
                .active(true)
                .build();

        feedbackRepository.save(feedback);
        log.info("User #{} dismissed interview preparation recommendation '{}'", principal.getId(), recommendationId);

        Long companyId = resolveCompanyId(principal);
        cacheInvalidationService.invalidateInterviewPrep(principal.getId(), companyId);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<InterviewPrepRecommendationDto> getHiringManagerDecisions(UserPrincipal principal, int page, int size) {
        if (!isHiringManagerOrAdmin(principal)) {
            throw new AccessDeniedException("Hiring manager decisions are restricted to authorized Hiring Managers and Company Administrators");
        }

        Long companyId = resolveCompanyId(principal);
        List<InterviewPrepRecommendationDto> decisionRecs = detectHiringManagerDecisionActions(principal, companyId);

        int start = Math.min(page * size, decisionRecs.size());
        int end = Math.min(start + size, decisionRecs.size());
        List<InterviewPrepRecommendationDto> pageContent = decisionRecs.subList(start, end);

        PageImpl<InterviewPrepRecommendationDto> pageResult = new PageImpl<>(pageContent, PageRequest.of(page, size), decisionRecs.size());
        return PageResponse.of(pageResult);
    }

    // =========================================================================
    // DETECTION ENGINE IMPLEMENTATION
    // =========================================================================

    private List<InterviewPrepRecommendationDto> detectRecommendations(UserPrincipal principal, Long companyId) {
        List<InterviewPrepRecommendationDto> recs = new ArrayList<>();

        // 1. Detect assigned interviews for interviewer
        List<Interview> assignedInterviews = interviewRepository.findByInterviewerId(principal.getId());

        // Also if Hiring Manager/Recruiter/Admin, include relevant company interviews
        if (isHiringManagerOrAdmin(principal)) {
            List<Interview> allInterviews = interviewRepository.findByStatusIn(List.of(
                    InterviewStatus.SCHEDULED, InterviewStatus.RESCHEDULED));
            for (Interview iv : allInterviews) {
                if (iv.getInterviewer() == null || !iv.getInterviewer().getId().equals(principal.getId())) {
                    assignedInterviews.add(iv);
                }
            }
        }

        LocalDateTime now = LocalDateTime.now();

        for (Interview interview : assignedInterviews) {
            if (interview.getStatus() == InterviewStatus.CANCELLED) {
                continue;
            }

            JobApplication app = interview.getApplication();
            String candidateName = (app != null && app.getUser() != null) ? app.getUser().getName() : "Candidate";
            String jobTitle = (app != null && app.getJobTitle() != null) ? app.getJobTitle() : "Software Engineer";
            String roundStr = interview.getRound() != null ? interview.getRound().name() : "TECHNICAL";

            // A. Upcoming Interview Preparation
            if (interview.getStatus() == InterviewStatus.SCHEDULED && interview.getScheduledAt().isAfter(now.minusHours(1))) {
                Duration until = Duration.between(now, interview.getScheduledAt());
                long hoursUntil = Math.max(0, until.toHours());

                Optional<InterviewPrepChecklist> checklistOpt = prepChecklistRepository
                        .findByInterviewIdAndInterviewerId(interview.getId(), principal.getId());

                boolean completed = checklistOpt.isPresent() && checklistOpt.get().isCompleted();
                HiringActionPriority priority;
                String explanation;

                if (!completed) {
                    if (hoursUntil <= 4) {
                        priority = HiringActionPriority.CRITICAL;
                        explanation = String.format("Urgent: Interview with %s is scheduled in %d hours. Complete candidate briefing and review rubric.", candidateName, hoursUntil);
                    } else if (hoursUntil <= 24) {
                        priority = HiringActionPriority.HIGH;
                        explanation = String.format("Upcoming: Interview with %s is scheduled for %s. Review candidate profile and question prompts.", candidateName, formatDateTime(interview.getScheduledAt()));
                    } else {
                        priority = HiringActionPriority.MEDIUM;
                        explanation = String.format("Scheduled %s interview with %s for %s. Prepare evaluation rubric and tailored question prompts.", roundStr, candidateName, formatDateTime(interview.getScheduledAt()));
                    }
                } else {
                    if (hoursUntil <= 2) {
                        priority = HiringActionPriority.HIGH;
                        explanation = String.format("Preparation complete! Interview with %s starts in %d minutes. Join meeting when ready.", candidateName, Math.max(5, until.toMinutes()));
                    } else {
                        priority = HiringActionPriority.LOW;
                        explanation = String.format("Checklist completed for %s interview with %s. Review questions anytime before scheduled start.", roundStr, candidateName);
                    }
                }

                Map<String, Object> evidence = new HashMap<>();
                evidence.put("round", roundStr);
                evidence.put("scheduledAt", interview.getScheduledAt().toString());
                evidence.put("hoursUntil", hoursUntil);
                evidence.put("checklistCompleted", completed);

                recs.add(InterviewPrepRecommendationDto.builder()
                        .recommendationId("prep:interview:" + interview.getId())
                        .prepCategory(InterviewPrepCategory.UPCOMING_INTERVIEW_PREPARATION)
                        .priority(priority)
                        .status(completed ? HiringActionStatus.IN_PROGRESS : HiringActionStatus.RECOMMENDED)
                        .score(priorityToScore(priority))
                        .scoreType("INTERVIEW_PREPARATION_PRIORITY")
                        .title("Prepare for " + roundStr + " Interview: " + candidateName)
                        .explanation(explanation)
                        .interviewId(interview.getId())
                        .applicationId(app != null ? app.getId() : null)
                        .candidateId(app != null && app.getUser() != null ? app.getUser().getId() : null)
                        .candidateName(candidateName)
                        .jobTitle(jobTitle)
                        .roundType(roundStr)
                        .scheduledAt(interview.getScheduledAt())
                        .durationMinutes(interview.getDurationMinutes())
                        .locationOrLink(interview.getMeetingLink())
                        .deadline(interview.getScheduledAt())
                        .hoursUntilInterview(hoursUntil)
                        .actionUrl("/app/interviewer/interview-details/?id=" + interview.getId())
                        .actionButtonText("Open Preparation Dossier")
                        .prepChecklistCompleted(completed)
                        .supportingEvidence(evidence)
                        .build());

                // B. Interview logistics check: Missing meeting link
                if (interview.getMeetingLink() == null || interview.getMeetingLink().isBlank()) {
                    recs.add(InterviewPrepRecommendationDto.builder()
                            .recommendationId("logistics:interview:" + interview.getId())
                            .prepCategory(InterviewPrepCategory.INTERVIEW_WORKFLOW_BLOCKER)
                            .priority(hoursUntil <= 24 ? HiringActionPriority.HIGH : HiringActionPriority.MEDIUM)
                            .status(HiringActionStatus.RECOMMENDED)
                            .score(priorityToScore(hoursUntil <= 24 ? HiringActionPriority.HIGH : HiringActionPriority.MEDIUM))
                            .scoreType("INTERVIEW_PREPARATION_PRIORITY")
                            .title("Missing Meeting Coordinates: " + candidateName)
                            .explanation(String.format("Scheduled interview on %s has no video link or dial-in details recorded. Add meeting coordinates.", formatDateTime(interview.getScheduledAt())))
                            .interviewId(interview.getId())
                            .applicationId(app != null ? app.getId() : null)
                            .candidateName(candidateName)
                            .jobTitle(jobTitle)
                            .roundType(roundStr)
                            .scheduledAt(interview.getScheduledAt())
                            .actionUrl("/app/interviewer/interview-details/?id=" + interview.getId())
                            .actionButtonText("Update Meeting Link")
                            .build());
                }
            }

            // C. Pending Interview Feedback (Completed or time has passed)
            boolean evalExists = interviewEvaluationRepository.existsByInterviewIdAndInterviewerId(interview.getId(), principal.getId());
            boolean hasOccurred = interview.getStatus() == InterviewStatus.COMPLETED || interview.getScheduledAt().isBefore(now);

            if (hasOccurred && !evalExists) {
                Duration elapsed = Duration.between(interview.getScheduledAt(), now);
                long hoursElapsed = Math.max(1, elapsed.toHours());

                HiringActionPriority priority;
                InterviewPrepCategory category;
                String explanation;

                if (hoursElapsed >= 48) {
                    priority = HiringActionPriority.CRITICAL;
                    category = InterviewPrepCategory.INTERVIEW_FEEDBACK_DEADLINE;
                    explanation = String.format("Overdue: Evaluation for completed interview with %s is %d hours overdue (exceeds SLA). Submit evaluation now.", candidateName, hoursElapsed);
                } else if (hoursElapsed >= 24) {
                    priority = HiringActionPriority.HIGH;
                    category = InterviewPrepCategory.INTERVIEW_FEEDBACK_DEADLINE;
                    explanation = String.format("Action Required: %s interview with %s concluded %d hours ago. Please log evaluation scores.", roundStr, candidateName, hoursElapsed);
                } else {
                    priority = HiringActionPriority.HIGH;
                    category = InterviewPrepCategory.PENDING_INTERVIEW_FEEDBACK;
                    explanation = String.format("Interview with %s has concluded. Record your evaluation feedback and recommendation.", candidateName);
                }

                Map<String, Object> evidence = new HashMap<>();
                evidence.put("hoursElapsed", hoursElapsed);
                evidence.put("scheduledAt", interview.getScheduledAt().toString());

                recs.add(InterviewPrepRecommendationDto.builder()
                        .recommendationId("eval:interview:" + interview.getId())
                        .prepCategory(category)
                        .priority(priority)
                        .status(HiringActionStatus.RECOMMENDED)
                        .score(priorityToScore(priority))
                        .scoreType("INTERVIEW_PREPARATION_PRIORITY")
                        .title("Submit Evaluation: " + candidateName)
                        .explanation(explanation)
                        .interviewId(interview.getId())
                        .applicationId(app != null ? app.getId() : null)
                        .candidateId(app != null && app.getUser() != null ? app.getUser().getId() : null)
                        .candidateName(candidateName)
                        .jobTitle(jobTitle)
                        .roundType(roundStr)
                        .scheduledAt(interview.getScheduledAt())
                        .deadline(interview.getScheduledAt().plusHours(24))
                        .hoursOverdue(hoursElapsed > 24 ? hoursElapsed - 24 : 0)
                        .actionUrl("/app/interviewer/evaluation-form/?id=" + interview.getId())
                        .actionButtonText("Submit Evaluation")
                        .supportingEvidence(evidence)
                        .build());
            }
        }

        // D. Hiring Manager Decision Actions
        if (isHiringManagerOrAdmin(principal)) {
            recs.addAll(detectHiringManagerDecisionActions(principal, companyId));
        }

        return recs;
    }

    private List<InterviewPrepRecommendationDto> detectHiringManagerDecisionActions(UserPrincipal principal, Long companyId) {
        List<InterviewPrepRecommendationDto> decisionRecs = new ArrayList<>();

        List<Interview> activeInterviews = interviewRepository.findActiveInterviewsForPendingApplications();
        if (activeInterviews.isEmpty()) {
            return decisionRecs;
        }

        // Group interviews by application (Zero N+1)
        Map<JobApplication, List<Interview>> interviewsByApp = activeInterviews.stream()
                .filter(i -> i.getApplication() != null)
                .collect(Collectors.groupingBy(Interview::getApplication, LinkedHashMap::new, Collectors.toList()));

        // Batch-fetch evaluations for all completed interviews (Zero N+1)
        List<Long> completedInterviewIds = activeInterviews.stream()
                .filter(i -> i.getStatus() == InterviewStatus.COMPLETED)
                .map(Interview::getId)
                .toList();

        Map<Long, List<InterviewEvaluation>> evaluationsByInterview = completedInterviewIds.isEmpty()
                ? Collections.emptyMap()
                : interviewEvaluationRepository.findByInterviewIdIn(completedInterviewIds).stream()
                        .collect(Collectors.groupingBy(e -> e.getInterview().getId()));

        for (Map.Entry<JobApplication, List<Interview>> entry : interviewsByApp.entrySet()) {
            JobApplication app = entry.getKey();
            List<Interview> appInterviews = entry.getValue();

            boolean allInterviewsFinished = !appInterviews.isEmpty() && appInterviews.stream()
                    .allMatch(i -> i.getStatus() == InterviewStatus.COMPLETED);

            if (allInterviewsFinished) {
                List<InterviewEvaluation> evaluations = appInterviews.stream()
                        .flatMap(i -> evaluationsByInterview.getOrDefault(i.getId(), Collections.emptyList()).stream())
                        .toList();

                if (!evaluations.isEmpty()) {
                    double avgScore = evaluations.stream()
                            .mapToDouble(e -> e.getOverallScore() != null ? e.getOverallScore().doubleValue() : 3.0)
                            .average()
                            .orElse(3.0);

                    String candName = app.getUser() != null ? app.getUser().getName() : "Candidate";
                    String title = app.getJobTitle() != null ? app.getJobTitle() : "Software Engineer";

                    decisionRecs.add(InterviewPrepRecommendationDto.builder()
                            .recommendationId("hm:decision:app:" + app.getId())
                            .prepCategory(InterviewPrepCategory.HIRING_DECISION_REVIEW)
                            .priority(HiringActionPriority.HIGH)
                            .status(HiringActionStatus.RECOMMENDED)
                            .score(priorityToScore(HiringActionPriority.HIGH))
                            .scoreType("INTERVIEW_PREPARATION_PRIORITY")
                            .title("Hiring Decision Needed: " + candName)
                            .explanation(String.format("All %d interview rounds completed for %s (%s). Average panel score: %.1f / 5.0. Log hiring manager decision.",
                                    appInterviews.size(), candName, title, avgScore))
                            .applicationId(app.getId())
                            .candidateId(app.getUser() != null ? app.getUser().getId() : null)
                            .candidateName(candName)
                            .jobTitle(title)
                            .actionUrl("/app/hiring-manager/decisions/?applicationId=" + app.getId())
                            .actionButtonText("Make Hiring Decision")
                            .build());
                }
            }
        }

        return decisionRecs;
    }

    private long countPendingHiringDecisions(Long companyId) {
        return detectHiringManagerDecisionActions(null, companyId).size();
    }

    // =========================================================================
    // QUESTION BANK & RUBRIC GENERATION
    // =========================================================================

    private List<InterviewPreparationDossierDto.InterviewQuestionPrompt> buildTailoredQuestions(
            InterviewRound round, List<String> requiredSkills, List<String> candidateSkills) {

        List<InterviewPreparationDossierDto.InterviewQuestionPrompt> questions = new ArrayList<>();

        if (round == InterviewRound.TECHNICAL) {
            questions.add(InterviewPreparationDossierDto.InterviewQuestionPrompt.builder()
                    .category("Architecture & Concurrency")
                    .competency("Thread Safety & Distributed State")
                    .question("How would you design a thread-safe caching mechanism in Spring Boot that handles high-concurrency eviction and stampede prevention?")
                    .whatToLookFor("Mentions ConcurrentHashMap, Redis distributed locks, atomic primitives, and bounded TTL strategies.")
                    .difficulty("ADVANCED")
                    .build());

            questions.add(InterviewPreparationDossierDto.InterviewQuestionPrompt.builder()
                    .category("Data Access & Optimization")
                    .competency("PostgreSQL & JPA Performance")
                    .question("Walk us through identifying and diagnosing an N+1 query vulnerability in Spring Data JPA with Hibernate. How do you resolve it?")
                    .whatToLookFor("Mentions JOIN FETCH, EntityGraphs, batch fetching, and hibernate query logging.")
                    .difficulty("INTERMEDIATE")
                    .build());

            questions.add(InterviewPreparationDossierDto.InterviewQuestionPrompt.builder()
                    .category("System Resilience")
                    .competency("Fault Tolerance & Circuit Breaking")
                    .question("How do you handle cascading failures across distributed microservices when a downstream dependency experiences severe latency?")
                    .whatToLookFor("Mentions Circuit Breaker pattern (Resilience4j), timeouts, fallback degrades, and asynchronous decoupling.")
                    .difficulty("ADVANCED")
                    .build());
        } else if (round == InterviewRound.MANAGERIAL) {
            questions.add(InterviewPreparationDossierDto.InterviewQuestionPrompt.builder()
                    .category("Engineering Delivery")
                    .competency("Cross-functional Execution")
                    .question("Describe a scenario where a high-priority business deliverable was delayed by technical debt. How did you negotiate tradeoffs?")
                    .whatToLookFor("Balances business urgency with code health; establishes transparent risk assessment and incremental refactoring milestones.")
                    .difficulty("INTERMEDIATE")
                    .build());

            questions.add(InterviewPreparationDossierDto.InterviewQuestionPrompt.builder()
                    .category("Mentorship & Culture")
                    .competency("Talent Development")
                    .question("How do you mentor mid-level engineers toward architectural autonomy and code ownership?")
                    .whatToLookFor("Structured pair programming, design doc reviews, blameless postmortems, and delegating ownership.")
                    .difficulty("INTERMEDIATE")
                    .build());
        } else {
            // HR / Cultural / General
            questions.add(InterviewPreparationDossierDto.InterviewQuestionPrompt.builder()
                    .category("Collaboration")
                    .competency("Conflict Resolution")
                    .question("Tell us about a technical disagreement you had with a peer or lead architect. How did you resolve the impasse?")
                    .whatToLookFor("Constructive, evidence-based discussion; commits to team consensus and avoids personal friction.")
                    .difficulty("BASIC")
                    .build());

            questions.add(InterviewPreparationDossierDto.InterviewQuestionPrompt.builder()
                    .category("Career Motivation")
                    .competency("Role Alignment")
                    .question("What technical challenges in this role excite you most, and where do you see your engineering focus evolving over the next two years?")
                    .whatToLookFor("Authentic curiosity, proactive self-learning, and clear alignment with company engineering direction.")
                    .difficulty("BASIC")
                    .build());
        }

        return questions;
    }

    private List<InterviewPreparationDossierDto.RubricDimension> buildStandardRubric(InterviewRound round) {
        List<InterviewPreparationDossierDto.RubricDimension> rubric = new ArrayList<>();

        rubric.add(InterviewPreparationDossierDto.RubricDimension.builder()
                .name("Technical Knowledge & Engineering Rigor")
                .description("Depth of understanding in core programming languages, frameworks, concurrency, and architecture.")
                .maxScore(5)
                .criteria1("Struggles with basic syntax and core principles; requires extensive guidance.")
                .criteria3("Demonstrates solid competence with expected frameworks; writes clean, functional code.")
                .criteria5("Mastery of deep runtime internals, edge cases, distributed systems, and performance tuning.")
                .build());

        rubric.add(InterviewPreparationDossierDto.RubricDimension.builder()
                .name("Problem Solving & Analytical Thinking")
                .description("Ability to break down ambiguous business requirements into modular, testable components.")
                .maxScore(5)
                .criteria1("Jumps into code without understanding constraints; unable to adapt to changing assumptions.")
                .criteria3("Asks clarifying questions, considers edge cases, and delivers a robust working solution.")
                .criteria5("Explores optimal complexity tradeoffs, proactively anticipates scaling bottlenecks.")
                .build());

        rubric.add(InterviewPreparationDossierDto.RubricDimension.builder()
                .name("Communication & Technical Articulation")
                .description("Clarity in explaining technical tradeoffs, receiving feedback, and structured dialogue.")
                .maxScore(5)
                .criteria1("Difficult to follow; defensive when challenged on architectural choices.")
                .criteria3("Explains reasoning clearly; receptive to interviewer hints and collaborative.")
                .criteria5("Crisp, engaging communicator who articulates complex abstractions with structured brevity.")
                .build());

        rubric.add(InterviewPreparationDossierDto.RubricDimension.builder()
                .name("System Design & Architecture")
                .description("Designing scalable, fault-tolerant systems with clean data modeling and separation of concerns.")
                .maxScore(5)
                .criteria1("Lacks understanding of decoupling, data consistency, or network boundaries.")
                .criteria3("Constructs clean multi-tiered architecture with appropriate database and cache choices.")
                .criteria5("Designs elegant, enterprise-scale distributed architecture with zero single-points-of-failure.")
                .build());

        return rubric;
    }

    // =========================================================================
    // HELPER METHODS
    // =========================================================================

    private void verifyInterviewAccess(UserPrincipal principal, Interview interview) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to access interview preparation");
        }
        if (principal.getRole() == Role.ADMIN || principal.getRole() == Role.SUPER_ADMIN) {
            return;
        }

        // Assigned interviewer access
        if (interview.getInterviewer() != null && interview.getInterviewer().getId().equals(principal.getId())) {
            return;
        }

        // Company role access: verify caller is an active member of the company that owns the application
        if (principal.getRole() == Role.COMPANY_OWNER || principal.getRole() == Role.COMPANY_ADMIN ||
                principal.getRole() == Role.HIRING_MANAGER || principal.getRole() == Role.RECRUITER) {
            String appCompany = interview.getApplication() != null ? interview.getApplication().getCompanyName() : null;
            if (appCompany != null) {
                boolean matchesCompany = companyMemberRepository.findByUserId(principal.getId()).stream()
                        .filter(cm -> cm.getStatus() == CompanyMemberStatus.ACTIVE && cm.getCompany() != null)
                        .anyMatch(cm -> appCompany.equalsIgnoreCase(cm.getCompany().getName()));
                if (matchesCompany) {
                    return;
                }
            }
        }

        throw new AccessDeniedException("Access denied: You are not authorized to view interview #" + interview.getId());
    }

    private Long resolveCompanyId(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            return null;
        }
        Optional<CompanyMember> membership = companyMemberRepository.findByUserId(principal.getId()).stream()
                .filter(cm -> cm.getStatus() == CompanyMemberStatus.ACTIVE && cm.getCompany() != null)
                .findFirst();
        return membership.map(cm -> cm.getCompany().getId()).orElse(null);
    }

    private boolean isHiringManagerOrAdmin(UserPrincipal principal) {
        if (principal == null) return false;
        Role r = principal.getRole();
        return r == Role.ADMIN || r == Role.SUPER_ADMIN || r == Role.COMPANY_OWNER ||
                r == Role.COMPANY_ADMIN || r == Role.HIRING_MANAGER || r == Role.RECRUITER;
    }

    private Set<String> getSuppressedRecommendationIds(Long userId) {
        List<Long> suppressedIds = feedbackRepository.findActiveSuppressedTargetIds(
                userId,
                RecommendationCategory.INTERVIEW_PREPARATION,
                Set.of(FeedbackType.DISMISS, FeedbackType.NOT_INTERESTED),
                LocalDateTime.now()
        );
        if (suppressedIds == null) {
            return Collections.emptySet();
        }
        return suppressedIds.stream()
                .map(id -> "prep:interview:" + id)
                .collect(Collectors.toSet());
    }

    private Long extractTargetId(String recommendationId) {
        if (recommendationId == null) return 0L;
        try {
            int lastColon = recommendationId.lastIndexOf(':');
            if (lastColon != -1 && lastColon < recommendationId.length() - 1) {
                return Long.parseLong(recommendationId.substring(lastColon + 1));
            }
        } catch (NumberFormatException ignored) {}
        return 0L;
    }

    private Double priorityToScore(HiringActionPriority priority) {
        if (priority == null) return 50.0;
        return switch (priority) {
            case CRITICAL -> 100.0;
            case HIGH -> 75.0;
            case MEDIUM -> 50.0;
            case LOW -> 25.0;
        };
    }

    private String formatDateTime(LocalDateTime dt) {
        if (dt == null) return "TBD";
        return dt.format(java.time.format.DateTimeFormatter.ofPattern("MMM dd, yyyy 'at' hh:mm a"));
    }

    private String formatExperienceDuration(java.time.LocalDate start, java.time.LocalDate end) {
        if (start == null) return "Past role";
        String startStr = start.getYear() + "";
        String endStr = end != null ? end.getYear() + "" : "Present";
        return startStr + " – " + endStr;
    }
}
