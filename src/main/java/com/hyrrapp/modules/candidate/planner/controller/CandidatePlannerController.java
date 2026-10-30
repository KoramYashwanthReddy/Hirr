package com.hyrrapp.modules.candidate.planner.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.planner.dto.*;
import com.hyrrapp.modules.candidate.planner.entity.ApplicationPriorityLevel;
import com.hyrrapp.modules.candidate.planner.entity.PlannerTaskCategory;
import com.hyrrapp.modules.candidate.planner.service.CandidatePlannerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/candidates/planner")
@RequiredArgsConstructor
public class CandidatePlannerController {

    private final CandidatePlannerService plannerService;

    // --- 1. Dashboard Summary ---

    @GetMapping("/dashboard")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PlannerDashboardSummaryDto>> getDashboardSummary(
            @AuthenticationPrincipal UserPrincipal principal) {
        PlannerDashboardSummaryDto summary = plannerService.getDashboardSummary(principal);
        return ResponseEntity.ok(ApiResponse.success("Planner dashboard retrieved successfully", summary));
    }

    // --- 2. Application Priority Management ---

    @GetMapping("/applications")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<PlannerApplicationContextDto>>> getApplicationsWithPlanning(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) ApplicationPriorityLevel priority) {
        List<PlannerApplicationContextDto> apps = plannerService.getApplicationsWithPlanning(principal, priority);
        return ResponseEntity.ok(ApiResponse.success("Applications retrieved successfully", apps));
    }

    @PutMapping("/applications/{applicationId}/priority")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidateApplicationPriorityDto>> setApplicationPriority(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long applicationId,
            @Valid @RequestBody UpdateApplicationPriorityRequest request) {
        CandidateApplicationPriorityDto priorityDto = plannerService.setApplicationPriority(principal, applicationId, request);
        return ResponseEntity.ok(ApiResponse.success("Application personal priority updated successfully", priorityDto));
    }

    @DeleteMapping("/applications/{applicationId}/priority")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> removeApplicationPriority(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long applicationId) {
        plannerService.removeApplicationPriority(principal, applicationId);
        return ResponseEntity.ok(ApiResponse.success("Application personal priority reset successfully", null));
    }

    // --- 3. Follow-Up Task Management ---

    @GetMapping("/tasks")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<CandidatePlannerTaskDto>>> getTasks(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Boolean isCompleted,
            @RequestParam(required = false) PlannerTaskCategory category,
            @RequestParam(required = false) ApplicationPriorityLevel priority,
            @RequestParam(required = false) Long applicationId,
            @RequestParam(required = false) Boolean isOverdue,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by("dueDate").ascending().and(Sort.by("createdAt").descending()));
        Page<CandidatePlannerTaskDto> taskPage = plannerService.getTasks(
                principal, isCompleted, category, priority, applicationId, isOverdue, pageable
        );
        return ResponseEntity.ok(ApiResponse.success("Planner tasks retrieved successfully", taskPage));
    }

    @GetMapping("/tasks/{taskId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidatePlannerTaskDto>> getTaskById(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long taskId) {
        CandidatePlannerTaskDto task = plannerService.getTaskById(principal, taskId);
        return ResponseEntity.ok(ApiResponse.success("Planner task retrieved successfully", task));
    }

    @PostMapping("/tasks")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidatePlannerTaskDto>> createTask(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreatePlannerTaskRequest request) {
        CandidatePlannerTaskDto task = plannerService.createTask(principal, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Planner task created successfully", task));
    }

    @PutMapping("/tasks/{taskId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidatePlannerTaskDto>> updateTask(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long taskId,
            @Valid @RequestBody UpdatePlannerTaskRequest request) {
        CandidatePlannerTaskDto updated = plannerService.updateTask(principal, taskId, request);
        return ResponseEntity.ok(ApiResponse.success("Planner task updated successfully", updated));
    }

    @PatchMapping("/tasks/{taskId}/complete")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidatePlannerTaskDto>> toggleTaskCompletion(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long taskId,
            @RequestParam(defaultValue = "true") boolean completed) {
        CandidatePlannerTaskDto updated = plannerService.toggleTaskCompletion(principal, taskId, completed);
        return ResponseEntity.ok(ApiResponse.success(
                completed ? "Task marked as completed" : "Task reopened", updated
        ));
    }

    @DeleteMapping("/tasks/{taskId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> deleteTask(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long taskId) {
        plannerService.deleteTask(principal, taskId);
        return ResponseEntity.ok(ApiResponse.success("Planner task deleted successfully", null));
    }

    // --- 4. Reminders ---

    @PostMapping("/tasks/{taskId}/reminders")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidatePlannerReminderDto>> addReminder(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long taskId,
            @Valid @RequestBody CreatePlannerReminderRequest request) {
        CandidatePlannerReminderDto reminder = plannerService.addReminder(principal, taskId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Reminder added successfully", reminder));
    }

    @DeleteMapping("/reminders/{reminderId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> deleteReminder(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long reminderId) {
        plannerService.deleteReminder(principal, reminderId);
        return ResponseEntity.ok(ApiResponse.success("Reminder deleted successfully", null));
    }

    // --- 5. Upcoming Interviews Context ---

    @GetMapping("/interviews")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<PlannerInterviewContextDto>>> getUpcomingInterviews(
            @AuthenticationPrincipal UserPrincipal principal) {
        List<PlannerInterviewContextDto> interviews = plannerService.getUpcomingInterviews(principal);
        return ResponseEntity.ok(ApiResponse.success("Upcoming interviews retrieved successfully", interviews));
    }

    // --- 6. Subscription Entitlements ---

    @GetMapping("/entitlements")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PlannerEntitlementDto>> getEntitlements(
            @AuthenticationPrincipal UserPrincipal principal) {
        PlannerEntitlementDto entitlements = plannerService.getEntitlements(principal);
        return ResponseEntity.ok(ApiResponse.success("Planner entitlements retrieved successfully", entitlements));
    }
}

