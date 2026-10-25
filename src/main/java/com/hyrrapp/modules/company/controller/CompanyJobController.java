package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.CompanyJobDto;
import com.hyrrapp.modules.company.dto.CompanyJobStatsDto;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.service.CompanyJobService;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.jobs.form.service.DynamicJobFormService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/company/{companyId}/jobs")
@RequiredArgsConstructor
public class CompanyJobController {

    private final CompanyJobService companyJobService;
    private final CompanyAccessPolicyService companyAccessPolicyService;
    private final DynamicJobFormService dynamicJobFormService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
    public ResponseEntity<ApiResponse<PageResponse<CompanyJobDto>>> getCompanyJobs(
            @PathVariable Long companyId,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "department", required = false) String department,
            @RequestParam(value = "location", required = false) String location,
            @RequestParam(value = "sort", required = false, defaultValue = "recent") String sort,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "10") int size) {

        Pageable pageable = PageRequest.of(page, size);
        PageResponse<CompanyJobDto> jobs = companyJobService.getCompanyJobs(companyId, search, status, department, location, sort, pageable);
        return ResponseEntity.ok(ApiResponse.success("Company jobs retrieved successfully", jobs));
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<CompanyJobStatsDto>> getCompanyJobStats(@PathVariable Long companyId) {
        CompanyJobStatsDto stats = companyJobService.getCompanyJobStats(companyId);
        return ResponseEntity.ok(ApiResponse.success("Company job stats retrieved successfully", stats));
    }

    @GetMapping("/{jobId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
    public ResponseEntity<ApiResponse<CompanyJobDto>> getJobDetails(
            @PathVariable Long companyId,
            @PathVariable Long jobId) {
        CompanyJobDto job = companyJobService.getJobDetails(companyId, jobId);
        return ResponseEntity.ok(ApiResponse.success("Job details retrieved successfully", job));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<CompanyJobDto>> createJob(
            @PathVariable Long companyId,
            @RequestBody CompanyJobDto dto,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        String username = userPrincipal != null ? userPrincipal.getUsername() : "Koram Bhopal Reddy";
        CompanyJobDto created = companyJobService.createJob(companyId, dto, username);
        return ResponseEntity.ok(ApiResponse.success("Job posting created successfully", created));
    }

    @PutMapping("/{jobId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<CompanyJobDto>> updateJob(
            @PathVariable Long companyId,
            @PathVariable Long jobId,
            @RequestBody CompanyJobDto dto) {
        CompanyJobDto updated = companyJobService.updateJob(companyId, jobId, dto);
        return ResponseEntity.ok(ApiResponse.success("Job posting updated successfully", updated));
    }

    @PatchMapping("/{jobId}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<CompanyJobDto>> updateJobStatus(
            @PathVariable Long companyId,
            @PathVariable Long jobId,
            @RequestBody Map<String, String> body) {
        String status = body.getOrDefault("status", "ACTIVE");
        CompanyJobDto updated = companyJobService.updateJobStatus(companyId, jobId, status);
        return ResponseEntity.ok(ApiResponse.success("Job status updated to " + status, updated));
    }

    @PostMapping("/{jobId}/publish")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<CompanyJobDto>> publishJob(
            @PathVariable Long companyId,
            @PathVariable Long jobId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        String username = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        CompanyJobDto published = companyJobService.publishJob(companyId, jobId, username);
        return ResponseEntity.ok(ApiResponse.success("Job requisition published successfully", published));
    }

    @PostMapping("/{jobId}/pause")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<CompanyJobDto>> pauseJob(
            @PathVariable Long companyId,
            @PathVariable Long jobId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        String username = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        CompanyJobDto paused = companyJobService.pauseJob(companyId, jobId, username);
        return ResponseEntity.ok(ApiResponse.success("Job requisition paused", paused));
    }

    @PostMapping("/{jobId}/close")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<CompanyJobDto>> closeJob(
            @PathVariable Long companyId,
            @PathVariable Long jobId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        String username = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        CompanyJobDto closed = companyJobService.closeJob(companyId, jobId, username);
        return ResponseEntity.ok(ApiResponse.success("Job requisition closed", closed));
    }

    @PostMapping("/{jobId}/archive")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<CompanyJobDto>> archiveJob(
            @PathVariable Long companyId,
            @PathVariable Long jobId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        String username = userPrincipal != null ? userPrincipal.getUsername() : "USER";
        CompanyJobDto archived = companyJobService.archiveJob(companyId, jobId, username);
        return ResponseEntity.ok(ApiResponse.success("Job requisition archived", archived));
    }

    @DeleteMapping("/{jobId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<Void>> deleteJob(
            @PathVariable Long companyId,
            @PathVariable Long jobId) {
        companyJobService.deleteJob(companyId, jobId);
        return ResponseEntity.ok(ApiResponse.success("Job posting deleted successfully", null));
    }

    @PostMapping("/{jobId}/share")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> generateShareLink(
            @PathVariable Long companyId,
            @PathVariable Long jobId,
            @RequestBody(required = false) Map<String, String> body) {
        String channel = (body != null && body.containsKey("channel")) ? body.get("channel") : "DIRECT_LINK";
        Map<String, Object> shareData = companyJobService.generateJobShareLink(companyId, jobId, channel);
        return ResponseEntity.ok(ApiResponse.success("Job share link generated successfully", shareData));
    }

    @GetMapping("/{jobId}/form")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.jobs.form.dto.JobFormDto>> getJobForm(
            @PathVariable Long companyId,
            @PathVariable Long jobId) {
        companyAccessPolicyService.enforceCompanyMembership(companyId, CompanyRole.values());
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, "VIEW_JOB_FORMS");
        com.hyrrapp.modules.jobs.form.dto.JobFormDto form = dynamicJobFormService.getFormForJob(companyId, jobId);
        return ResponseEntity.ok(ApiResponse.success("Job application form retrieved", form));
    }
}
