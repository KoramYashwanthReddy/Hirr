package com.hyrrapp.modules.application.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.application.dto.ApplicationPipelineResponse;
import com.hyrrapp.modules.application.dto.ApplicationPipelineSummaryResponse;
import com.hyrrapp.modules.application.dto.ApplicationStatusHistoryResponse;
import com.hyrrapp.modules.application.dto.ApplicationStatusUpdateRequest;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.service.ApplicationPipelineService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import com.hyrrapp.modules.billing.enforcement.annotation.RequireRecruitmentEntitlement;

@RestController
@RequestMapping("/api/applications")
@RequiredArgsConstructor
public class ApplicationPipelineController {

    private final ApplicationPipelineService pipelineService;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.application.service.RecruitmentPipelineService> recruitmentPipelineServiceProvider;

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<JobApplicationResponse>> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody ApplicationStatusUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        JobApplicationResponse response = pipelineService.updateStatus(id, request.getStatus(), userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Application status updated successfully", response));
    }

    @PatchMapping({"/{id}/stage", "/{id}/phase"})
    @RequireRecruitmentEntitlement("APPLICATION_PIPELINE")
    public ResponseEntity<ApiResponse<JobApplicationResponse>> updateStage(
            @PathVariable Long id,
            @Valid @RequestBody com.hyrrapp.modules.application.dto.PipelineStageMoveRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        com.hyrrapp.modules.application.service.RecruitmentPipelineService recruitmentPipelineService =
                recruitmentPipelineServiceProvider.getIfAvailable();
        if (recruitmentPipelineService == null) {
            throw new IllegalStateException("RecruitmentPipelineService is not available");
        }
        JobApplicationResponse response = recruitmentPipelineService.moveApplicationStage(id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Application stage updated successfully", response));
    }

    @PostMapping({"/{id}/assign", "/{id}/recruiter"})
    @RequireRecruitmentEntitlement("APPLICATION_PIPELINE")
    public ResponseEntity<ApiResponse<JobApplicationResponse>> assignRecruiter(
            @PathVariable Long id,
            @Valid @RequestBody com.hyrrapp.modules.application.dto.RecruiterAssignmentRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        com.hyrrapp.modules.application.service.RecruitmentPipelineService recruitmentPipelineService =
                recruitmentPipelineServiceProvider.getIfAvailable();
        if (recruitmentPipelineService == null) {
            throw new IllegalStateException("RecruitmentPipelineService is not available");
        }
        JobApplicationResponse response = recruitmentPipelineService.assignRecruiter(id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Recruiter assigned successfully", response));
    }

    @PostMapping("/{id}/reopen")
    public ResponseEntity<ApiResponse<JobApplicationResponse>> reopenApplication(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        JobApplicationResponse response = pipelineService.reopenApplication(id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Application reopened successfully", response));
    }

    @GetMapping({"/{id}/status-history", "/{id}/stage-history", "/{id}/history"})
    public ResponseEntity<ApiResponse<List<ApplicationStatusHistoryResponse>>> getStatusHistory(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        try {
            List<ApplicationStatusHistoryResponse> history = pipelineService.getStatusHistory(id, userPrincipal.getUsername());
            return ResponseEntity.ok(ApiResponse.success("Application status history retrieved successfully", history));
        } catch (org.springframework.security.access.AccessDeniedException ex) {
            throw new com.hyrrapp.common.exception.ResourceNotFoundException("JobApplication", "id", id);
        }
    }

    @GetMapping("/pipeline")
    public ResponseEntity<ApiResponse<ApplicationPipelineResponse>> getPipeline(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        ApplicationPipelineResponse pipeline = pipelineService.getPipeline(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Application pipeline retrieved successfully", pipeline));
    }

    @GetMapping("/pipeline/summary")
    public ResponseEntity<ApiResponse<ApplicationPipelineSummaryResponse>> getPipelineSummary(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        ApplicationPipelineSummaryResponse summary = pipelineService.getPipelineSummary(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Application pipeline summary retrieved successfully", summary));
    }
}
