package com.hyrrapp.modules.application.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.application.dto.ApplicationStatusHistoryResponse;
import com.hyrrapp.modules.application.dto.ApplicationStatusTransitionRequest;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.service.ApplicationPipelineService;
import com.hyrrapp.modules.application.service.JobApplicationService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Controller exposing recruiter and hiring-team endpoints for Job Application Lifecycle management.
 * Enforces company tenant isolation and recruitment capability authorization.
 */
@RestController
@RequestMapping({"/api/recruiter/applications", "/api/v1/recruiter/applications"})
@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class RecruiterJobApplicationController {

    private final JobApplicationService jobApplicationService;
    private final ApplicationPipelineService applicationPipelineService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<JobApplicationResponse>>> getApplications(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) ApplicationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Sort sortObj = parseSort(sort);
        Pageable pageable = PageRequest.of(page, size, sortObj);

        PageResponse<JobApplicationResponse> response = jobApplicationService.getApplicationsForRecruiter(
                companyId, jobId, status, pageable, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Recruiter applications retrieved successfully", response));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<JobApplicationResponse>> getApplicationById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        JobApplicationResponse response = jobApplicationService.getRecruiterApplicationById(id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Application details retrieved successfully", response));
    }

    @RequestMapping(value = "/{id}/status", method = {RequestMethod.PATCH, RequestMethod.PUT})
    public ResponseEntity<ApiResponse<JobApplicationResponse>> updateStatus(
            @PathVariable Long id,
            @RequestBody(required = false) ApplicationStatusTransitionRequest request,
            @RequestParam(required = false) ApplicationStatus status,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        ApplicationStatusTransitionRequest effectiveRequest = request;
        if (effectiveRequest == null || effectiveRequest.getStatus() == null) {
            if (status != null) {
                effectiveRequest = ApplicationStatusTransitionRequest.builder()
                        .status(status)
                        .reason("Status updated via recruiter controls")
                        .build();
            } else {
                throw new com.hyrrapp.common.exception.BadRequestException("Target status is required");
            }
        }
        JobApplicationResponse response = jobApplicationService.updateStatusByRecruiter(id, effectiveRequest, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Application status updated successfully", response));
    }

    /**
     * Compatibility endpoint for recruiter applications board (accepts { "stage": "Screening" }).
     */
    @PatchMapping("/{id}/stage")
    public ResponseEntity<ApiResponse<JobApplicationResponse>> updateStage(
            @PathVariable Long id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String rawStage = body.getOrDefault("stage", body.get("status"));
        if (rawStage == null || rawStage.isBlank()) {
            throw new com.hyrrapp.common.exception.BadRequestException("Stage or status value is required");
        }

        com.hyrrapp.modules.application.entity.ApplicationStatusConverter converter =
                new com.hyrrapp.modules.application.entity.ApplicationStatusConverter();
        ApplicationStatus status = converter.convertToEntityAttribute(rawStage);

        ApplicationStatusTransitionRequest request = ApplicationStatusTransitionRequest.builder()
                .status(status)
                .reason(body.get("reason"))
                .notes(body.get("notes"))
                .build();

        JobApplicationResponse response = jobApplicationService.updateStatusByRecruiter(id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Application stage updated successfully", response));
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<ApiResponse<List<ApplicationStatusHistoryResponse>>> getStatusHistory(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<ApplicationStatusHistoryResponse> history = applicationPipelineService.getStatusHistory(id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Application status history retrieved successfully", history));
    }

    private Sort parseSort(String sortParam) {
        if (sortParam == null || sortParam.isBlank()) {
            return Sort.by(Sort.Direction.DESC, "createdAt");
        }
        String[] parts = sortParam.split(",");
        String property = parts[0].trim();
        if (!property.equals("createdAt") && !property.equals("appliedDate") && !property.equals("status") && !property.equals("jobTitle")) {
            property = "createdAt";
        }
        Sort.Direction direction = (parts.length > 1 && parts[1].trim().equalsIgnoreCase("asc"))
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;
        return Sort.by(direction, property);
    }
}
