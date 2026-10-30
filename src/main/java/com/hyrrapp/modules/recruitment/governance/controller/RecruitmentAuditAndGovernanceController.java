package com.hyrrapp.modules.recruitment.governance.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recruitment.governance.dto.*;
import com.hyrrapp.modules.recruitment.governance.enums.PrivacyRequestType;
import com.hyrrapp.modules.recruitment.governance.service.RecruitmentAuditLogService;
import com.hyrrapp.modules.recruitment.governance.service.RecruitmentPrivacyAndRetentionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Controller exposing recruitment audit trail, compliance verification,
 * legal holds, retention policies, and candidate privacy endpoints (Module 33).
 */
@RestController
@RequiredArgsConstructor
@Slf4j
public class RecruitmentAuditAndGovernanceController {

    private final RecruitmentAuditLogService auditLogService;
    private final RecruitmentPrivacyAndRetentionService privacyAndRetentionService;

    // ==========================================
    // RECRUITER & GOVERNANCE ADMIN ENDPOINTS
    // ==========================================

    @GetMapping({"/api/v1/recruitment/governance/audit/logs", "/api/recruiter/audit/logs"})
    @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<RecruitmentAuditLogDto>>> searchAuditLogs(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String resourceType,
            @RequestParam(required = false) String actorEmail,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Long effectiveTenant = tenantId != null ? tenantId : 0L;
        AuditSearchRequestDto criteria = AuditSearchRequestDto.builder()
                .eventType(eventType)
                .resourceType(resourceType)
                .actorEmail(actorEmail)
                .startDate(startDate)
                .endDate(endDate)
                .build();

        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "timestamp"));
        Page<RecruitmentAuditLogDto> results = auditLogService.searchAuditLogs(effectiveTenant, criteria, pageRequest);

        PageResponse<RecruitmentAuditLogDto> pageResponse = PageResponse.<RecruitmentAuditLogDto>builder()
                .content(results.getContent())
                .page(results.getNumber())
                .size(results.getSize())
                .totalElements(results.getTotalElements())
                .totalPages(results.getTotalPages())
                .last(results.isLast())
                .first(results.isFirst())
                .build();

        return ResponseEntity.ok(ApiResponse.success("Audit logs retrieved successfully", pageResponse));
    }

    @GetMapping({"/api/v1/recruitment/governance/audit/resource/{resourceType}/{resourceId}", "/api/recruiter/audit/resource/{resourceType}/{resourceId}"})
    @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<RecruitmentAuditLogDto>>> getResourceTimeline(
            @PathVariable String resourceType,
            @PathVariable Long resourceId,
            @RequestParam(required = false, defaultValue = "0") Long tenantId) {

        List<RecruitmentAuditLogDto> timeline = auditLogService.getResourceTimeline(tenantId, resourceType, resourceId);
        return ResponseEntity.ok(ApiResponse.success("Resource timeline retrieved successfully", timeline));
    }

    @GetMapping({"/api/v1/recruitment/governance/audit/integrity", "/api/recruiter/audit/integrity"})
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<AuditIntegrityReportDto>> verifyIntegrity(
            @RequestParam(required = false, defaultValue = "0") Long tenantId) {

        AuditIntegrityReportDto report = auditLogService.verifyAuditChainIntegrity(tenantId);
        return ResponseEntity.ok(ApiResponse.success("Audit log integrity report generated", report));
    }

    @PostMapping({"/api/v1/recruitment/governance/legal-holds", "/api/recruiter/governance/legal-holds"})
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<LegalHoldDto>> placeLegalHold(
            @Valid @RequestBody LegalHoldRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal) {

        String placedBy = principal != null && principal.getEmail() != null ? principal.getEmail() : "compliance-admin@hyrrapp.internal";
        LegalHoldDto hold = privacyAndRetentionService.placeLegalHold(request, placedBy);
        return ResponseEntity.ok(ApiResponse.success("Legal hold placed successfully", hold));
    }

    @DeleteMapping({"/api/v1/recruitment/governance/legal-holds/{holdRef}", "/api/recruiter/governance/legal-holds/{holdRef}"})
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<LegalHoldDto>> releaseLegalHold(
            @PathVariable String holdRef,
            @AuthenticationPrincipal UserPrincipal principal) {

        String releasedBy = principal != null && principal.getEmail() != null ? principal.getEmail() : "compliance-admin@hyrrapp.internal";
        LegalHoldDto hold = privacyAndRetentionService.releaseLegalHold(holdRef, releasedBy);
        return ResponseEntity.ok(ApiResponse.success("Legal hold released successfully", hold));
    }

    @GetMapping({"/api/v1/recruitment/governance/legal-holds", "/api/recruiter/governance/legal-holds"})
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<LegalHoldDto>>> getActiveLegalHolds() {
        List<LegalHoldDto> holds = privacyAndRetentionService.getActiveLegalHolds();
        return ResponseEntity.ok(ApiResponse.success("Active legal holds retrieved successfully", holds));
    }

    @PostMapping({"/api/v1/recruitment/governance/retention/execute", "/api/recruiter/governance/retention/execute"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<RetentionExecutionSummaryDto>> executeRetentionSweep() {
        RetentionExecutionSummaryDto summary = privacyAndRetentionService.executeRetentionSweep();
        return ResponseEntity.ok(ApiResponse.success("Retention sweep executed successfully", summary));
    }

    @GetMapping({"/api/v1/recruitment/governance/retention/policies", "/api/recruiter/governance/retention/policies"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<RetentionPolicyDto>>> getRetentionPolicies() {
        List<RetentionPolicyDto> policies = privacyAndRetentionService.getRetentionPolicies();
        return ResponseEntity.ok(ApiResponse.success("Retention policies retrieved successfully", policies));
    }

    @PutMapping({"/api/v1/recruitment/governance/retention/policies/{dataCategory}", "/api/recruiter/governance/retention/policies/{dataCategory}"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<RetentionPolicyDto>> updateRetentionPolicy(
            @PathVariable String dataCategory,
            @RequestParam int durationDays,
            @RequestParam(defaultValue = "true") boolean active) {

        RetentionPolicyDto updated = privacyAndRetentionService.updateRetentionPolicy(dataCategory, durationDays, active);
        return ResponseEntity.ok(ApiResponse.success("Retention policy updated successfully", updated));
    }

    @PostMapping({"/api/v1/recruitment/governance/privacy/requests/{requestRef}/process-deletion", "/api/recruiter/governance/privacy/requests/{requestRef}/process-deletion"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CandidatePrivacyRequestDto>> processCandidateDeletion(
            @PathVariable String requestRef,
            @AuthenticationPrincipal UserPrincipal principal) {

        String approvedBy = principal != null && principal.getEmail() != null ? principal.getEmail() : "privacy-officer@hyrrapp.internal";
        CandidatePrivacyRequestDto result = privacyAndRetentionService.processCandidateDeletion(requestRef, approvedBy);
        return ResponseEntity.ok(ApiResponse.success("Candidate deletion processed", result));
    }

    // ==========================================
    // CANDIDATE PRIVACY WORKFLOW ENDPOINTS (DSAR)
    // ==========================================

    @PostMapping({"/api/candidate/privacy/requests", "/api/v1/candidate/privacy/requests"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidatePrivacyRequestDto>> submitCandidatePrivacyRequest(
            @RequestParam PrivacyRequestType requestType,
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal principal) {

        Long candidateId = principal != null && principal.getId() != null ? principal.getId() : 1L;
        String email = principal != null && principal.getEmail() != null ? principal.getEmail() : "candidate@example.com";

        CandidatePrivacyRequestDto created = privacyAndRetentionService.submitPrivacyRequest(candidateId, email, tenantId, requestType);
        return ResponseEntity.ok(ApiResponse.success("Privacy request submitted successfully", created));
    }

    @GetMapping({"/api/candidate/privacy/requests", "/api/v1/candidate/privacy/requests"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CandidatePrivacyRequestDto>>> getCandidatePrivacyRequests(
            @AuthenticationPrincipal UserPrincipal principal) {

        Long candidateId = principal != null && principal.getId() != null ? principal.getId() : 1L;
        List<CandidatePrivacyRequestDto> requests = privacyAndRetentionService.getCandidateRequests(candidateId);
        return ResponseEntity.ok(ApiResponse.success("Privacy requests retrieved successfully", requests));
    }

    @GetMapping({"/api/candidate/privacy/export", "/api/v1/candidate/privacy/export"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidateDataExportDto>> exportPersonalData(
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal principal) {

        Long candidateId = principal != null && principal.getId() != null ? principal.getId() : 1L;
        CandidateDataExportDto exportDto = privacyAndRetentionService.exportCandidatePersonalData(candidateId, tenantId);
        return ResponseEntity.ok(ApiResponse.success("Candidate personal data exported successfully", exportDto));
    }
}

