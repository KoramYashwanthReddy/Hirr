package com.hyrrapp.modules.candidate.planner.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.planner.dto.*;
import com.hyrrapp.modules.candidate.planner.entity.ApplicationPriorityLevel;
import com.hyrrapp.modules.candidate.planner.entity.PlannerTaskCategory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface CandidatePlannerService {

    PlannerDashboardSummaryDto getDashboardSummary(UserPrincipal principal);

    List<PlannerApplicationContextDto> getApplicationsWithPlanning(UserPrincipal principal, ApplicationPriorityLevel priorityFilter);

    CandidateApplicationPriorityDto setApplicationPriority(UserPrincipal principal, Long applicationId, UpdateApplicationPriorityRequest request);

    void removeApplicationPriority(UserPrincipal principal, Long applicationId);

    Page<CandidatePlannerTaskDto> getTasks(
            UserPrincipal principal,
            Boolean isCompleted,
            PlannerTaskCategory category,
            ApplicationPriorityLevel priority,
            Long applicationId,
            Boolean isOverdue,
            Pageable pageable
    );

    CandidatePlannerTaskDto getTaskById(UserPrincipal principal, Long taskId);

    CandidatePlannerTaskDto createTask(UserPrincipal principal, CreatePlannerTaskRequest request);

    CandidatePlannerTaskDto updateTask(UserPrincipal principal, Long taskId, UpdatePlannerTaskRequest request);

    CandidatePlannerTaskDto toggleTaskCompletion(UserPrincipal principal, Long taskId, boolean completed);

    void deleteTask(UserPrincipal principal, Long taskId);

    CandidatePlannerReminderDto addReminder(UserPrincipal principal, Long taskId, CreatePlannerReminderRequest request);

    void deleteReminder(UserPrincipal principal, Long reminderId);

    List<PlannerInterviewContextDto> getUpcomingInterviews(UserPrincipal principal);

    PlannerEntitlementDto getEntitlements(UserPrincipal principal);
}

