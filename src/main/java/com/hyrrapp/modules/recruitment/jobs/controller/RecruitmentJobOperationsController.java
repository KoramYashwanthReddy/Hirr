package com.hyrrapp.modules.recruitment.jobs.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.entity.BackgroundJobEntity;
import com.hyrrapp.modules.jobs.enums.JobStatus;
import com.hyrrapp.modules.jobs.enums.JobType;
import com.hyrrapp.modules.jobs.repository.BackgroundJobRepository;
import com.hyrrapp.modules.jobs.service.BackgroundJobOrchestrationEngine;
import com.hyrrapp.modules.jobs.service.BackgroundJobSchedulerService;
import com.hyrrapp.modules.recruitment.governance.enums.AuditActorType;
import com.hyrrapp.modules.recruitment.governance.enums.AuditDataClassification;
import com.hyrrapp.modules.recruitment.governance.service.RecruitmentAuditLogService;
import com.hyrrapp.modules.recruitment.jobs.dto.*;
import com.hyrrapp.modules.recruitment.notification.dto.RecruitmentNotificationDeliveryDto;
import com.hyrrapp.modules.recruitment.notification.service.RecruitmentNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Production operational API for inspecting, monitoring, manually retrying,
 * and cancelling recruitment background jobs and notification deliveries.
 */
@RestController
@RequestMapping("/api/v1/recruitment/jobs")
@RequiredArgsConstructor
@Slf4j
public class RecruitmentJobOperationsController {

    private final BackgroundJobRepository jobRepository;
    private final BackgroundJobSchedulerService schedulerService;
    private final BackgroundJobOrchestrationEngine orchestrationEngine;
    private final RecruitmentNotificationService notificationService;
    private final ObjectProvider<RecruitmentAuditLogService> auditLogServiceProvider;

    /**
     * Paginated list of background jobs filtered by status or tenant.
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<RecruitmentJobDto>>> listJobs(
            @RequestParam(required = false) String tenantId,
            @RequestParam(required = false) JobStatus status,
            @RequestParam(required = false) JobType jobType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<BackgroundJobEntity> entities;

        if (tenantId != null && !tenantId.isBlank() && status != null) {
            entities = jobRepository.findByTenantIdAndStatusOrderByCreatedAtDesc(tenantId, status, pageable);
        } else if (tenantId != null && !tenantId.isBlank()) {
            entities = jobRepository.findByTenantIdOrderByCreatedAtDesc(tenantId, pageable);
        } else if (status != null) {
            entities = jobRepository.findByStatusOrderByCreatedAtDesc(status, pageable);
        } else if (jobType != null) {
            entities = jobRepository.findByJobTypeOrderByCreatedAtDesc(jobType, pageable);
        } else {
            entities = jobRepository.findAll(pageable);
        }

        PageResponse<RecruitmentJobDto> response = PageResponse.of(entities, RecruitmentJobDto::fromEntity);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    /**
     * Paginated list of dead-letter (exhausted or non-retryable) background jobs.
     */
    @GetMapping("/dead-letter")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<RecruitmentJobDto>>> listDeadLetterJobs(
            @RequestParam(required = false) String tenantId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<BackgroundJobEntity> entities;

        if (tenantId != null && !tenantId.isBlank()) {
            entities = jobRepository.findByTenantIdAndStatusOrderByCreatedAtDesc(tenantId, JobStatus.DEAD_LETTER, pageable);
        } else {
            entities = jobRepository.findByStatusOrderByCreatedAtDesc(JobStatus.DEAD_LETTER, pageable);
        }

        PageResponse<RecruitmentJobDto> response = PageResponse.of(entities, RecruitmentJobDto::fromEntity);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    /**
     * Controlled manual retry of a failed or dead-letter job.
     */
    @PostMapping("/{jobId}/retry")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<RecruitmentJobDto>> retryJob(
            @PathVariable String jobId,
            @RequestBody(required = false) RecruitmentJobRetryRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal) {

        String actor = (principal != null && principal.getUsername() != null) ? principal.getUsername() : "ADMIN";
        BackgroundJobEntity retried = schedulerService.retryJob(jobId, actor);

        // Audit action via Module 33 governance engine if available
        RecruitmentAuditLogService auditLogService = auditLogServiceProvider.getIfAvailable();
        if (auditLogService != null) {
            try {
                Long tenantIdVal = null;
                if (retried.getTenantId() != null && !retried.getTenantId().equals("SYSTEM")) {
                    try {
                        tenantIdVal = Long.parseLong(retried.getTenantId());
                    } catch (NumberFormatException ignored) {}
                }
                auditLogService.logEvent(
                        tenantIdVal,
                        "BACKGROUND_JOB_MANUAL_RETRY",
                        AuditActorType.RECRUITER,
                        principal != null ? principal.getId() : 0L,
                        actor,
                        "BACKGROUND_JOB",
                        retried.getId(),
                        "RETRY",
                        "SUCCESS",
                        AuditDataClassification.INTERNAL,
                        "Manual retry scheduled for background job: " + jobId + (request != null && request.getReason() != null ? " (" + request.getReason() + ")" : ""),
                        Map.of("jobId", jobId, "jobType", retried.getJobType().name()),
                        retried.getCorrelationId()
                );
            } catch (Exception ex) {
                log.warn("Failed to audit manual background job retry: {}", ex.getMessage());
            }
        }

        return ResponseEntity.ok(ApiResponse.success(RecruitmentJobDto.fromEntity(retried)));
    }

    /**
     * Cancels a pending, scheduled, or failed background job.
     */
    @PostMapping("/{jobId}/cancel")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<RecruitmentJobDto>> cancelJob(
            @PathVariable String jobId,
            @RequestBody(required = false) RecruitmentJobCancelRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal) {

        String actor = (principal != null && principal.getUsername() != null) ? principal.getUsername() : "ADMIN";
        String reason = (request != null && request.getReason() != null) ? request.getReason() : "Cancelled via Operations Console";

        BackgroundJobEntity cancelled = schedulerService.cancelJob(jobId, reason, actor);

        RecruitmentAuditLogService auditLogService = auditLogServiceProvider.getIfAvailable();
        if (auditLogService != null) {
            try {
                Long tenantIdVal = null;
                if (cancelled.getTenantId() != null && !cancelled.getTenantId().equals("SYSTEM")) {
                    try {
                        tenantIdVal = Long.parseLong(cancelled.getTenantId());
                    } catch (NumberFormatException ignored) {}
                }
                auditLogService.logEvent(
                        tenantIdVal,
                        "BACKGROUND_JOB_CANCEL",
                        AuditActorType.RECRUITER,
                        principal != null ? principal.getId() : 0L,
                        actor,
                        "BACKGROUND_JOB",
                        cancelled.getId(),
                        "CANCEL",
                        "SUCCESS",
                        AuditDataClassification.INTERNAL,
                        "Cancelled background job: " + jobId + " Reason: " + reason,
                        Map.of("jobId", jobId, "reason", reason),
                        cancelled.getCorrelationId()
                );
            } catch (Exception ex) {
                log.warn("Failed to audit manual background job cancellation: {}", ex.getMessage());
            }
        }

        return ResponseEntity.ok(ApiResponse.success(RecruitmentJobDto.fromEntity(cancelled)));
    }

    /**
     * Live metrics and health counters for background processing.
     */
    @GetMapping("/metrics")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<RecruitmentJobMetricsDto>> getMetrics() {
        RecruitmentJobMetricsDto metrics = RecruitmentJobMetricsDto.builder()
                .pendingCount(jobRepository.countByStatus(JobStatus.PENDING))
                .runningCount(jobRepository.countByStatus(JobStatus.RUNNING))
                .retryWaitCount(jobRepository.countByStatus(JobStatus.RETRY_WAIT))
                .scheduledCount(jobRepository.countByStatus(JobStatus.SCHEDULED))
                .succeededCount(jobRepository.countByStatus(JobStatus.SUCCEEDED))
                .failedCount(jobRepository.countByStatus(JobStatus.FAILED))
                .deadLetterCount(jobRepository.countByStatus(JobStatus.DEAD_LETTER))
                .cancelledCount(jobRepository.countByStatus(JobStatus.CANCELLED))
                .jobsClaimedTotal(orchestrationEngine.getJobsClaimedCount().get())
                .jobsCompletedSuccessTotal(orchestrationEngine.getJobsCompletedSuccessCount().get())
                .jobsFailedTotal(orchestrationEngine.getJobsFailedCount().get())
                .jobsRetriedTotal(orchestrationEngine.getJobsRetriedCount().get())
                .jobsDeadLetterTotal(orchestrationEngine.getJobsDeadLetterCount().get())
                .staleClaimsRecoveredTotal(orchestrationEngine.getStaleClaimsRecoveredCount().get())
                .build();

        return ResponseEntity.ok(ApiResponse.success(metrics));
    }

    /**
     * Paginated view of recruitment notification deliveries.
     */
    @GetMapping("/deliveries")
    @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<RecruitmentNotificationDeliveryDto>>> listDeliveries(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<RecruitmentNotificationDeliveryDto> deliveries = notificationService.getDeliveries(tenantId, status, pageable);

        return ResponseEntity.ok(ApiResponse.success(PageResponse.of(deliveries)));
    }

    /**
     * Retries a failed notification delivery.
     */
    @PostMapping("/deliveries/{deliveryRef}/retry")
    @PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<RecruitmentNotificationDeliveryDto>> retryDelivery(
            @PathVariable String deliveryRef) {

        RecruitmentNotificationDeliveryDto dto = notificationService.retryDelivery(deliveryRef);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }

    /**
     * Cancels a pending or queued notification delivery.
     */
    @PostMapping("/deliveries/{deliveryRef}/cancel")
    @PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<RecruitmentNotificationDeliveryDto>> cancelDelivery(
            @PathVariable String deliveryRef) {

        RecruitmentNotificationDeliveryDto dto = notificationService.cancelDelivery(deliveryRef);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }
}

