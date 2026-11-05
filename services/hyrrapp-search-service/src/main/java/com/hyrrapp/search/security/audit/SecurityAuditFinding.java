package com.hyrrapp.search.security.audit;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Finding identified during HUSP security audit and compliance verification (Module 58).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SecurityAuditFinding {

    private String findingId;
    private String title;
    private SecurityControlCategory category;
    private String severity; // "CRITICAL", "HIGH", "MEDIUM", "LOW", "INFORMATIONAL"
    private String affectedComponent;
    private String description;
    private String rootCause;
    private String remediationStatus; // "REMEDIATED", "MITIGATED", "ACCEPTED_RISK", "PENDING_INFRA"
    private String remediationSummary;
    private String regressionTestReference;
}

