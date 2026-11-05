package com.hyrrapp.search.security.audit;

import com.hyrrapp.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administrative controller for HUSP search security audits and compliance verification.
 * Restricted strictly to platform administrators (ROLE_ADMIN, ROLE_SUPERADMIN, ROLE_SUPER_ADMIN).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/admin/security/audit")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")
public class SearchSecurityAuditAdminController {

    private final SearchSecurityAuditService auditService;

    /**
     * Retrieves the latest security audit and compliance verification report.
     */
    @GetMapping("/report")
    public ResponseEntity<ApiResponse<SearchSecurityComplianceReport>> getSecurityAuditReport() {
        log.info("Generating HUSP search security audit and compliance report");
        SearchSecurityComplianceReport report = auditService.executeSecurityAudit();
        return ResponseEntity.ok(ApiResponse.success("Security audit report generated successfully", report));
    }

    /**
     * Triggers an on-demand security audit scan and returns the compiled report.
     */
    @PostMapping("/scan")
    public ResponseEntity<ApiResponse<SearchSecurityComplianceReport>> runSecurityAuditScan() {
        log.info("Triggering on-demand HUSP search security audit scan");
        SearchSecurityComplianceReport report = auditService.executeSecurityAudit();
        return ResponseEntity.ok(ApiResponse.success("Security audit scan completed successfully", report));
    }
}

