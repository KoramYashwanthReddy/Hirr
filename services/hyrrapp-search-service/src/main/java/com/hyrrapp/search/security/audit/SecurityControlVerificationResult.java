package com.hyrrapp.search.security.audit;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Detailed verification outcome for an audited security control (Module 58).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SecurityControlVerificationResult {

    private String controlId;
    private String name;
    private SecurityControlCategory category;
    private String standardReference; // e.g. "OWASP ASVS v4.0.3 V4.1" or "OWASP Top 10 A01:2021"
    private SecurityComplianceLevel complianceLevel;
    private String verificationEvidence;
    private String responsibleComponent;
    private String notes;
}

