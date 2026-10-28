package com.hyrrapp.modules.jobs.authenticity.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.authenticity.dto.*;
import com.hyrrapp.modules.jobs.authenticity.enums.EmployerVerificationStatus;
import com.hyrrapp.modules.jobs.authenticity.enums.JobFraudReportCategory;
import com.hyrrapp.modules.jobs.authenticity.enums.JobFraudReportStatus;
import com.hyrrapp.modules.jobs.authenticity.enums.JobRiskAssessmentStatus;
import com.hyrrapp.modules.jobs.authenticity.enums.JobRiskLevel;
import com.hyrrapp.modules.jobs.authenticity.service.EmployerVerificationService;
import com.hyrrapp.modules.jobs.authenticity.service.JobFraudReportingService;
import com.hyrrapp.modules.jobs.authenticity.service.JobModerationService;
import com.hyrrapp.modules.jobs.authenticity.service.JobRiskAssessmentService;
import com.hyrrapp.modules.jobs.dto.JobResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class AdminModerationController {

    private final JobFraudReportingService fraudReportingService;
    private final JobRiskAssessmentService riskAssessmentService;
    private final EmployerVerificationService verificationService;
    private final JobModerationService moderationService;

    // --- FRAUD REPORTS QUEUE & TRIAGE ---

    @GetMapping({"/api/v1/admin/job-reports", "/api/admin/job-reports"})
    public ResponseEntity<ApiResponse<PageResponse<JobFraudReportDto>>> getJobReports(
            @RequestParam(required = false) JobFraudReportStatus status,
            @RequestParam(required = false) JobFraudReportCategory category,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size) {

        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<JobFraudReportDto> reports = fraudReportingService.getReportsQueue(status, category, jobId, query, pageable);
        return ResponseEntity.ok(ApiResponse.success("Job fraud reports queue retrieved", reports));
    }

    @GetMapping({"/api/v1/admin/job-reports/{reportId}", "/api/admin/job-reports/{reportId}"})
    public ResponseEntity<ApiResponse<JobFraudReportDto>> getJobReportDetail(@PathVariable Long reportId) {
        JobFraudReportDto report = fraudReportingService.getReportById(reportId);
        return ResponseEntity.ok(ApiResponse.success("Job fraud report detail retrieved", report));
    }

    @PatchMapping({"/api/v1/admin/job-reports/{reportId}/status", "/api/admin/job-reports/{reportId}/status"})
    public ResponseEntity<ApiResponse<JobFraudReportDto>> updateReportStatus(
            @PathVariable Long reportId,
            @Valid @RequestBody JobFraudReportStatusUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {

        String actor = (principal != null) ? principal.getEmail() : "admin";
        JobFraudReportDto updated = fraudReportingService.updateReportStatus(reportId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Job report status updated successfully", updated));
    }

    // --- RISK ASSESSMENTS & EXPLAINABILITY ---

    @GetMapping({"/api/v1/admin/job-risk-assessments", "/api/admin/job-risk-assessments"})
    public ResponseEntity<ApiResponse<PageResponse<JobRiskAssessmentDto>>> getRiskAssessments(
            @RequestParam(required = false) JobRiskLevel riskLevel,
            @RequestParam(required = false) Boolean requiresReview,
            @RequestParam(required = false) JobRiskAssessmentStatus status,
            @RequestParam(required = false) Long jobId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size) {

        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "assessmentTimestamp"));
        PageResponse<JobRiskAssessmentDto> response = riskAssessmentService.getAssessments(riskLevel, requiresReview, status, jobId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Job risk assessments retrieved", response));
    }

    @GetMapping({"/api/v1/admin/job-risk-assessments/job/{jobId}", "/api/admin/job-risk-assessments/job/{jobId}"})
    public ResponseEntity<ApiResponse<JobRiskAssessmentDto>> getJobRiskAssessment(@PathVariable Long jobId) {
        JobRiskAssessmentDto response = riskAssessmentService.getLatestAssessment(jobId);
        return ResponseEntity.ok(ApiResponse.success("Job risk assessment detail retrieved", response));
    }

    @PostMapping({"/api/v1/admin/jobs/{jobId}/assess-risk", "/api/admin/jobs/{jobId}/assess-risk"})
    public ResponseEntity<ApiResponse<JobRiskAssessmentDto>> triggerRiskAssessment(
            @PathVariable Long jobId,
            @RequestParam(defaultValue = "MANUAL_ADMIN_TRIGGER") String triggerReason) {

        JobRiskAssessmentDto response = riskAssessmentService.assessJobRisk(jobId, triggerReason);
        return ResponseEntity.ok(ApiResponse.success("Job risk assessment executed", response));
    }

    @PostMapping({"/api/v1/admin/job-risk-assessments/{assessmentId}/override", "/api/admin/job-risk-assessments/{assessmentId}/override"})
    public ResponseEntity<ApiResponse<JobRiskAssessmentDto>> overrideRiskAssessment(
            @PathVariable Long assessmentId,
            @Valid @RequestBody JobRiskOverrideRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {

        String actor = (principal != null) ? principal.getEmail() : "admin";
        JobRiskAssessmentDto overridden = riskAssessmentService.overrideAssessment(assessmentId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Risk assessment overridden with documented justification", overridden));
    }

    // --- EMPLOYER VERIFICATION REQUESTS QUEUE ---

    @GetMapping({"/api/v1/admin/job-verification-requests", "/api/admin/job-verification-requests"})
    public ResponseEntity<ApiResponse<PageResponse<EmployerVerificationResponseDto>>> getVerificationRequests(
            @RequestParam(required = false) EmployerVerificationStatus status,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size) {

        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<EmployerVerificationResponseDto> response = verificationService.getVerificationQueue(status, query, pageable);
        return ResponseEntity.ok(ApiResponse.success("Employer verification queue retrieved", response));
    }

    @PostMapping({"/api/v1/admin/job-verification-requests/{requestId}/decision", "/api/admin/job-verification-requests/{requestId}/decision"})
    public ResponseEntity<ApiResponse<EmployerVerificationResponseDto>> decideVerificationRequest(
            @PathVariable Long requestId,
            @RequestParam EmployerVerificationStatus decision,
            @RequestParam(required = false) String notes,
            @AuthenticationPrincipal UserPrincipal principal) {

        String actor = (principal != null) ? principal.getEmail() : "admin";
        EmployerVerificationResponseDto response = verificationService.reviewVerification(requestId, decision, notes, actor);
        return ResponseEntity.ok(ApiResponse.success("Employer verification decision recorded successfully", response));
    }

    // --- MODERATION ACTION WORKSPACE ---

    @PostMapping({"/api/v1/admin/moderation/jobs/{jobId}/decision", "/api/admin/moderation/jobs/{jobId}/decision"})
    public ResponseEntity<ApiResponse<JobResponse>> takeModerationDecision(
            @PathVariable Long jobId,
            @Valid @RequestBody JobModerationDecisionDto decision,
            @AuthenticationPrincipal UserPrincipal principal) {

        String actor = (principal != null) ? principal.getEmail() : "admin";
        JobResponse response = moderationService.takeModerationDecision(jobId, decision, actor);
        return ResponseEntity.ok(ApiResponse.success("Job moderation decision applied successfully", response));
    }
}
