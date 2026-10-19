package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.VerificationJobStatus;
import com.hyrrapp.modules.company.security.VerificationPermission;
import com.hyrrapp.modules.company.security.VerificationSecurityService;
import com.hyrrapp.modules.company.service.VerificationJobService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping({"/api/v1/company-verification/jobs", "/api/company-verification/jobs"})
@RequiredArgsConstructor
public class VerificationBackgroundJobController {

    private final VerificationJobService jobService;
    private final VerificationSecurityService verificationSecurity;

    /**
     * Reads background job processing metrics and pipeline health.
     */
    @GetMapping("/metrics")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_ADMIN', 'REVIEWER')")
    public ResponseEntity<ApiResponse<VerificationJobMetricsDto>> getMetrics() {
        verificationSecurity.enforcePermission(VerificationPermission.DASHBOARD_READ);
        VerificationJobMetricsDto metrics = jobService.getMetrics();
        return ResponseEntity.ok(ApiResponse.success("Verification background job metrics retrieved", metrics));
    }

    /**
     * Paged inspection of background jobs with status filter.
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_ADMIN', 'REVIEWER')")
    public ResponseEntity<ApiResponse<PageResponse<VerificationJobDto>>> listJobs(
            @RequestParam(required = false) VerificationJobStatus status,
            @RequestParam(required = false) Long companyId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {

        verificationSecurity.enforcePermission(VerificationPermission.DASHBOARD_READ);

        PageRequest pageRequest = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<VerificationJobDto> resultPage;

        if (companyId != null) {
            resultPage = jobService.listCompanyJobs(companyId, pageRequest);
        } else {
            resultPage = jobService.listJobs(status, pageRequest);
        }

        return ResponseEntity.ok(ApiResponse.success("Background jobs retrieved", PageResponse.of(resultPage)));
    }

    /**
     * Detailed inspection of a specific job including payload and stack trace snippet.
     */
    @GetMapping("/{jobId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_ADMIN', 'REVIEWER')")
    public ResponseEntity<ApiResponse<VerificationJobDetailDto>> getJobDetail(
            @PathVariable String jobId) {
        verificationSecurity.enforcePermission(VerificationPermission.DASHBOARD_READ);
        VerificationJobDetailDto detail = jobService.getJobDetail(jobId);
        return ResponseEntity.ok(ApiResponse.success("Job details retrieved", detail));
    }

    /**
     * Lists dead-lettered operations requiring administrative attention.
     */
    @GetMapping("/dead-letter")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'REVIEWER')")
    public ResponseEntity<ApiResponse<PageResponse<VerificationJobDto>>> listDeadLetterJobs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        verificationSecurity.enforcePermission(VerificationPermission.WORKFLOW_MANAGE);
        PageRequest pageRequest = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<VerificationJobDto> deadLetters = jobService.listDeadLetterJobs(pageRequest);
        return ResponseEntity.ok(ApiResponse.success("Dead-letter jobs retrieved", PageResponse.of(deadLetters)));
    }

    /**
     * Operator manual retry for a dead-lettered or failed job.
     */
    @PostMapping("/{jobId}/retry")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'REVIEWER')")
    public ResponseEntity<ApiResponse<VerificationJobDto>> retryJob(
            @PathVariable String jobId,
            Authentication authentication) {
        verificationSecurity.enforcePermission(VerificationPermission.WORKFLOW_MANAGE);
        String actor = authentication != null ? authentication.getName() : "system";
        VerificationJobDto retried = jobService.retryDeadLetterJob(jobId, actor);
        return ResponseEntity.ok(ApiResponse.success("Job re-queued successfully for execution", retried));
    }

    /**
     * Operator manual cancellation of a pending or failed job.
     */
    @PostMapping("/{jobId}/cancel")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'REVIEWER')")
    public ResponseEntity<ApiResponse<VerificationJobDto>> cancelJob(
            @PathVariable String jobId,
            @RequestBody(required = false) ManualJobActionRequest request,
            Authentication authentication) {
        verificationSecurity.enforcePermission(VerificationPermission.WORKFLOW_MANAGE);
        String actor = authentication != null ? authentication.getName() : "system";
        String reason = request != null ? request.getReason() : "Operator cancellation";
        VerificationJobDto cancelled = jobService.cancelJob(jobId, reason, actor);
        return ResponseEntity.ok(ApiResponse.success("Job cancelled successfully", cancelled));
    }

    /**
     * Manually enqueues a verification background job.
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'REVIEWER')")
    public ResponseEntity<ApiResponse<VerificationJobDto>> enqueueJob(
            @Valid @RequestBody EnqueueJobRequest request,
            Authentication authentication) {
        verificationSecurity.enforcePermission(VerificationPermission.WORKFLOW_MANAGE);
        String actor = authentication != null ? authentication.getName() : "system";
        VerificationJobDto enqueued = jobService.enqueueJob(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Background job enqueued successfully", enqueued));
    }
}
