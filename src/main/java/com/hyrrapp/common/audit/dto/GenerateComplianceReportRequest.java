package com.hyrrapp.common.audit.dto;

import lombok.*;

import java.time.Instant;
import java.util.Map;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GenerateComplianceReportRequest {
    private String reportType; // AUDIT_ACTIVITY, PRIVILEGED_ACCESS, COMPANY_ADMINISTRATION, EVIDENCE_INVENTORY, RETENTION_EXECUTION, INTEGRITY_VERIFICATION, COMPLIANCE_CONTROL_STATUS, SECURITY_EVENT_SUMMARY
    private String title;
    private Instant reportingPeriodStart;
    private Instant reportingPeriodEnd;
    private Long companyId;
    private String companyScope;
    private Map<String, Object> filters;
    @Builder.Default
    private String reportFormat = "JSON"; // JSON, CSV
}

