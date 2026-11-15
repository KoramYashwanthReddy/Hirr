package com.hyrrapp.common.processing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.processing.dto.*;
import com.hyrrapp.common.processing.service.ReliableProcessingService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/processing")
@RequiredArgsConstructor
public class ReliableProcessingController {

    private final ReliableProcessingService processingService;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewProcessingDashboard()")
    public ResponseEntity<ApiResponse<ProcessingCatalogDto>> getCatalog() {
        ProcessingCatalogDto catalog = processingService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Processing catalog retrieved successfully", catalog));
    }

    @GetMapping("/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewProcessingDashboard()")
    public ResponseEntity<ApiResponse<ProcessingSummaryDto>> getSummary(
            @AuthenticationPrincipal UserPrincipal principal) {
        ProcessingSummaryDto summary = processingService.getSummary(principal);
        return ResponseEntity.ok(ApiResponse.success("Processing summary metrics retrieved successfully", summary));
    }

    @GetMapping("/jobs")
    @PreAuthorize("@supportSecurityEvaluator.canViewProcessingDashboard()")
    public ResponseEntity<ApiResponse<List<ProcessingBackgroundJobDto>>> listJobs(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<ProcessingBackgroundJobDto> list = processingService.listJobs(status, tenantId, principal);
        return ResponseEntity.ok(ApiResponse.success("Background jobs retrieved successfully", list));
    }

    @GetMapping("/jobs/{jobId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewProcessingDashboard()")
    public ResponseEntity<ApiResponse<ProcessingBackgroundJobDto>> getJob(
            @PathVariable String jobId,
            @AuthenticationPrincipal UserPrincipal principal) {
        ProcessingBackgroundJobDto dto = processingService.getJob(jobId, principal);
        return ResponseEntity.ok(ApiResponse.success("Background job details retrieved successfully", dto));
    }

    @PostMapping("/jobs/enqueue")
    @PreAuthorize("@supportSecurityEvaluator.canManageBackgroundJobs()")
    public ResponseEntity<ApiResponse<ProcessingBackgroundJobDto>> enqueueJob(
            @Valid @RequestBody EnqueueJobRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ProcessingBackgroundJobDto dto = processingService.enqueueJob(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Background job enqueued successfully", dto));
    }

    @PostMapping("/jobs/claim")
    @PreAuthorize("@supportSecurityEvaluator.canManageBackgroundJobs()")
    public ResponseEntity<ApiResponse<ProcessingBackgroundJobDto>> claimJob(
            @Valid @RequestBody ClaimJobRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ProcessingBackgroundJobDto dto = processingService.claimNextJob(request, principal);
        return ResponseEntity.ok(ApiResponse.success(
                dto != null ? "Job claimed successfully" : "No pending jobs available", dto));
    }

    @PostMapping("/jobs/{jobId}/complete")
    @PreAuthorize("@supportSecurityEvaluator.canManageBackgroundJobs()")
    public ResponseEntity<ApiResponse<ProcessingBackgroundJobDto>> completeJob(
            @PathVariable String jobId,
            @Valid @RequestBody CompleteJobRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ProcessingBackgroundJobDto dto = processingService.completeJob(jobId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Job completed successfully", dto));
    }

    @PostMapping("/jobs/{jobId}/fail")
    @PreAuthorize("@supportSecurityEvaluator.canManageBackgroundJobs()")
    public ResponseEntity<ApiResponse<ProcessingBackgroundJobDto>> failJob(
            @PathVariable String jobId,
            @Valid @RequestBody FailJobRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ProcessingBackgroundJobDto dto = processingService.failJob(jobId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Job failure recorded successfully", dto));
    }

    @PostMapping("/jobs/{jobId}/cancel")
    @PreAuthorize("@supportSecurityEvaluator.canManageBackgroundJobs()")
    public ResponseEntity<ApiResponse<ProcessingBackgroundJobDto>> cancelJob(
            @PathVariable String jobId,
            @RequestParam(required = false, defaultValue = "Operator requested cancellation") String reason,
            @AuthenticationPrincipal UserPrincipal principal) {
        ProcessingBackgroundJobDto dto = processingService.cancelJob(jobId, reason, principal);
        return ResponseEntity.ok(ApiResponse.success("Job cancelled successfully", dto));
    }

    @GetMapping("/jobs/{jobId}/attempts")
    @PreAuthorize("@supportSecurityEvaluator.canViewProcessingDashboard()")
    public ResponseEntity<ApiResponse<List<ProcessingJobAttemptDto>>> getJobAttempts(
            @PathVariable String jobId,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<ProcessingJobAttemptDto> list = processingService.getJobAttempts(jobId, principal);
        return ResponseEntity.ok(ApiResponse.success("Job execution attempts retrieved successfully", list));
    }

    @PostMapping("/outbox/publish")
    @PreAuthorize("@supportSecurityEvaluator.canManageBackgroundJobs()")
    public ResponseEntity<ApiResponse<ProcessingOutboxEventDto>> publishOutboxEvent(
            @Valid @RequestBody PublishOutboxEventRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ProcessingOutboxEventDto dto = processingService.publishOutboxEvent(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Outbox event published successfully", dto));
    }

    @GetMapping("/outbox")
    @PreAuthorize("@supportSecurityEvaluator.canViewProcessingDashboard()")
    public ResponseEntity<ApiResponse<List<ProcessingOutboxEventDto>>> listOutboxEvents(
            @RequestParam(required = false) String status,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<ProcessingOutboxEventDto> list = processingService.listOutboxEvents(status, principal);
        return ResponseEntity.ok(ApiResponse.success("Outbox events retrieved successfully", list));
    }

    @PostMapping("/locks/acquire")
    @PreAuthorize("@supportSecurityEvaluator.canManageBackgroundJobs()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> acquireScheduleLock(
            @Valid @RequestBody AcquireScheduleLockRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        boolean acquired = processingService.acquireScheduleLock(request, principal);
        return ResponseEntity.ok(ApiResponse.success(
                acquired ? "Schedule lock acquired" : "Schedule lock busy",
                Map.of("lockKey", request.getLockKey(), "acquired", acquired)));
    }

    @PostMapping("/locks/release")
    @PreAuthorize("@supportSecurityEvaluator.canManageBackgroundJobs()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> releaseScheduleLock(
            @RequestParam String lockKey,
            @RequestParam String workerId,
            @RequestParam(defaultValue = "true") boolean success,
            @AuthenticationPrincipal UserPrincipal principal) {
        processingService.releaseScheduleLock(lockKey, workerId, success, principal);
        return ResponseEntity.ok(ApiResponse.success("Schedule lock released successfully",
                Map.of("lockKey", lockKey, "released", true)));
    }

    @GetMapping("/locks")
    @PreAuthorize("@supportSecurityEvaluator.canViewProcessingDashboard()")
    public ResponseEntity<ApiResponse<List<ProcessingScheduledLockDto>>> listScheduledLocks(
            @AuthenticationPrincipal UserPrincipal principal) {
        List<ProcessingScheduledLockDto> list = processingService.listScheduledLocks(principal);
        return ResponseEntity.ok(ApiResponse.success("Scheduled locks retrieved successfully", list));
    }

    @GetMapping("/dead-letter")
    @PreAuthorize("@supportSecurityEvaluator.canViewProcessingDashboard()")
    public ResponseEntity<ApiResponse<List<ProcessingDeadLetterDto>>> listDeadLetters(
            @RequestParam(required = false) String replayStatus,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<ProcessingDeadLetterDto> list = processingService.listDeadLetters(replayStatus, principal);
        return ResponseEntity.ok(ApiResponse.success("Dead letter items retrieved successfully", list));
    }

    @PostMapping("/dead-letter/{dlqId}/replay")
    @PreAuthorize("@supportSecurityEvaluator.canReplayDeadLetter()")
    public ResponseEntity<ApiResponse<ProcessingDeadLetterDto>> replayDeadLetter(
            @PathVariable String dlqId,
            @Valid @RequestBody ReplayDeadLetterRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ProcessingDeadLetterDto dto = processingService.replayDeadLetter(dlqId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Dead letter item replayed successfully", dto));
    }

    @GetMapping("/audit-ledger/{entityId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewProcessingDashboard()")
    public ResponseEntity<ApiResponse<List<ProcessingAuditLedgerDto>>> getAuditLedger(
            @PathVariable String entityId,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<ProcessingAuditLedgerDto> list = processingService.getAuditLedger(entityId, principal);
        return ResponseEntity.ok(ApiResponse.success("Processing audit ledger retrieved successfully", list));
    }
}

