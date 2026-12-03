package com.hyrrapp.modules.jobs.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.jobs.entity.BackgroundJobEntity;
import com.hyrrapp.modules.jobs.entity.BackgroundJobExecutionEntity;
import com.hyrrapp.modules.jobs.enums.JobStatus;
import com.hyrrapp.modules.jobs.enums.JobType;
import com.hyrrapp.modules.jobs.repository.BackgroundJobExecutionRepository;
import com.hyrrapp.modules.jobs.repository.BackgroundJobRepository;
import com.hyrrapp.modules.jobs.service.BackgroundJobOrchestrationEngine;
import com.hyrrapp.modules.jobs.service.BackgroundJobSchedulerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Super Admin Operational Controller for Background Job Scheduling & Retry Orchestration.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/admin/background-jobs", "/api/super-admin/background-jobs"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
public class SuperAdminJobController {

    private final BackgroundJobRepository jobRepository;
    private final BackgroundJobExecutionRepository executionRepository;
    private final BackgroundJobSchedulerService schedulerService;
    private final BackgroundJobOrchestrationEngine orchestrationEngine;

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getJobMetrics() {
        long pending = jobRepository.countByStatus(JobStatus.PENDING);
        long scheduled = jobRepository.countByStatus(JobStatus.SCHEDULED);
        long running = jobRepository.countByStatus(JobStatus.RUNNING);
        long retryWait = jobRepository.countByStatus(JobStatus.RETRY_WAIT);
        long succeeded = jobRepository.countByStatus(JobStatus.SUCCEEDED);
        long failed = jobRepository.countByStatus(JobStatus.FAILED);
        long deadLetter = jobRepository.countByStatus(JobStatus.DEAD_LETTER);
        long cancelled = jobRepository.countByStatus(JobStatus.CANCELLED);

        Long oldestPendingAgeSeconds = 0L;
        var oldest = jobRepository.findFirstByStatusOrderByCreatedAtAsc(JobStatus.PENDING);
        if (oldest.isPresent() && oldest.get().getCreatedAt() != null) {
            oldestPendingAgeSeconds = Duration.between(oldest.get().getCreatedAt(), LocalDateTime.now()).getSeconds();
        }

        Map<String, Object> metrics = new HashMap<>();
        metrics.put("pendingCount", pending);
        metrics.put("scheduledCount", scheduled);
        metrics.put("runningCount", running);
        metrics.put("retryWaitCount", retryWait);
        metrics.put("succeededCount", succeeded);
        metrics.put("failedCount", failed);
        metrics.put("deadLetterCount", deadLetter);
        metrics.put("cancelledCount", cancelled);
        metrics.put("oldestPendingAgeSeconds", Math.max(0, oldestPendingAgeSeconds));
        metrics.put("jobsClaimedCount", orchestrationEngine.getJobsClaimedCount().get());
        metrics.put("jobsCompletedSuccessCount", orchestrationEngine.getJobsCompletedSuccessCount().get());
        metrics.put("jobsFailedCount", orchestrationEngine.getJobsFailedCount().get());
        metrics.put("jobsRetriedCount", orchestrationEngine.getJobsRetriedCount().get());
        metrics.put("jobsDeadLetterCount", orchestrationEngine.getJobsDeadLetterCount().get());
        metrics.put("staleClaimsRecoveredCount", orchestrationEngine.getStaleClaimsRecoveredCount().get());

        return ResponseEntity.ok(ApiResponse.success("Job orchestration metrics retrieved", metrics));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<BackgroundJobEntity>>> listJobs(
            @RequestParam(required = false) JobStatus status,
            @RequestParam(required = false) JobType jobType,
            @RequestParam(required = false) String tenantId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageRequest pageRequest = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<BackgroundJobEntity> result;

        if (tenantId != null && status != null) {
            result = jobRepository.findByTenantIdAndStatusOrderByCreatedAtDesc(tenantId, status, pageRequest);
        } else if (tenantId != null) {
            result = jobRepository.findByTenantIdOrderByCreatedAtDesc(tenantId, pageRequest);
        } else if (status != null) {
            result = jobRepository.findByStatusOrderByCreatedAtDesc(status, pageRequest);
        } else if (jobType != null) {
            result = jobRepository.findByJobTypeOrderByCreatedAtDesc(jobType, pageRequest);
        } else {
            result = jobRepository.findAll(pageRequest);
        }

        return ResponseEntity.ok(ApiResponse.success("Background jobs retrieved", result));
    }

    @GetMapping("/{jobId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getJobDetail(@PathVariable String jobId) {
        BackgroundJobEntity job = jobRepository.findByJobId(jobId)
                .orElseThrow(() -> new IllegalArgumentException("Job not found: " + jobId));

        List<BackgroundJobExecutionEntity> executions = executionRepository.findByJobIdOrderByAttemptNumberDesc(jobId);

        Map<String, Object> data = new HashMap<>();
        data.put("job", job);
        data.put("executions", executions);

        return ResponseEntity.ok(ApiResponse.success("Job detail retrieved", data));
    }

    @PostMapping("/{jobId}/retry")
    public ResponseEntity<ApiResponse<BackgroundJobEntity>> retryJob(
            @PathVariable String jobId,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "super-admin";
        BackgroundJobEntity job = schedulerService.retryJob(jobId, actor);
        return ResponseEntity.ok(ApiResponse.success("Job rescheduled for immediate retry", job));
    }

    @PostMapping("/{jobId}/cancel")
    public ResponseEntity<ApiResponse<BackgroundJobEntity>> cancelJob(
            @PathVariable String jobId,
            @RequestParam(defaultValue = "Admin initiated cancellation") String reason,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "super-admin";
        BackgroundJobEntity job = schedulerService.cancelJob(jobId, reason, actor);
        return ResponseEntity.ok(ApiResponse.success("Job successfully cancelled", job));
    }

    @PostMapping("/dispatch-now")
    public ResponseEntity<ApiResponse<Map<String, Object>>> dispatchNow() {
        int processed = orchestrationEngine.pollAndDispatchEligibleJobs();
        return ResponseEntity.ok(ApiResponse.success("Background job sweep completed", Map.of("processedJobs", processed)));
    }

    @PostMapping("/definitions/{jobType}/pause")
    public ResponseEntity<ApiResponse<String>> pauseRecurringJob(@PathVariable JobType jobType) {
        schedulerService.setRecurringJobActive(jobType, false);
        return ResponseEntity.ok(ApiResponse.success("Recurring schedule paused", jobType.name()));
    }

    @PostMapping("/definitions/{jobType}/resume")
    public ResponseEntity<ApiResponse<String>> resumeRecurringJob(@PathVariable JobType jobType) {
        schedulerService.setRecurringJobActive(jobType, true);
        return ResponseEntity.ok(ApiResponse.success("Recurring schedule resumed", jobType.name()));
    }
}
