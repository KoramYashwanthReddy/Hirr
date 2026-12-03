package com.hyrrapp.modules.referral.superadmin.fraud.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.fraudqueue.dto.*;
import com.hyrrapp.modules.fraudqueue.model.CasePriority;
import com.hyrrapp.modules.fraudqueue.model.CaseStatus;
import com.hyrrapp.modules.fraudqueue.model.NoteType;
import com.hyrrapp.modules.referral.superadmin.fraud.dto.*;
import com.hyrrapp.modules.referral.superadmin.fraud.service.SuperAdminReferralFraudInvestigationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/**
 * Super Admin Referral Fraud Investigation & Operational Review Console Controller (Module 83).
 * Provides cross-company operational investigation workflows, defensible evidence dossiers,
 * reviewer assignment, structured note-taking, and explainable dispute resolution.
 * Strictly read-only regarding ledger balances and financial mutations.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/superadmin/referrals/investigations", "/api/superadmin/referrals/investigations"})
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('SYSTEM_ADMIN') or hasRole('ADMIN') or hasAuthority('REFERRAL_FRAUD_INVESTIGATE')")
public class SuperAdminReferralFraudInvestigationController {

    private final SuperAdminReferralFraudInvestigationService investigationService;

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<FraudQueueMetricsDto>> getInvestigationMetrics() {
        log.debug("SuperAdmin fraud investigation metrics requested");
        FraudQueueMetricsDto metrics = investigationService.getInvestigationMetrics();
        return ResponseEntity.ok(ApiResponse.success("Investigation metrics retrieved successfully", metrics));
    }

    @GetMapping("/cases")
    public ResponseEntity<ApiResponse<Page<InvestigationCaseDto>>> searchCases(
            @RequestParam(required = false) CaseStatus status,
            @RequestParam(required = false) CasePriority priority,
            @RequestParam(required = false) String riskCategory,
            @RequestParam(required = false) String query,
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(required = false) Long companyId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        String effectiveQuery = (query != null && !query.isBlank()) ? query : q;
        log.debug("SuperAdmin search fraud cases: status={}, priority={}, riskCat={}, q={}, companyId={}",
                status, priority, riskCategory, effectiveQuery, companyId);
        Page<InvestigationCaseDto> cases = investigationService.searchCases(
                status, priority, riskCategory, effectiveQuery, companyId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Investigation cases retrieved successfully", cases));
    }

    @GetMapping("/cases/{caseReference}")
    public ResponseEntity<ApiResponse<InvestigationCaseDetailDto>> getCaseDetail(
            @PathVariable String caseReference) {
        log.debug("SuperAdmin get case detail for ref={}", caseReference);
        InvestigationCaseDetailDto detail = investigationService.getCaseDetail(caseReference);
        return ResponseEntity.ok(ApiResponse.success("Case detail retrieved successfully", detail));
    }

    @GetMapping("/cases/{caseReference}/evidence")
    public ResponseEntity<ApiResponse<CaseEvidenceDossierDto>> getCaseEvidenceDossier(
            @PathVariable String caseReference) {
        log.debug("SuperAdmin get case evidence dossier for ref={}", caseReference);
        CaseEvidenceDossierDto dossier = investigationService.getCaseEvidenceDossier(caseReference);
        return ResponseEntity.ok(ApiResponse.success("Case evidence dossier retrieved successfully", dossier));
    }

    @PostMapping("/cases")
    public ResponseEntity<ApiResponse<InvestigationCaseDto>> createCase(
            @Valid @RequestBody CreateCaseRequest request,
            Authentication authentication) {
        log.info("SuperAdmin manual case creation requested: subjectType={}, subjectId={}",
                request.getSubjectType(), request.getSubjectId());
        InvestigationCaseDto created = investigationService.createCase(request, authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Investigation case created successfully", created));
    }

    @PostMapping("/cases/detect-risks")
    public ResponseEntity<ApiResponse<RiskDetectionSweepResultDto>> runRiskDetectionSweep(
            Authentication authentication) {
        log.info("SuperAdmin trigger risk detection sweep requested");
        RiskDetectionSweepResultDto result = investigationService.runDeterministicRiskDetectionSweep(authentication);
        return ResponseEntity.ok(ApiResponse.success("Deterministic risk detection sweep completed successfully", result));
    }

    @PostMapping("/cases/{caseReference}/assign")
    public ResponseEntity<ApiResponse<InvestigationCaseDto>> assignCase(
            @PathVariable String caseReference,
            @Valid @RequestBody AdminAssignCaseRequest request,
            Authentication authentication) {
        log.info("SuperAdmin assign case ref={} to user #{}", caseReference, request.getAssignedToUserId());
        InvestigationCaseDto updated = investigationService.assignCase(caseReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Case assigned successfully", updated));
    }

    @PatchMapping("/cases/{caseReference}/status")
    public ResponseEntity<ApiResponse<InvestigationCaseDto>> updateCaseStatus(
            @PathVariable String caseReference,
            @Valid @RequestBody AdminUpdateCaseStatusRequest request,
            Authentication authentication) {
        log.info("SuperAdmin update case ref={} status to {}", caseReference, request.getNewStatus());
        InvestigationCaseDto updated = investigationService.updateCaseStatus(caseReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Case status updated successfully", updated));
    }

    @PostMapping("/cases/{caseReference}/notes")
    public ResponseEntity<ApiResponse<CaseNoteDto>> addNote(
            @PathVariable String caseReference,
            @Valid @RequestBody AddNoteRequest request,
            Authentication authentication) {
        log.info("SuperAdmin add note to case ref={}", caseReference);
        NoteType noteType = request.getNoteType() != null ? request.getNoteType() : NoteType.ANALYSIS;
        CaseNoteDto note = investigationService.addNote(caseReference, request.getContent(), noteType, authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Investigation note recorded successfully", note));
    }

    @PostMapping("/cases/{caseReference}/decisions")
    public ResponseEntity<ApiResponse<CaseDecisionDto>> recordDecision(
            @PathVariable String caseReference,
            @Valid @RequestBody AdminResolveCaseRequest request,
            Authentication authentication) {
        log.info("SuperAdmin record decision on case ref={} with type={}", caseReference, request.getDecisionType());
        CaseDecisionDto decision = investigationService.recordDecision(caseReference, request, authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Investigation decision recorded successfully", decision));
    }
}

