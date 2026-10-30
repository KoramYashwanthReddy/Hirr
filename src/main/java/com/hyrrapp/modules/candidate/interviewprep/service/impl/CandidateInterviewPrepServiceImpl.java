package com.hyrrapp.modules.candidate.interviewprep.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.matrix.FeatureAccessEvaluationDto;
import com.hyrrapp.modules.billing.matrix.FeatureEntitlementMatrixService;
import com.hyrrapp.modules.candidate.interviewprep.dto.*;
import com.hyrrapp.modules.candidate.interviewprep.entity.*;
import com.hyrrapp.modules.candidate.interviewprep.repository.*;
import com.hyrrapp.modules.candidate.interviewprep.service.CandidateInterviewPrepService;
import com.hyrrapp.modules.candidate.planner.dto.PlannerInterviewContextDto;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CandidateInterviewPrepServiceImpl implements CandidateInterviewPrepService {

    private final CandidateInterviewPrepPlanRepository planRepository;
    private final CandidateInterviewPrepChecklistItemRepository checklistItemRepository;
    private final InterviewPrepResourceRepository resourceRepository;
    private final CandidatePrepResourceBookmarkRepository bookmarkRepository;
    private final CandidateInterviewPrivateNoteRepository privateNoteRepository;
    private final CandidateInterviewPracticeSessionRepository practiceSessionRepository;
    private final CandidateInterviewPrepTemplateRepository templateRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final InterviewRepository interviewRepository;
    private final FeatureEntitlementMatrixService entitlementMatrixService;
    private final ObjectMapper objectMapper;

    private static final String FEATURE_INTERVIEW_PREP = "CANDIDATE_INTERVIEW_PREP";
    private static final String FEATURE_INTERVIEW_PREP_ADVANCED = "CANDIDATE_INTERVIEW_PREP_ADVANCED";

    @Override
    @Transactional(readOnly = true)
    public PrepDashboardDto getDashboard(User candidate) {
        Long userId = candidate.getId();

        long activePlans = planRepository.countActivePlans(userId);
        long completedPlans = planRepository.countCompletedPlans(userId);
        long completedItems = checklistItemRepository.countCompletedItems(userId);
        long pendingItems = checklistItemRepository.countPendingItems(userId);
        long totalItems = completedItems + pendingItems;
        int overallPct = totalItems > 0 ? (int) Math.round(((double) completedItems / totalItems) * 100.0) : 0;

        long totalPracticeMinutes = practiceSessionRepository.sumPracticeDurationMinutesByCandidate(userId);
        double totalPracticeHours = Math.round((totalPracticeMinutes / 60.0) * 10.0) / 10.0;
        long totalSessions = practiceSessionRepository.countSessionsByCandidate(userId);

        // Fetch recent active plans
        List<CandidateInterviewPrepPlan> recentEntityPlans = planRepository.findRecentPlans(userId, PageRequest.of(0, 5));
        List<PrepPlanDto> activePlanDtos = recentEntityPlans.stream()
                .map(this::toPlanDto)
                .collect(Collectors.toList());

        // Fetch upcoming interviews
        List<Interview> upcomingInterviews = interviewRepository.findUpcomingInterviews(
                userId,
                List.of(InterviewStatus.SCHEDULED),
                java.time.LocalDateTime.now(),
                PageRequest.of(0, 10)
        );

        List<PlannerInterviewContextDto> interviewContexts = upcomingInterviews.stream()
                .filter(i -> i.getScheduledAt() != null)
                .map(i -> PlannerInterviewContextDto.builder()
                        .interviewId(i.getId())
                        .applicationId(i.getApplicationId())
                        .jobTitle(i.getApplication() != null && i.getApplication().getJobTitle() != null ? i.getApplication().getJobTitle() : "Candidate Interview")
                        .companyName(i.getApplication() != null && i.getApplication().getCompanyName() != null
                                ? i.getApplication().getCompanyName() : "Enterprise Partner")
                        .round(i.getRound() != null ? i.getRound().name() : "General Round")
                        .scheduledAt(i.getScheduledAt())
                        .status(i.getStatus() != null ? i.getStatus().name() : "SCHEDULED")
                        .build())
                .collect(Collectors.toList());

        // Featured resources
        List<InterviewPrepResource> featuredEntities = resourceRepository.findTop5ByIsPublishedTrueAndIsFeaturedTrueOrderByCreatedAtDesc();
        List<Long> bookmarkedIds = bookmarkRepository.findBookmarkedResourceIds(userId);
        List<PrepResourceDto> featuredDtos = featuredEntities.stream()
                .map(r -> toResourceDto(r, bookmarkedIds.contains(r.getId())))
                .collect(Collectors.toList());

        return PrepDashboardDto.builder()
                .totalActivePlans(activePlans)
                .completedPlansCount(completedPlans)
                .totalChecklistItems(totalItems)
                .completedChecklistItems(completedItems)
                .pendingChecklistItems(pendingItems)
                .overallCompletionPercentage(overallPct)
                .totalPracticeMinutes(totalPracticeMinutes)
                .totalPracticeHours(totalPracticeHours)
                .totalPracticeSessionsCount(totalSessions)
                .upcomingInterviewsRequiringPrepCount(interviewContexts.size())
                .activePlans(activePlanDtos)
                .upcomingInterviews(interviewContexts)
                .featuredResources(featuredDtos)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PrepEntitlementDto getEntitlements(User candidate) {
        FeatureAccessEvaluationDto coreAccess = null;
        FeatureAccessEvaluationDto advancedAccess = null;
        if (entitlementMatrixService != null) {
            coreAccess = entitlementMatrixService.evaluateAccess(
                    candidate, FEATURE_INTERVIEW_PREP, null, candidate.getId(), null
            );
            advancedAccess = entitlementMatrixService.evaluateAccess(
                    candidate, FEATURE_INTERVIEW_PREP_ADVANCED, null, candidate.getId(), null
            );
        }

        boolean isAdvanced = advancedAccess != null && advancedAccess.isOverallAllowed();
        boolean isCore = coreAccess == null || coreAccess.isOverallAllowed();
        String tier = isAdvanced ? "PRO" : (isCore ? "FREE" : "RESTRICTED");
        int maxPlans = isAdvanced ? -1 : 10;
        long activePlans = planRepository.countActivePlans(candidate.getId());
        long remaining = maxPlans == -1 ? 999999L : Math.max(0, maxPlans - activePlans);

        return PrepEntitlementDto.builder()
                .tier(tier)
                .isAdvancedPrepEnabled(isAdvanced)
                .maxActivePlans(maxPlans)
                .activePlansCount(activePlans)
                .remainingPlanCapacity(remaining)
                .customTemplatesAllowed(isAdvanced)
                .bookmarkingAllowed(isAdvanced)
                .upgradeUrl("/app/user/settings/subscription.html")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PrepPlanDto> listPlans(User candidate, PrepPlanStatus status, Pageable pageable) {
        Page<CandidateInterviewPrepPlan> page = (status == null)
                ? planRepository.findByCandidateUserId(candidate.getId(), pageable)
                : planRepository.findByCandidateUserIdAndStatus(candidate.getId(), status, pageable);

        List<PrepPlanDto> dtos = page.getContent().stream()
                .map(this::toPlanDto)
                .collect(Collectors.toList());

        return new PageImpl<>(dtos, pageable, page.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public PrepPlanDto getPlan(User candidate, Long planId) {
        CandidateInterviewPrepPlan plan = findPlanOwnedByCandidate(candidate, planId);
        return toPlanDto(plan);
    }

    @Override
    @Transactional
    public PrepPlanDto createPlan(User candidate, CreatePrepPlanRequest request) {
        PrepEntitlementDto entitlements = getEntitlements(candidate);
        if (entitlements.getMaxActivePlans() != -1 && entitlements.getActivePlansCount() >= entitlements.getMaxActivePlans()) {
            throw new BadRequestException("You have reached the maximum of " + entitlements.getMaxActivePlans()
                    + " active preparation plans for your current plan. Complete existing plans or upgrade to Pro.");
        }

        JobApplication app = resolveAuthorizedApplication(candidate, request.getApplicationId());
        Interview interview = resolveAuthorizedInterview(candidate, request.getInterviewId());

        CandidateInterviewPrepPlan plan = CandidateInterviewPrepPlan.builder()
                .candidateUser(candidate)
                .jobApplication(app)
                .interview(interview)
                .title(request.getTitle().trim())
                .description(request.getDescription())
                .priority(request.getPriority())
                .status(PrepPlanStatus.IN_PROGRESS)
                .targetCompletionDate(request.getTargetCompletionDate())
                .build();

        CandidateInterviewPrepPlan saved = planRepository.save(plan);

        // If initial checklist items provided
        if (request.getInitialItems() != null && !request.getInitialItems().isEmpty()) {
            int order = 0;
            for (CreateChecklistItemRequest itemReq : request.getInitialItems()) {
                CandidateInterviewPrepChecklistItem item = CandidateInterviewPrepChecklistItem.builder()
                        .plan(saved)
                        .candidateUser(candidate)
                        .title(itemReq.getTitle().trim())
                        .description(itemReq.getDescription())
                        .category(itemReq.getCategory() != null ? itemReq.getCategory() : PrepChecklistCategory.GENERAL)
                        .completed(false)
                        .dueDate(itemReq.getDueDate())
                        .displayOrder(itemReq.getDisplayOrder() != null ? itemReq.getDisplayOrder() : order++)
                        .build();
                checklistItemRepository.save(item);
                saved.getChecklistItems().add(item);
            }
        }

        log.info("[InterviewPrep] Created plan {} for candidate {}", saved.getId(), candidate.getId());
        return toPlanDto(saved);
    }

    @Override
    @Transactional
    public PrepPlanDto updatePlan(User candidate, Long planId, UpdatePrepPlanRequest request) {
        CandidateInterviewPrepPlan plan = findPlanOwnedByCandidate(candidate, planId);

        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            plan.setTitle(request.getTitle().trim());
        }
        if (request.getDescription() != null) {
            plan.setDescription(request.getDescription());
        }
        if (request.getPriority() != null) {
            plan.setPriority(request.getPriority());
        }
        if (request.getTargetCompletionDate() != null) {
            plan.setTargetCompletionDate(request.getTargetCompletionDate());
        }
        if (request.getStatus() != null) {
            plan.setStatus(request.getStatus());
            if (request.getStatus() == PrepPlanStatus.COMPLETED && plan.getCompletedAt() == null) {
                plan.setCompletedAt(Instant.now());
            } else if (request.getStatus() != PrepPlanStatus.COMPLETED) {
                plan.setCompletedAt(null);
            }
        }

        CandidateInterviewPrepPlan updated = planRepository.save(plan);
        return toPlanDto(updated);
    }

    @Override
    @Transactional
    public PrepPlanDto completePlan(User candidate, Long planId, boolean completed) {
        CandidateInterviewPrepPlan plan = findPlanOwnedByCandidate(candidate, planId);
        if (completed) {
            plan.setStatus(PrepPlanStatus.COMPLETED);
            plan.setCompletedAt(Instant.now());
        } else {
            plan.setStatus(PrepPlanStatus.IN_PROGRESS);
            plan.setCompletedAt(null);
        }
        CandidateInterviewPrepPlan saved = planRepository.save(plan);
        return toPlanDto(saved);
    }

    @Override
    @Transactional
    public PrepPlanDto duplicatePlan(User candidate, Long planId) {
        CandidateInterviewPrepPlan original = findPlanOwnedByCandidate(candidate, planId);

        CandidateInterviewPrepPlan duplicate = CandidateInterviewPrepPlan.builder()
                .candidateUser(candidate)
                .jobApplication(original.getJobApplication())
                .interview(original.getInterview())
                .title("Copy of " + original.getTitle())
                .description(original.getDescription())
                .priority(original.getPriority())
                .status(PrepPlanStatus.IN_PROGRESS)
                .targetCompletionDate(original.getTargetCompletionDate())
                .templateApplied(original.getTemplateApplied())
                .build();

        CandidateInterviewPrepPlan saved = planRepository.save(duplicate);

        List<CandidateInterviewPrepChecklistItem> originalItems = checklistItemRepository.findByPlanIdOrderByDisplayOrderAscIdAsc(original.getId());
        for (CandidateInterviewPrepChecklistItem item : originalItems) {
            CandidateInterviewPrepChecklistItem newItem = CandidateInterviewPrepChecklistItem.builder()
                    .plan(saved)
                    .candidateUser(candidate)
                    .title(item.getTitle())
                    .description(item.getDescription())
                    .category(item.getCategory())
                    .completed(false)
                    .dueDate(item.getDueDate())
                    .displayOrder(item.getDisplayOrder())
                    .build();
            checklistItemRepository.save(newItem);
            saved.getChecklistItems().add(newItem);
        }

        log.info("[InterviewPrep] Duplicated plan {} to new plan {}", planId, saved.getId());
        return toPlanDto(saved);
    }

    @Override
    @Transactional
    public void deletePlan(User candidate, Long planId) {
        CandidateInterviewPrepPlan plan = findPlanOwnedByCandidate(candidate, planId);
        planRepository.delete(plan);
        log.info("[InterviewPrep] Deleted plan {} for candidate {}", planId, candidate.getId());
    }

    @Override
    @Transactional
    public PrepChecklistItemDto addChecklistItem(User candidate, Long planId, CreateChecklistItemRequest request) {
        CandidateInterviewPrepPlan plan = findPlanOwnedByCandidate(candidate, planId);

        int displayOrder = (request.getDisplayOrder() != null)
                ? request.getDisplayOrder()
                : (int) checklistItemRepository.countByPlanId(planId);

        CandidateInterviewPrepChecklistItem item = CandidateInterviewPrepChecklistItem.builder()
                .plan(plan)
                .candidateUser(candidate)
                .title(request.getTitle().trim())
                .description(request.getDescription())
                .category(request.getCategory() != null ? request.getCategory() : PrepChecklistCategory.GENERAL)
                .completed(false)
                .dueDate(request.getDueDate())
                .displayOrder(displayOrder)
                .build();

        CandidateInterviewPrepChecklistItem saved = checklistItemRepository.save(item);
        return toChecklistItemDto(saved);
    }

    @Override
    @Transactional
    public PrepChecklistItemDto updateChecklistItem(User candidate, Long itemId, UpdateChecklistItemRequest request) {
        CandidateInterviewPrepChecklistItem item = checklistItemRepository.findByIdAndCandidateUserId(itemId, candidate.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Checklist item not found: " + itemId));

        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            item.setTitle(request.getTitle().trim());
        }
        if (request.getDescription() != null) {
            item.setDescription(request.getDescription());
        }
        if (request.getCategory() != null) {
            item.setCategory(request.getCategory());
        }
        if (request.getDueDate() != null) {
            item.setDueDate(request.getDueDate());
        }
        if (request.getDisplayOrder() != null) {
            item.setDisplayOrder(request.getDisplayOrder());
        }
        if (request.getCompleted() != null) {
            item.setCompleted(request.getCompleted());
            if (request.getCompleted()) {
                item.setCompletedAt(Instant.now());
            } else {
                item.setCompletedAt(null);
            }
        }

        CandidateInterviewPrepChecklistItem saved = checklistItemRepository.save(item);
        return toChecklistItemDto(saved);
    }

    @Override
    @Transactional
    public void deleteChecklistItem(User candidate, Long itemId) {
        CandidateInterviewPrepChecklistItem item = checklistItemRepository.findByIdAndCandidateUserId(itemId, candidate.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Checklist item not found: " + itemId));
        checklistItemRepository.delete(item);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PrepResourceDto> listResources(User candidate, PrepResourceCategory category, PrepResourceType resourceType, String search, Pageable pageable) {
        Page<InterviewPrepResource> page = resourceRepository.searchResources(category, resourceType, search, pageable);
        List<Long> bookmarkedIds = bookmarkRepository.findBookmarkedResourceIds(candidate.getId());

        List<PrepResourceDto> dtos = page.getContent().stream()
                .map(r -> toResourceDto(r, bookmarkedIds.contains(r.getId())))
                .collect(Collectors.toList());

        return new PageImpl<>(dtos, pageable, page.getTotalElements());
    }

    @Override
    @Transactional
    public void bookmarkResource(User candidate, Long resourceId, boolean bookmark) {
        PrepEntitlementDto entitlements = getEntitlements(candidate);
        if (!entitlements.isBookmarkingAllowed()) {
            throw new BadRequestException("Resource bookmarking is available on Pro and Premium subscription plans.");
        }

        InterviewPrepResource resource = resourceRepository.findById(resourceId)
                .orElseThrow(() -> new ResourceNotFoundException("Resource not found: " + resourceId));

        if (bookmark) {
            if (!bookmarkRepository.existsByCandidateUserIdAndResourceId(candidate.getId(), resourceId)) {
                CandidatePrepResourceBookmark b = CandidatePrepResourceBookmark.builder()
                        .candidateUser(candidate)
                        .resource(resource)
                        .build();
                bookmarkRepository.save(b);
            }
        } else {
            bookmarkRepository.deleteByCandidateUserIdAndResourceId(candidate.getId(), resourceId);
        }
    }

    @Override
    @Transactional
    public PracticeSessionDto logPracticeSession(User candidate, LogPracticeSessionRequest request) {
        CandidateInterviewPrepPlan plan = null;
        if (request.getPlanId() != null) {
            plan = findPlanOwnedByCandidate(candidate, request.getPlanId());
        }

        Interview interview = null;
        if (request.getInterviewId() != null) {
            interview = resolveAuthorizedInterview(candidate, request.getInterviewId());
        }

        CandidateInterviewPracticeSession session = CandidateInterviewPracticeSession.builder()
                .candidateUser(candidate)
                .plan(plan)
                .interview(interview)
                .title(request.getTitle().trim())
                .practiceCategory(request.getPracticeCategory())
                .sessionDate(request.getSessionDate() != null ? request.getSessionDate() : Instant.now())
                .durationMinutes(request.getDurationMinutes())
                .topicsPracticed(request.getTopicsPracticed())
                .personalReflection(request.getPersonalReflection())
                .selfReportedConfidence(request.getSelfReportedConfidence() != null ? request.getSelfReportedConfidence() : "MEDIUM")
                .build();

        CandidateInterviewPracticeSession saved = practiceSessionRepository.save(session);
        log.info("[InterviewPrep] Candidate {} logged practice session {} ({} min, {})",
                candidate.getId(), saved.getId(), saved.getDurationMinutes(), saved.getPracticeCategory());
        return toPracticeSessionDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PracticeSessionDto> listPracticeSessions(User candidate, PracticeCategory category, Pageable pageable) {
        Page<CandidateInterviewPracticeSession> page = (category == null)
                ? practiceSessionRepository.findByCandidateUserId(candidate.getId(), pageable)
                : practiceSessionRepository.findByCandidateUserIdAndPracticeCategory(candidate.getId(), category, pageable);

        List<PracticeSessionDto> dtos = page.getContent().stream()
                .map(this::toPracticeSessionDto)
                .collect(Collectors.toList());

        return new PageImpl<>(dtos, pageable, page.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public PracticeHistorySummaryDto getPracticeHistorySummary(User candidate) {
        Long userId = candidate.getId();
        long totalSessions = practiceSessionRepository.countSessionsByCandidate(userId);
        long totalMinutes = practiceSessionRepository.sumPracticeDurationMinutesByCandidate(userId);
        double totalHours = Math.round((totalMinutes / 60.0) * 10.0) / 10.0;

        List<Object[]> aggregates = practiceSessionRepository.aggregateSessionsByCategory(userId);
        Map<String, Long> countMap = new LinkedHashMap<>();
        Map<String, Long> durationMap = new LinkedHashMap<>();

        for (Object[] row : aggregates) {
            String cat = row[0] != null ? row[0].toString() : "OTHER";
            Long count = (Long) row[1];
            Long dur = (Long) row[2];
            countMap.put(cat, count);
            durationMap.put(cat, dur);
        }

        return PracticeHistorySummaryDto.builder()
                .totalSessions(totalSessions)
                .totalMinutes(totalMinutes)
                .totalHours(totalHours)
                .categoryCountMap(countMap)
                .categoryDurationMinutesMap(durationMap)
                .build();
    }

    @Override
    @Transactional
    public void deletePracticeSession(User candidate, Long sessionId) {
        CandidateInterviewPracticeSession session = practiceSessionRepository.findByIdAndCandidateUserId(sessionId, candidate.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Practice session not found: " + sessionId));
        practiceSessionRepository.delete(session);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PrivateNoteDto> listNotes(User candidate, Long planId, Long interviewId, Long applicationId) {
        Long userId = candidate.getId();
        List<CandidateInterviewPrivateNote> notes;

        if (planId != null) {
            notes = privateNoteRepository.findByCandidateUserIdAndPlanIdOrderByUpdatedAtDesc(userId, planId);
        } else if (interviewId != null) {
            notes = privateNoteRepository.findByCandidateUserIdAndInterviewIdOrderByUpdatedAtDesc(userId, interviewId);
        } else if (applicationId != null) {
            notes = privateNoteRepository.findByCandidateUserIdAndJobApplicationIdOrderByUpdatedAtDesc(userId, applicationId);
        } else {
            notes = privateNoteRepository.findByCandidateUserIdOrderByUpdatedAtDesc(userId);
        }

        return notes.stream().map(this::toNoteDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public PrivateNoteDto createNote(User candidate, CreatePrivateNoteRequest request) {
        CandidateInterviewPrepPlan plan = (request.getPlanId() != null)
                ? findPlanOwnedByCandidate(candidate, request.getPlanId()) : null;
        Interview interview = (request.getInterviewId() != null)
                ? resolveAuthorizedInterview(candidate, request.getInterviewId()) : null;
        JobApplication app = (request.getApplicationId() != null)
                ? resolveAuthorizedApplication(candidate, request.getApplicationId()) : null;

        CandidateInterviewPrivateNote note = CandidateInterviewPrivateNote.builder()
                .candidateUser(candidate)
                .plan(plan)
                .interview(interview)
                .jobApplication(app)
                .title(request.getTitle().trim())
                .content(request.getContent())
                .build();

        CandidateInterviewPrivateNote saved = privateNoteRepository.save(note);
        return toNoteDto(saved);
    }

    @Override
    @Transactional
    public PrivateNoteDto updateNote(User candidate, Long noteId, CreatePrivateNoteRequest request) {
        CandidateInterviewPrivateNote note = privateNoteRepository.findByIdAndCandidateUserId(noteId, candidate.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Private note not found: " + noteId));

        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            note.setTitle(request.getTitle().trim());
        }
        if (request.getContent() != null) {
            note.setContent(request.getContent());
        }

        CandidateInterviewPrivateNote saved = privateNoteRepository.save(note);
        return toNoteDto(saved);
    }

    @Override
    @Transactional
    public void deleteNote(User candidate, Long noteId) {
        CandidateInterviewPrivateNote note = privateNoteRepository.findByIdAndCandidateUserId(noteId, candidate.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Private note not found: " + noteId));
        privateNoteRepository.delete(note);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PrepTemplateDto> listTemplates(User candidate) {
        List<CandidateInterviewPrepTemplate> templates = templateRepository.findAllAvailableTemplates(candidate.getId());
        return templates.stream()
                .map(t -> PrepTemplateDto.builder()
                        .id(t.getId())
                        .title(t.getTitle())
                        .description(t.getDescription())
                        .category(t.getCategory())
                        .isSystemTemplate(t.isSystemTemplate())
                        .templateItemsJson(t.getTemplateItemsJson())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public PrepPlanDto applyTemplate(User candidate, ApplyTemplateRequest request) {
        PrepEntitlementDto entitlements = getEntitlements(candidate);
        if (entitlements.getMaxActivePlans() != -1 && entitlements.getActivePlansCount() >= entitlements.getMaxActivePlans()) {
            throw new BadRequestException("You have reached the maximum of " + entitlements.getMaxActivePlans()
                    + " active preparation plans for your current plan. Complete existing plans or upgrade to Pro.");
        }

        CandidateInterviewPrepTemplate template = templateRepository.findById(request.getTemplateId())
                .orElseThrow(() -> new ResourceNotFoundException("Preparation template not found: " + request.getTemplateId()));

        JobApplication app = resolveAuthorizedApplication(candidate, request.getApplicationId());
        Interview interview = resolveAuthorizedInterview(candidate, request.getInterviewId());

        String planTitle = (request.getCustomTitle() != null && !request.getCustomTitle().isBlank())
                ? request.getCustomTitle().trim()
                : template.getTitle();

        CandidateInterviewPrepPlan plan = CandidateInterviewPrepPlan.builder()
                .candidateUser(candidate)
                .jobApplication(app)
                .interview(interview)
                .title(planTitle)
                .description(template.getDescription())
                .priority(request.getPriority())
                .status(PrepPlanStatus.IN_PROGRESS)
                .targetCompletionDate(request.getTargetCompletionDate())
                .templateApplied(template.getTitle())
                .build();

        CandidateInterviewPrepPlan saved = planRepository.save(plan);

        // Parse items JSON
        try {
            List<Map<String, String>> items = objectMapper.readValue(
                    template.getTemplateItemsJson(),
                    new TypeReference<List<Map<String, String>>>() {}
            );

            int order = 0;
            for (Map<String, String> itemMap : items) {
                String title = itemMap.get("title");
                String desc = itemMap.get("description");
                String catStr = itemMap.get("category");
                PrepChecklistCategory cat = PrepChecklistCategory.GENERAL;
                if (catStr != null) {
                    try {
                        cat = PrepChecklistCategory.valueOf(catStr);
                    } catch (Exception ignored) {}
                }

                CandidateInterviewPrepChecklistItem item = CandidateInterviewPrepChecklistItem.builder()
                        .plan(saved)
                        .candidateUser(candidate)
                        .title(title != null ? title : "Checklist Item")
                        .description(desc)
                        .category(cat)
                        .completed(false)
                        .displayOrder(order++)
                        .build();

                checklistItemRepository.save(item);
                saved.getChecklistItems().add(item);
            }
        } catch (Exception e) {
            log.error("[InterviewPrep] Failed to parse template items JSON for template {}", template.getId(), e);
        }

        log.info("[InterviewPrep] Applied template {} to new plan {} for candidate {}", template.getId(), saved.getId(), candidate.getId());
        return toPlanDto(saved);
    }

    // =========================================================================
    // Helper Methods
    // =========================================================================

    private CandidateInterviewPrepPlan findPlanOwnedByCandidate(User candidate, Long planId) {
        return planRepository.findByIdAndCandidateUserId(planId, candidate.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Preparation plan not found: " + planId));
    }

    private JobApplication resolveAuthorizedApplication(User candidate, Long applicationId) {
        if (applicationId == null) return null;
        JobApplication app = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found: " + applicationId));
        if (app.getUser() == null || !app.getUser().getId().equals(candidate.getId())) {
            throw new AccessDeniedException("You are not authorized to associate prep plans with this application");
        }
        return app;
    }

    private Interview resolveAuthorizedInterview(User candidate, Long interviewId) {
        if (interviewId == null) return null;
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found: " + interviewId));
        if (interview.getApplication() == null || interview.getApplication().getUser() == null || !interview.getApplication().getUser().getId().equals(candidate.getId())) {
            throw new AccessDeniedException("You are not authorized to associate prep plans with this interview");
        }
        return interview;
    }

    private PrepPlanDto toPlanDto(CandidateInterviewPrepPlan plan) {
        List<CandidateInterviewPrepChecklistItem> items = checklistItemRepository.findByPlanIdOrderByDisplayOrderAscIdAsc(plan.getId());
        int total = items.size();
        int completed = (int) items.stream().filter(CandidateInterviewPrepChecklistItem::isCompleted).count();
        int pct = total > 0 ? (int) Math.round(((double) completed / total) * 100.0) : 0;

        List<PrepChecklistItemDto> itemDtos = items.stream()
                .map(this::toChecklistItemDto)
                .collect(Collectors.toList());

        String jobTitle = null;
        String companyName = null;
        String appStatus = null;
        if (plan.getJobApplication() != null) {
            jobTitle = plan.getJobApplication().getJobTitle();
            companyName = plan.getJobApplication().getCompanyName();
            appStatus = plan.getJobApplication().getStatus() != null ? plan.getJobApplication().getStatus().name() : null;
        }

        String interviewRound = null;
        Instant scheduledAt = null;
        String interviewStatus = null;
        if (plan.getInterview() != null) {
            interviewRound = plan.getInterview().getRound() != null ? plan.getInterview().getRound().name() : null;
            scheduledAt = plan.getInterview().getScheduledAt() != null
                    ? plan.getInterview().getScheduledAt().atZone(java.time.ZoneOffset.UTC).toInstant() : null;
            interviewStatus = plan.getInterview().getStatus() != null ? plan.getInterview().getStatus().name() : null;
        }

        return PrepPlanDto.builder()
                .id(plan.getId())
                .applicationId(plan.getJobApplication() != null ? plan.getJobApplication().getId() : null)
                .jobTitle(jobTitle)
                .companyName(companyName)
                .applicationStatus(appStatus)
                .interviewId(plan.getInterview() != null ? plan.getInterview().getId() : null)
                .interviewRound(interviewRound)
                .interviewScheduledAt(scheduledAt)
                .interviewStatus(interviewStatus)
                .title(plan.getTitle())
                .description(plan.getDescription())
                .priority(plan.getPriority())
                .status(plan.getStatus())
                .targetCompletionDate(plan.getTargetCompletionDate())
                .completedAt(plan.getCompletedAt())
                .templateApplied(plan.getTemplateApplied())
                .totalChecklistItems(total)
                .completedChecklistItems(completed)
                .completionPercentage(pct)
                .checklistItems(itemDtos)
                .createdAt(plan.getCreatedAt())
                .updatedAt(plan.getUpdatedAt())
                .build();
    }

    private PrepChecklistItemDto toChecklistItemDto(CandidateInterviewPrepChecklistItem item) {
        return PrepChecklistItemDto.builder()
                .id(item.getId())
                .planId(item.getPlan().getId())
                .title(item.getTitle())
                .description(item.getDescription())
                .category(item.getCategory())
                .completed(item.isCompleted())
                .dueDate(item.getDueDate())
                .displayOrder(item.getDisplayOrder())
                .completedAt(item.getCompletedAt())
                .createdAt(item.getCreatedAt())
                .updatedAt(item.getUpdatedAt())
                .build();
    }

    private PrepResourceDto toResourceDto(InterviewPrepResource r, boolean isBookmarked) {
        return PrepResourceDto.builder()
                .id(r.getId())
                .title(r.getTitle())
                .description(r.getDescription())
                .category(r.getCategory())
                .resourceType(r.getResourceType())
                .contentOrUrl(r.getContentOrUrl())
                .estimatedReadTimeMinutes(r.getEstimatedReadTimeMinutes())
                .isFeatured(r.isFeatured())
                .isBookmarked(isBookmarked)
                .createdAt(r.getCreatedAt())
                .build();
    }

    private PracticeSessionDto toPracticeSessionDto(CandidateInterviewPracticeSession s) {
        return PracticeSessionDto.builder()
                .id(s.getId())
                .planId(s.getPlan() != null ? s.getPlan().getId() : null)
                .planTitle(s.getPlan() != null ? s.getPlan().getTitle() : null)
                .interviewId(s.getInterview() != null ? s.getInterview().getId() : null)
                .interviewRound(s.getInterview() != null && s.getInterview().getRound() != null ? s.getInterview().getRound().name() : null)
                .title(s.getTitle())
                .practiceCategory(s.getPracticeCategory())
                .sessionDate(s.getSessionDate())
                .durationMinutes(s.getDurationMinutes())
                .topicsPracticed(s.getTopicsPracticed())
                .personalReflection(s.getPersonalReflection())
                .selfReportedConfidence(s.getSelfReportedConfidence())
                .createdAt(s.getCreatedAt())
                .build();
    }

    private PrivateNoteDto toNoteDto(CandidateInterviewPrivateNote n) {
        return PrivateNoteDto.builder()
                .id(n.getId())
                .planId(n.getPlan() != null ? n.getPlan().getId() : null)
                .interviewId(n.getInterview() != null ? n.getInterview().getId() : null)
                .applicationId(n.getJobApplication() != null ? n.getJobApplication().getId() : null)
                .title(n.getTitle())
                .content(n.getContent())
                .createdAt(n.getCreatedAt())
                .updatedAt(n.getUpdatedAt())
                .build();
    }
}
