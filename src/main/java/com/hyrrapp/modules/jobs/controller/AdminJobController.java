package com.hyrrapp.modules.jobs.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.dto.*;
import com.hyrrapp.modules.jobs.service.AdminJobService;
import com.hyrrapp.modules.superadmin.dto.AuditLogResponse;
import com.hyrrapp.modules.superadmin.dto.ModerationReportResponse;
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

import java.util.List;

/**
 * Enterprise Admin REST Controller for Module 15:
 * Admin Job Operations & Company-Scoped Controls.
 */
@Slf4j
@RestController
@RequestMapping({"/api/admin/jobs", "/api/app/admin/jobs"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class AdminJobController {

    private final AdminJobService adminJobService;

    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<AdminJobDashboardDto>> getDashboard(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal principal) {

        AdminJobDashboardDto dashboard = adminJobService.getDashboard(principal, companyId);
        return ResponseEntity.ok(ApiResponse.success("Admin job dashboard retrieved successfully", dashboard));
    }

    @GetMapping("/companies")
    public ResponseEntity<ApiResponse<List<CompanyScopeDto>>> getAuthorizedCompanies(
            @AuthenticationPrincipal UserPrincipal principal) {

        List<CompanyScopeDto> companies = adminJobService.getAuthorizedCompanies(principal);
        return ResponseEntity.ok(ApiResponse.success("Authorized companies retrieved successfully", companies));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<AdminJobSummaryDto>>> listJobs(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String jobType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size,
            @RequestParam(defaultValue = "updatedAt,desc") String sort,
            @AuthenticationPrincipal UserPrincipal principal) {

        Pageable pageable = parsePageable(page, size, sort);
        PageResponse<AdminJobSummaryDto> response = adminJobService.searchJobs(
                principal, companyId, query, status, department, location, jobType, pageable);
        return ResponseEntity.ok(ApiResponse.success("Authorized jobs retrieved successfully", response));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AdminJobDetailDto>> getJobDetail(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {

        AdminJobDetailDto detail = adminJobService.getJobDetail(id, principal);
        return ResponseEntity.ok(ApiResponse.success("Job details retrieved successfully", detail));
    }

    @PostMapping("/{id}/action")
    public ResponseEntity<ApiResponse<AdminJobDetailDto>> executeAction(
            @PathVariable Long id,
            @Valid @RequestBody AdminJobActionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {

        AdminJobDetailDto updated = adminJobService.performLifecycleAction(id, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Job action executed successfully", updated));
    }

    @PostMapping("/{id}/publish")
    public ResponseEntity<ApiResponse<AdminJobDetailDto>> publishJob(
            @PathVariable Long id,
            @RequestBody(required = false) AdminJobActionRequest body,
            @AuthenticationPrincipal UserPrincipal principal) {

        AdminJobActionRequest req = body != null ? body : new AdminJobActionRequest();
        req.setAction("PUBLISH");
        AdminJobDetailDto updated = adminJobService.performLifecycleAction(id, req, principal);
        return ResponseEntity.ok(ApiResponse.success("Job published successfully", updated));
    }

    @PostMapping("/{id}/pause")
    public ResponseEntity<ApiResponse<AdminJobDetailDto>> pauseJob(
            @PathVariable Long id,
            @RequestBody(required = false) AdminJobActionRequest body,
            @AuthenticationPrincipal UserPrincipal principal) {

        AdminJobActionRequest req = body != null ? body : new AdminJobActionRequest();
        req.setAction("PAUSE");
        AdminJobDetailDto updated = adminJobService.performLifecycleAction(id, req, principal);
        return ResponseEntity.ok(ApiResponse.success("Job paused successfully", updated));
    }

    @PostMapping("/{id}/resume")
    public ResponseEntity<ApiResponse<AdminJobDetailDto>> resumeJob(
            @PathVariable Long id,
            @RequestBody(required = false) AdminJobActionRequest body,
            @AuthenticationPrincipal UserPrincipal principal) {

        AdminJobActionRequest req = body != null ? body : new AdminJobActionRequest();
        req.setAction("RESUME");
        AdminJobDetailDto updated = adminJobService.performLifecycleAction(id, req, principal);
        return ResponseEntity.ok(ApiResponse.success("Job resumed successfully", updated));
    }

    @PostMapping("/{id}/close")
    public ResponseEntity<ApiResponse<AdminJobDetailDto>> closeJob(
            @PathVariable Long id,
            @RequestBody(required = false) AdminJobActionRequest body,
            @AuthenticationPrincipal UserPrincipal principal) {

        AdminJobActionRequest req = body != null ? body : new AdminJobActionRequest();
        req.setAction("CLOSE");
        AdminJobDetailDto updated = adminJobService.performLifecycleAction(id, req, principal);
        return ResponseEntity.ok(ApiResponse.success("Job closed successfully", updated));
    }

    @PostMapping("/{id}/reopen")
    public ResponseEntity<ApiResponse<AdminJobDetailDto>> reopenJob(
            @PathVariable Long id,
            @RequestBody(required = false) AdminJobActionRequest body,
            @AuthenticationPrincipal UserPrincipal principal) {

        AdminJobActionRequest req = body != null ? body : new AdminJobActionRequest();
        req.setAction("REOPEN");
        AdminJobDetailDto updated = adminJobService.performLifecycleAction(id, req, principal);
        return ResponseEntity.ok(ApiResponse.success("Job reopened successfully", updated));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<ApiResponse<AdminJobDetailDto>> approveJob(
            @PathVariable Long id,
            @RequestBody(required = false) AdminJobActionRequest body,
            @AuthenticationPrincipal UserPrincipal principal) {

        AdminJobActionRequest req = body != null ? body : new AdminJobActionRequest();
        req.setAction("APPROVE");
        AdminJobDetailDto updated = adminJobService.performLifecycleAction(id, req, principal);
        return ResponseEntity.ok(ApiResponse.success("Job approved successfully", updated));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<AdminJobDetailDto>> rejectJob(
            @PathVariable Long id,
            @Valid @RequestBody AdminJobActionRequest body,
            @AuthenticationPrincipal UserPrincipal principal) {

        body.setAction("REJECT");
        AdminJobDetailDto updated = adminJobService.performLifecycleAction(id, body, principal);
        return ResponseEntity.ok(ApiResponse.success("Job rejected successfully", updated));
    }

    @PostMapping("/{id}/suspend")
    public ResponseEntity<ApiResponse<AdminJobDetailDto>> suspendJob(
            @PathVariable Long id,
            @Valid @RequestBody AdminJobActionRequest body,
            @AuthenticationPrincipal UserPrincipal principal) {

        body.setAction("SUSPEND");
        AdminJobDetailDto updated = adminJobService.performLifecycleAction(id, body, principal);
        return ResponseEntity.ok(ApiResponse.success("Job suspended successfully", updated));
    }

    @PostMapping("/{id}/restore")
    public ResponseEntity<ApiResponse<AdminJobDetailDto>> restoreJob(
            @PathVariable Long id,
            @Valid @RequestBody AdminJobActionRequest body,
            @AuthenticationPrincipal UserPrincipal principal) {

        body.setAction("RESTORE");
        AdminJobDetailDto updated = adminJobService.performLifecycleAction(id, body, principal);
        return ResponseEntity.ok(ApiResponse.success("Job restored successfully", updated));
    }

    @GetMapping("/{id}/reports")
    public ResponseEntity<ApiResponse<List<ModerationReportResponse>>> getJobReports(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {

        List<ModerationReportResponse> reports = adminJobService.getJobModerationReports(id, principal);
        return ResponseEntity.ok(ApiResponse.success("Job moderation reports retrieved successfully", reports));
    }

    @GetMapping("/{id}/audit")
    public ResponseEntity<ApiResponse<PageResponse<AuditLogResponse>>> getJobAudit(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal) {

        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "timestamp"));
        PageResponse<AuditLogResponse> logs = adminJobService.getJobAuditLogs(id, principal, pageable);
        return ResponseEntity.ok(ApiResponse.success("Job audit logs retrieved successfully", logs));
    }

    @GetMapping("/moderation")
    public ResponseEntity<ApiResponse<PageResponse<ModerationReportResponse>>> getModerationQueue(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size,
            @AuthenticationPrincipal UserPrincipal principal) {

        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<ModerationReportResponse> queue = adminJobService.getModerationQueue(
                principal, companyId, status, query, pageable);
        return ResponseEntity.ok(ApiResponse.success("Moderation queue retrieved successfully", queue));
    }

    @PostMapping("/moderation/{reportId}/decision")
    public ResponseEntity<ApiResponse<ModerationReportResponse>> takeDecision(
            @PathVariable Long reportId,
            @Valid @RequestBody AdminJobModerationDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {

        ModerationReportResponse response = adminJobService.takeModerationDecision(reportId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Moderation decision recorded successfully", response));
    }

    private Pageable parsePageable(int page, int size, String sortParam) {
        int boundedSize = Math.max(1, Math.min(size, 100));
        Sort sort = Sort.by(Sort.Direction.DESC, "updatedAt");
        if (sortParam != null && !sortParam.isBlank()) {
            String[] parts = sortParam.split(",");
            String prop = parts[0].trim();
            Sort.Direction dir = (parts.length > 1 && "asc".equalsIgnoreCase(parts[1].trim()))
                    ? Sort.Direction.ASC
                    : Sort.Direction.DESC;
            sort = Sort.by(dir, prop);
        }
        return PageRequest.of(Math.max(0, page), boundedSize, sort);
    }
}
