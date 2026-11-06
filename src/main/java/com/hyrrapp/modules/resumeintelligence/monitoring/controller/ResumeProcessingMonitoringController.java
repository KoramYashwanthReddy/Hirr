package com.hyrrapp.modules.resumeintelligence.monitoring.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.monitoring.dto.*;
import com.hyrrapp.modules.resumeintelligence.monitoring.service.ResumeProcessingMonitoringService;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.FailureCategory;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageType;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Administrative Operations, Monitoring & Observability REST Controller (Module 24)
 * Provides centralized operational metrics, real-time job execution queue visibility,
 * diagnostic failure analysis, safe administrative retries, and subsystem health monitoring.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/admin/resume-monitoring", "/api/admin/resume-monitoring"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class ResumeProcessingMonitoringController {

    private final ResumeProcessingMonitoringService monitoringService;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<ResumeProcessingOverviewMetricsDto>> getOverviewMetrics(
            @RequestParam(required = false, defaultValue = "1440") Integer timeWindowMinutes
    ) {
        log.debug("GET /api/v1/admin/resume-monitoring/overview (window: {}m)", timeWindowMinutes);
        ResumeProcessingOverviewMetricsDto metrics = monitoringService.getOverviewMetrics(timeWindowMinutes);
        return ResponseEntity.ok(ApiResponse.success("Operational overview metrics retrieved successfully", metrics));
    }

    @GetMapping("/jobs")
    public ResponseEntity<ApiResponse<Page<ResumeProcessingJobSummaryDto>>> listProcessingJobs(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) ProcessingJobStatus status,
            @RequestParam(required = false) ProcessingStageType stage,
            @RequestParam(required = false) FailureCategory errorCategory,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        log.debug("GET /api/v1/admin/resume-monitoring/jobs [status={}, stage={}, cat={}, search={}]",
                status, stage, errorCategory, search);
        PageRequest pageRequest = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<ResumeProcessingJobSummaryDto> result = monitoringService.listProcessingJobs(principal, status, stage, errorCategory, search, pageRequest);
        return ResponseEntity.ok(ApiResponse.success("Resume processing jobs retrieved successfully", result));
    }

    @GetMapping("/jobs/{jobId}")
    public ResponseEntity<ApiResponse<ResumeProcessingJobDetailDto>> getJobDetail(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long jobId
    ) {
        log.debug("GET /api/v1/admin/resume-monitoring/jobs/{}", jobId);
        ResumeProcessingJobDetailDto detail = monitoringService.getJobDetail(principal, jobId);
        return ResponseEntity.ok(ApiResponse.success("Processing job details retrieved successfully", detail));
    }

    @GetMapping("/failures")
    public ResponseEntity<ApiResponse<ResumeProcessingFailureAnalysisDto>> getFailureAnalysis(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.debug("GET /api/v1/admin/resume-monitoring/failures");
        ResumeProcessingFailureAnalysisDto analysis = monitoringService.getFailureAnalysis(principal);
        return ResponseEntity.ok(ApiResponse.success("Failure diagnostic analysis retrieved successfully", analysis));
    }

    @PostMapping("/jobs/{jobId}/retry")
    public ResponseEntity<ApiResponse<ResumeProcessingRetryResultDto>> retryJob(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long jobId,
            @Valid @RequestBody ResumeProcessingRetryRequest request
    ) {
        log.info("POST /api/v1/admin/resume-monitoring/jobs/{}/retry by {}", jobId, principal != null ? principal.getId() : null);
        ResumeProcessingRetryResultDto result = monitoringService.retryJob(principal, jobId, request);
        return ResponseEntity.ok(ApiResponse.success("Administrative processing retry initiated successfully", result));
    }

    @GetMapping("/health")
    public ResponseEntity<ApiResponse<ResumeProcessingSubsystemHealthDto>> getSubsystemHealth() {
        log.debug("GET /api/v1/admin/resume-monitoring/health");
        ResumeProcessingSubsystemHealthDto health = monitoringService.getSubsystemHealth();
        return ResponseEntity.ok(ApiResponse.success("Subsystem operational health retrieved successfully", health));
    }

    @GetMapping("/activities")
    public ResponseEntity<ApiResponse<List<ResumeProcessingActivityDto>>> getRecentActivities(
            @RequestParam(defaultValue = "20") int limit
    ) {
        log.debug("GET /api/v1/admin/resume-monitoring/activities (limit: {})", limit);
        List<ResumeProcessingActivityDto> activities = monitoringService.getRecentActivities(limit);
        return ResponseEntity.ok(ApiResponse.success("Recent processing operational activities retrieved successfully", activities));
    }
}

