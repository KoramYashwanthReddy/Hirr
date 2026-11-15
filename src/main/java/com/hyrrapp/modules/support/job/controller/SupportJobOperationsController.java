package com.hyrrapp.modules.support.job.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.job.dto.*;
import com.hyrrapp.modules.support.job.registry.JobTypeDefinition;
import com.hyrrapp.modules.support.job.registry.JobTypeRegistry;
import com.hyrrapp.modules.support.job.service.BackgroundJobEnqueueService;
import com.hyrrapp.modules.support.job.service.BackgroundJobRecoveryService;
import com.hyrrapp.modules.support.job.service.JobOperationsDashboardService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Collection;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/jobs")
@RequiredArgsConstructor
public class SupportJobOperationsController {

    private final BackgroundJobEnqueueService enqueueService;
    private final BackgroundJobRecoveryService recoveryService;
    private final JobOperationsDashboardService dashboardService;
    private final JobTypeRegistry jobTypeRegistry;

    // -------------------------------------------------------------------------
    // 1. Job Management & Inquiries
    // -------------------------------------------------------------------------
    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewJobOperations()")
    public ResponseEntity<Page<BackgroundJobDto>> getJobs(
            @RequestParam(required = false) String jobType,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) String correlationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(enqueueService.getJobs(jobType, status, tenantId, correlationId, pageable));
    }

    @GetMapping("/{jobId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewJobOperations()")
    public ResponseEntity<BackgroundJobDto> getJobById(@PathVariable String jobId) {
        return enqueueService.getJobById(jobId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/enqueue")
    @PreAuthorize("@supportSecurityEvaluator.canEnqueueBackgroundJob()")
    public ResponseEntity<BackgroundJobDto> enqueueJob(
            @Valid @RequestBody EnqueueJobRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(enqueueService.enqueueJob(request, actor));
    }

    @PostMapping("/{jobId}/cancel")
    @PreAuthorize("@supportSecurityEvaluator.canCancelBackgroundJob()")
    public ResponseEntity<BackgroundJobDto> cancelJob(
            @PathVariable String jobId,
            @Valid @RequestBody CancelJobRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        return ResponseEntity.ok(recoveryService.cancelJob(jobId, request, actor));
    }

    // -------------------------------------------------------------------------
    // 2. Dead-Letter Quarantine & Requeue
    // -------------------------------------------------------------------------
    @GetMapping("/dead-letter")
    @PreAuthorize("@supportSecurityEvaluator.canViewJobOperations()")
    public ResponseEntity<Page<JobDeadLetterDto>> getDeadLetterJobs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(recoveryService.getDeadLetterJobs(pageable));
    }

    @PostMapping("/dead-letter/{jobId}/requeue")
    @PreAuthorize("@supportSecurityEvaluator.canRequeueDeadLetterJob()")
    public ResponseEntity<BackgroundJobDto> requeueJob(
            @PathVariable String jobId,
            @Valid @RequestBody RequeueJobRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        return ResponseEntity.ok(recoveryService.requeueDeadLetterJob(jobId, request, actor));
    }

    // -------------------------------------------------------------------------
    // 3. Retry Policies
    // -------------------------------------------------------------------------
    @GetMapping("/retry-policies")
    @PreAuthorize("@supportSecurityEvaluator.canViewJobOperations()")
    public ResponseEntity<List<JobRetryPolicyDto>> getRetryPolicies() {
        return ResponseEntity.ok(recoveryService.getAllRetryPolicies());
    }

    @PostMapping("/retry-policies")
    @PreAuthorize("@supportSecurityEvaluator.canManageRetryPolicies()")
    public ResponseEntity<JobRetryPolicyDto> createRetryPolicy(
            @Valid @RequestBody CreateRetryPolicyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(recoveryService.createRetryPolicy(request, actor));
    }

    @PutMapping("/retry-policies/{policyId}")
    @PreAuthorize("@supportSecurityEvaluator.canManageRetryPolicies()")
    public ResponseEntity<JobRetryPolicyDto> updateRetryPolicy(
            @PathVariable String policyId,
            @Valid @RequestBody UpdateRetryPolicyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        return ResponseEntity.ok(recoveryService.updateRetryPolicy(policyId, request, actor));
    }

    // -------------------------------------------------------------------------
    // 4. Registry & Operations Dashboard
    // -------------------------------------------------------------------------
    @GetMapping("/types")
    @PreAuthorize("@supportSecurityEvaluator.canViewJobOperations()")
    public ResponseEntity<Collection<JobTypeDefinition>> getJobTypes() {
        return ResponseEntity.ok(jobTypeRegistry.getAllDefinitions());
    }

    @GetMapping("/dashboard")
    @PreAuthorize("@supportSecurityEvaluator.canViewJobOperations()")
    public ResponseEntity<JobOperationsDashboardDto> getDashboardMetrics() {
        return ResponseEntity.ok(dashboardService.getDashboardMetrics());
    }

    @PostMapping("/recover-stale")
    @PreAuthorize("@supportSecurityEvaluator.canManageRetryPolicies()")
    public ResponseEntity<Integer> recoverStaleLeases() {
        return ResponseEntity.ok(recoveryService.recoverStaleLeases());
    }
}

