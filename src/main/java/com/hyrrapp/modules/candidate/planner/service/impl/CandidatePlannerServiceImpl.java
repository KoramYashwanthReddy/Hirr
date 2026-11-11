package com.hyrrapp.modules.candidate.planner.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import org.springframework.security.access.AccessDeniedException;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.matrix.FeatureAccessEvaluationDto;
import com.hyrrapp.modules.billing.matrix.FeatureEntitlementMatrixService;
import com.hyrrapp.modules.candidate.planner.dto.*;
import com.hyrrapp.modules.candidate.planner.entity.*;
import com.hyrrapp.modules.candidate.planner.repository.CandidateApplicationPriorityRepository;
import com.hyrrapp.modules.candidate.planner.repository.CandidatePlannerReminderRepository;
import com.hyrrapp.modules.candidate.planner.repository.CandidatePlannerTaskRepository;
import com.hyrrapp.modules.candidate.planner.service.CandidatePlannerService;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CandidatePlannerServiceImpl implements CandidatePlannerService {

    private final CandidateApplicationPriorityRepository priorityRepository;
    private final CandidatePlannerTaskRepository taskRepository;
    private final CandidatePlannerReminderRepository reminderRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final InterviewRepository interviewRepository;
    private final UserRepository userRepository;
    private final FeatureEntitlementMatrixService matrixService;

    private static final int FREE_MAX_ACTIVE_REMINDERS = 10;

    @Override
    @Transactional(propagation = Propagation.SUPPORTS, noRollbackFor = { Exception.class })
    public PlannerDashboardSummaryDto getDashboardSummary(UserPrincipal principal) {
        Long userId = principal.getId();
        LocalDateTime now = LocalDateTime.now();

        long totalApplications = jobApplicationRepository.countByUserId(userId);
        long overdueTasksCount = taskRepository.countByUserIdAndIsCompletedFalseAndDueDateBefore(userId, now);
        long completedTasksCount = taskRepository.countByUserIdAndIsCompleted(userId, true);
        long upcomingRemindersCount = reminderRepository.countByUserIdAndStatus(userId, ReminderStatus.PENDING);

        long highPriorityCount = priorityRepository.countByUserIdAndPriority(userId, ApplicationPriorityLevel.HIGH)
                + priorityRepository.countByUserIdAndPriority(userId, ApplicationPriorityLevel.URGENT);

        Set<InterviewStatus> activeInterviewStatuses = Set.of(InterviewStatus.SCHEDULED, InterviewStatus.RESCHEDULED);
        long upcomingInterviewsCount = interviewRepository.countByApplicationUserIdAndStatusInAndScheduledAtAfter(
                userId, activeInterviewStatuses, now
        );

        // Fetch upcoming interviews context
        List<Interview> upcomingInterviewEntities = interviewRepository.findByApplicationUserIdAndStatusIn(
                userId, activeInterviewStatuses
        ).stream()
                .filter(i -> i.getScheduledAt() != null && i.getScheduledAt().isAfter(now))
                .sorted(Comparator.comparing(Interview::getScheduledAt))
                .limit(5)
                .toList();

        List<PlannerInterviewContextDto> upcomingInterviews = upcomingInterviewEntities.stream()
                .map(this::mapInterviewToContextDto)
                .toList();

        // Fetch high-priority applications
        List<CandidateApplicationPriority> highPriorityEntries = priorityRepository.findByUserId(userId).stream()
                .filter(p -> p.getPriority() == ApplicationPriorityLevel.HIGH || p.getPriority() == ApplicationPriorityLevel.URGENT)
                .limit(6)
                .toList();

        List<PlannerApplicationContextDto> highPriorityApps = highPriorityEntries.stream()
                .map(p -> mapPriorityToApplicationContext(p, userId))
                .filter(Objects::nonNull)
                .toList();

        // Fetch upcoming and overdue tasks
        List<CandidatePlannerTaskDto> upcomingTasks = taskRepository.findByUserIdAndIsCompletedOrderByDueDateAsc(userId, false).stream()
                .filter(t -> t.getDueDate() == null || !t.getDueDate().isBefore(now))
                .limit(10)
                .map(this::mapTaskToDto)
                .toList();

        List<CandidatePlannerTaskDto> overdueTasks = taskRepository.findByUserIdAndIsCompletedOrderByDueDateAsc(userId, false).stream()
                .filter(t -> t.getDueDate() != null && t.getDueDate().isBefore(now))
                .limit(10)
                .map(this::mapTaskToDto)
                .toList();

        // Applications requiring follow-up: count of active applications with pending follow-up tasks
        long appsRequiringFollowUp = taskRepository.findByUserIdAndIsCompletedOrderByDueDateAsc(userId, false).stream()
                .filter(t -> t.getApplicationId() != null && t.getCategory() == PlannerTaskCategory.FOLLOW_UP)
                .map(CandidatePlannerTask::getApplicationId)
                .distinct()
                .count();

        PlannerEntitlementDto entitlements = getEntitlements(principal);

        return PlannerDashboardSummaryDto.builder()
                .totalApplications(totalApplications)
                .applicationsRequiringFollowUp(appsRequiringFollowUp)
                .upcomingInterviewsCount(upcomingInterviewsCount)
                .upcomingDeadlinesCount(upcomingTasks.stream().filter(t -> t.getDueDate() != null).count())
                .overdueTasksCount(overdueTasksCount)
                .completedTasksCount(completedTasksCount)
                .highPriorityApplicationsCount(highPriorityCount)
                .upcomingRemindersCount(upcomingRemindersCount)
                .highPriorityApplications(highPriorityApps)
                .upcomingInterviews(upcomingInterviews)
                .upcomingTasks(upcomingTasks)
                .overdueTasks(overdueTasks)
                .entitlements(entitlements)
                .build();
    }

    @Override
    @Transactional(propagation = Propagation.SUPPORTS, noRollbackFor = { Exception.class })
    public List<PlannerApplicationContextDto> getApplicationsWithPlanning(UserPrincipal principal, ApplicationPriorityLevel priorityFilter) {
        Long userId = principal.getId();
        List<JobApplication> applications = jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(userId);
        Map<Long, CandidateApplicationPriority> priorityMap = priorityRepository.findByUserId(userId).stream()
                .collect(Collectors.toMap(CandidateApplicationPriority::getApplicationId, p -> p, (a, b) -> a));

        List<PlannerApplicationContextDto> result = new ArrayList<>();
        for (JobApplication app : applications) {
            CandidateApplicationPriority prio = priorityMap.get(app.getId());
            ApplicationPriorityLevel level = prio != null ? prio.getPriority() : ApplicationPriorityLevel.NORMAL;

            if (priorityFilter != null && level != priorityFilter) {
                continue;
            }

            long openTasks = taskRepository.findByUserIdAndApplicationIdOrderByCreatedAtDesc(userId, app.getId()).stream()
                    .filter(t -> !t.isCompleted())
                    .count();

            LocalDateTime nextInterview = interviewRepository.findByApplicationIdOrderByScheduledAtAsc(app.getId()).stream()
                    .filter(i -> i.getScheduledAt() != null && i.getScheduledAt().isAfter(LocalDateTime.now()))
                    .map(Interview::getScheduledAt)
                    .findFirst()
                    .orElse(null);

            result.add(PlannerApplicationContextDto.builder()
                    .applicationId(app.getId())
                    .companyName(app.getCompanyName() != null ? app.getCompanyName() : "Confidential Company")
                    .jobTitle(app.getJobTitle() != null ? app.getJobTitle() : "Position")
                    .status(app.getStatus() != null ? app.getStatus().name() : "APPLIED")
                    .appliedDate(app.getAppliedDate())
                    .priority(level)
                    .notes(prio != null ? prio.getNotes() : null)
                    .openTasksCount(openTasks)
                    .nextInterviewScheduledAt(nextInterview)
                    .build());
        }
        return result;
    }

    @Override
    @Transactional
    public CandidateApplicationPriorityDto setApplicationPriority(UserPrincipal principal, Long applicationId, UpdateApplicationPriorityRequest request) {
        Long userId = principal.getId();
        JobApplication app = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with ID: " + applicationId));

        if (!Objects.equals(app.getUserId(), userId)) {
            throw new AccessDeniedException("Cannot modify priority on an application belonging to another candidate");
        }

        CandidateApplicationPriority priorityEntity = priorityRepository.findByUserIdAndApplicationId(userId, applicationId)
                .orElseGet(() -> CandidateApplicationPriority.builder()
                        .userId(userId)
                        .applicationId(applicationId)
                        .build());

        priorityEntity.setPriority(request.getPriority());
        if (request.getNotes() != null) {
            priorityEntity.setNotes(request.getNotes().trim());
        }

        CandidateApplicationPriority saved = priorityRepository.save(priorityEntity);

        long openTasks = taskRepository.findByUserIdAndApplicationIdOrderByCreatedAtDesc(userId, applicationId).stream()
                .filter(t -> !t.isCompleted())
                .count();

        return CandidateApplicationPriorityDto.builder()
                .id(saved.getId())
                .userId(userId)
                .applicationId(applicationId)
                .companyName(app.getCompanyName())
                .jobTitle(app.getJobTitle())
                .applicationStatus(app.getStatus() != null ? app.getStatus().name() : "APPLIED")
                .appliedDate(app.getAppliedDate())
                .priority(saved.getPriority())
                .notes(saved.getNotes())
                .openTasksCount(openTasks)
                .createdAt(saved.getCreatedAt())
                .updatedAt(saved.getUpdatedAt())
                .build();
    }

    @Override
    @Transactional
    public void removeApplicationPriority(UserPrincipal principal, Long applicationId) {
        Long userId = principal.getId();
        priorityRepository.deleteByUserIdAndApplicationId(userId, applicationId);
    }

    @Override
    @Transactional(propagation = Propagation.SUPPORTS, noRollbackFor = { Exception.class })
    public Page<CandidatePlannerTaskDto> getTasks(
            UserPrincipal principal,
            Boolean isCompleted,
            PlannerTaskCategory category,
            ApplicationPriorityLevel priority,
            Long applicationId,
            Boolean isOverdue,
            Pageable pageable
    ) {
        Long userId = principal.getId();
        LocalDateTime now = LocalDateTime.now();

        Page<CandidatePlannerTask> taskPage = taskRepository.findFilteredTasks(
                userId, isCompleted, category, priority, applicationId, isOverdue, now, pageable
        );

        return taskPage.map(this::mapTaskToDto);
    }

    @Override
    @Transactional(propagation = Propagation.SUPPORTS, noRollbackFor = { Exception.class })
    public CandidatePlannerTaskDto getTaskById(UserPrincipal principal, Long taskId) {
        Long userId = principal.getId();
        CandidatePlannerTask task = taskRepository.findByIdAndUserId(taskId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Planner task not found with ID: " + taskId));
        return mapTaskToDto(task);
    }

    @Override
    @Transactional
    public CandidatePlannerTaskDto createTask(UserPrincipal principal, CreatePlannerTaskRequest request) {
        Long userId = principal.getId();

        // Validate application ownership if attached
        if (request.getApplicationId() != null) {
            JobApplication app = jobApplicationRepository.findById(request.getApplicationId())
                    .orElseThrow(() -> new ResourceNotFoundException("Application not found with ID: " + request.getApplicationId()));
            if (!Objects.equals(app.getUserId(), userId)) {
                throw new AccessDeniedException("Cannot attach task to an application that does not belong to you");
            }
        }

        // Validate interview ownership if attached
        if (request.getInterviewId() != null) {
            Interview interview = interviewRepository.findById(request.getInterviewId())
                    .orElseThrow(() -> new ResourceNotFoundException("Interview not found with ID: " + request.getInterviewId()));
            if (interview.getApplication() == null || !Objects.equals(interview.getApplication().getUserId(), userId)) {
                throw new AccessDeniedException("Cannot attach task to an interview that does not belong to you");
            }
        }

        CandidatePlannerTask task = CandidatePlannerTask.builder()
                .userId(userId)
                .applicationId(request.getApplicationId())
                .interviewId(request.getInterviewId())
                .title(request.getTitle().trim())
                .description(request.getDescription() != null ? request.getDescription().trim() : null)
                .category(request.getCategory() != null ? request.getCategory() : PlannerTaskCategory.FOLLOW_UP)
                .priority(request.getPriority() != null ? request.getPriority() : ApplicationPriorityLevel.NORMAL)
                .dueDate(request.getDueDate())
                .isCompleted(false)
                .build();

        CandidatePlannerTask savedTask = taskRepository.save(task);

        // Schedule initial reminder if requested
        if (request.getReminderType() != null && (savedTask.getDueDate() != null || request.getReminderType() == ReminderType.CUSTOM)) {
            scheduleReminderForTask(userId, savedTask, request.getReminderType(), request.getCustomRemindAt());
        }

        return mapTaskToDto(savedTask);
    }

    @Override
    @Transactional
    public CandidatePlannerTaskDto updateTask(UserPrincipal principal, Long taskId, UpdatePlannerTaskRequest request) {
        Long userId = principal.getId();
        CandidatePlannerTask task = taskRepository.findByIdAndUserId(taskId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Planner task not found with ID: " + taskId));

        if (request.getApplicationId() != null && !Objects.equals(request.getApplicationId(), task.getApplicationId())) {
            JobApplication app = jobApplicationRepository.findById(request.getApplicationId())
                    .orElseThrow(() -> new ResourceNotFoundException("Application not found with ID: " + request.getApplicationId()));
            if (!Objects.equals(app.getUserId(), userId)) {
                throw new AccessDeniedException("Cannot attach task to an application that does not belong to you");
            }
            task.setApplicationId(request.getApplicationId());
        } else if (request.getApplicationId() == null) {
            task.setApplicationId(null);
        }

        if (request.getInterviewId() != null && !Objects.equals(request.getInterviewId(), task.getInterviewId())) {
            Interview interview = interviewRepository.findById(request.getInterviewId())
                    .orElseThrow(() -> new ResourceNotFoundException("Interview not found with ID: " + request.getInterviewId()));
            if (interview.getApplication() == null || !Objects.equals(interview.getApplication().getUserId(), userId)) {
                throw new AccessDeniedException("Cannot attach task to an interview that does not belong to you");
            }
            task.setInterviewId(request.getInterviewId());
        } else if (request.getInterviewId() == null) {
            task.setInterviewId(null);
        }

        task.setTitle(request.getTitle().trim());
        task.setDescription(request.getDescription() != null ? request.getDescription().trim() : null);
        if (request.getCategory() != null) {
            task.setCategory(request.getCategory());
        }
        if (request.getPriority() != null) {
            task.setPriority(request.getPriority());
        }
        task.setDueDate(request.getDueDate());

        if (request.getIsCompleted() != null) {
            boolean wasCompleted = task.isCompleted();
            task.setCompleted(request.getIsCompleted());
            if (request.getIsCompleted() && !wasCompleted) {
                task.setCompletedAt(LocalDateTime.now());
                cancelPendingReminders(task.getId());
            } else if (!request.getIsCompleted() && wasCompleted) {
                task.setCompletedAt(null);
            }
        }

        CandidatePlannerTask updated = taskRepository.save(task);
        return mapTaskToDto(updated);
    }

    @Override
    @Transactional
    public CandidatePlannerTaskDto toggleTaskCompletion(UserPrincipal principal, Long taskId, boolean completed) {
        Long userId = principal.getId();
        CandidatePlannerTask task = taskRepository.findByIdAndUserId(taskId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Planner task not found with ID: " + taskId));

        task.setCompleted(completed);
        if (completed) {
            task.setCompletedAt(LocalDateTime.now());
            cancelPendingReminders(taskId);
        } else {
            task.setCompletedAt(null);
        }

        CandidatePlannerTask updated = taskRepository.save(task);
        return mapTaskToDto(updated);
    }

    @Override
    @Transactional
    public void deleteTask(UserPrincipal principal, Long taskId) {
        Long userId = principal.getId();
        CandidatePlannerTask task = taskRepository.findByIdAndUserId(taskId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Planner task not found with ID: " + taskId));

        reminderRepository.deleteByTaskId(taskId);
        taskRepository.delete(task);
    }

    @Override
    @Transactional
    public CandidatePlannerReminderDto addReminder(UserPrincipal principal, Long taskId, CreatePlannerReminderRequest request) {
        Long userId = principal.getId();
        CandidatePlannerTask task = taskRepository.findByIdAndUserId(taskId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Planner task not found with ID: " + taskId));

        if (task.isCompleted()) {
            throw new BadRequestException("Cannot add reminder to an already completed task");
        }

        // Entitlement quota validation
        PlannerEntitlementDto entitlements = getEntitlements(principal);
        long activeReminders = reminderRepository.countByUserIdAndStatus(userId, ReminderStatus.PENDING);
        if (!entitlements.isAdvancedPlannerEnabled() && activeReminders >= entitlements.getMaxActiveReminders()) {
            throw new BadRequestException("You have reached the maximum active reminders limit (" +
                    entitlements.getMaxActiveReminders() + ") for your subscription plan. Upgrade to Pro for unlimited reminders.");
        }

        if (request.getReminderType() == ReminderType.CUSTOM && !entitlements.isCustomRemindersAllowed()) {
            throw new BadRequestException("Custom reminder times are available exclusively on Pro and Premium plans.");
        }

        CandidatePlannerReminder reminder = scheduleReminderForTask(userId, task, request.getReminderType(), request.getCustomRemindAt());
        return mapReminderToDto(reminder, task.getTitle());
    }

    @Override
    @Transactional
    public void deleteReminder(UserPrincipal principal, Long reminderId) {
        Long userId = principal.getId();
        CandidatePlannerReminder reminder = reminderRepository.findByIdAndUserId(reminderId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Reminder not found with ID: " + reminderId));
        reminderRepository.delete(reminder);
    }

    @Override
    @Transactional(propagation = Propagation.SUPPORTS, noRollbackFor = { Exception.class })
    public List<PlannerInterviewContextDto> getUpcomingInterviews(UserPrincipal principal) {
        Long userId = principal.getId();
        LocalDateTime now = LocalDateTime.now();
        Set<InterviewStatus> activeStatuses = Set.of(InterviewStatus.SCHEDULED, InterviewStatus.RESCHEDULED);

        return interviewRepository.findByApplicationUserIdAndStatusIn(userId, activeStatuses).stream()
                .filter(i -> i.getScheduledAt() != null && i.getScheduledAt().isAfter(now))
                .sorted(Comparator.comparing(Interview::getScheduledAt))
                .map(this::mapInterviewToContextDto)
                .toList();
    }

    @Override
    @Transactional(propagation = Propagation.SUPPORTS, noRollbackFor = { Exception.class })
    public PlannerEntitlementDto getEntitlements(UserPrincipal principal) {
        User caller = userRepository.findById(principal.getId()).orElse(null);
        if (caller == null) {
            return PlannerEntitlementDto.builder()
                    .tier("FREE")
                    .isPlannerEnabled(true)
                    .isAdvancedPlannerEnabled(false)
                    .maxActiveReminders(FREE_MAX_ACTIVE_REMINDERS)
                    .customRemindersAllowed(false)
                    .build();
        }

        FeatureAccessEvaluationDto advancedAccess = matrixService.evaluateAccess(
                caller, "CANDIDATE_PLANNER_ADVANCED", null, caller.getId(), null
        );

        boolean isAdvanced = advancedAccess != null && advancedAccess.isOverallAllowed();

        return PlannerEntitlementDto.builder()
                .tier(isAdvanced ? "PRO" : "FREE")
                .isPlannerEnabled(true)
                .isAdvancedPlannerEnabled(isAdvanced)
                .maxActiveReminders(isAdvanced ? Integer.MAX_VALUE : FREE_MAX_ACTIVE_REMINDERS)
                .customRemindersAllowed(isAdvanced)
                .build();
    }

    // --- Private Helper Methods ---

    private CandidatePlannerReminder scheduleReminderForTask(
            Long userId,
            CandidatePlannerTask task,
            ReminderType reminderType,
            LocalDateTime customRemindAt
    ) {
        LocalDateTime remindAt;
        if (reminderType == ReminderType.CUSTOM) {
            if (customRemindAt == null) {
                throw new BadRequestException("customRemindAt must be provided when reminderType is CUSTOM");
            }
            if (customRemindAt.isBefore(LocalDateTime.now())) {
                throw new BadRequestException("Reminder time cannot be in the past");
            }
            remindAt = customRemindAt;
        } else {
            if (task.getDueDate() == null) {
                throw new BadRequestException("Task must have a due date to configure standard reminders");
            }
            remindAt = switch (reminderType) {
                case AT_DUE_TIME -> task.getDueDate();
                case FIFTEEN_MIN_BEFORE -> task.getDueDate().minusMinutes(15);
                case ONE_HOUR_BEFORE -> task.getDueDate().minusHours(1);
                case ONE_DAY_BEFORE -> task.getDueDate().minusDays(1);
                default -> task.getDueDate();
            };
        }

        String idempotencyKey = "planner-rem-" + task.getId() + "-" + remindAt.toString();

        CandidatePlannerReminder reminder = CandidatePlannerReminder.builder()
                .taskId(task.getId())
                .userId(userId)
                .remindAt(remindAt)
                .reminderType(reminderType)
                .status(ReminderStatus.PENDING)
                .idempotencyKey(idempotencyKey)
                .build();

        return reminderRepository.save(reminder);
    }

    private void cancelPendingReminders(Long taskId) {
        List<CandidatePlannerReminder> pending = reminderRepository.findByTaskIdAndStatus(taskId, ReminderStatus.PENDING);
        for (CandidatePlannerReminder r : pending) {
            r.setStatus(ReminderStatus.CANCELLED);
        }
        reminderRepository.saveAll(pending);
    }

    private CandidatePlannerTaskDto mapTaskToDto(CandidatePlannerTask task) {
        LocalDateTime now = LocalDateTime.now();
        boolean isOverdue = !task.isCompleted() && task.getDueDate() != null && task.getDueDate().isBefore(now);

        String companyName = null;
        String jobTitle = null;
        String appStatus = null;
        if (task.getApplicationId() != null) {
            Optional<JobApplication> appOpt = jobApplicationRepository.findById(task.getApplicationId());
            if (appOpt.isPresent()) {
                JobApplication app = appOpt.get();
                companyName = app.getCompanyName();
                jobTitle = app.getJobTitle();
                appStatus = app.getStatus() != null ? app.getStatus().name() : null;
            }
        }

        String interviewRound = null;
        if (task.getInterviewId() != null) {
            Optional<Interview> interviewOpt = interviewRepository.findById(task.getInterviewId());
            if (interviewOpt.isPresent()) {
                Interview inv = interviewOpt.get();
                interviewRound = inv.getRound() != null ? inv.getRound().name() : null;
            }
        }

        List<CandidatePlannerReminderDto> reminders = reminderRepository.findByTaskIdOrderByRemindAtAsc(task.getId()).stream()
                .map(r -> mapReminderToDto(r, task.getTitle()))
                .toList();

        return CandidatePlannerTaskDto.builder()
                .id(task.getId())
                .userId(task.getUserId())
                .applicationId(task.getApplicationId())
                .companyName(companyName)
                .jobTitle(jobTitle)
                .applicationStatus(appStatus)
                .interviewId(task.getInterviewId())
                .interviewRound(interviewRound)
                .title(task.getTitle())
                .description(task.getDescription())
                .category(task.getCategory())
                .priority(task.getPriority())
                .dueDate(task.getDueDate())
                .isCompleted(task.isCompleted())
                .completedAt(task.getCompletedAt())
                .isOverdue(isOverdue)
                .reminders(reminders)
                .createdAt(task.getCreatedAt())
                .updatedAt(task.getUpdatedAt())
                .build();
    }

    private CandidatePlannerReminderDto mapReminderToDto(CandidatePlannerReminder reminder, String taskTitle) {
        return CandidatePlannerReminderDto.builder()
                .id(reminder.getId())
                .taskId(reminder.getTaskId())
                .taskTitle(taskTitle)
                .remindAt(reminder.getRemindAt())
                .reminderType(reminder.getReminderType())
                .status(reminder.getStatus())
                .sentAt(reminder.getSentAt())
                .createdAt(reminder.getCreatedAt())
                .build();
    }

    private PlannerApplicationContextDto mapPriorityToApplicationContext(CandidateApplicationPriority p, Long userId) {
        return jobApplicationRepository.findById(p.getApplicationId())
                .map(app -> {
                    long openTasks = taskRepository.findByUserIdAndApplicationIdOrderByCreatedAtDesc(userId, app.getId()).stream()
                            .filter(t -> !t.isCompleted())
                            .count();

                    LocalDateTime nextInterview = interviewRepository.findByApplicationIdOrderByScheduledAtAsc(app.getId()).stream()
                            .filter(i -> i.getScheduledAt() != null && i.getScheduledAt().isAfter(LocalDateTime.now()))
                            .map(Interview::getScheduledAt)
                            .findFirst()
                            .orElse(null);

                    return PlannerApplicationContextDto.builder()
                            .applicationId(app.getId())
                            .companyName(app.getCompanyName() != null ? app.getCompanyName() : "Confidential Company")
                            .jobTitle(app.getJobTitle() != null ? app.getJobTitle() : "Position")
                            .status(app.getStatus() != null ? app.getStatus().name() : "APPLIED")
                            .appliedDate(app.getAppliedDate())
                            .priority(p.getPriority())
                            .notes(p.getNotes())
                            .openTasksCount(openTasks)
                            .nextInterviewScheduledAt(nextInterview)
                            .build();
                })
                .orElse(null);
    }

    private PlannerInterviewContextDto mapInterviewToContextDto(Interview i) {
        long prepTasks = 0;
        String companyName = null;
        String jobTitle = null;
        Long appId = null;

        if (i.getApplication() != null) {
            companyName = i.getApplication().getCompanyName();
            jobTitle = i.getApplication().getJobTitle();
            appId = i.getApplication().getId();
        }

        if (appId != null) {
            prepTasks = taskRepository.findByUserIdAndApplicationIdOrderByCreatedAtDesc(
                    i.getApplication().getUserId(), appId
            ).stream()
                    .filter(t -> !t.isCompleted() && t.getCategory() == PlannerTaskCategory.PREPARATION)
                    .count();
        }

        return PlannerInterviewContextDto.builder()
                .interviewId(i.getId())
                .applicationId(appId)
                .companyName(companyName != null ? companyName : "Confidential Company")
                .jobTitle(jobTitle != null ? jobTitle : "Position")
                .round(i.getRound() != null ? i.getRound().name() : "ROUND")
                .interviewType(i.getInterviewType() != null ? i.getInterviewType().name() : "VIDEO")
                .scheduledAt(i.getScheduledAt())
                .durationMinutes(i.getDurationMinutes())
                .timezone(i.getTimezone())
                .meetingLink(i.getMeetingLink())
                .status(i.getStatus() != null ? i.getStatus().name() : "SCHEDULED")
                .preparationTasksCount(prepTasks)
                .build();
    }
}

