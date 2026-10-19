package com.hyrrapp.modules.recommendation.scheduler.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.scheduler.dto.EnqueueRecommendationTaskRequest;
import com.hyrrapp.modules.recommendation.scheduler.dto.RecommendationSchedulerMetricsDto;
import com.hyrrapp.modules.recommendation.scheduler.dto.RecommendationTaskDto;
import com.hyrrapp.modules.recommendation.scheduler.entity.RecommendationBackgroundTask;
import com.hyrrapp.modules.recommendation.scheduler.service.RecommendationBackgroundTaskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * REST Operations Controller for Module 29: Background Recommendation Processing, Scheduling & Refresh.
 * Exposes operational task lifecycle management, metrics, sanitized failure diagnostics,
 * and authorized recomputation enqueuing.
 */
@RestController
@RequestMapping("/api/v1/recommendations/tasks")
@RequiredArgsConstructor
@Slf4j
public class RecommendationSchedulerOperationsController {

    private final RecommendationBackgroundTaskService taskService;

    @GetMapping("/metrics")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<RecommendationSchedulerMetricsDto>> getSchedulerMetrics() {
        RecommendationSchedulerMetricsDto metrics = taskService.getMetrics();
        return ResponseEntity.ok(ApiResponse.success("Recommendation background processing metrics retrieved successfully", metrics));
    }

    @GetMapping("/{taskId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'USER')")
    public ResponseEntity<ApiResponse<RecommendationTaskDto>> getTaskDetails(
            @PathVariable String taskId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        RecommendationBackgroundTask task = taskService.getTask(taskId);
        enforceTaskAccessPermission(task, principal);

        RecommendationTaskDto dto = RecommendationTaskDto.fromEntity(task);
        return ResponseEntity.ok(ApiResponse.success("Task details retrieved successfully", dto));
    }

    @PostMapping("/enqueue")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'USER')")
    public ResponseEntity<ApiResponse<RecommendationTaskDto>> enqueueTask(
            @RequestBody EnqueueRecommendationTaskRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        enforceEnqueuePermission(request, principal);

        RecommendationBackgroundTask task = taskService.enqueueTask(request);
        RecommendationTaskDto dto = RecommendationTaskDto.fromEntity(task);
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(ApiResponse.success("Recommendation background task enqueued successfully", dto));
    }

    @PostMapping("/{taskId}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<RecommendationTaskDto>> cancelTask(
            @PathVariable String taskId,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        RecommendationBackgroundTask task = taskService.getTask(taskId);
        enforceTaskAccessPermission(task, principal);

        String reason = body != null ? body.get("reason") : "Manual cancellation via REST API";
        RecommendationBackgroundTask cancelled = taskService.cancelTask(taskId, reason);
        return ResponseEntity.ok(ApiResponse.success("Task cancelled successfully", RecommendationTaskDto.fromEntity(cancelled)));
    }

    @PostMapping("/{taskId}/retry")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<RecommendationTaskDto>> retryTask(
            @PathVariable String taskId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        RecommendationBackgroundTask retried = taskService.retryTask(taskId);
        return ResponseEntity.ok(ApiResponse.success("Task reset for immediate retry", RecommendationTaskDto.fromEntity(retried)));
    }

    @GetMapping("/failed")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<RecommendationTaskDto>>> getRecentFailedTasks(
            @RequestParam(defaultValue = "20") int limit
    ) {
        List<RecommendationBackgroundTask> failed = taskService.getRecentFailedTasks(limit);
        List<RecommendationTaskDto> dtos = failed.stream().map(RecommendationTaskDto::fromEntity).toList();
        return ResponseEntity.ok(ApiResponse.success("Recent failed tasks retrieved successfully", dtos));
    }

    @GetMapping("/user/{userId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'USER')")
    public ResponseEntity<ApiResponse<List<RecommendationTaskDto>>> getTasksByUserId(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "10") int limit,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        boolean isSuperAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN;
        if (!isSuperAdmin && !Objects.equals(principal.getId(), userId)) {
            throw new AccessDeniedException("Access denied: You can only inspect your own recommendation tasks");
        }

        List<RecommendationBackgroundTask> tasks = taskService.getTasksByUserId(userId, limit);
        List<RecommendationTaskDto> dtos = tasks.stream().map(RecommendationTaskDto::fromEntity).toList();
        return ResponseEntity.ok(ApiResponse.success("User recommendation tasks retrieved successfully", dtos));
    }

    private void enforceTaskAccessPermission(RecommendationBackgroundTask task, UserPrincipal principal) {
        boolean isSuperAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN;
        if (isSuperAdmin) {
            return;
        }

        // Non-admin callers can only view their own user tasks
        if (task.getUserId() != null && Objects.equals(task.getUserId(), principal.getId())) {
            return;
        }

        throw new AccessDeniedException("Access denied: You are not authorized to view this recommendation task");
    }

    private void enforceEnqueuePermission(EnqueueRecommendationTaskRequest request, UserPrincipal principal) {
        boolean isSuperAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN;
        if (isSuperAdmin) {
            return;
        }

        // Non-admin callers can only enqueue refresh for their own profile
        if (request.getUserId() == null || !request.getUserId().equals(principal.getId())) {
            request.setUserId(principal.getId());
        }
        if (principal.getRole() == Role.USER) {
            request.setCompanyId(null);
        }
    }
}
