package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.CompanyVerificationCase;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.security.VerificationSecurityService;
import com.hyrrapp.modules.company.service.VerificationAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@RestController
@RequestMapping
@RequiredArgsConstructor
public class VerificationAuditController {

    private final VerificationAuditService auditService;
    private final VerificationSecurityService verificationSecurity;
    private final CompanyVerificationCaseRepository caseRepository;

    /**
     * Company Owner / Applicant verification activity timeline.
     * Enforces tenant boundaries and filters out internal reviewer notes and security alerts.
     */
    @GetMapping({"/api/v1/company-verification/timeline", "/api/company-verification/timeline"})
    public ResponseEntity<ApiResponse<PageResponse<AuditTimelineEventDto>>> getCompanyTimeline(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String stage,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Long effectiveCompanyId = verificationSecurity.resolveAuthorizedCompanyId(companyId);
        CompanyVerificationCase vCase = caseRepository.findByCompanyId(effectiveCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("No verification case found for company: " + effectiveCompanyId));

        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)), Sort.by("createdAt").descending());
        PageResponse<AuditTimelineEventDto> result = auditService.getTimelineForCase(vCase.getId(), category, stage, pageable, false);

        return ResponseEntity.ok(ApiResponse.success("Verification timeline retrieved successfully", result));
    }

    /**
     * Case-specific timeline for authorized company owner or reviewer.
     */
    @GetMapping("/api/v1/company-verification/cases/{caseId}/timeline")
    @PreAuthorize("@verificationSecurity.canAccessCase(#caseId)")
    public ResponseEntity<ApiResponse<PageResponse<AuditTimelineEventDto>>> getCaseTimeline(
            @PathVariable Long caseId,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String stage,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)), Sort.by("createdAt").descending());
        boolean internalView = verificationSecurity.hasPermission("verification.audit.read");
        PageResponse<AuditTimelineEventDto> result = auditService.getTimelineForCase(caseId, category, stage, pageable, internalView);

        return ResponseEntity.ok(ApiResponse.success("Case timeline retrieved successfully", result));
    }

    /**
     * Evidence version chain and decision audit history for a specific document.
     */
    @GetMapping("/api/v1/company-verification/cases/{caseId}/evidence-history")
    @PreAuthorize("@verificationSecurity.canAccessCase(#caseId)")
    public ResponseEntity<ApiResponse<DocumentEvidenceHistoryDto>> getEvidenceHistory(
            @PathVariable Long caseId,
            @RequestParam Long documentId) {

        DocumentEvidenceHistoryDto history = auditService.getEvidenceHistory(caseId, documentId);
        return ResponseEntity.ok(ApiResponse.success("Evidence history retrieved successfully", history));
    }

    /**
     * Admin & Compliance Reviewer: Comprehensive audit trail for a case.
     */
    @GetMapping({"/api/admin/verifications/{caseId}/audit-trail", "/api/super-admin/verifications/{caseId}/audit-trail"})
    @PreAuthorize("@verificationSecurity.canAccessCase(#caseId) and @verificationSecurity.hasPermission('verification.audit.read')")
    public ResponseEntity<ApiResponse<PageResponse<AuditTimelineEventDto>>> getAdminCaseAuditTrail(
            @PathVariable Long caseId,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String stage,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)), Sort.by("createdAt").descending());
        PageResponse<AuditTimelineEventDto> result = auditService.getTimelineForCase(caseId, category, stage, pageable, true);

        return ResponseEntity.ok(ApiResponse.success("Case audit trail retrieved successfully", result));
    }

    /**
     * Admin & Compliance Reviewer: Decision snapshots including immutable evidence checksums.
     */
    @GetMapping({"/api/admin/verifications/{caseId}/decisions", "/api/super-admin/verifications/{caseId}/decisions"})
    @PreAuthorize("@verificationSecurity.canAccessCase(#caseId) and @verificationSecurity.hasPermission('verification.audit.read')")
    public ResponseEntity<ApiResponse<List<DecisionSnapshotDto>>> getCaseDecisions(@PathVariable Long caseId) {
        List<DecisionSnapshotDto> decisions = auditService.getDecisionHistory(caseId);
        return ResponseEntity.ok(ApiResponse.success("Case decision history retrieved successfully", decisions));
    }

    /**
     * Admin & Compliance Reviewer: Field-level change history with before-and-after values.
     */
    @GetMapping({"/api/admin/verifications/{caseId}/field-history", "/api/super-admin/verifications/{caseId}/field-history"})
    @PreAuthorize("@verificationSecurity.canAccessCase(#caseId) and @verificationSecurity.hasPermission('verification.audit.read')")
    public ResponseEntity<ApiResponse<PageResponse<FieldChangeHistoryDto>>> getCaseFieldHistory(
            @PathVariable Long caseId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)), Sort.by("createdAt").descending());
        PageResponse<FieldChangeHistoryDto> result = auditService.getFieldChangeHistory(caseId, pageable);

        return ResponseEntity.ok(ApiResponse.success("Field change history retrieved successfully", result));
    }

    /**
     * Admin: Enterprise global audit search across all verification cases.
     */
    @GetMapping({"/api/admin/verifications/audit/search", "/api/super-admin/verifications/audit/search"})
    @PreAuthorize("@verificationSecurity.hasPermission('verification.audit.read')")
    public ResponseEntity<ApiResponse<PageResponse<AuditTimelineEventDto>>> searchAuditEvents(
            @RequestParam(required = false) Long caseId,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String stage,
            @RequestParam(required = false) String actorEmail,
            @RequestParam(required = false) String outcome,
            @RequestParam(required = false) Boolean onlyCompanyFacing,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        AuditSearchCriteria criteria = AuditSearchCriteria.builder()
                .caseId(caseId)
                .companyId(companyId)
                .category(category)
                .stage(stage)
                .actorEmail(actorEmail)
                .outcome(outcome)
                .onlyCompanyFacing(onlyCompanyFacing)
                .fromDate(fromDate)
                .toDate(toDate)
                .page(page)
                .size(size)
                .build();

        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)), Sort.by("createdAt").descending());
        PageResponse<AuditTimelineEventDto> result = auditService.searchAuditEvents(criteria, pageable, true);

        return ResponseEntity.ok(ApiResponse.success("Audit search completed successfully", result));
    }

    /**
     * Admin: Compliance audit trail export in JSON or CSV format.
     */
    @GetMapping({"/api/admin/verifications/{caseId}/audit/export", "/api/super-admin/verifications/{caseId}/audit/export"})
    @PreAuthorize("@verificationSecurity.canAccessCase(#caseId) and @verificationSecurity.hasPermission('verification.audit.export')")
    public ResponseEntity<String> exportAuditTrail(
            @PathVariable Long caseId,
            @RequestParam(defaultValue = "json") String format) {

        String payload = auditService.exportAuditTrail(caseId, format, true);
        String contentType = "csv".equalsIgnoreCase(format) ? "text/csv" : "application/json";
        String fileName = "verification_audit_case_" + caseId + "." + ("csv".equalsIgnoreCase(format) ? "csv" : "json");

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                .contentType(MediaType.parseMediaType(contentType))
                .body(payload);
    }
}
