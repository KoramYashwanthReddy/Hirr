package com.hyrrapp.modules.superadmin.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.dto.AuditLogResponse;
import com.hyrrapp.modules.superadmin.dto.AuditLogStatsResponse;
import com.hyrrapp.modules.superadmin.dto.CreateAdminRequest;
import com.hyrrapp.modules.superadmin.dto.SuperAdminDashboardResponse;
import com.hyrrapp.modules.superadmin.dto.SuperAdminUserResponse;
import com.hyrrapp.modules.superadmin.dto.UpdateStatusRequest;
import com.hyrrapp.modules.superadmin.dto.UserDetailResponse;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import com.hyrrapp.modules.superadmin.service.SuperAdminService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;


@RestController
@RequestMapping("/api/super-admin")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class SuperAdminController {

    private final SuperAdminService superAdminService;
    private final SuperAdminAuditLogService auditLogService;
    private final com.hyrrapp.modules.superadmin.service.SuperAdminDiagnosticsService diagnosticsService;
    private final com.hyrrapp.modules.superadmin.service.SuperAdminSettingsService settingsService;
    private final com.hyrrapp.modules.superadmin.service.EmailTemplateService emailTemplateService;
    private final com.hyrrapp.modules.superadmin.service.SuperAdminCompanyService superAdminCompanyService;
    private final com.hyrrapp.modules.superadmin.service.SuperAdminJobService superAdminJobService;
    private final com.hyrrapp.modules.superadmin.service.SuperAdminAnalyticsService superAdminAnalyticsService;
    private final com.hyrrapp.modules.company.service.CompanyApprovalService companyApprovalService;
    private final com.hyrrapp.modules.company.service.CompanyRegistrationService companyRegistrationService;
    private final com.hyrrapp.modules.application.service.JobApplicationService jobApplicationService;

    @GetMapping("/verifications")
    public ResponseEntity<ApiResponse<PageResponse<com.hyrrapp.modules.company.dto.CompanyVerificationResponse>>> getVerifications(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String riskLevel,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<com.hyrrapp.modules.company.dto.CompanyVerificationResponse> response =
                companyApprovalService.getVerifications(search, status, riskLevel, pageable);
        return ResponseEntity.ok(ApiResponse.success("Company verification queue retrieved successfully", response));
    }

    @GetMapping("/verifications/{companyId}")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.company.dto.CompanyVerificationResponse>> getVerificationDetails(@PathVariable Long companyId) {
        com.hyrrapp.modules.company.dto.CompanyVerificationResponse response = companyRegistrationService.getVerificationStatus(companyId);
        return ResponseEntity.ok(ApiResponse.success("Company verification details retrieved successfully", response));
    }

    @PostMapping("/verifications/{companyId}/action")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.company.dto.CompanyVerificationResponse>> handleReviewAction(
            @PathVariable Long companyId,
            @RequestBody com.hyrrapp.modules.company.dto.SuperAdminReviewActionRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        String actor = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "superadmin@hyrrapp.com";
        com.hyrrapp.modules.company.dto.CompanyVerificationResponse response = companyApprovalService.handleAdminReviewAction(companyId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Review action processed successfully", response));
    }

    @GetMapping("/verifications/{companyId}/events")
    public ResponseEntity<ApiResponse<java.util.List<com.hyrrapp.modules.company.dto.VerificationEventResponse>>> getVerificationEvents(@PathVariable Long companyId) {
        java.util.List<com.hyrrapp.modules.company.dto.VerificationEventResponse> response = companyApprovalService.getVerificationEvents(companyId);
        return ResponseEntity.ok(ApiResponse.success("Verification history events retrieved successfully", response));
    }

    @GetMapping("/analytics/overview")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.SuperAdminAnalyticsOverviewResponse>> getAnalyticsOverview(
            @RequestParam(defaultValue = "overview") String subtab,
            @RequestParam(defaultValue = "30d") String timeRange,
            @RequestParam(required = false) String company,
            @RequestParam(required = false) String jobType,
            @RequestParam(required = false) String location) {
        com.hyrrapp.modules.superadmin.dto.SuperAdminAnalyticsOverviewResponse response =
                superAdminAnalyticsService.getAnalyticsOverview(subtab, timeRange, company, jobType, location);
        return ResponseEntity.ok(ApiResponse.success("Analytics overview retrieved successfully", response));
    }

    @GetMapping("/jobs/stats")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.JobStatsResponse>> getJobStats() {
        com.hyrrapp.modules.superadmin.dto.JobStatsResponse stats = superAdminJobService.getJobStats();
        return ResponseEntity.ok(ApiResponse.success("Job stats retrieved successfully", stats));
    }

    @GetMapping("/jobs")
    public ResponseEntity<ApiResponse<PageResponse<com.hyrrapp.modules.superadmin.dto.SuperAdminJobResponse>>> getJobs(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String company,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String jobType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<com.hyrrapp.modules.superadmin.dto.SuperAdminJobResponse> response =
                superAdminJobService.getJobs(search, status, company, location, jobType, pageable);
        return ResponseEntity.ok(ApiResponse.success("Jobs retrieved successfully", response));
    }

    @GetMapping("/jobs/{id}")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.SuperAdminJobResponse>> getJobById(@PathVariable Long id) {
        com.hyrrapp.modules.superadmin.dto.SuperAdminJobResponse response = superAdminJobService.getJobById(id);
        return ResponseEntity.ok(ApiResponse.success("Job details retrieved successfully", response));
    }

    @GetMapping("/jobs/{id}/applications")
    public ResponseEntity<ApiResponse<java.util.List<com.hyrrapp.modules.application.dto.JobApplicationResponse>>> getJobApplications(@PathVariable Long id) {
        java.util.List<com.hyrrapp.modules.application.dto.JobApplicationResponse> list = superAdminJobService.getJobApplications(id);
        return ResponseEntity.ok(ApiResponse.success("Job applications retrieved successfully", list));
    }

    @GetMapping("/jobs/{id}/company")
    public ResponseEntity<ApiResponse<java.util.Map<String, Object>>> getJobCompany(@PathVariable Long id) {
        java.util.Map<String, Object> map = superAdminJobService.getJobCompany(id);
        return ResponseEntity.ok(ApiResponse.success("Job company details retrieved successfully", map));
    }

    @GetMapping("/jobs/{id}/activity")
    public ResponseEntity<ApiResponse<java.util.List<java.util.Map<String, Object>>>> getJobActivity(@PathVariable Long id) {
        java.util.List<java.util.Map<String, Object>> logs = superAdminJobService.getJobActivityLogs(id);
        return ResponseEntity.ok(ApiResponse.success("Job activity logs retrieved successfully", logs));
    }

    @GetMapping("/jobs/{id}/moderation")
    public ResponseEntity<ApiResponse<java.util.Map<String, Object>>> getJobModeration(@PathVariable Long id) {
        java.util.Map<String, Object> mod = superAdminJobService.getJobModeration(id);
        return ResponseEntity.ok(ApiResponse.success("Job moderation details retrieved successfully", mod));
    }

    @PostMapping("/jobs")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.SuperAdminJobResponse>> createJob(
            @Valid @RequestBody com.hyrrapp.modules.superadmin.dto.CreateJobRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        String actor = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "superadmin@hyrrapp.com";
        com.hyrrapp.modules.superadmin.dto.SuperAdminJobResponse response = superAdminJobService.createJob(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Job created successfully", response));
    }

    @PatchMapping("/jobs/{id}/status")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.SuperAdminJobResponse>> updateJobStatus(
            @PathVariable Long id,
            @RequestBody com.hyrrapp.modules.superadmin.dto.UpdateStatusRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        String actor = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "superadmin@hyrrapp.com";
        com.hyrrapp.modules.superadmin.dto.SuperAdminJobResponse response = superAdminJobService.updateJobStatus(id, request.getResolvedStatus(), actor);
        return ResponseEntity.ok(ApiResponse.success("Job status updated successfully", response));
    }

    @DeleteMapping("/jobs/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteJob(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        String actor = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "superadmin@hyrrapp.com";
        superAdminJobService.deleteJob(id, actor);
        return ResponseEntity.ok(ApiResponse.success("Job deleted successfully", null));
    }

    @PostMapping(value = "/companies", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.SuperAdminCompanyResponse>> createCompany(
            @Valid @RequestBody com.hyrrapp.modules.superadmin.dto.CreateCompanyRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        String actor = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "superadmin@hyrrapp.com";
        com.hyrrapp.modules.superadmin.dto.SuperAdminCompanyResponse response = superAdminCompanyService.createCompany(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Company created successfully", response));
    }

    @PostMapping(value = "/companies", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.SuperAdminCompanyResponse>> createCompanyWithFiles(
            @ModelAttribute com.hyrrapp.modules.superadmin.dto.CreateCompanyRequest request,
            @RequestParam(value = "files", required = false) org.springframework.web.multipart.MultipartFile[] files,
            @RequestParam(value = "docTypes", required = false) String[] docTypes,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        String actor = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "superadmin@hyrrapp.com";
        com.hyrrapp.modules.superadmin.dto.SuperAdminCompanyResponse response = superAdminCompanyService.createCompany(request, files, docTypes, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Company created successfully", response));
    }

    @GetMapping("/companies/stats")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.CompanyStatsResponse>> getCompanyStats() {
        com.hyrrapp.modules.superadmin.dto.CompanyStatsResponse stats = superAdminCompanyService.getCompanyStats();
        return ResponseEntity.ok(ApiResponse.success("Company stats retrieved successfully", stats));
    }

    @GetMapping("/companies")
    public ResponseEntity<ApiResponse<PageResponse<com.hyrrapp.modules.superadmin.dto.SuperAdminCompanyResponse>>> getCompanies(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String verification,
            @RequestParam(required = false) String industry,
            @RequestParam(required = false) String location,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<com.hyrrapp.modules.superadmin.dto.SuperAdminCompanyResponse> response =
                superAdminCompanyService.getCompanies(search, status, verification, industry, location, pageable);
        return ResponseEntity.ok(ApiResponse.success("Companies retrieved successfully", response));
    }

    @GetMapping("/companies/{id}")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.SuperAdminCompanyResponse>> getCompanyById(@PathVariable Long id) {
        com.hyrrapp.modules.superadmin.dto.SuperAdminCompanyResponse response = superAdminCompanyService.getCompanyById(id);
        return ResponseEntity.ok(ApiResponse.success("Company details retrieved successfully", response));
    }

    @PutMapping("/companies/{id}")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.SuperAdminCompanyResponse>> updateCompany(
            @PathVariable Long id,
            @RequestBody com.hyrrapp.modules.superadmin.dto.UpdateCompanyRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        String actor = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "superadmin@hyrrapp.com";
        com.hyrrapp.modules.superadmin.dto.SuperAdminCompanyResponse response = superAdminCompanyService.updateCompany(id, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Company updated successfully", response));
    }

    @PatchMapping("/companies/{id}/status")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.SuperAdminCompanyResponse>> updateCompanyStatus(
            @PathVariable Long id,
            @RequestBody com.hyrrapp.modules.superadmin.dto.UpdateStatusRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        String actor = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "superadmin@hyrrapp.com";
        com.hyrrapp.modules.superadmin.dto.SuperAdminCompanyResponse response = superAdminCompanyService.updateCompanyStatus(id, request.getResolvedStatus(), actor);
        return ResponseEntity.ok(ApiResponse.success("Company status updated successfully", response));
    }

    @PatchMapping("/companies/{id}/verification")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.SuperAdminCompanyResponse>> toggleCompanyVerification(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        String actor = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "superadmin@hyrrapp.com";
        com.hyrrapp.modules.superadmin.dto.SuperAdminCompanyResponse response = superAdminCompanyService.toggleVerification(id, actor);
        return ResponseEntity.ok(ApiResponse.success("Company verification toggled successfully", response));
    }

    @DeleteMapping("/companies/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteCompany(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        String actor = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "superadmin@hyrrapp.com";
        superAdminCompanyService.deleteCompany(id, actor);
        return ResponseEntity.ok(ApiResponse.success("Company moved to Deleted Pool", null));
    }

    @PostMapping("/companies/{id}/restore")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.SuperAdminCompanyResponse>> restoreCompany(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        String actor = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "superadmin@hyrrapp.com";
        com.hyrrapp.modules.superadmin.dto.SuperAdminCompanyResponse response = superAdminCompanyService.restoreCompany(id, actor);
        return ResponseEntity.ok(ApiResponse.success("Company restored successfully", response));
    }

    @DeleteMapping({"/companies/{id}/purge", "/companies/{id}/permanent"})
    public ResponseEntity<ApiResponse<Void>> purgeCompany(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        String actor = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "superadmin@hyrrapp.com";
        superAdminCompanyService.purgeCompany(id, actor);
        return ResponseEntity.ok(ApiResponse.success("Company permanently purged", null));
    }

    @GetMapping("/companies/deleted")
    public ResponseEntity<ApiResponse<PageResponse<com.hyrrapp.modules.superadmin.dto.SuperAdminCompanyResponse>>> getDeletedCompanies(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @RequestParam(required = false) String query,
            Pageable pageable) {
        PageResponse<com.hyrrapp.modules.superadmin.dto.SuperAdminCompanyResponse> response = superAdminCompanyService.getCompanies(query, "DELETED", null, null, null, pageable);
        return ResponseEntity.ok(ApiResponse.success("Deleted companies retrieved successfully", response));
    }

    @PostMapping("/companies/{id}/contact")
    public ResponseEntity<ApiResponse<Void>> contactCompany(
            @PathVariable Long id,
            @RequestBody com.hyrrapp.modules.superadmin.dto.ContactCompanyRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        String actor = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "superadmin@hyrrapp.com";
        superAdminCompanyService.contactCompany(id, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Message sent to company admin successfully", null));
    }

    @GetMapping("/companies/{id}/team")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.CompanyTeamResponse>> getCompanyTeam(
            @PathVariable Long id,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size);
        com.hyrrapp.modules.superadmin.dto.CompanyTeamResponse response =
                superAdminCompanyService.getCompanyTeam(id, role, status, search, pageable);
        return ResponseEntity.ok(ApiResponse.success("Company team members retrieved successfully", response));
    }

    @GetMapping("/companies/{id}/jobs")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.CompanyJobsSubtabResponse>> getCompanyJobs(
            @PathVariable Long id,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size);
        com.hyrrapp.modules.superadmin.dto.CompanyJobsSubtabResponse response =
                superAdminCompanyService.getCompanyJobs(id, status, type, location, search, pageable);
        return ResponseEntity.ok(ApiResponse.success("Company jobs retrieved successfully", response));
    }

    @GetMapping("/companies/{id}/applications")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.CompanyApplicationsSubtabResponse>> getCompanyApplications(
            @PathVariable Long id,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size);
        com.hyrrapp.modules.superadmin.dto.CompanyApplicationsSubtabResponse response =
                superAdminCompanyService.getCompanyApplications(id, search, pageable);
        return ResponseEntity.ok(ApiResponse.success("Company applications retrieved successfully", response));
    }

    @GetMapping("/companies/{id}/activity")
    public ResponseEntity<ApiResponse<java.util.List<com.hyrrapp.modules.superadmin.dto.CompanyActivityResponse>>> getCompanyActivity(
            @PathVariable Long id) {
        java.util.List<com.hyrrapp.modules.superadmin.dto.CompanyActivityResponse> response =
                superAdminCompanyService.getCompanyActivity(id);
        return ResponseEntity.ok(ApiResponse.success("Company activity logs retrieved successfully", response));
    }

    @GetMapping("/companies/{id}/reports")
    public ResponseEntity<ApiResponse<java.util.List<com.hyrrapp.modules.superadmin.dto.CompanyReportResponse>>> getCompanyReports(
            @PathVariable Long id) {
        java.util.List<com.hyrrapp.modules.superadmin.dto.CompanyReportResponse> response =
                superAdminCompanyService.getCompanyReports(id);
        return ResponseEntity.ok(ApiResponse.success("Company reports retrieved successfully", response));
    }

    @GetMapping("/companies/{id}/interviews")
    public ResponseEntity<ApiResponse<java.util.List<java.util.Map<String, Object>>>> getCompanyInterviews(
            @PathVariable Long id) {
        java.util.List<java.util.Map<String, Object>> response =
                superAdminCompanyService.getCompanyInterviews(id);
        return ResponseEntity.ok(ApiResponse.success("Company interviews retrieved successfully", response));
    }

    @GetMapping("/companies/{id}/documents")
    public ResponseEntity<ApiResponse<java.util.List<java.util.Map<String, Object>>>> getCompanyDocuments(
            @PathVariable Long id) {
        java.util.List<java.util.Map<String, Object>> response =
                superAdminCompanyService.getCompanyDocuments(id);
        return ResponseEntity.ok(ApiResponse.success("Company documents retrieved successfully", response));
    }

    @GetMapping("/companies/{id}/subscription")
    public ResponseEntity<ApiResponse<java.util.Map<String, Object>>> getCompanySubscription(
            @PathVariable Long id) {
        java.util.Map<String, Object> response =
                superAdminCompanyService.getCompanySubscription(id);
        return ResponseEntity.ok(ApiResponse.success("Company subscription retrieved successfully", response));
    }

    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<SuperAdminDashboardResponse>> getDashboardMetrics() {
        SuperAdminDashboardResponse response = superAdminService.getDashboardMetrics();
        return ResponseEntity.ok(ApiResponse.success("Dashboard metrics retrieved successfully", response));
    }

    @GetMapping("/admins")
    public ResponseEntity<ApiResponse<PageResponse<SuperAdminUserResponse>>> getAdmins(
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<SuperAdminUserResponse> response = superAdminService.getAdmins(query, pageable);
        return ResponseEntity.ok(ApiResponse.success("Admins retrieved successfully", response));
    }

    @GetMapping("/admins/{id}")
    public ResponseEntity<ApiResponse<SuperAdminUserResponse>> getAdminById(@PathVariable Long id) {
        SuperAdminUserResponse response = superAdminService.getAdminById(id);
        return ResponseEntity.ok(ApiResponse.success("Admin details retrieved successfully", response));
    }

    @PostMapping("/admins")
    public ResponseEntity<ApiResponse<SuperAdminUserResponse>> createAdmin(
            @Valid @RequestBody CreateAdminRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        SuperAdminUserResponse response = superAdminService.createAdmin(request, currentSuperAdmin.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Admin account created successfully", response));
    }

    @PutMapping("/admins/{id}")
    public ResponseEntity<ApiResponse<SuperAdminUserResponse>> updateAdmin(
            @PathVariable Long id,
            @Valid @RequestBody com.hyrrapp.modules.superadmin.dto.UpdateUserRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        SuperAdminUserResponse response = superAdminService.updateUser(id, request, currentSuperAdmin.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Admin details updated successfully", response));
    }

    @PatchMapping("/admins/{id}/status")
    public ResponseEntity<ApiResponse<SuperAdminUserResponse>> updateAdminStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateStatusRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        SuperAdminUserResponse response = superAdminService.updateAdminStatus(id, request, currentSuperAdmin.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Admin status updated successfully", response));
    }

    @DeleteMapping("/admins/{id}")
    public ResponseEntity<ApiResponse<SuperAdminUserResponse>> removeAdminRole(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        SuperAdminUserResponse response = superAdminService.removeAdminRole(id, currentSuperAdmin.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Admin role removed successfully", response));
    }

    @GetMapping("/users/check-email")
    public ResponseEntity<ApiResponse<java.util.Map<String, Boolean>>> checkEmailExists(@RequestParam String email) {
        boolean exists = superAdminService.checkEmailExists(email);
        return ResponseEntity.ok(ApiResponse.success("Email check completed", java.util.Map.of("exists", exists)));
    }

    @GetMapping("/users")
    public ResponseEntity<ApiResponse<PageResponse<SuperAdminUserResponse>>> getUsers(
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<SuperAdminUserResponse> response = superAdminService.getUsers(query, pageable);
        return ResponseEntity.ok(ApiResponse.success("Users retrieved successfully", response));
    }

    @GetMapping("/users/suspended")
    public ResponseEntity<ApiResponse<PageResponse<SuperAdminUserResponse>>> getSuspendedUsers(
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "updatedAt"));
        PageResponse<SuperAdminUserResponse> response = superAdminService.getSuspendedUsers(query, pageable);
        return ResponseEntity.ok(ApiResponse.success("Suspended users retrieved successfully", response));
    }

    @GetMapping("/users/deleted")
    public ResponseEntity<ApiResponse<PageResponse<SuperAdminUserResponse>>> getDeletedUsers(
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "deletedAt"));
        PageResponse<SuperAdminUserResponse> response = superAdminService.getDeletedUsers(query, pageable);
        return ResponseEntity.ok(ApiResponse.success("Deleted users pool retrieved successfully", response));
    }

    @GetMapping("/users/{id}")
    public ResponseEntity<ApiResponse<SuperAdminUserResponse>> getUserById(@PathVariable Long id) {
        SuperAdminUserResponse response = superAdminService.getUserById(id);
        return ResponseEntity.ok(ApiResponse.success("User details retrieved successfully", response));
    }

    @GetMapping("/users/{id}/detail")
    public ResponseEntity<ApiResponse<UserDetailResponse>> getUserDetail(@PathVariable Long id) {
        UserDetailResponse response = superAdminService.getUserDetail(id);
        return ResponseEntity.ok(ApiResponse.success("User detail retrieved successfully", response));
    }

    @GetMapping("/users/{id}/applications")
    public ResponseEntity<ApiResponse<java.util.List<com.hyrrapp.modules.application.entity.JobApplication>>> getUserApplications(@PathVariable Long id) {
        java.util.List<com.hyrrapp.modules.application.entity.JobApplication> list = superAdminService.getUserApplications(id);
        return ResponseEntity.ok(ApiResponse.success("User applications retrieved successfully", list));
    }

    @GetMapping("/users/{id}/interviews")
    public ResponseEntity<ApiResponse<java.util.List<Object>>> getUserInterviews(@PathVariable Long id) {
        java.util.List<Object> list = superAdminService.getUserInterviews(id);
        return ResponseEntity.ok(ApiResponse.success("User interviews retrieved successfully", list));
    }

    @GetMapping("/users/{id}/saved-jobs")
    public ResponseEntity<ApiResponse<java.util.List<Object>>> getUserSavedJobs(@PathVariable Long id) {
        java.util.List<Object> list = superAdminService.getUserSavedJobs(id);
        return ResponseEntity.ok(ApiResponse.success("User saved jobs retrieved successfully", list));
    }

    @GetMapping("/users/{id}/education")
    public ResponseEntity<ApiResponse<java.util.List<Object>>> getUserEducation(@PathVariable Long id) {
        java.util.List<Object> list = superAdminService.getUserEducation(id);
        return ResponseEntity.ok(ApiResponse.success("User education retrieved successfully", list));
    }

    @GetMapping("/users/{id}/experience")
    public ResponseEntity<ApiResponse<java.util.List<Object>>> getUserExperience(@PathVariable Long id) {
        java.util.List<Object> list = superAdminService.getUserExperience(id);
        return ResponseEntity.ok(ApiResponse.success("User experience retrieved successfully", list));
    }

    @GetMapping("/users/{id}/documents")
    public ResponseEntity<ApiResponse<java.util.List<Object>>> getUserDocuments(@PathVariable Long id) {
        java.util.List<Object> list = superAdminService.getUserDocuments(id);
        return ResponseEntity.ok(ApiResponse.success("User documents retrieved successfully", list));
    }

    @GetMapping("/users/{id}/activity")
    public ResponseEntity<ApiResponse<java.util.List<AuditLogResponse>>> getUserActivityLogs(@PathVariable Long id) {
        java.util.List<AuditLogResponse> list = superAdminService.getUserActivityLogs(id);
        return ResponseEntity.ok(ApiResponse.success("User activity logs retrieved successfully", list));
    }

    @PatchMapping("/users/{id}/status")
    public ResponseEntity<ApiResponse<SuperAdminUserResponse>> updateUserStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateStatusRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        SuperAdminUserResponse response = superAdminService.updateUserStatus(id, request, currentSuperAdmin.getUsername());
        return ResponseEntity.ok(ApiResponse.success("User status updated successfully", response));
    }

    @PutMapping("/users/{id}")
    public ResponseEntity<ApiResponse<SuperAdminUserResponse>> updateUser(
            @PathVariable Long id,
            @Valid @RequestBody com.hyrrapp.modules.superadmin.dto.UpdateUserRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        SuperAdminUserResponse response = superAdminService.updateUser(id, request, currentSuperAdmin.getUsername());
        return ResponseEntity.ok(ApiResponse.success("User details updated successfully", response));
    }

    @PostMapping("/users")
    public ResponseEntity<ApiResponse<SuperAdminUserResponse>> createUser(
            @Valid @RequestBody com.hyrrapp.modules.superadmin.dto.CreateUserRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        SuperAdminUserResponse response = superAdminService.createUser(request, currentSuperAdmin.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("User account created successfully", response));
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteUser(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        superAdminService.deleteUser(id, currentSuperAdmin.getUsername());
        return ResponseEntity.ok(ApiResponse.success("User account moved to deleted pool successfully", null));
    }

    @PostMapping("/users/{id}/restore")
    public ResponseEntity<ApiResponse<SuperAdminUserResponse>> restoreUser(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        SuperAdminUserResponse response = superAdminService.restoreUser(id, currentSuperAdmin.getUsername());
        return ResponseEntity.ok(ApiResponse.success("User account restored successfully", response));
    }

    @DeleteMapping("/users/{id}/permanent")
    public ResponseEntity<ApiResponse<Void>> purgeUser(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        superAdminService.purgeUser(id, currentSuperAdmin.getUsername());
        return ResponseEntity.ok(ApiResponse.success("User account permanently deleted successfully", null));
    }

    @PostMapping("/reports/export")
    public ResponseEntity<byte[]> exportReport(
            @RequestBody com.hyrrapp.modules.superadmin.dto.ReportExportRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        byte[] fileData = superAdminService.generateReport(request, currentSuperAdmin.getUsername());

        String format = request.getFormat() != null ? request.getFormat().toUpperCase() : "CSV";
        String extension = format.equals("PDF") ? "pdf" : "csv";
        String mediaType = format.equals("PDF") ? "application/pdf" : "text/csv;charset=UTF-8";
        String fileName = "Hyrr_Platform_Report_" + java.time.LocalDate.now() + "." + extension;

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                .contentType(MediaType.parseMediaType(mediaType))
                .body(fileData);
    }

    @GetMapping("/reports")
    public ResponseEntity<ApiResponse<PageResponse<com.hyrrapp.modules.superadmin.dto.ReportItemDto>>> getRecentReports(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String format,
            @RequestParam(required = false) String status) {
        PageResponse<com.hyrrapp.modules.superadmin.dto.ReportItemDto> reports = superAdminService.getRecentReports(query, category, format, status, page, size);
        return ResponseEntity.ok(ApiResponse.success("Reports retrieved successfully", reports));
    }

    @PostMapping("/reports/generate")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.ReportItemDto>> createReport(
            @RequestBody com.hyrrapp.modules.superadmin.dto.ReportExportRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        String actorEmail = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "System Admin";
        com.hyrrapp.modules.superadmin.dto.ReportItemDto dto = superAdminService.createReport(request, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Report generated successfully", dto));
    }

    @GetMapping("/reports/{id}/download")
    public ResponseEntity<byte[]> downloadReportFile(
            @PathVariable Long id,
            @RequestParam(required = false, defaultValue = "CSV") String format) {
        byte[] fileData = superAdminService.downloadReportContent(id, format);
        String fmtUpper = format.toUpperCase();
        String extension = fmtUpper.contains("PDF") ? "pdf" : "csv";
        String mediaType = fmtUpper.contains("PDF") ? "application/pdf" : "text/csv;charset=UTF-8";
        String fileName = "Hyrr_Report_" + id + "_" + java.time.LocalDate.now() + "." + extension;

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                .contentType(MediaType.parseMediaType(mediaType))
                .body(fileData);
    }

    @PostMapping("/reports/{id}/regenerate")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.ReportItemDto>> regenerateReport(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        String actorEmail = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "System Admin";
        com.hyrrapp.modules.superadmin.dto.ReportItemDto dto = superAdminService.regenerateReport(id, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Report re-generated successfully", dto));
    }

    @DeleteMapping("/reports/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteReport(@PathVariable Long id) {
        superAdminService.deleteReport(id);
        return ResponseEntity.ok(ApiResponse.success("Report deleted successfully", null));
    }

    @GetMapping("/reports/{id}")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.ReportItemDto>> getReportDetail(@PathVariable Long id) {
        com.hyrrapp.modules.superadmin.dto.ReportItemDto dto = superAdminService.getReportDetail(id);
        return ResponseEntity.ok(ApiResponse.success("Report detail retrieved successfully", dto));
    }





    @GetMapping("/audit-logs")
    public ResponseEntity<ApiResponse<PageResponse<AuditLogResponse>>> getAuditLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String actor) {
        PageResponse<AuditLogResponse> response = auditLogService.getAuditLogs(page, size, query, action, type, actor);
        return ResponseEntity.ok(ApiResponse.success("Audit logs retrieved successfully", response));
    }

    @GetMapping("/audit-logs/stats")
    public ResponseEntity<ApiResponse<AuditLogStatsResponse>> getAuditLogStats() {
        AuditLogStatsResponse stats = auditLogService.getAuditLogStats();
        return ResponseEntity.ok(ApiResponse.success("Audit log stats retrieved successfully", stats));
    }

    @DeleteMapping("/audit-logs/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteAuditLog(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        auditLogService.deleteAuditLog(id);
        return ResponseEntity.ok(ApiResponse.success("Audit log deleted successfully", null));
    }

    @GetMapping("/diagnostics")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.SystemDiagnosticsResponse>> getSystemDiagnostics() {
        com.hyrrapp.modules.superadmin.dto.SystemDiagnosticsResponse response = diagnosticsService.getSystemDiagnostics();
        return ResponseEntity.ok(ApiResponse.success("System diagnostics retrieved successfully", response));
    }

    @GetMapping("/settings")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.PlatformSettingsResponse>> getPlatformSettings() {
        com.hyrrapp.modules.superadmin.dto.PlatformSettingsResponse response = settingsService.getPlatformSettings();
        return ResponseEntity.ok(ApiResponse.success("Platform settings retrieved successfully", response));
    }

    @PutMapping("/settings")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.PlatformSettingsResponse>> updatePlatformSettings(
            @RequestBody com.hyrrapp.modules.superadmin.dto.UpdatePlatformSettingsRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        com.hyrrapp.modules.superadmin.dto.PlatformSettingsResponse response = settingsService.updatePlatformSettings(request, currentSuperAdmin.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Platform settings updated successfully", response));
    }

    @GetMapping("/email-templates")
    public ResponseEntity<ApiResponse<java.util.List<com.hyrrapp.modules.superadmin.dto.EmailTemplateResponse>>> getEmailTemplates(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String category) {
        java.util.List<com.hyrrapp.modules.superadmin.dto.EmailTemplateResponse> templates = emailTemplateService.getEmailTemplates(search, category);
        return ResponseEntity.ok(ApiResponse.success("Email templates retrieved successfully", templates));
    }

    @GetMapping("/email-templates/{id}")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.EmailTemplateResponse>> getEmailTemplateById(@PathVariable Long id) {
        com.hyrrapp.modules.superadmin.dto.EmailTemplateResponse response = emailTemplateService.getEmailTemplateById(id);
        return ResponseEntity.ok(ApiResponse.success("Email template retrieved successfully", response));
    }

    @PostMapping("/email-templates")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.EmailTemplateResponse>> createEmailTemplate(
            @RequestBody com.hyrrapp.modules.superadmin.dto.CreateEmailTemplateRequest request) {
        com.hyrrapp.modules.superadmin.dto.EmailTemplateResponse response = emailTemplateService.createEmailTemplate(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Email template created successfully", response));
    }

    @PutMapping("/email-templates/{id}")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.EmailTemplateResponse>> updateEmailTemplate(
            @PathVariable Long id,
            @RequestBody com.hyrrapp.modules.superadmin.dto.UpdateEmailTemplateRequest request) {
        com.hyrrapp.modules.superadmin.dto.EmailTemplateResponse response = emailTemplateService.updateEmailTemplate(id, request);
        return ResponseEntity.ok(ApiResponse.success("Email template updated successfully", response));
    }

    @PatchMapping("/email-templates/{id}/toggle")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.EmailTemplateResponse>> toggleEmailTemplateStatus(@PathVariable Long id) {
        com.hyrrapp.modules.superadmin.dto.EmailTemplateResponse response = emailTemplateService.toggleEmailTemplateStatus(id);
        return ResponseEntity.ok(ApiResponse.success("Email template status updated successfully", response));
    }

    @DeleteMapping("/email-templates/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteEmailTemplate(@PathVariable Long id) {
        emailTemplateService.deleteEmailTemplate(id);
        return ResponseEntity.ok(ApiResponse.success("Email template deleted successfully", null));
    }

    @PostMapping("/email-templates/{id}/test-send")
    public ResponseEntity<ApiResponse<Void>> sendTestEmail(
            @PathVariable Long id,
            @RequestBody com.hyrrapp.modules.superadmin.dto.SendTestEmailRequest request) {
        emailTemplateService.sendTestEmail(id, request);
        return ResponseEntity.ok(ApiResponse.success("Test email request queued successfully", null));
    }

    // ─── SUPER ADMIN APPLICATIONS ENDPOINTS ───
    @GetMapping("/applications")
    public ResponseEntity<ApiResponse<PageResponse<com.hyrrapp.modules.application.dto.JobApplicationResponse>>> getSuperAdminApplications(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        PageResponse<com.hyrrapp.modules.application.dto.JobApplicationResponse> response = jobApplicationService.getAllApplicationsForAdmin(pageable);
        return ResponseEntity.ok(ApiResponse.success("Applications retrieved successfully", response));
    }

    @GetMapping("/applications/summary")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.application.dto.ApplicationAuditSummaryResponse>> getSuperAdminAppSummary() {
        com.hyrrapp.modules.application.dto.ApplicationAuditSummaryResponse response = jobApplicationService.getAuditSummary();
        return ResponseEntity.ok(ApiResponse.success("Applications summary retrieved successfully", response));
    }

    @GetMapping("/applications/analytics")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.application.dto.ApplicationsAuditAnalyticsResponse>> getSuperAdminAppAnalytics() {
        com.hyrrapp.modules.application.dto.ApplicationsAuditAnalyticsResponse response = jobApplicationService.getAuditAnalytics();
        return ResponseEntity.ok(ApiResponse.success("Applications analytics retrieved successfully", response));
    }

    @GetMapping("/applications/{id}")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse>> getSuperAdminAppDetails(@PathVariable Long id) {
        com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse response = jobApplicationService.getFullDetails(id);
        return ResponseEntity.ok(ApiResponse.success("Application details retrieved successfully", response));
    }

    @PutMapping("/applications/{id}/status")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse>> updateSuperAdminAppStatus(
            @PathVariable Long id,
            @RequestBody com.hyrrapp.modules.superadmin.dto.UpdateStatusRequest request,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        String actor = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "superadmin@hyrrapp.com";
        com.hyrrapp.modules.application.entity.ApplicationStatus statusEnum = null;
        try {
            statusEnum = com.hyrrapp.modules.application.entity.ApplicationStatus.valueOf(request.getResolvedStatus());
        } catch (Exception e) {
            statusEnum = com.hyrrapp.modules.application.entity.ApplicationStatus.SCREENING;
        }
        com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse response = jobApplicationService.updateStatusAdmin(id, statusEnum, actor);
        return ResponseEntity.ok(ApiResponse.success("Application status updated successfully", response));
    }

    @DeleteMapping("/applications/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteSuperAdminApp(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        String actor = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "superadmin@hyrrapp.com";
        jobApplicationService.deleteApplicationAdmin(id, actor);
        return ResponseEntity.ok(ApiResponse.success("Application deleted successfully", null));
    }

    // ─── SUPER ADMIN FEATURE FLAGS ENDPOINTS ───
    private static final java.util.List<java.util.Map<String, Object>> featureFlagsStore = new java.util.concurrent.CopyOnWriteArrayList<>();
    static {
        if (featureFlagsStore.isEmpty()) {
            featureFlagsStore.add(createFFMap(1L, "AI Resume Parser", "AI_RESUME_PARSER", "Enable AI-powered resume parsing, skills extraction, and candidate profile enrichment.", "Production", "All Tenants", 100, "Enabled", "22/09/2026, 10:45 PM", "System Admin", "System Admin", "12/08/2026, 09:30 AM", "All organizations and users", "None", "AI & Automation", "Release Flag"));
            featureFlagsStore.add(createFFMap(2L, "Google Meet Auto-Scheduling", "GOOGLE_MEET_INTEGRATION", "Automatic scheduling for interview calendar invites.", "Production", "All Tenants", 100, "Enabled", "21/09/2026, 03:20 PM", "System Admin", "System Admin", "15/08/2026, 11:00 AM", "Recruiters and Interviewers", "Google Workspace API", "Integrations", "Release Flag"));
            featureFlagsStore.add(createFFMap(3L, "Advanced Platform Analytics V2", "ADVANCED_ANALYTICS_V2", "Next-gen analytics and custom dashboard widgets.", "Staging", "Enterprise", 0, "Disabled", "21/09/2026, 11:12 AM", "System Admin", "System Admin", "20/08/2026, 02:15 PM", "Enterprise Admins", "Analytics Engine V2", "Analytics & Reporting", "Experiment Flag"));
            featureFlagsStore.add(createFFMap(4L, "Smart Job Matching", "SMART_JOB_MATCHING", "AI-based job matching algorithm for candidate recommendations.", "Production", "All Tenants", 75, "Enabled", "20/09/2026, 06:30 PM", "Product Team", "Product Team", "01/09/2026, 10:00 AM", "All Candidates", "Vector DB Index", "AI & Automation", "Release Flag"));
            featureFlagsStore.add(createFFMap(5L, "Resume Builder V2", "RESUME_BUILDER_V2", "Enhanced resume builder tool with template export.", "Production", "All Tenants", 50, "Enabled", "19/09/2026, 01:15 PM", "System Admin", "System Admin", "05/09/2026, 04:30 PM", "Candidate Users", "PDF Rendering Service", "Candidate Tools", "Release Flag"));
            featureFlagsStore.add(createFFMap(6L, "Interview Auto-Reminders", "INTERVIEW_REMINDERS", "Automated email & SMS reminders for interview schedules.", "Production", "All Tenants", 100, "Enabled", "18/09/2026, 04:22 PM", "System Admin", "System Admin", "10/09/2026, 08:45 AM", "All Participants", "Twilio SMS & SendGrid", "Communications", "Release Flag"));
            featureFlagsStore.add(createFFMap(7L, "Company Verification V2", "COMPANY_VERIFICATION_V2", "Enhanced company verification workflow with automated document OCR.", "Staging", "Selective", 25, "Scheduled", "18/09/2026, 02:18 PM", "Compliance", "Compliance", "12/09/2026, 01:20 PM", "New Employers", "OCR Service V1", "Security & Verification", "Release Flag"));
            featureFlagsStore.add(createFFMap(8L, "AI Job Recommendations", "AI_JOB_RECOMMENDATIONS", "Personalized job recommendations for active job seekers.", "Production", "All Tenants", 60, "Enabled", "17/09/2026, 11:05 AM", "Product Team", "Product Team", "14/09/2026, 03:10 PM", "Job Seekers", "Recommendation Model 3", "AI & Automation", "Release Flag"));
        }
    }

    private static java.util.Map<String, Object> createFFMap(Long id, String name, String key, String desc, String env, String scope, int rollout, String status, String updatedAt, String updatedBy, String owner, String created, String audience, String deps, String category, String type) {
        java.util.Map<String, Object> map = new java.util.HashMap<>();
        map.put("id", id);
        map.put("name", name);
        map.put("flagKey", key);
        map.put("desc", desc);
        map.put("env", env);
        map.put("scope", scope);
        map.put("rollout", rollout);
        map.put("status", status);
        map.put("updatedAt", updatedAt);
        map.put("updatedBy", updatedBy);
        map.put("owner", owner);
        map.put("created", created);
        map.put("targetAudience", audience);
        map.put("dependencies", deps);
        map.put("category", category);
        map.put("featureType", type);
        return map;
    }

    @GetMapping("/features")
    public ResponseEntity<ApiResponse<java.util.List<java.util.Map<String, Object>>>> getFeatureFlags() {
        return ResponseEntity.ok(ApiResponse.success("Feature flags retrieved successfully", featureFlagsStore));
    }

    @PostMapping("/features")
    public ResponseEntity<ApiResponse<java.util.Map<String, Object>>> createFeatureFlag(
            @RequestBody java.util.Map<String, Object> body,
            @AuthenticationPrincipal UserPrincipal currentSuperAdmin) {
        String actor = currentSuperAdmin != null ? currentSuperAdmin.getUsername() : "System Admin";
        long nextId = featureFlagsStore.size() + 1L;
        String nowStr = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy, hh:mm a"));
        
        java.util.Map<String, Object> newFlag = new java.util.HashMap<>(body);
        newFlag.put("id", nextId);
        newFlag.put("updatedAt", nowStr);
        newFlag.put("created", nowStr);
        newFlag.put("updatedBy", actor);
        if (!newFlag.containsKey("owner")) newFlag.put("owner", actor);
        if (!newFlag.containsKey("scope")) newFlag.put("scope", "All Tenants");
        if (!newFlag.containsKey("rollout")) newFlag.put("rollout", 100);
        if (!newFlag.containsKey("status")) newFlag.put("status", "Enabled");
        if (!newFlag.containsKey("env")) newFlag.put("env", "Production");
        if (!newFlag.containsKey("flagKey") && newFlag.containsKey("name")) {
            newFlag.put("flagKey", String.valueOf(newFlag.get("name")).toUpperCase().replaceAll("[^A-Z0-9]+", "_"));
        }

        featureFlagsStore.add(0, newFlag);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Feature flag created successfully", newFlag));
    }

    @PutMapping("/features/{id}/toggle")
    public ResponseEntity<ApiResponse<java.util.Map<String, Object>>> toggleFeatureFlag(
            @PathVariable Long id,
            @RequestBody java.util.Map<String, Object> body) {
        String newStatus = (String) body.getOrDefault("status", "Enabled");
        for (java.util.Map<String, Object> flag : featureFlagsStore) {
            if (Long.valueOf(String.valueOf(flag.get("id"))).equals(id)) {
                flag.put("status", newStatus);
                flag.put("updatedAt", java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy, hh:mm a")));
                return ResponseEntity.ok(ApiResponse.success("Feature flag status updated", flag));
            }
        }
        return ResponseEntity.ok(ApiResponse.success("Feature flag status updated", body));
    }
}
