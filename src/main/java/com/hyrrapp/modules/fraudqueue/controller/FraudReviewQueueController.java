package com.hyrrapp.modules.fraudqueue.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.fraudqueue.dto.*;
import com.hyrrapp.modules.fraudqueue.model.CasePriority;
import com.hyrrapp.modules.fraudqueue.model.CaseStatus;
import com.hyrrapp.modules.fraudqueue.model.EnforcementStatus;
import com.hyrrapp.modules.fraudqueue.service.FraudReviewQueueService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/admin/referral-fraud-queue")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
public class FraudReviewQueueController {

    private final FraudReviewQueueService queueService;

    // =========================================================================
    // 1. CASES MANAGEMENT
    // =========================================================================

    @PostMapping("/cases")
    public ResponseEntity<ApiResponse<InvestigationCaseDto>> createCase(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody CreateCaseRequest request) {

        InvestigationCaseDto result = queueService.createCase(authentication, companyId, request);
        return ResponseEntity.ok(ApiResponse.success("Fraud investigation case created successfully", result));
    }

    @GetMapping("/cases")
    public ResponseEntity<ApiResponse<Page<InvestigationCaseDto>>> getCases(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) CaseStatus status,
            @RequestParam(required = false) CasePriority priority,
            @PageableDefault(size = 20) Pageable pageable) {

        Page<InvestigationCaseDto> page = queueService.getCases(authentication, companyId, status, priority, pageable);
        return ResponseEntity.ok(ApiResponse.success("Investigation cases retrieved successfully", page));
    }

    @GetMapping("/cases/{caseRef}")
    public ResponseEntity<ApiResponse<InvestigationCaseDetailDto>> getCaseDetail(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable String caseRef) {

        InvestigationCaseDetailDto detail = queueService.getCaseDetail(authentication, companyId, caseRef);
        return ResponseEntity.ok(ApiResponse.success("Investigation case details retrieved successfully", detail));
    }

    @PostMapping("/cases/{caseRef}/assign")
    public ResponseEntity<ApiResponse<InvestigationCaseDto>> assignCase(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable String caseRef,
            @Valid @RequestBody AssignCaseRequest request) {

        InvestigationCaseDto result = queueService.assignCase(authentication, companyId, caseRef, request);
        return ResponseEntity.ok(ApiResponse.success("Case assigned successfully", result));
    }

    @PatchMapping("/cases/{caseRef}/status")
    public ResponseEntity<ApiResponse<InvestigationCaseDto>> updateCaseStatus(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable String caseRef,
            @Valid @RequestBody UpdateCaseStatusRequest request) {

        InvestigationCaseDto result = queueService.updateCaseStatus(authentication, companyId, caseRef, request);
        return ResponseEntity.ok(ApiResponse.success("Case status updated successfully", result));
    }

    // =========================================================================
    // 2. NOTES & EVIDENCE
    // =========================================================================

    @PostMapping("/cases/{caseRef}/notes")
    public ResponseEntity<ApiResponse<CaseNoteDto>> addNote(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable String caseRef,
            @Valid @RequestBody AddNoteRequest request) {

        CaseNoteDto result = queueService.addNote(authentication, companyId, caseRef, request);
        return ResponseEntity.ok(ApiResponse.success("Investigation note added successfully", result));
    }

    // =========================================================================
    // 3. DECISIONS (FALSE POSITIVE, VIOLATION CONFIRMED, ETC.)
    // =========================================================================

    @PostMapping("/cases/{caseRef}/decisions")
    public ResponseEntity<ApiResponse<CaseDecisionDto>> recordDecision(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable String caseRef,
            @Valid @RequestBody RecordDecisionRequest request) {

        CaseDecisionDto result = queueService.recordDecision(authentication, companyId, caseRef, request);
        return ResponseEntity.ok(ApiResponse.success("Investigation decision recorded successfully", result));
    }

    // =========================================================================
    // 4. ENFORCEMENT ACTIONS (PROPOSE, APPROVE/DUAL-CONTROL, REJECT, REVOKE)
    // =========================================================================

    @PostMapping("/cases/{caseRef}/enforcements")
    public ResponseEntity<ApiResponse<EnforcementActionDto>> proposeEnforcement(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable String caseRef,
            @Valid @RequestBody ProposeEnforcementRequest request) {

        EnforcementActionDto result = queueService.proposeEnforcement(authentication, companyId, caseRef, request);
        return ResponseEntity.ok(ApiResponse.success("Enforcement action proposed successfully", result));
    }

    @PostMapping("/enforcements/{actionRef}/approve")
    public ResponseEntity<ApiResponse<EnforcementActionDto>> approveEnforcement(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable String actionRef,
            @Valid @RequestBody(required = false) ApproveEnforcementRequest request) {

        EnforcementActionDto result = queueService.approveEnforcement(authentication, companyId, actionRef, request);
        return ResponseEntity.ok(ApiResponse.success("Enforcement action approved successfully", result));
    }

    @PostMapping("/enforcements/{actionRef}/reject")
    public ResponseEntity<ApiResponse<EnforcementActionDto>> rejectEnforcement(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable String actionRef,
            @Valid @RequestBody RejectEnforcementRequest request) {

        EnforcementActionDto result = queueService.rejectEnforcement(authentication, companyId, actionRef, request);
        return ResponseEntity.ok(ApiResponse.success("Enforcement action rejected successfully", result));
    }

    @PostMapping("/enforcements/{actionRef}/revoke")
    public ResponseEntity<ApiResponse<EnforcementActionDto>> revokeEnforcement(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable String actionRef,
            @Valid @RequestBody RevokeEnforcementRequest request) {

        EnforcementActionDto result = queueService.revokeEnforcement(authentication, companyId, actionRef, request);
        return ResponseEntity.ok(ApiResponse.success("Enforcement action revoked successfully", result));
    }

    @GetMapping("/enforcements")
    public ResponseEntity<ApiResponse<Page<EnforcementActionDto>>> getEnforcementActions(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) EnforcementStatus status,
            @PageableDefault(size = 20) Pageable pageable) {

        Page<EnforcementActionDto> page = queueService.getEnforcementActions(authentication, companyId, status, pageable);
        return ResponseEntity.ok(ApiResponse.success("Enforcement actions retrieved successfully", page));
    }

    // =========================================================================
    // 5. METRICS & POLICIES
    // =========================================================================

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<FraudQueueMetricsDto>> getMetrics(
            Authentication authentication,
            @RequestParam(required = false) Long companyId) {

        FraudQueueMetricsDto metrics = queueService.getMetrics(authentication, companyId);
        return ResponseEntity.ok(ApiResponse.success("Fraud review queue metrics retrieved successfully", metrics));
    }

    @GetMapping("/policies")
    public ResponseEntity<ApiResponse<List<FraudQueuePolicyDto>>> getPolicies() {
        List<FraudQueuePolicyDto> policies = queueService.getPolicies();
        return ResponseEntity.ok(ApiResponse.success("Fraud review queue policies retrieved successfully", policies));
    }
}

