package com.hyrrapp.modules.recommendation.experiment.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.experiment.dto.*;
import com.hyrrapp.modules.recommendation.experiment.entity.ExperimentAuditLog;
import com.hyrrapp.modules.recommendation.experiment.model.ExperimentStatus;
import com.hyrrapp.modules.recommendation.experiment.model.ExperimentalUnitType;
import com.hyrrapp.modules.recommendation.experiment.service.RecommendationExperimentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for Module 25: Recommendation Experiments, A/B Testing & Ranking Optimization.
 */
@RestController
@RequestMapping("/api/v1/recommendations/experiments")
@RequiredArgsConstructor
@Slf4j
public class RecommendationExperimentController {

    private final RecommendationExperimentService experimentService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ExperimentDto>> createExperiment(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ExperimentCreateRequest request
    ) {
        ExperimentDto result = experimentService.createExperiment(principal, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Experiment created successfully in DRAFT status", result));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<ExperimentDto>>> listExperiments(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) ExperimentStatus status,
            @RequestParam(required = false) RecommendationCategory category,
            @RequestParam(required = false) Long companyId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageResponse<ExperimentDto> result = experimentService.listExperiments(principal, status, category, companyId, page, size);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ExperimentDto>> getExperiment(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        ExperimentDto result = experimentService.getExperiment(principal, id);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/by-key/{experimentKey}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ExperimentDto>> getExperimentByKey(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String experimentKey
    ) {
        ExperimentDto result = experimentService.getExperimentByKey(principal, experimentKey);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ExperimentDto>> updateExperiment(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody ExperimentUpdateRequest request
    ) {
        ExperimentDto result = experimentService.updateExperiment(principal, id, request);
        return ResponseEntity.ok(ApiResponse.success("Experiment updated successfully", result));
    }

    @PostMapping("/{id}/transition")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ExperimentDto>> transitionLifecycle(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody ExperimentTransitionRequest request
    ) {
        ExperimentDto result = experimentService.transitionLifecycle(principal, id, request);
        return ResponseEntity.ok(ApiResponse.success("Experiment lifecycle transitioned successfully", result));
    }

    @PostMapping("/{id}/rollback")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ExperimentDto>> rollbackExperiment(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody ExperimentRollbackRequest request
    ) {
        ExperimentDto result = experimentService.rollbackExperiment(principal, id, request);
        return ResponseEntity.ok(ApiResponse.success("Emergency rollback executed successfully", result));
    }

    @GetMapping("/{id}/assignment")
    public ResponseEntity<ApiResponse<ExperimentAssignmentDto>> resolveAssignment(
            @PathVariable Long id,
            @RequestParam(defaultValue = "USER") ExperimentalUnitType unitType,
            @RequestParam String unitId
    ) {
        ExperimentAssignmentDto result = experimentService.resolveAssignment(id, unitType, unitId);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/exposures")
    public ResponseEntity<ApiResponse<String>> recordExposure(
            @Valid @RequestBody ExperimentExposureRequest request
    ) {
        experimentService.recordExposure(request);
        return ResponseEntity.ok(ApiResponse.success("Exposure event recorded successfully"));
    }

    @PostMapping("/exposures/batch")
    public ResponseEntity<ApiResponse<String>> recordBatchExposures(
            @Valid @RequestBody List<ExperimentExposureRequest> requests
    ) {
        experimentService.recordBatchExposures(requests);
        return ResponseEntity.ok(ApiResponse.success("Batch exposure events recorded successfully"));
    }

    @GetMapping("/{id}/evaluation")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ExperimentEvaluationDto>> evaluateExperiment(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        ExperimentEvaluationDto result = experimentService.evaluateExperiment(principal, id);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/{id}/audit-logs")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<List<ExperimentAuditLog>>> getAuditLogs(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        List<ExperimentAuditLog> logs = experimentService.getAuditLogs(principal, id);
        return ResponseEntity.ok(ApiResponse.success(logs));
    }
}
