package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.VerificationCaseStatus;
import com.hyrrapp.modules.company.entity.VerificationStageType;
import com.hyrrapp.modules.company.service.AdminVerificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/api/admin/verifications", "/api/app/admin/verifications"})
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'MODERATOR')")
@RequiredArgsConstructor
public class AdminVerificationCenterController {

    private final AdminVerificationService adminVerificationService;

    @GetMapping
    @PreAuthorize("@verificationSecurity.hasPermission('verification.queue.read')")
    public ResponseEntity<ApiResponse<PageResponse<VerificationCaseResponse>>> getVerificationCases(
            @RequestParam(required = false) VerificationCaseStatus status,
            @RequestParam(required = false) VerificationStageType stage,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "submittedAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {

        Sort sort = sortDir.equalsIgnoreCase("ASC") ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(page, size, sort);

        PageResponse<VerificationCaseResponse> result = adminVerificationService.searchVerificationCases(status, stage, search, pageable);
        return ResponseEntity.ok(ApiResponse.success("Verification cases retrieved", result));
    }

    @GetMapping("/{caseId}")
    @PreAuthorize("@verificationSecurity.canAccessCase(#caseId, 'verification.application.read')")
    public ResponseEntity<ApiResponse<VerificationCaseResponse>> getCaseDetails(@PathVariable Long caseId) {
        VerificationCaseResponse response = adminVerificationService.getVerificationCaseDetails(caseId);
        return ResponseEntity.ok(ApiResponse.success("Verification case details retrieved", response));
    }

    @PostMapping("/{caseId}/stages/{stageType}/approve")
    @PreAuthorize("@verificationSecurity.canApproveCase(#caseId)")
    public ResponseEntity<ApiResponse<VerificationCaseResponse>> approveStage(
            @PathVariable Long caseId,
            @PathVariable VerificationStageType stageType,
            @RequestBody(required = false) StageReviewRequest request,
            Authentication authentication) {
        VerificationCaseResponse response = adminVerificationService.approveStage(caseId, stageType, authentication.getName(), request);
        return ResponseEntity.ok(ApiResponse.success("Verification stage " + stageType + " approved", response));
    }

    @PostMapping("/{caseId}/approve")
    @PreAuthorize("@verificationSecurity.canApproveCase(#caseId)")
    public ResponseEntity<ApiResponse<VerificationCaseResponse>> approveCase(
            @PathVariable Long caseId,
            @RequestBody(required = false) StageReviewRequest request,
            Authentication authentication) {
        VerificationCaseResponse response = adminVerificationService.approveFullCase(
                caseId, authentication.getName(), request != null ? request.getNotes() : "Full verification approved by administrator");
        return ResponseEntity.ok(ApiResponse.success("Verification case approved and organization workspace activated", response));
    }

    @PostMapping("/{caseId}/request-changes")
    @PreAuthorize("@verificationSecurity.canMakeDecision(#caseId, 'REQUEST_CHANGES')")
    public ResponseEntity<ApiResponse<VerificationCaseResponse>> requestChanges(
            @PathVariable Long caseId,
            @Valid @RequestBody RequestChangesRequest request,
            Authentication authentication) {
        VerificationCaseResponse response = adminVerificationService.requestChanges(caseId, request, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Changes requested for verification case", response));
    }

    @PostMapping("/{caseId}/reject")
    @PreAuthorize("@verificationSecurity.canMakeDecision(#caseId, 'REJECT')")
    public ResponseEntity<ApiResponse<VerificationCaseResponse>> rejectCase(
            @PathVariable Long caseId,
            @Valid @RequestBody RejectCaseRequest request,
            Authentication authentication) {
        VerificationCaseResponse response = adminVerificationService.rejectCase(caseId, request, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Verification case rejected", response));
    }

    @PostMapping("/{caseId}/notes")
    @PreAuthorize("@verificationSecurity.canReviewCase(#caseId)")
    public ResponseEntity<ApiResponse<VerificationCaseResponse>> addInternalNote(
            @PathVariable Long caseId,
            @Valid @RequestBody AddNoteRequest request,
            Authentication authentication) {
        VerificationCaseResponse response = adminVerificationService.addInternalNote(caseId, request.getNote(), authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Internal note added successfully", response));
    }

    @PostMapping("/{caseId}/assign")
    @PreAuthorize("@verificationSecurity.hasPermission('verification.assignment.manage')")
    public ResponseEntity<ApiResponse<VerificationCaseResponse>> assignReviewer(
            @PathVariable Long caseId,
            @Valid @RequestBody AssignReviewerRequest request,
            Authentication authentication) {
        VerificationCaseResponse response = adminVerificationService.assignReviewer(caseId, request, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Reviewer assigned successfully", response));
    }

    @PostMapping("/{caseId}/escalate")
    @PreAuthorize("@verificationSecurity.hasPermission('verification.escalation.manage')")
    public ResponseEntity<ApiResponse<VerificationCaseResponse>> escalateCase(
            @PathVariable Long caseId,
            @RequestBody(required = false) EscalateCaseRequest request,
            Authentication authentication) {
        VerificationCaseResponse response = adminVerificationService.escalateCase(caseId, request, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Case escalated successfully", response));
    }

    @GetMapping("/{caseId}/documents/{docType}/versions")
    @PreAuthorize("@verificationSecurity.canAccessCase(#caseId, 'verification.document.read_authorized')")
    public ResponseEntity<ApiResponse<java.util.List<VerificationDocumentResponse>>> getDocumentVersions(
            @PathVariable Long caseId,
            @PathVariable com.hyrrapp.modules.company.entity.VerificationDocumentType docType) {
        java.util.List<VerificationDocumentResponse> versions = adminVerificationService.getDocumentVersionHistory(caseId, docType);
        return ResponseEntity.ok(ApiResponse.success("Document version history retrieved", versions));
    }
}
