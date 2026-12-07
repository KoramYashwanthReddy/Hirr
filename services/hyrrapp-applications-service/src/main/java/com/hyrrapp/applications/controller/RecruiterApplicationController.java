package com.hyrrapp.applications.controller;

import com.hyrrapp.applications.dto.ApplicationStatusHistoryDto;
import com.hyrrapp.applications.dto.ApplicationStatusTransitionRequest;
import com.hyrrapp.applications.dto.JobApplicationResponse;
import com.hyrrapp.applications.model.ApplicationStatus;
import com.hyrrapp.applications.service.JobApplicationLifecycleService;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequiredArgsConstructor
public class RecruiterApplicationController {

    private final JobApplicationLifecycleService applicationService;

    @GetMapping({"/api/recruiter/applications", "/api/v1/recruiter/applications"})
    public ResponseEntity<ApiResponse<PageResponse<JobApplicationResponse>>> getApplications(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) ApplicationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
            @RequestHeader(value = "X-User-Role", required = false) String headerUserRole,
            Authentication authentication) {

        Long effectiveCompanyId = authenticatedCompanyId(authentication);
        Long recruiterId = authenticatedUserId(authentication);
        String role = authenticatedRole(authentication);
        Pageable pageable = parsePageable(page, size, sort);

        PageResponse<JobApplicationResponse> response = applicationService.getApplicationsForRecruiter(
                effectiveCompanyId, jobId, status, pageable, recruiterId, role);

        return ResponseEntity.ok(ApiResponse.success("Applications retrieved successfully", response));
    }

    @GetMapping({"/api/recruiter/applications/{id}", "/api/v1/recruiter/applications/{id}"})
    public ResponseEntity<ApiResponse<JobApplicationResponse>> getApplicationById(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
            @RequestHeader(value = "X-User-Role", required = false) String headerUserRole,
            Authentication authentication) {

        Long effectiveCompanyId = authenticatedCompanyId(authentication);
        Long recruiterId = authenticatedUserId(authentication);
        String role = authenticatedRole(authentication);

        JobApplicationResponse response = applicationService.getRecruiterApplicationById(
                id, effectiveCompanyId, recruiterId, role);

        return ResponseEntity.ok(ApiResponse.success("Application details retrieved successfully", response));
    }

    @PatchMapping({"/api/recruiter/applications/{id}/status", "/api/v1/recruiter/applications/{id}/status"})
    public ResponseEntity<ApiResponse<JobApplicationResponse>> updateStatusPatch(
            @PathVariable Long id,
            @Valid @RequestBody ApplicationStatusTransitionRequest request,
            @RequestParam(required = false) Long companyId,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
            @RequestHeader(value = "X-User-Email", required = false) String headerUserEmail,
            @RequestHeader(value = "X-User-Role", required = false) String headerUserRole,
            Authentication authentication) {

        return doUpdateStatus(id, request, companyId, headerCompanyId, headerUserId, headerUserEmail, headerUserRole, authentication);
    }

    @PutMapping({"/api/recruiter/applications/{id}/status", "/api/v1/recruiter/applications/{id}/status"})
    public ResponseEntity<ApiResponse<JobApplicationResponse>> updateStatusPut(
            @PathVariable Long id,
            @RequestBody(required = false) ApplicationStatusTransitionRequest bodyRequest,
            @RequestParam(required = false) ApplicationStatus status,
            @RequestParam(required = false) Long companyId,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
            @RequestHeader(value = "X-User-Email", required = false) String headerUserEmail,
            @RequestHeader(value = "X-User-Role", required = false) String headerUserRole,
            Authentication authentication) {

        ApplicationStatusTransitionRequest effectiveRequest = bodyRequest;
        if (effectiveRequest == null || effectiveRequest.getStatus() == null) {
            if (status != null) {
                effectiveRequest = ApplicationStatusTransitionRequest.builder()
                        .status(status)
                        .reason("Status updated via recruiter controls")
                        .build();
            }
        }

        return doUpdateStatus(id, effectiveRequest, companyId, headerCompanyId, headerUserId, headerUserEmail, headerUserRole, authentication);
    }

    private ResponseEntity<ApiResponse<JobApplicationResponse>> doUpdateStatus(
            Long id,
            ApplicationStatusTransitionRequest request,
            Long companyId,
            Long headerCompanyId,
            Long headerUserId,
            String headerUserEmail,
            String headerUserRole,
            Authentication authentication) {

        Long effectiveCompanyId = authenticatedCompanyId(authentication);
        Long recruiterId = authenticatedUserId(authentication);
        String recruiterEmail = authenticatedEmail(authentication);
        String role = authenticatedRole(authentication);

        JobApplicationResponse response = applicationService.updateStatusByRecruiter(
                id, request, recruiterId, recruiterEmail, effectiveCompanyId, role);

        return ResponseEntity.ok(ApiResponse.success("Application status updated successfully", response));
    }

    @GetMapping({"/api/recruiter/applications/{id}/history", "/api/v1/recruiter/applications/{id}/history"})
    public ResponseEntity<ApiResponse<List<ApplicationStatusHistoryDto>>> getApplicationHistory(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @RequestHeader(value = "X-User-Id", required = false) Long headerUserId,
            @RequestHeader(value = "X-User-Role", required = false) String headerUserRole,
            Authentication authentication) {

        Long effectiveCompanyId = authenticatedCompanyId(authentication);
        Long actorId = authenticatedUserId(authentication);
        String role = authenticatedRole(authentication);

        List<ApplicationStatusHistoryDto> history = applicationService.getApplicationHistory(
                id, effectiveCompanyId, actorId, role);

        return ResponseEntity.ok(ApiResponse.success("Application history retrieved successfully", history));
    }

    private Pageable parsePageable(int page, int size, String sort) {
        int boundedSize = Math.max(1, Math.min(size, 100));
        Sort sortObj = Sort.by(Sort.Direction.DESC, "createdAt");
        if (sort != null && sort.contains(",")) {
            String[] parts = sort.split(",");
            Sort.Direction dir = parts[1].trim().equalsIgnoreCase("asc") ? Sort.Direction.ASC : Sort.Direction.DESC;
            sortObj = Sort.by(dir, parts[0].trim());
        }
        return PageRequest.of(page, boundedSize, sortObj);
    }

    private Long authenticatedUserId(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof Number id) return id.longValue();
        throw new org.springframework.security.access.AccessDeniedException("Authenticated recruiter identity is required");
    }
    private io.jsonwebtoken.Claims claims(Authentication authentication) {
        if (authentication != null && authentication.getDetails() instanceof io.jsonwebtoken.Claims claims) return claims;
        throw new org.springframework.security.access.AccessDeniedException("Authenticated recruiter claims are required");
    }
    private Long authenticatedCompanyId(Authentication authentication) {
        Object companyId = claims(authentication).get("companyId");
        if (companyId instanceof Number id && id.longValue() > 0) return id.longValue();
        throw new org.springframework.security.access.AccessDeniedException("An authorized company context is required");
    }
    private String authenticatedRole(Authentication authentication) { return claims(authentication).get("role", String.class); }
    private String authenticatedEmail(Authentication authentication) { return claims(authentication).getSubject(); }
}
