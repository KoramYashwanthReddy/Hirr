package com.hyrrapp.modules.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.HiringActionOverviewDto;
import com.hyrrapp.modules.recommendation.dto.HiringActionRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.CreateRecruiterTaskRequest;
import com.hyrrapp.modules.recommendation.dto.request.HiringActionFilterRequest;
import com.hyrrapp.modules.recommendation.entity.RecruiterTask;
import com.hyrrapp.modules.recommendation.enums.HiringActionCategory;
import com.hyrrapp.modules.recommendation.enums.HiringActionPriority;
import com.hyrrapp.modules.recommendation.enums.HiringActionStatus;
import com.hyrrapp.modules.recommendation.service.HiringActionRecommendationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for Recruiter Productivity & Hiring Action Recommendation Engine (Module 19).
 * Exposes endpoints for:
 * - Recommended next actions based on real recruitment workflows
 * - Productivity overview metrics and operational counts
 * - Dismissing, inspecting, or acknowledging recommended actions
 * - Recruiter workspace tasks management
 */
@RestController
@RequestMapping("/api/v1/recommendations/hiring-actions")
@RequiredArgsConstructor
@Slf4j
public class HiringActionRecommendationController {

    private final HiringActionRecommendationService actionService;

    /**
     * Retrieves personalized, prioritized hiring action recommendations for the authenticated recruiter.
     */
    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<HiringActionRecommendationDto>>> getRecommendedActions(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) HiringActionPriority priority,
            @RequestParam(required = false) HiringActionCategory category,
            @RequestParam(required = false) HiringActionStatus status,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) Long candidateId,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        HiringActionFilterRequest filter = HiringActionFilterRequest.builder()
                .priority(priority)
                .actionCategory(category)
                .status(status)
                .jobId(jobId)
                .candidateId(candidateId)
                .query(query)
                .page(page)
                .size(size)
                .build();

        PageResponse<HiringActionRecommendationDto> actions = actionService.getRecommendedHiringActions(principal, filter);
        return ResponseEntity.ok(ApiResponse.success("Hiring action recommendations retrieved successfully", actions));
    }

    /**
     * Retrieves productivity overview metrics for the recruiter's tenant.
     */
    @GetMapping("/overview")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<HiringActionOverviewDto>> getActionOverview(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        HiringActionOverviewDto overview = actionService.getHiringActionOverview(principal);
        return ResponseEntity.ok(ApiResponse.success("Hiring action overview metrics retrieved successfully", overview));
    }

    /**
     * Retrieves detail and supporting evidence for a single hiring action recommendation.
     */
    @GetMapping("/{actionId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<HiringActionRecommendationDto>> getActionDetail(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String actionId
    ) {
        HiringActionRecommendationDto detail = actionService.getHiringActionDetail(principal, actionId);
        return ResponseEntity.ok(ApiResponse.success("Hiring action detail retrieved successfully", detail));
    }

    /**
     * Dismisses a recommended action and suppresses it from future attention feeds.
     */
    @PostMapping("/{actionId}/dismiss")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> dismissAction(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String actionId,
            @RequestParam(required = false) String reason
    ) {
        actionService.dismissHiringAction(principal, actionId, reason);
        return ResponseEntity.ok(ApiResponse.success("Hiring action recommendation dismissed successfully", null));
    }

    /**
     * Marks an action as IN_PROGRESS.
     */
    @PostMapping("/{actionId}/start")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<HiringActionRecommendationDto>> startAction(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String actionId
    ) {
        HiringActionRecommendationDto updated = actionService.startHiringAction(principal, actionId);
        return ResponseEntity.ok(ApiResponse.success("Hiring action marked in-progress", updated));
    }

    /**
     * Retrieves live recruiter workspace tasks.
     */
    @GetMapping("/tasks")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<HiringActionRecommendationDto>>> getTasks(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        List<HiringActionRecommendationDto> tasks = actionService.getRecruiterTasks(principal);
        return ResponseEntity.ok(ApiResponse.success("Recruiter tasks retrieved successfully", tasks));
    }

    /**
     * Creates a manual recruiter task.
     */
    @PostMapping("/tasks")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecruiterTask>> createTask(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateRecruiterTaskRequest request
    ) {
        RecruiterTask task = actionService.createRecruiterTask(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Recruiter task created successfully", task));
    }

    /**
     * Toggles task completion status.
     */
    @PatchMapping("/tasks/{taskId}/complete")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecruiterTask>> toggleTaskComplete(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long taskId
    ) {
        RecruiterTask task = actionService.toggleTaskComplete(principal, taskId);
        return ResponseEntity.ok(ApiResponse.success("Recruiter task completion status updated", task));
    }

    /**
     * Deletes a recruiter task.
     */
    @DeleteMapping("/tasks/{taskId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> deleteTask(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long taskId
    ) {
        actionService.deleteTask(principal, taskId);
        return ResponseEntity.ok(ApiResponse.success("Recruiter task deleted successfully", null));
    }
}
