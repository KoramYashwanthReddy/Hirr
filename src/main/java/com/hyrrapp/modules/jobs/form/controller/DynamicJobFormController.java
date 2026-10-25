package com.hyrrapp.modules.jobs.form.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.form.dto.*;
import com.hyrrapp.modules.jobs.form.service.DynamicJobFormService;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.common.exception.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Recruiter & Company Owner Controller for the Dynamic Job Form Engine.
 * Allows configuring application questions, reusable templates, and versioned schemas.
 */
@RestController
@RequestMapping("/api/company/{companyId}/forms")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
public class DynamicJobFormController {

    private final DynamicJobFormService dynamicJobFormService;
    private final CompanyAccessPolicyService companyAccessPolicyService;

    private void authorizeCompany(Long companyId, UserPrincipal userPrincipal, String capability) {
        if (userPrincipal == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, userPrincipal.getUsername(), capability);
    }

    @PostMapping
    public ResponseEntity<ApiResponse<JobFormDto>> createForm(
            @PathVariable Long companyId,
            @RequestParam(required = false) Long jobId,
            @RequestBody JobFormDto dto,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        authorizeCompany(companyId, userPrincipal, "MANAGE_JOB_FORMS");
        String username = userPrincipal.getUsername();
        JobFormDto created = dynamicJobFormService.createForm(companyId, jobId, dto, username);
        return ResponseEntity.ok(ApiResponse.success("Application form created successfully", created));
    }

    @GetMapping("/{formId}")
    public ResponseEntity<ApiResponse<JobFormDto>> getForm(
            @PathVariable Long companyId,
            @PathVariable Long formId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        authorizeCompany(companyId, userPrincipal, "VIEW_JOB_FORMS");
        JobFormDto form = dynamicJobFormService.getForm(companyId, formId);
        return ResponseEntity.ok(ApiResponse.success("Application form retrieved successfully", form));
    }

    @PutMapping("/{formId}")
    public ResponseEntity<ApiResponse<JobFormDto>> updateDraftForm(
            @PathVariable Long companyId,
            @PathVariable Long formId,
            @RequestBody List<JobFormFieldDto> fields,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        authorizeCompany(companyId, userPrincipal, "MANAGE_JOB_FORMS");
        String username = userPrincipal.getUsername();
        JobFormDto updated = dynamicJobFormService.updateDraftForm(companyId, formId, fields, username);
        return ResponseEntity.ok(ApiResponse.success("Draft form schema updated successfully", updated));
    }

    @PostMapping("/{formId}/publish")
    public ResponseEntity<ApiResponse<JobFormVersionDto>> publishForm(
            @PathVariable Long companyId,
            @PathVariable Long formId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        authorizeCompany(companyId, userPrincipal, "MANAGE_JOB_FORMS");
        String username = userPrincipal.getUsername();
        JobFormVersionDto published = dynamicJobFormService.publishForm(companyId, formId, username);
        return ResponseEntity.ok(ApiResponse.success("Application form version published successfully", published));
    }

    @GetMapping("/{formId}/versions")
    public ResponseEntity<ApiResponse<List<JobFormVersionDto>>> getFormVersions(
            @PathVariable Long companyId,
            @PathVariable Long formId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        authorizeCompany(companyId, userPrincipal, "VIEW_JOB_FORMS");
        List<JobFormVersionDto> versions = dynamicJobFormService.getFormVersions(companyId, formId);
        return ResponseEntity.ok(ApiResponse.success("Form versions retrieved successfully", versions));
    }

    @GetMapping("/{formId}/versions/{versionNumber}")
    public ResponseEntity<ApiResponse<JobFormVersionDto>> getFormVersion(
            @PathVariable Long companyId,
            @PathVariable Long formId,
            @PathVariable Integer versionNumber,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        authorizeCompany(companyId, userPrincipal, "VIEW_JOB_FORMS");
        JobFormVersionDto version = dynamicJobFormService.getFormVersion(companyId, formId, versionNumber);
        return ResponseEntity.ok(ApiResponse.success("Form version " + versionNumber + " retrieved successfully", version));
    }

    @GetMapping("/templates")
    public ResponseEntity<ApiResponse<List<JobFormDto>>> getTemplates(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        authorizeCompany(companyId, userPrincipal, "VIEW_JOB_FORMS");
        List<JobFormDto> templates = dynamicJobFormService.getAvailableTemplates(companyId);
        return ResponseEntity.ok(ApiResponse.success("Available application form templates retrieved", templates));
    }

    @PostMapping("/from-template")
    public ResponseEntity<ApiResponse<JobFormDto>> createFromTemplate(
            @PathVariable Long companyId,
            @RequestParam(required = false) Long jobId,
            @RequestParam Long templateId,
            @RequestParam(required = false) String formName,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        authorizeCompany(companyId, userPrincipal, "MANAGE_JOB_FORMS");
        String username = userPrincipal.getUsername();
        JobFormDto created = dynamicJobFormService.createFormFromTemplate(companyId, jobId, templateId, formName, username);
        return ResponseEntity.ok(ApiResponse.success("Application form created from template", created));
    }
}
