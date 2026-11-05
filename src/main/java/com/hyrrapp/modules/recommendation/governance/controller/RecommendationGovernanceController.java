package com.hyrrapp.modules.recommendation.governance.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.governance.dto.*;
import com.hyrrapp.modules.recommendation.governance.enums.FindingReviewStatus;
import com.hyrrapp.modules.recommendation.governance.enums.FindingSeverity;
import com.hyrrapp.modules.recommendation.governance.enums.OperationalGroupDimension;
import com.hyrrapp.modules.recommendation.governance.service.RecommendationGovernanceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * REST API Controller for Recommendation Governance, Quality Measurement,
 * Explainability Inspection & Operational Fairness Monitoring (Module 32).
 */
@RestController
@RequestMapping("/api/v1/recommendations/governance")
@RequiredArgsConstructor
@Slf4j
public class RecommendationGovernanceController {

    private final RecommendationGovernanceService governanceService;

    /**
     * Retrieves current deterministic quality metrics over a time window.
     */
    @GetMapping("/metrics")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<RecommendationQualityMetricsDto>> getMetrics(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime windowStart,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime windowEnd,
            @RequestParam(required = false) Long companyId
    ) {
        Long resolvedCompanyId = resolveCompanyScope(principal, companyId);
        RecommendationQualityMetricsDto metrics = governanceService.calculateCurrentQualityMetrics(
                windowStart, windowEnd, resolvedCompanyId
        );
        return ResponseEntity.ok(ApiResponse.success("Recommendation quality metrics retrieved", metrics));
    }

    /**
     * Triggers and records a formal recommendation evaluation run.
     */
    @PostMapping("/evaluations/run")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<EvaluationRunDto>> triggerEvaluation(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody TriggerEvaluationRequest request
    ) {
        String actor = principal != null ? principal.getUsername() : "SYSTEM";
        EvaluationRunDto run = governanceService.executeEvaluationRun(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Recommendation evaluation run executed successfully", run));
    }

    /**
     * Lists paginated historical evaluation runs.
     */
    @GetMapping("/evaluations")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<EvaluationRunDto>>> getEvaluationRuns(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long companyId,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        Long resolvedCompanyId = resolveCompanyScope(principal, companyId);
        Page<EvaluationRunDto> page = governanceService.getEvaluationRuns(resolvedCompanyId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Evaluation runs retrieved", PageResponse.of(page)));
    }

    /**
     * Retrieves a single evaluation run by ID.
     */
    @GetMapping("/evaluations/{evaluationId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<EvaluationRunDto>> getEvaluationRun(
            @PathVariable String evaluationId
    ) {
        EvaluationRunDto run = governanceService.getEvaluationRun(evaluationId);
        return ResponseEntity.ok(ApiResponse.success("Evaluation run retrieved", run));
    }

    /**
     * Lists paginated recommendation governance findings.
     */
    @GetMapping("/findings")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<GovernanceFindingDto>>> getFindings(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) FindingReviewStatus status,
            @RequestParam(required = false) FindingSeverity severity,
            @RequestParam(required = false) Long companyId,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        Long resolvedCompanyId = resolveCompanyScope(principal, companyId);
        Page<GovernanceFindingDto> page = governanceService.getFindings(status, severity, resolvedCompanyId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Governance findings retrieved", PageResponse.of(page)));
    }

    /**
     * Retrieves a single governance finding by ID.
     */
    @GetMapping("/findings/{findingId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<GovernanceFindingDto>> getFinding(
            @PathVariable String findingId
    ) {
        GovernanceFindingDto finding = governanceService.getFinding(findingId);
        return ResponseEntity.ok(ApiResponse.success("Governance finding retrieved", finding));
    }

    /**
     * Updates review status, remediation plan, and review notes for a finding.
     */
    @PutMapping("/findings/{findingId}/review")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<GovernanceFindingDto>> reviewFinding(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String findingId,
            @Valid @RequestBody ReviewFindingRequest request
    ) {
        String reviewer = principal != null ? principal.getUsername() : "ADMIN";
        GovernanceFindingDto updated = governanceService.reviewFinding(findingId, request, reviewer);
        return ResponseEntity.ok(ApiResponse.success("Governance finding review status updated", updated));
    }

    /**
     * Executes non-sensitive operational disparity assessments across operational categories.
     */
    @PostMapping("/fairness/assess")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<FairnessAssessmentDto>>> assessFairness(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody RunFairnessAssessmentRequest request
    ) {
        String actor = principal != null ? principal.getUsername() : "SYSTEM";
        List<FairnessAssessmentDto> results = governanceService.executeOperationalFairnessAssessment(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Operational fairness assessment completed", results));
    }

    /**
     * Retrieves paginated fairness assessments.
     */
    @GetMapping("/fairness")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<FairnessAssessmentDto>>> getFairnessAssessments(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) OperationalGroupDimension dimension,
            @RequestParam(required = false) Long companyId,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        Long resolvedCompanyId = resolveCompanyScope(principal, companyId);
        Page<FairnessAssessmentDto> page = governanceService.getFairnessAssessments(dimension, resolvedCompanyId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Fairness assessments retrieved", PageResponse.of(page)));
    }

    /**
     * Retrieves governance audit history.
     */
    @GetMapping("/audit")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<GovernanceAuditEntryDto>>> getAuditHistory(
            @RequestParam(required = false) Long tenantId,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        Page<GovernanceAuditEntryDto> page = governanceService.getAuditHistory(tenantId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Governance audit trail retrieved", PageResponse.of(page)));
    }

    /**
     * Inspects explanation completeness and evidence traceability for a candidate and job match.
     */
    @GetMapping("/explanations/inspect")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<ExplanationInspectionDto>> inspectExplanation(
            @RequestParam Long candidateId,
            @RequestParam Long jobId
    ) {
        ExplanationInspectionDto dto = governanceService.inspectExplanation(candidateId, jobId);
        return ResponseEntity.ok(ApiResponse.success("Explanation evidence inspected successfully", dto));
    }

    private Long resolveCompanyScope(UserPrincipal principal, Long requestedCompanyId) {
        return requestedCompanyId;
    }
}

