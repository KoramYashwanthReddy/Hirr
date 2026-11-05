package com.hyrrapp.search.security.audit;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Enterprise compliance and security verification audit report for HUSP (Module 58).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchSecurityComplianceReport {

    private String auditId;
    private LocalDateTime auditTimestamp;
    private String overallAuditStatus; // "PASS", "PARTIAL", "FAIL"
    private double complianceScorePercent;
    private String benchmarkStandard;  // e.g. "OWASP ASVS v4.0.3 Level 2"
    private Map<SecurityControlCategory, Long> controlsSummaryByCategory;
    private List<SecurityControlVerificationResult> controlResults;
    private List<SecurityAuditFinding> auditFindings;
    private List<String> remainingRisksAndLimitations;
}

