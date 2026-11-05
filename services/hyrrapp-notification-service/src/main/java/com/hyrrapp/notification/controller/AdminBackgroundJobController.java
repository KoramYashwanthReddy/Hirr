package com.hyrrapp.notification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.notification.dto.CancelJobRequest;
import com.hyrrapp.notification.dto.JobExecutionStatsResponse;
import com.hyrrapp.notification.dto.RescheduleJobRequest;
import com.hyrrapp.notification.dto.ScheduledJobResponse;
import com.hyrrapp.notification.entity.ScheduledJobStatus;
import com.hyrrapp.notification.entity.ScheduledJobType;
import com.hyrrapp.notification.service.BackgroundJobSchedulerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Module 24: Super Admin Background Job, Scheduling & Recovery Controller.
 * Exposes administrative operational visibility, manual sweeps, retries, and cancellation.
 */
@Slf4j
@RestController
@RequestMapping({"/api/admin/background-jobs", "/api/v1/admin/background-jobs"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'INTERNAL_SERVICE')")
public class AdminBackgroundJobController {

    private final BackgroundJobSchedulerService schedulerService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<ScheduledJobResponse>>> getJobs(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) ScheduledJobStatus status,
            @RequestParam(required = false) ScheduledJobType jobType,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "desc") String sortDirection
    ) {
        PageResponse<ScheduledJobResponse> response = schedulerService.filterJobs(
                tenantId, status, jobType, search, page, size, sortDirection);
        return ResponseEntity.ok(ApiResponse.success("Scheduled background jobs retrieved successfully", response));
    }

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<JobExecutionStatsResponse>> getJobStats() {
        JobExecutionStatsResponse stats = schedulerService.getStats();
        return ResponseEntity.ok(ApiResponse.success("Background scheduler stats retrieved successfully", stats));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ScheduledJobResponse>> getJobById(@PathVariable Long id) {
        ScheduledJobResponse job = schedulerService.getJobById(id);
        return ResponseEntity.ok(ApiResponse.success("Scheduled job details retrieved successfully", job));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<ScheduledJobResponse>> cancelJob(
            @PathVariable Long id,
            @RequestBody(required = false) CancelJobRequest request,
            Authentication authentication
    ) {
        String actor = authentication != null ? authentication.getName() : "admin";
        String reason = (request != null && request.getReason() != null) ? request.getReason() : "Cancelled by admin";
        ScheduledJobResponse cancelled = schedulerService.cancelJob(id, reason, actor);
        return ResponseEntity.ok(ApiResponse.success("Job cancelled successfully", cancelled));
    }

    @PostMapping("/{id}/reschedule")
    public ResponseEntity<ApiResponse<ScheduledJobResponse>> rescheduleJob(
            @PathVariable Long id,
            @Valid @RequestBody RescheduleJobRequest request,
            Authentication authentication
    ) {
        String actor = authentication != null ? authentication.getName() : "admin";
        ScheduledJobResponse rescheduled = schedulerService.rescheduleJob(id, request.getNewScheduledTime(), actor);
        return ResponseEntity.ok(ApiResponse.success("Job rescheduled successfully", rescheduled));
    }

    @PostMapping("/{id}/retry")
    public ResponseEntity<ApiResponse<ScheduledJobResponse>> retryJob(
            @PathVariable Long id,
            Authentication authentication
    ) {
        String actor = authentication != null ? authentication.getName() : "admin";
        ScheduledJobResponse retried = schedulerService.retryJobManually(id, actor);
        return ResponseEntity.ok(ApiResponse.success("Job re-queued for immediate retry", retried));
    }

    @PostMapping("/trigger-sweep")
    public ResponseEntity<ApiResponse<Map<String, Object>>> triggerSweep(
            @RequestParam(defaultValue = "50") int batchSize
    ) {
        int executed = schedulerService.sweepAndExecuteDueJobs(batchSize);
        return ResponseEntity.ok(ApiResponse.success("Background job sweep triggered successfully",
                Map.of("executedCount", executed)));
    }

    @PostMapping("/trigger-recovery")
    public ResponseEntity<ApiResponse<Map<String, Object>>> triggerRecovery(
            @RequestParam(defaultValue = "50") int batchSize
    ) {
        int recovered = schedulerService.recoverStaleJobs(batchSize);
        return ResponseEntity.ok(ApiResponse.success("Stale job recovery triggered successfully",
                Map.of("recoveredCount", recovered)));
    }

    @PostMapping("/trigger-escalation")
    public ResponseEntity<ApiResponse<Map<String, Object>>> triggerEscalation() {
        int escalated = schedulerService.escalateOverdueAndFailedJobs();
        return ResponseEntity.ok(ApiResponse.success("Overdue job escalation triggered successfully",
                Map.of("escalatedCount", escalated)));
    }
}

