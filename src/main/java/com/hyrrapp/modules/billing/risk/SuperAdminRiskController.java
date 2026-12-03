package com.hyrrapp.modules.billing.risk;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.risk.dto.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/billing/admin/risk", "/api/super-admin/billing/risk"})
@PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class SuperAdminRiskController {

    private final RiskEvaluationService riskEvaluationService;
    private final RiskCaseService riskCaseService;
    private final RiskPolicyService riskPolicyService;

    // --- 1. Overview & Metrics ---

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<RiskOverviewMetricsDto>> getRiskOverview() {
        return ResponseEntity.ok(ApiResponse.success("Risk metrics overview retrieved", riskCaseService.getOverviewMetrics()));
    }

    // --- 2. Risk Assessments ---

    @PostMapping("/assessments/evaluate")
    public ResponseEntity<ApiResponse<RiskAssessmentResultDto>> evaluateRisk(
            @Valid @RequestBody RiskAssessmentRequest request
    ) {
        RiskAssessmentResultDto result = riskEvaluationService.evaluateRisk(request);
        return ResponseEntity.ok(ApiResponse.success("Risk assessment completed", result));
    }

    @GetMapping("/assessments")
    public ResponseEntity<ApiResponse<Page<RiskAssessmentResultDto>>> listAssessments(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Long billingAccountId,
            @RequestParam(required = false) RiskCategory category,
            @RequestParam(required = false) RiskDecision decision
    ) {
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<RiskAssessmentResultDto> results = riskEvaluationService.listAssessments(pageRequest, billingAccountId, category, decision);
        return ResponseEntity.ok(ApiResponse.success("Risk assessments retrieved", results));
    }

    @GetMapping("/assessments/{assessmentId}")
    public ResponseEntity<ApiResponse<RiskAssessmentResultDto>> getAssessment(
            @PathVariable String assessmentId
    ) {
        return ResponseEntity.ok(ApiResponse.success("Risk assessment details retrieved", riskEvaluationService.getAssessment(assessmentId)));
    }

    // --- 3. Review Cases ---

    @GetMapping("/cases")
    public ResponseEntity<ApiResponse<Page<RiskCaseDto>>> listCases(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) RiskCaseStatus status,
            @RequestParam(required = false) RiskCategory severity
    ) {
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(ApiResponse.success("Risk cases retrieved", riskCaseService.getReviewQueue(pageRequest, status, severity)));
    }

    @GetMapping("/cases/{caseId}")
    public ResponseEntity<ApiResponse<RiskCaseDetailDto>> getCaseDetails(
            @PathVariable String caseId
    ) {
        return ResponseEntity.ok(ApiResponse.success("Risk case details retrieved", riskCaseService.getCaseDetails(caseId)));
    }

    @PostMapping("/cases/{caseId}/assign")
    public ResponseEntity<ApiResponse<RiskCaseDto>> assignReviewer(
            @PathVariable String caseId,
            @Valid @RequestBody AssignReviewerRequest request,
            Authentication auth
    ) {
        return ResponseEntity.ok(ApiResponse.success("Reviewer assigned successfully", riskCaseService.assignReviewer(caseId, request, auth)));
    }

    @PostMapping("/cases/{caseId}/notes")
    public ResponseEntity<ApiResponse<RiskCaseDto>> addCaseNotes(
            @PathVariable String caseId,
            @Valid @RequestBody AddCaseNotesRequest request,
            Authentication auth
    ) {
        return ResponseEntity.ok(ApiResponse.success("Notes added successfully", riskCaseService.addCaseNotes(caseId, request, auth)));
    }

    @PostMapping("/cases/{caseId}/escalate")
    public ResponseEntity<ApiResponse<RiskCaseDto>> escalateCase(
            @PathVariable String caseId,
            @Valid @RequestBody EscalateCaseRequest request,
            Authentication auth
    ) {
        return ResponseEntity.ok(ApiResponse.success("Case escalated successfully", riskCaseService.escalateCase(caseId, request, auth)));
    }

    @PostMapping("/cases/{caseId}/resolve")
    public ResponseEntity<ApiResponse<RiskCaseDto>> resolveCase(
            @PathVariable String caseId,
            @Valid @RequestBody ResolveCaseRequest request,
            Authentication auth
    ) {
        return ResponseEntity.ok(ApiResponse.success("Case resolved successfully", riskCaseService.resolveCase(caseId, request, auth)));
    }

    // --- 4. Policies ---

    @GetMapping("/policies")
    public ResponseEntity<ApiResponse<List<RiskPolicyDto>>> getAllPolicies() {
        return ResponseEntity.ok(ApiResponse.success("Risk policies retrieved", riskPolicyService.getAllPolicies()));
    }

    @GetMapping("/policies/active")
    public ResponseEntity<ApiResponse<RiskPolicyDto>> getActivePolicy() {
        return ResponseEntity.ok(ApiResponse.success("Active risk policy retrieved", riskPolicyService.getActivePolicy()));
    }

    @GetMapping("/policies/{policyId}")
    public ResponseEntity<ApiResponse<RiskPolicyDto>> getPolicyById(
            @PathVariable String policyId
    ) {
        return ResponseEntity.ok(ApiResponse.success("Risk policy retrieved", riskPolicyService.getPolicyById(policyId)));
    }

    @PostMapping("/policies")
    public ResponseEntity<ApiResponse<RiskPolicyDto>> createPolicy(
            @Valid @RequestBody CreateRiskPolicyRequest request,
            Authentication auth
    ) {
        return ResponseEntity.ok(ApiResponse.success("Risk policy created in DRAFT", riskPolicyService.createPolicy(request, auth)));
    }

    @PutMapping("/policies/{policyId}")
    public ResponseEntity<ApiResponse<RiskPolicyDto>> updatePolicy(
            @PathVariable String policyId,
            @Valid @RequestBody UpdateRiskPolicyRequest request,
            Authentication auth
    ) {
        return ResponseEntity.ok(ApiResponse.success("Risk policy updated", riskPolicyService.updatePolicy(policyId, request, auth)));
    }

    @PostMapping("/policies/{policyId}/publish")
    public ResponseEntity<ApiResponse<RiskPolicyDto>> publishPolicy(
            @PathVariable String policyId,
            Authentication auth
    ) {
        return ResponseEntity.ok(ApiResponse.success("Risk policy published", riskPolicyService.publishPolicy(policyId, auth)));
    }

    @PostMapping("/policies/{policyId}/retire")
    public ResponseEntity<ApiResponse<RiskPolicyDto>> retirePolicy(
            @PathVariable String policyId,
            Authentication auth
    ) {
        return ResponseEntity.ok(ApiResponse.success("Risk policy retired", riskPolicyService.retirePolicy(policyId, auth)));
    }

    @PostMapping("/policies/{policyId}/validate")
    public ResponseEntity<ApiResponse<RiskPolicyDto>> validatePolicy(
            @PathVariable String policyId
    ) {
        return ResponseEntity.ok(ApiResponse.success("Risk policy validated successfully", riskPolicyService.validatePolicy(policyId)));
    }
}
