# HirrApp Module 09 — Open Decisions & Risk Register

**Document Reference:** `docs/architecture/recruitment/module-09/module-09-open-decisions-and-risk-register.md`  
**Module ID:** Module 09  
**Module Name:** Recruitment Security, Tenant Isolation & Data Integrity Architecture  
**Phase:** Phase 2 — Database, Security & Core Engine Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal Application Security Architect & Enterprise Risk Consultant  

---

## 1. Upstream Decision Confirmation & Alignment

All eight foundational business decisions established in **Module 02** (`REC-001` through `REC-008`) remain fully verified, locked, and active. There are zero conflicting business rules.

---

## 2. Open Decisions Awaiting Business & Legal Approval

The following items are designated as **Open Decisions** that require formal corporate, legal, or commercial sign-off prior to production deployment:

| Decision ID | Domain & Scope | Proposed Default Specification | Stakeholder Approval Needed | Target Resolution Module |
| :--- | :--- | :--- | :--- | :---: |
| **OPEN-SEC-01** | **Statutory Data Retention Windows** | 2 years retention for rejected candidate applications and interview evaluations (to defend against EEOC/employment claims); 7 years for accepted offer and financial records. | Legal Counsel & Compliance Officer | Module 10 |
| **OPEN-SEC-02** | **Candidate Right-to-be-Forgotten Scope** | GDPR deletion request anonymizes candidate user account, email, and phone, but retains pseudonymized application transaction logs (`ANON_USER_8901`) with frozen resume deleted. | Data Protection Officer (DPO) | Module 23 |
| **OPEN-SEC-03** | **Recruitment Entitlement Quotas** | Free tier: 2 active jobs, 2 team seats; Pro tier: 10 active jobs, 10 seats, 100 AI parses/mo; Enterprise: Unlimited. | Commercial / Product Management | Module 22 |
| **OPEN-SEC-04** | **Background Check Vendor Disclosures** | Direct consent disclosure form presented to candidates prior to initiating third-party Checkr / FirstAdvantage checks. | Legal / HR Compliance | Module 20 |
| **OPEN-SEC-05** | **Executive Compensation View Permission** | Off-band / executive salary visibility restricted strictly to `COMPANY_OWNER` and board-level admin, hiding from standard recruiters. | Chief People Officer / HR Lead | Module 18 |

---

## 3. High-Priority Architectural Vulnerabilities & Design Gaps

Repository inspection uncovered four critical design defects in the current code that MUST be resolved in **Module 10 (Reliability, Integration & Implementation Governance)**:

| Vulnerability ID | Code Location | Description of Defect | Severity | Remediation Mandate for Module 10 |
| :--- | :--- | :--- | :---: | :--- |
| **GAP-SEC-01** | `UserPrincipal.java:34` | **Authority Flattening Privilege Escalation:** Authorities from all active companies are flattened into a single set in `UserPrincipal`. A user who is a Recruiter in Company A has `ROLE_RECRUITER` when calling Company B endpoints. | **CRITICAL** | Associate authorities with `(companyId, role)` tuples; mandate active tenant context verification on all role checks. |
| **GAP-SEC-02** | `TenantContextFilter.java:76` | **Incomplete Path Whitelist in Tenant Filter:** Method `isStrictTenantScopedPath` omits `/api/applications`, `/api/v1/applications`, `/api/interviews`, `/api/recruitment/decisions`, and `/api/offers`. Failed tenant resolution is swallowed. | **CRITICAL** | Expand `isStrictTenantScopedPath` to cover all recruitment routes; reject requests missing valid tenant context with HTTP 403. |
| **GAP-SEC-03** | `CustomUserDetailsService.java:44` | **Development Role Alias Bypass:** `resolveRoleOrAlias` matches "admin", "recruiter", etc. to find the first user with that role. | **CRITICAL** | Restrict this resolution strictly to `@Profile("test")` or `@Profile("dev")`; enforce hard compilation block in production profiles. |
| **GAP-SEC-04** | `HiringManagerController.java:382` | **Direct Entity State Mutation:** `makeHiringDecision` executes `application.setStatus(decision)` directly via entity setter rather than delegating to the lifecycle engine. | **HIGH** | Route all hiring decisions through `ApplicationStateEngineService` and publish `recruitment.decision.recorded.v1`. |

---

## 4. Limitations of Available Repository Evidence

In strict accordance with the mandatory operating rules:
1. **Third-Party Pre-Hire APIs:** External API schemas for Checkr and First Advantage could not be directly verified in repository dependencies; specifications are defined based on industry-standard REST webhooks.
2. **Cloud Storage Provider:** Actual bucket permissions (AWS S3 vs Google Cloud Storage) depend on deployment environment configurations (`application-prod.yml`); the architecture mandates pre-signed ephemeral URLs regardless of the underlying cloud provider.

---

**Next Artifact:** `module-09-completion-report.md`

