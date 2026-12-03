package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.dto.CreateCompanyRequest;
import com.hyrrapp.modules.superadmin.dto.SuperAdminCompanyResponse;
import com.hyrrapp.modules.superadmin.service.SuperAdminCompanyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping({"/api/admin/companies", "/api/app/admin/companies"})
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN', 'COMPLIANCE_ADMIN')")
@RequiredArgsConstructor
public class AdminCompanyController {

    private final SuperAdminCompanyService superAdminCompanyService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<SuperAdminCompanyResponse>>> getCompanies(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String verification,
            @RequestParam(required = false) String industry,
            @RequestParam(required = false) String location,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<SuperAdminCompanyResponse> response =
                superAdminCompanyService.getCompanies(search, status, verification, industry, location, pageable);
        return ResponseEntity.ok(ApiResponse.success("Companies retrieved successfully", response));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<SuperAdminCompanyResponse>> createCompany(
            @Valid @RequestBody CreateCompanyRequest request,
            @AuthenticationPrincipal UserPrincipal currentAdmin) {
        String actor = currentAdmin != null ? currentAdmin.getUsername() : "admin@hyrrapp.com";
        SuperAdminCompanyResponse response = superAdminCompanyService.createCompany(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Company created successfully", response));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<SuperAdminCompanyResponse>> createCompanyWithFiles(
            @ModelAttribute CreateCompanyRequest request,
            @RequestParam(value = "files", required = false) MultipartFile[] files,
            @RequestParam(value = "docTypes", required = false) String[] docTypes,
            @AuthenticationPrincipal UserPrincipal currentAdmin) {
        String actor = currentAdmin != null ? currentAdmin.getUsername() : "admin@hyrrapp.com";
        SuperAdminCompanyResponse response = superAdminCompanyService.createCompany(request, files, docTypes, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Company created successfully", response));
    }

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.superadmin.dto.CompanyStatsResponse>> getCompanyStats() {
        com.hyrrapp.modules.superadmin.dto.CompanyStatsResponse stats = superAdminCompanyService.getCompanyStats();
        return ResponseEntity.ok(ApiResponse.success("Company stats retrieved successfully", stats));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<SuperAdminCompanyResponse>> getCompanyById(@PathVariable Long id) {
        SuperAdminCompanyResponse response = superAdminCompanyService.getCompanyById(id);
        return ResponseEntity.ok(ApiResponse.success("Company details retrieved successfully", response));
    }

    @GetMapping("/{id}/team")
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

    @GetMapping("/{id}/jobs")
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

    @GetMapping("/{id}/activity")
    public ResponseEntity<ApiResponse<java.util.List<com.hyrrapp.modules.superadmin.dto.CompanyActivityResponse>>> getCompanyActivity(
            @PathVariable Long id) {
        java.util.List<com.hyrrapp.modules.superadmin.dto.CompanyActivityResponse> response =
                superAdminCompanyService.getCompanyActivity(id);
        return ResponseEntity.ok(ApiResponse.success("Company activity logs retrieved successfully", response));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteCompany(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentAdmin) {
        String actor = currentAdmin != null ? currentAdmin.getUsername() : "admin@hyrrapp.com";
        superAdminCompanyService.deleteCompany(id, actor);
        return ResponseEntity.ok(ApiResponse.success("Company moved to deleted pool successfully", null));
    }

    @PostMapping("/{id}/restore")
    public ResponseEntity<ApiResponse<SuperAdminCompanyResponse>> restoreCompany(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentAdmin) {
        String actor = currentAdmin != null ? currentAdmin.getUsername() : "admin@hyrrapp.com";
        SuperAdminCompanyResponse response = superAdminCompanyService.restoreCompany(id, actor);
        return ResponseEntity.ok(ApiResponse.success("Company restored successfully from deleted pool", response));
    }

    @DeleteMapping("/{id}/purge")
    public ResponseEntity<ApiResponse<Void>> purgeCompany(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal currentAdmin) {
        String actor = currentAdmin != null ? currentAdmin.getUsername() : "admin@hyrrapp.com";
        superAdminCompanyService.purgeCompany(id, actor);
        return ResponseEntity.ok(ApiResponse.success("Company permanently purged", null));
    }
}
