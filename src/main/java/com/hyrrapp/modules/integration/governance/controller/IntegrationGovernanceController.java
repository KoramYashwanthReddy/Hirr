package com.hyrrapp.modules.integration.governance.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.governance.dto.*;
import com.hyrrapp.modules.integration.governance.entity.IntegrationIntegrityVerificationRun;
import com.hyrrapp.modules.integration.governance.service.*;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/integrations/governance")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN', 'SECURITY_ADMIN', 'AUDIT_ADMIN', 'COMPLIANCE_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
public class IntegrationGovernanceController {

    private final IntegrationGovernanceAuditService auditService;
    private final IntegrationAuditIntegrityService integrityService;
    private final IntegrationSecurityEventMonitoringService securityMonitoringService;
    private final IntegrationCompliancePolicyService policyService;
    private final IntegrationRetentionService retentionService;
    private final IntegrationGovernanceReportingService reportingService;

    @GetMapping("/summary")
    public ResponseEntity<GovernanceSummaryDto> getSummary(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(value = "companyId", required = false) Long companyId
    ) {
        return ResponseEntity.ok(reportingService.getGovernanceSummary(principal, companyId));
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<Page<GovernanceAuditLogDto>> searchAuditLogs(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(value = "companyId", required = false) Long companyId,
            @ModelAttribute GovernanceAuditSearchRequest request
    ) {
        return ResponseEntity.ok(auditService.searchAuditLogs(principal, companyId, request));
    }

    @GetMapping("/audit-logs/{id}")
    public ResponseEntity<GovernanceAuditLogDto> getAuditLog(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(auditService.getAuditLogById(principal, id));
    }

    @PostMapping("/audit-logs/{id}/legal-hold")
    public ResponseEntity<GovernanceAuditLogDto> toggleLegalHold(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @RequestBody Map<String, Object> body
    ) {
        boolean hold = body.get("hold") != null && Boolean.parseBoolean(body.get("hold").toString());
        String justification = body.get("justification") != null ? body.get("justification").toString() : null;
        return ResponseEntity.ok(auditService.toggleLegalHold(principal, id, hold, justification));
    }

    @PostMapping("/integrity/verify")
    public ResponseEntity<IntegrityVerificationResultDto> verifyIntegrity(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(value = "companyId", required = false) Long companyId,
            @RequestParam(value = "scope", required = false) IntegrationScope scope
    ) {
        return ResponseEntity.ok(integrityService.verifyChainIntegrity(principal, companyId, scope));
    }

    @GetMapping("/integrity/history")
    public ResponseEntity<Page<IntegrationIntegrityVerificationRun>> getIntegrityHistory(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(value = "companyId", required = false) Long companyId,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(integrityService.getVerificationHistory(principal, companyId, pageable));
    }

    @GetMapping("/security-events")
    public ResponseEntity<Page<SecurityEventAlertDto>> getSecurityEvents(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(value = "companyId", required = false) Long companyId,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(securityMonitoringService.getSecurityEvents(principal, companyId, pageable));
    }

    @GetMapping("/policies")
    public ResponseEntity<List<CompliancePolicyDto>> getPolicies(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(value = "companyId", required = false) Long companyId
    ) {
        return ResponseEntity.ok(policyService.getPolicies(principal, companyId));
    }

    @GetMapping("/policies/{id}")
    public ResponseEntity<CompliancePolicyDto> getPolicy(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(policyService.getPolicyById(principal, id));
    }

    @PostMapping("/policies")
    public ResponseEntity<CompliancePolicyDto> createPolicy(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateCompliancePolicyRequest request
    ) {
        return ResponseEntity.ok(policyService.createPolicy(principal, request));
    }

    @PutMapping("/policies/{id}")
    public ResponseEntity<CompliancePolicyDto> updatePolicy(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @RequestBody UpdateCompliancePolicyRequest request
    ) {
        return ResponseEntity.ok(policyService.updatePolicy(principal, id, request));
    }

    @PostMapping("/policies/{id}/activate")
    public ResponseEntity<CompliancePolicyDto> activatePolicy(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(policyService.activatePolicy(principal, id));
    }

    @GetMapping("/retention/preview")
    public ResponseEntity<RetentionPreviewResponse> previewRetention(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(value = "companyId", required = false) Long companyId,
            @RequestParam(value = "retentionDays", defaultValue = "365") int retentionDays
    ) {
        return ResponseEntity.ok(retentionService.previewRetention(principal, companyId, retentionDays));
    }

    @PostMapping("/retention/execute")
    public ResponseEntity<RetentionExecutionDto> executeRetention(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(value = "companyId", required = false) Long companyId,
            @Valid @RequestBody ExecuteRetentionRequest request
    ) {
        return ResponseEntity.ok(retentionService.executeRetention(principal, companyId, request));
    }

    @GetMapping("/retention/history")
    public ResponseEntity<Page<RetentionExecutionDto>> getRetentionHistory(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(value = "companyId", required = false) Long companyId,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(retentionService.getExecutionHistory(principal, companyId, pageable));
    }

    @PostMapping("/reports/export")
    public ResponseEntity<byte[]> exportEvidence(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(value = "companyId", required = false) Long companyId,
            @Valid @RequestBody EvidenceExportRequest request
    ) {
        byte[] bytes = reportingService.exportEvidence(principal, companyId, request);
        String format = request.getFormat() != null ? request.getFormat().trim().toLowerCase() : "csv";
        String extension = "json".equals(format) ? "json" : "csv";
        MediaType mediaType = "json".equals(format) ? MediaType.APPLICATION_JSON : MediaType.parseMediaType("text/csv");
        String filename = "governance-evidence-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + "." + extension;

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(mediaType)
                .body(bytes);
    }
}
