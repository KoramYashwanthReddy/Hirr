package com.hyrrapp.common.audit.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.audit.dto.*;
import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/audit")
@RequiredArgsConstructor
public class EnterpriseAuditIntegrityController {

    private final EnterpriseAuditIntegrityService auditService;

    @GetMapping("/catalog")
    public ResponseEntity<ApiResponse<AuditCatalogDto>> getCatalog() {
        return ResponseEntity.ok(ApiResponse.success("Audit catalog retrieved successfully", auditService.getCatalog()));
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<AuditSummaryDto>> getSummary(
            @RequestParam(value = "companyScope", required = false) String companyScope) {
        return ResponseEntity.ok(ApiResponse.success("Audit summary metrics retrieved successfully", auditService.getSummary(companyScope)));
    }

    @PostMapping("/events")
    public ResponseEntity<ApiResponse<AuditEventDto>> recordEvent(
            @RequestBody RecordAuditEventRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "system";
        String role = extractPrimaryRole(authentication);
        return ResponseEntity.ok(ApiResponse.success("Audit event recorded and chained successfully", auditService.recordEvent(request, actor, role)));
    }

    @GetMapping("/events")
    public ResponseEntity<ApiResponse<AuditEventPageResponse>> searchEvents(
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "actorEmail", required = false) String actorEmail,
            @RequestParam(value = "companyScope", required = false) String companyScope,
            @RequestParam(value = "outcome", required = false) String outcome,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        SearchAuditEventsRequest request = SearchAuditEventsRequest.builder()
                .category(category)
                .actorEmail(actorEmail)
                .companyScope(companyScope)
                .outcome(outcome)
                .page(page)
                .size(size)
                .build();
        return ResponseEntity.ok(ApiResponse.success("Audit events retrieved successfully", auditService.searchEvents(request)));
    }

    @GetMapping("/events/{eventId}")
    public ResponseEntity<ApiResponse<AuditEventDto>> getEvent(@PathVariable("eventId") String eventId) {
        return ResponseEntity.ok(ApiResponse.success("Audit event retrieved successfully", auditService.getEvent(eventId)));
    }

    @PostMapping("/integrity/verify")
    public ResponseEntity<ApiResponse<IntegrityVerificationResultDto>> verifyIntegrity(
            @RequestBody(required = false) IntegrityVerificationRequest request,
            Authentication authentication) {
        if (request == null) {
            request = IntegrityVerificationRequest.builder().partitionKey("GLOBAL").build();
        }
        String actor = authentication != null ? authentication.getName() : "system";
        return ResponseEntity.ok(ApiResponse.success("Integrity verification completed", auditService.verifyIntegrity(request, actor)));
    }

    @PostMapping("/checkpoints")
    public ResponseEntity<ApiResponse<CheckpointDto>> createCheckpoint(
            @RequestBody CreateCheckpointRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "system";
        String role = extractPrimaryRole(authentication);
        return ResponseEntity.ok(ApiResponse.success("Integrity checkpoint created successfully", auditService.createCheckpoint(request, actor, role)));
    }

    @GetMapping("/checkpoints")
    public ResponseEntity<ApiResponse<List<CheckpointDto>>> listCheckpoints(
            @RequestParam(value = "partitionKey", required = false) String partitionKey) {
        return ResponseEntity.ok(ApiResponse.success("Checkpoints retrieved successfully", auditService.listCheckpoints(partitionKey)));
    }

    @GetMapping("/evidence")
    public ResponseEntity<ApiResponse<List<EvidenceDto>>> listEvidence(
            @RequestParam(value = "companyScope", required = false) String companyScope) {
        return ResponseEntity.ok(ApiResponse.success("Evidence registry items retrieved successfully", auditService.listEvidence(companyScope)));
    }

    @PostMapping("/evidence")
    public ResponseEntity<ApiResponse<EvidenceDto>> registerEvidence(
            @RequestBody RegisterEvidenceRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "system";
        String role = extractPrimaryRole(authentication);
        return ResponseEntity.ok(ApiResponse.success("Evidence registered successfully", auditService.registerEvidence(request, actor, role)));
    }

    @GetMapping("/evidence/{evidenceId}")
    public ResponseEntity<ApiResponse<EvidenceDto>> getEvidence(@PathVariable("evidenceId") String evidenceId) {
        return ResponseEntity.ok(ApiResponse.success("Evidence artifact retrieved successfully", auditService.getEvidence(evidenceId)));
    }

    @PostMapping("/evidence/{evidenceId}/verify")
    public ResponseEntity<ApiResponse<EvidenceVerificationResultDto>> verifyEvidenceContent(
            @PathVariable("evidenceId") String evidenceId,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "system";
        return ResponseEntity.ok(ApiResponse.success("Evidence verification completed", auditService.verifyEvidenceContent(evidenceId, actor)));
    }

    @GetMapping("/retention/policies")
    public ResponseEntity<ApiResponse<List<RetentionPolicyDto>>> listRetentionPolicies() {
        return ResponseEntity.ok(ApiResponse.success("Retention policies retrieved successfully", auditService.listRetentionPolicies()));
    }

    @PostMapping("/retention/policies")
    public ResponseEntity<ApiResponse<RetentionPolicyDto>> createRetentionPolicy(
            @RequestBody CreateRetentionPolicyRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "system";
        String role = extractPrimaryRole(authentication);
        return ResponseEntity.ok(ApiResponse.success("Retention policy created in PROPOSED status", auditService.createRetentionPolicy(request, actor, role)));
    }

    @PutMapping("/retention/policies/{policyId}/approve")
    public ResponseEntity<ApiResponse<RetentionPolicyDto>> approveRetentionPolicy(
            @PathVariable("policyId") String policyId,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "system";
        String role = extractPrimaryRole(authentication);
        return ResponseEntity.ok(ApiResponse.success("Retention policy approved successfully", auditService.approveRetentionPolicy(policyId, actor, role)));
    }

    @PostMapping("/retention/execute")
    public ResponseEntity<ApiResponse<RetentionRunDto>> executeRetention(
            @RequestBody ExecuteRetentionRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "system";
        String role = extractPrimaryRole(authentication);
        return ResponseEntity.ok(ApiResponse.success("Retention execution completed", auditService.executeRetention(request, actor, role)));
    }

    @GetMapping("/retention/runs")
    public ResponseEntity<ApiResponse<List<RetentionRunDto>>> listRetentionRuns() {
        return ResponseEntity.ok(ApiResponse.success("Retention runs retrieved successfully", auditService.listRetentionRuns()));
    }

    @GetMapping("/legal-holds")
    public ResponseEntity<ApiResponse<List<LegalHoldDto>>> listLegalHolds(
            @RequestParam(value = "companyScope", required = false) String companyScope) {
        return ResponseEntity.ok(ApiResponse.success("Legal holds retrieved successfully", auditService.listLegalHolds(companyScope)));
    }

    @PostMapping("/legal-holds")
    public ResponseEntity<ApiResponse<LegalHoldDto>> createLegalHold(
            @RequestBody CreateLegalHoldRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "system";
        String role = extractPrimaryRole(authentication);
        return ResponseEntity.ok(ApiResponse.success("Legal hold created successfully", auditService.createLegalHold(request, actor, role)));
    }

    @PutMapping("/legal-holds/{holdId}/release")
    public ResponseEntity<ApiResponse<LegalHoldDto>> releaseLegalHold(
            @PathVariable("holdId") String holdId,
            @RequestBody ReleaseLegalHoldRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "system";
        String role = extractPrimaryRole(authentication);
        return ResponseEntity.ok(ApiResponse.success("Legal hold released successfully", auditService.releaseLegalHold(holdId, request, actor, role)));
    }

    @PostMapping("/reports/generate")
    public ResponseEntity<ApiResponse<ComplianceReportDto>> generateComplianceReport(
            @RequestBody GenerateComplianceReportRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "system";
        String role = extractPrimaryRole(authentication);
        return ResponseEntity.ok(ApiResponse.success("Compliance report generated successfully", auditService.generateComplianceReport(request, actor, role)));
    }

    @GetMapping("/reports")
    public ResponseEntity<ApiResponse<List<ComplianceReportDto>>> listReports(
            @RequestParam(value = "companyScope", required = false) String companyScope) {
        return ResponseEntity.ok(ApiResponse.success("Compliance reports retrieved successfully", auditService.listComplianceReports(companyScope)));
    }

    @GetMapping("/reports/{reportId}")
    public ResponseEntity<ApiResponse<ComplianceReportDto>> getReport(@PathVariable("reportId") String reportId) {
        return ResponseEntity.ok(ApiResponse.success("Compliance report retrieved successfully", auditService.getComplianceReport(reportId)));
    }

    @GetMapping("/reports/{reportId}/export")
    public ResponseEntity<String> exportReport(
            @PathVariable("reportId") String reportId,
            @RequestParam(value = "format", defaultValue = "JSON") String format) {
        String content = auditService.exportComplianceReport(reportId, format);
        MediaType mediaType = "CSV".equalsIgnoreCase(format) ? MediaType.TEXT_PLAIN : MediaType.APPLICATION_JSON;
        String filename = reportId + ("CSV".equalsIgnoreCase(format) ? ".csv" : ".json");
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .body(content);
    }

    private String extractPrimaryRole(Authentication authentication) {
        if (authentication == null || authentication.getAuthorities() == null || authentication.getAuthorities().isEmpty()) {
            return "ROLE_USER";
        }
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .findFirst()
                .orElse("ROLE_USER");
    }
}

