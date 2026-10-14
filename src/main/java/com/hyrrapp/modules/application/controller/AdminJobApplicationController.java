package com.hyrrapp.modules.application.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.service.JobApplicationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/admin/applications", "/api/app/admin/applications"})
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminJobApplicationController {

    private final JobApplicationService jobApplicationService;
    private final com.hyrrapp.modules.application.service.ApplicationPipelineService applicationPipelineService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<JobApplicationResponse>>> getAllApplications(
            @RequestParam(required = false) Long jobId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        PageResponse<JobApplicationResponse> response = jobApplicationService.getAllApplicationsForAdmin(jobId, pageable);
        return ResponseEntity.ok(ApiResponse.success("All job applications retrieved successfully", response));
    }


    @GetMapping("/pipeline")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.application.dto.ApplicationPipelineResponse>> getAdminPipeline() {
        com.hyrrapp.modules.application.dto.ApplicationPipelineResponse response = applicationPipelineService.getAdminPipeline();
        return ResponseEntity.ok(ApiResponse.success("Admin pipeline retrieved successfully", response));
    }

    // ─── ADMIN APPLICATIONS AUDIT & DETAILS BACKEND ENDPOINTS ───

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.application.dto.ApplicationAuditSummaryResponse>> getAuditSummary() {
        com.hyrrapp.modules.application.dto.ApplicationAuditSummaryResponse response = jobApplicationService.getAuditSummary();
        return ResponseEntity.ok(ApiResponse.success("Applications audit KPI summary retrieved successfully", response));
    }

    @GetMapping("/analytics")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.application.dto.ApplicationsAuditAnalyticsResponse>> getAuditAnalytics() {
        com.hyrrapp.modules.application.dto.ApplicationsAuditAnalyticsResponse response = jobApplicationService.getAuditAnalytics();
        return ResponseEntity.ok(ApiResponse.success("Applications audit analytics & charts retrieved successfully", response));
    }

    @GetMapping("/{id}/full-details")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse>> getFullDetails(@org.springframework.web.bind.annotation.PathVariable Long id) {
        com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse response = jobApplicationService.getFullDetails(id);
        return ResponseEntity.ok(ApiResponse.success("Full application details retrieved successfully", response));
    }

    @GetMapping("/contact-templates")
    public ResponseEntity<ApiResponse<java.util.List<com.hyrrapp.modules.application.dto.ContactTemplateResponse>>> getContactTemplates() {
        java.util.List<com.hyrrapp.modules.application.dto.ContactTemplateResponse> response = jobApplicationService.getContactTemplates();
        return ResponseEntity.ok(ApiResponse.success("Contact email templates retrieved successfully", response));
    }

    @org.springframework.web.bind.annotation.PostMapping("/{id}/contact")
    public ResponseEntity<ApiResponse<String>> contactCandidate(
            @org.springframework.web.bind.annotation.PathVariable Long id,
            @jakarta.validation.Valid @org.springframework.web.bind.annotation.RequestBody com.hyrrapp.modules.application.dto.ContactCandidateRequest request,
            @org.springframework.security.core.annotation.AuthenticationPrincipal com.hyrrapp.modules.auth.security.UserPrincipal userPrincipal) {
        jobApplicationService.contactCandidate(id, request, userPrincipal != null ? userPrincipal.getUsername() : "admin@hyrr.com");
        return ResponseEntity.ok(ApiResponse.success("Email sent to candidate successfully", "SENT"));
    }

    @org.springframework.web.bind.annotation.PostMapping("/{id}/advance-stage")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse>> advanceStage(
            @org.springframework.web.bind.annotation.PathVariable Long id,
            @org.springframework.security.core.annotation.AuthenticationPrincipal com.hyrrapp.modules.auth.security.UserPrincipal userPrincipal) {
        com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse response = jobApplicationService.advanceStage(id, userPrincipal != null ? userPrincipal.getUsername() : "admin@hyrr.com");
        return ResponseEntity.ok(ApiResponse.success("Application moved to next stage successfully", response));
    }

    @org.springframework.web.bind.annotation.PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse>> rejectApplication(
            @org.springframework.web.bind.annotation.PathVariable Long id,
            @org.springframework.security.core.annotation.AuthenticationPrincipal com.hyrrapp.modules.auth.security.UserPrincipal userPrincipal) {
        com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse response = jobApplicationService.rejectApplication(id, userPrincipal != null ? userPrincipal.getUsername() : "admin@hyrr.com");
        return ResponseEntity.ok(ApiResponse.success("Application rejected successfully", response));
    }

    @org.springframework.web.bind.annotation.PostMapping("/{id}/add-note")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse>> addNote(
            @org.springframework.web.bind.annotation.PathVariable Long id,
            @org.springframework.web.bind.annotation.RequestParam String noteText,
            @org.springframework.security.core.annotation.AuthenticationPrincipal com.hyrrapp.modules.auth.security.UserPrincipal userPrincipal) {
        com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse response = jobApplicationService.addNote(id, noteText, userPrincipal != null ? userPrincipal.getUsername() : "admin@hyrr.com");
        return ResponseEntity.ok(ApiResponse.success("Note added to application successfully", response));
    }
}

