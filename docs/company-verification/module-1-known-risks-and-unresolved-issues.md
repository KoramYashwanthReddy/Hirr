# Module 1: Known Risks and Unresolved Issues
## HirrApp — Company Verification & Onboarding System

This document outlines architectural risks, technical debt, and items intentionally deferred to later modules.

---

### 1. Identified Risks & Mitigations

| Risk Description | Severity | Impact | Mitigation Strategy |
| :--- | :--- | :--- | :--- |
| **Recruitment Action Leakage in Other Services** | Medium | Other recruitment services (e.g. direct candidate messaging, interview scheduling) might also require pre-approval gating similar to `CompanyJobServiceImpl`. | As recruitment modules are touched, systematically inject `CompanyAccessPolicyService.enforceRecruitmentAccess(companyId)`. |
| **Legacy `company_verifications` Table vs `company_verification_cases`** | Low | Older features use `company_verifications` while newer workflows use `company_verification_cases`. | Module 2 should establish `company_verification_cases` as the single authoritative aggregate and provide a migration/sync hook for legacy rows. |
| **Concurrent Reviewer Conflict** | Medium | Multiple compliance officers might review the same case simultaneously. | Optimistic locking (`@Version`) is defined on `company_verification_cases`. Module 6 (Reviewer Assignment) will implement explicit assignment locking with lease timeouts. |
| **DNS TXT Record Propagation Delay** | Low | External DNS propagation can take up to 24-48 hours during domain verification. | Module 5 will introduce asynchronous background polling with exponential backoff and webhook notifications. |

---

### 2. Intentionally Deferred Capabilities (Modules 2–32)
1. **Interactive Stage-by-Stage Form Wizard:** Deferred to Module 3 (Company Information & Business Profile Entry).
2. **Multipart Evidence Upload UI:** Deferred to Module 4 (Evidence Ingestion & Document Verification).
3. **Automated DNS TXT Checker:** Deferred to Module 5 (Domain Verification Engine).
4. **Hirr Reviewer Queue & Assignment UI:** Deferred to Module 6 (Reviewer Operations).
5. **Two-Way Clarification Messaging Portal:** Deferred to Module 8 (Clarifications & Correction Requests).
6. **PDF Compliance Certificate Generation:** Deferred to Module 10 (Verification Badge & Verification Attestation).
