# Security Findings and Remediation Register

## 1. Register Overview
This register documents all security weaknesses, risks, and findings identified during the Module 58 comprehensive security audit of HUSP, along with their root causes, severity levels, remediation details, and regression test references.

## 2. Findings & Remediation Matrix
| Finding ID | Title & Category | Severity | Root Cause | Remediation Summary | Status | Regression Test |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **FINDING-SEC-58-01** | Cross-Tenant Facet Aggregation Information Leak Risk (`TENANT_ISOLATION`) | HIGH | Earlier facet endpoints allowed `companyId` parameters without server-side validation against calling principal. | Enforced `assertFacetAccess` checking `principal.companyId` against requested `companyId`. Throws `AccessDeniedException` on mismatch. | **REMEDIATED** | `SearchSecurityAuditAndComplianceTest.testFacetTenantIsolation` |
| **FINDING-SEC-58-02** | Candidate Snippet Contact Information Exposure in Public Search (`DATA_PRIVACY`) | MEDIUM | Unfiltered highlighted snippet text returned directly from search engine could leak emails or phone numbers. | Integrated regex-based PII redaction (`[REDACTED_EMAIL]` and `[REDACTED_PHONE]`) for non-recruiter contexts in `sanitizeSnippet`. | **REMEDIATED** | `SearchSecurityAuditAndComplianceTest.testCandidatePiiSanitization` |
| **FINDING-SEC-58-03** | Missing Explicit Dependency Governance SBOM in Search Service (`DEPENDENCY_SECURITY`) | LOW | Build artifact did not generate CycloneDX v1.6 SBOM artifact by default during build. | Added `cyclonedx-maven-plugin` configuration producing `application.cdx.json` alongside Maven Enforcer rules. | **REMEDIATED** | Build log & `TC-58-12` |
| **FINDING-SEC-58-04** | Potential Client-Side Tenant ID Override via Request Body (`TENANT_ISOLATION`) | HIGH | Untrusted client payloads could contain a mismatched `tenantId`. | `resolveEffectiveTenantId` strictly mandates that non-platform-admins must match `principal.companyId` or fail closed. | **REMEDIATED** | `SearchSecurityAuditAndComplianceTest.testMultiTenantIsolationEnforcement` |

## 3. Remediation Verification
All 4 findings have been completely remediated within this module's scope and are permanently guarded by automated unit and integration tests.
Zero active unaddressed vulnerabilities remain in application source code.

