package com.hyrrapp.modules.resumeintelligence.duplicate.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.duplicate.dto.*;
import com.hyrrapp.modules.resumeintelligence.duplicate.entity.CandidateReconciliationAuditEntity;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateCategory;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateReviewStatus;
import com.hyrrapp.modules.resumeintelligence.duplicate.service.CandidateRecordReconciliationService;
import com.hyrrapp.modules.resumeintelligence.duplicate.service.ResumeDuplicateDetectionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequiredArgsConstructor
public class ResumeDuplicateDetectionController {

    private final ResumeDuplicateDetectionService duplicateDetectionService;
    private final CandidateRecordReconciliationService reconciliationService;

    // ==========================================
    // Candidate Self-Service Duplicate Checking
    // ==========================================

    @PostMapping("/api/v1/candidates/me/resumes/duplicate-check")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidatePreUploadCheckResponse>> preUploadCheck(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody(required = false) CandidatePreUploadCheckRequest request
    ) {
        log.debug("Candidate #{} running pre-upload duplicate check", principal != null ? principal.getId() : null);
        CandidatePreUploadCheckResponse response = duplicateDetectionService.preUploadCheck(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Pre-upload duplicate check completed", response));
    }

    @GetMapping("/api/v1/candidates/me/resumes/{documentId}/duplicate-check")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<DuplicateDetectionResultDto>> checkDocumentDuplicate(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long documentId
    ) {
        log.debug("Candidate #{} running duplicate check for document #{}", principal != null ? principal.getId() : null, documentId);
        DuplicateDetectionResultDto result = duplicateDetectionService.evaluateDocumentDuplicate(principal, documentId);
        return ResponseEntity.ok(ApiResponse.success("Document duplicate check completed", result));
    }

    // ==========================================
    // Admin & Recruiter Review & Reconciliation
    // ==========================================

    @GetMapping({"/api/v1/admin/duplicate-cases", "/api/admin/duplicate-cases"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<Page<DuplicateCaseSummaryDto>>> listDuplicateCases(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) DuplicateReviewStatus status,
            @RequestParam(required = false) DuplicateCategory category,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageRequest pageRequest = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<DuplicateCaseSummaryDto> cases = duplicateDetectionService.listCases(principal, status, category, search, pageRequest);
        return ResponseEntity.ok(ApiResponse.success("Duplicate cases retrieved successfully", cases));
    }

    @GetMapping({"/api/v1/admin/duplicate-cases/{caseId}", "/api/admin/duplicate-cases/{caseId}"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<DuplicateCaseDetailDto>> getCaseDetail(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long caseId
    ) {
        DuplicateCaseDetailDto detail = duplicateDetectionService.getCaseDetail(principal, caseId);
        return ResponseEntity.ok(ApiResponse.success("Duplicate case detail retrieved successfully", detail));
    }

    @PostMapping({"/api/v1/admin/duplicate-cases/{caseId}/review", "/api/admin/duplicate-cases/{caseId}/review"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<DuplicateCaseDetailDto>> reviewCase(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long caseId,
            @Valid @RequestBody DuplicateReviewActionRequest request
    ) {
        DuplicateCaseDetailDto updated = duplicateDetectionService.reviewCase(principal, caseId, request);
        return ResponseEntity.ok(ApiResponse.success("Duplicate case review action recorded successfully", updated));
    }

    @PostMapping({"/api/v1/admin/duplicate-cases/{caseId}/reconcile", "/api/admin/duplicate-cases/{caseId}/reconcile"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<CandidateReconciliationResultDto>> reconcileCandidates(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long caseId,
            @Valid @RequestBody CandidateReconciliationRequest request
    ) {
        CandidateReconciliationResultDto result = reconciliationService.reconcileCandidates(principal, caseId, request);
        return ResponseEntity.ok(ApiResponse.success("Candidate records reconciled successfully", result));
    }

    @GetMapping({"/api/v1/admin/duplicate-cases/{caseId}/audit", "/api/admin/duplicate-cases/{caseId}/audit"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<List<CandidateReconciliationAuditEntity>>> getCaseAuditHistory(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long caseId
    ) {
        List<CandidateReconciliationAuditEntity> audit = duplicateDetectionService.getCaseAuditHistory(principal, caseId);
        return ResponseEntity.ok(ApiResponse.success("Case audit history retrieved successfully", audit));
    }
}

