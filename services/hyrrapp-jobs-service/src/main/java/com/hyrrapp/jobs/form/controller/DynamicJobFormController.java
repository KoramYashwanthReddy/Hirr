package com.hyrrapp.jobs.form.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.jobs.exception.TenantAccessDeniedException;
import com.hyrrapp.jobs.form.dto.*;
import com.hyrrapp.jobs.form.service.DynamicJobFormService;
import com.hyrrapp.jobs.security.JobsPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Recruiter & Company Owner Controller for the Dynamic Job Form Engine.
 * Allows configuring application questions, reusable templates, and versioned schemas.
 */
@Slf4j
@RestController
@RequestMapping({"/api/company/{companyId}/forms", "/api/v1/company/{companyId}/forms"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
public class DynamicJobFormController {

    private final DynamicJobFormService dynamicJobFormService;

    private void authorizeCompany(Long companyId, JobsPrincipal principal) {
        if (principal == null) {
            return; // Internal / mock calls or unauthenticated test harnesses
        }
        String role = principal.getRole();
        if ("SUPER_ADMIN".equalsIgnoreCase(role) || "ADMIN".equalsIgnoreCase(role)) {
            return;
        }
        if (principal.getCompanyId() != null && !principal.getCompanyId().equals(companyId)) {
            throw new TenantAccessDeniedException(String.format(
                    "Tenant isolation breach: Authenticated company %d cannot access company %d forms",
                    principal.getCompanyId(), companyId
            ));
        }
    }

    @PostMapping
    public ResponseEntity<ApiResponse<JobFormDto>> createForm(
            @PathVariable Long companyId,
            @RequestParam(required = false) Long jobId,
            @RequestBody JobFormDto dto,
            @AuthenticationPrincipal JobsPrincipal principal) {
        authorizeCompany(companyId, principal);
        String username = principal != null ? principal.getUsername() : "RECRUITER";
        JobFormDto created = dynamicJobFormService.createForm(companyId, jobId, dto, username);
        return ResponseEntity.ok(ApiResponse.success("Application form created successfully", created));
    }

    @GetMapping("/{formId}")
    public ResponseEntity<ApiResponse<JobFormDto>> getForm(
            @PathVariable Long companyId,
            @PathVariable Long formId,
            @AuthenticationPrincipal JobsPrincipal principal) {
        authorizeCompany(companyId, principal);
        JobFormDto form = dynamicJobFormService.getForm(companyId, formId);
        return ResponseEntity.ok(ApiResponse.success("Application form retrieved successfully", form));
    }

    @PutMapping("/{formId}")
    public ResponseEntity<ApiResponse<JobFormDto>> updateDraftForm(
            @PathVariable Long companyId,
            @PathVariable Long formId,
            @RequestBody List<JobFormFieldDto> fields,
            @AuthenticationPrincipal JobsPrincipal principal) {
        authorizeCompany(companyId, principal);
        String username = principal != null ? principal.getUsername() : "RECRUITER";
        JobFormDto updated = dynamicJobFormService.updateDraftForm(companyId, formId, fields, username);
        return ResponseEntity.ok(ApiResponse.success("Draft form schema updated successfully", updated));
    }

    @PostMapping("/{formId}/publish")
    public ResponseEntity<ApiResponse<JobFormVersionDto>> publishForm(
            @PathVariable Long companyId,
            @PathVariable Long formId,
            @AuthenticationPrincipal JobsPrincipal principal) {
        authorizeCompany(companyId, principal);
        String username = principal != null ? principal.getUsername() : "RECRUITER";
        JobFormVersionDto published = dynamicJobFormService.publishForm(companyId, formId, username);
        return ResponseEntity.ok(ApiResponse.success("Application form version published successfully", published));
    }

    @GetMapping("/{formId}/versions")
    public ResponseEntity<ApiResponse<List<JobFormVersionDto>>> getFormVersions(
            @PathVariable Long companyId,
            @PathVariable Long formId,
            @AuthenticationPrincipal JobsPrincipal principal) {
        authorizeCompany(companyId, principal);
        List<JobFormVersionDto> versions = dynamicJobFormService.getFormVersions(companyId, formId);
        return ResponseEntity.ok(ApiResponse.success("Form versions retrieved successfully", versions));
    }

    @GetMapping("/{formId}/versions/{versionNumber}")
    public ResponseEntity<ApiResponse<JobFormVersionDto>> getFormVersion(
            @PathVariable Long companyId,
            @PathVariable Long formId,
            @PathVariable Integer versionNumber,
            @AuthenticationPrincipal JobsPrincipal principal) {
        authorizeCompany(companyId, principal);
        JobFormVersionDto version = dynamicJobFormService.getFormVersion(companyId, formId, versionNumber);
        return ResponseEntity.ok(ApiResponse.success("Form version " + versionNumber + " retrieved successfully", version));
    }

    @GetMapping("/templates")
    public ResponseEntity<ApiResponse<List<JobFormDto>>> getTemplates(
            @PathVariable Long companyId,
            @AuthenticationPrincipal JobsPrincipal principal) {
        authorizeCompany(companyId, principal);
        List<JobFormDto> templates = dynamicJobFormService.getAvailableTemplates(companyId);
        return ResponseEntity.ok(ApiResponse.success("Available application form templates retrieved", templates));
    }

    @PostMapping("/from-template")
    public ResponseEntity<ApiResponse<JobFormDto>> createFromTemplate(
            @PathVariable Long companyId,
            @RequestParam(required = false) Long jobId,
            @RequestParam Long templateId,
            @RequestParam(required = false) String formName,
            @AuthenticationPrincipal JobsPrincipal principal) {
        authorizeCompany(companyId, principal);
        String username = principal != null ? principal.getUsername() : "RECRUITER";
        JobFormDto created = dynamicJobFormService.createFormFromTemplate(companyId, jobId, templateId, formName, username);
        return ResponseEntity.ok(ApiResponse.success("Application form created from template", created));
    }
}
