# HirrApp — Module 03 Deliverable D: Security, Authorization & Tenant Isolation Audit

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 03 — Non-Destructive Repository, Database & Migration Audit
- **Deliverable:** Deliverable D — Security, Multi-Tenancy & Authorization Audit
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Audit Date:** October 2026
- **Auditor Role:** DevSecOps Engineer, Security Architect
- **Status:** APPROVED / CANONICAL AUDIT EVIDENCE

### Executive Overview
This audit evaluates HirrApp's security architecture, tenant isolation mechanisms, role-based authorization rules, and candidate privacy controls across the recruitment lifecycle.

Key security findings:
1. **Stateless Authentication:** Spring Security and JJWT provide robust stateless token authentication, correlation tracking, and request rate limiting.
2. **Tenant Scoping:** The multi-tenant strategy relies on shared database tables with tenant discriminator columns (`company_id`). The authoritative boundary enforcement is managed via `CompanyAccessPolicyService`.
3. **Critical Tenant Boundary Risk:** Certain REST endpoints under `/api/applications/**` rely on generic `authenticated()` rules in `SecurityConfig`, requiring every downstream service method to rigorously call `companyAccessPolicyService.enforceRecruitmentAccess()`. Any omitted call introduces an Insecure Direct Object Reference (IDOR) risk.
4. **Candidate Privacy & Blind Review Gaps:** Full candidate personally identifiable information (PII) including name, email, phone number, and current employer is exposed indiscriminately to interviewers prior to scorecard submission, presenting bias risks during initial evaluations.

---

## 2. Authentication & Identity Architecture

### 2.1 JWT Token Architecture & Lifecycles
- **Implementation:** `JwtAuthenticationFilter` (`com/hyrrapp/config/JwtAuthenticationFilter.java`), `JwtTokenProvider` (`com/hyrrapp/config/JwtTokenProvider.java`).
- **Signature Algorithm:** HMAC-SHA512 (`HS512`) with strong externalized secret key.
- **Claims Extracted:** Subject (`username`/`email`), User ID, Authorities/Roles, Active Tenant/Company ID.
- **Session Model:** Purely stateless. Revocation is backed by a Redis-based token blocklist.
- **Security Audit Finding:** COMPLIANT. Token issuance, validation, and claims extraction adhere to modern OWASP security practices.

### 2.2 Security Configuration & Route Matchers
Inspected from `src/main/java/com/hyrrapp/config/SecurityConfig.java`:
- `/api/recruiter/**` -> Enforced to `hasAnyRole("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER")` (Line 184)
- `/api/hiring-manager/**` -> Enforced to `hasAnyRole("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "HIRING_MANAGER")` (Line 185)
- `/api/interviewer/**` -> Enforced to `hasAnyRole("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "HIRING_MANAGER", "INTERVIEWER")` (Line 186)
- `/api/applications/**` -> Generic `authenticated()` (Line 189)
- `/api/interviews/**` -> Generic `authenticated()` (Line 190)

**Security Observation on Generic Matchers:** Because `/api/applications/**` and `/api/interviews/**` are accessible to any authenticated principal (including candidates with `ROLE_USER`), authorization checks must be strictly applied at the method level (using `@PreAuthorize` or explicit `CompanyAccessPolicyService` assertions).

---

## 3. Multi-Tenancy & Tenant Isolation Verification

### 3.1 Tenant Isolation Architecture
HirrApp operates a **pooled multi-tenant database model**. All tenants share the same PostgreSQL schema, with row-level segregation enforced by `company_id` columns across `job_applications`, `job_postings`, `recruitment_stages`, and `job_screening_criteria`.

### 3.2 The Authoritative Gate: `CompanyAccessPolicyService`
- **Location:** `com/hyrrapp/modules/company/service/CompanyAccessPolicyService.java`
- **Key Enforcement Methods:**
  - `enforceRecruitmentAccess(Long companyId)` — Asserts the target company has an approved, active recruitment subscription.
  - `enforceRecruitmentAccess(Long companyId, String capability)` — Enforces capability entitlement (e.g., pipeline automation, premium analytics).
  - `enforceCompanyMembership(Long companyId, CompanyRole... allowedRoles)` — Verifies the actor belongs to the company with the required operational role.
  - `enforceRecruitmentAccess(Long companyId, String userEmail, String capability)` — Contextual user-plus-tenant capability validation.
- **Audit Finding:** EXCELLENT. Centralized enforcement ensures consistent company status checks and membership validation.

### 3.3 Potential IDOR & Horizontal Privilege Risks
1. **Direct ID Access in Application Details:** In `JobApplicationController.getApplicationById(Long id)`, if the service method only queries by application ID without verifying that `application.companyId == userPrincipal.companyId` (or `application.userId == userPrincipal.id` for candidates), an attacker could enumerate applications across rival companies.
2. **Missing `company_id` on `interviews` Table:** The `interviews` table does not store `company_id` directly, requiring an inner join on `job_applications` to determine tenant ownership. Any query failing to perform this join risks cross-tenant exposure.
3. **Remediation Action:** Audit all repository methods in Module 26 and Module 27 to ensure query predicates bind `companyId` parameters unconditionally for recruiter queries.

---

## 4. Candidate Privacy, Data Protection & Blind Review

### 4.1 Candidate PII Exposure Assessment
- **Current Behavior:**
  When interviewers fetch `/api/interviewer/interviews/{id}`, the response payload includes full candidate contact information (email, phone, address, portfolio links, and unredacted resume text).
- **Compliance & Fair Hiring Risk:**
  - Exposes demographic identifiers (names, graduation years, universities) that can introduce unconscious bias prior to technical evaluation.
  - Exposes personal contact details to interviewers who do not require outreach privileges.
- **Audit Finding:** GAPS IDENTIFIED. HirrApp lacks a configurable "Blind Screening / Anonymized Review" mode.

### 4.2 Candidate Right-to-Erasure (GDPR / CCPA)
- **Current Behavior:**
  Candidate applications have foreign key constraints (`ON DELETE SET NULL` or `CASCADE`) across audit logs and submission ledgers. No automated data anonymization pipeline exists to scrub candidate PII upon request while preserving recruitment metric aggregates (e.g. time-to-hire statistics).
- **Remediation Action:** Introduce candidate privacy anonymization services in Module 47 (Candidate Privacy & Data Governance).

---

## 5. Security Remediation Action Plan

| ID | Vulnerability / Gap | Affected Layer | Severity | Remediation Roadmap Target |
| :--- | :--- | :--- | :--- | :--- |
| **SEC-01** | Generic `/api/applications/**` permit all authenticated users | `SecurityConfig` / Controllers | HIGH | Add method-level `@PreAuthorize` across all application endpoints (Module 26). |
| **SEC-02** | Absence of `company_id` on `interviews` table | PostgreSQL Schema / Entity | MEDIUM | Add `company_id` column and index via `V91_1` forward migration (Module 04 / 25). |
| **SEC-03** | Lack of Blind Review / Candidate PII Redaction | DTOs & Services | MEDIUM | Implement `BlindReviewProjectionDto` masking name/email for interviewers (Module 27). |
| **SEC-04** | Missing Automated Candidate Data Erasure / Scrubbing | Candidate / Privacy Service | MEDIUM | Build GDPR-compliant candidate PII scrubbing routine in Module 47. |
| **SEC-05** | Sensitive Compensation Notes Stored as Unencrypted Text | `job_applications.notes` | MEDIUM | Encrypt sensitive compensation and internal review notes at rest (Module 31). |
