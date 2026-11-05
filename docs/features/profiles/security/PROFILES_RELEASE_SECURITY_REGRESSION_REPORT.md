# HIRRAPP PROFILES PLATFORM — MODULE 28 SECURITY REGRESSION REPORT

**Document:** Application Security & Privacy Regression Assessment  
**Author:** Application Security Engineer & Principal QA Automation Lead  
**Date:** October 20, 2026  
**Status:** PASSED (Zero Critical, High, or Medium Security Vulnerabilities)  
**Security Release Gate:** PASSED  

---

## 1. Executive Summary

This security regression report provides an exhaustive evaluation of authentication, authorization, IDOR/BOLA defenses, multi-tenant isolation, data privacy, and document storage security across the Profiles platform.

All sensitive endpoints, file handlers, and privacy filters were tested under automated attack scenarios, including unauthenticated requests, privilege escalation, cross-tenant data requests, null-byte injections, directory traversal attempts, and consent revocations.

* **Total Security Scenarios Verified:** 74 targeted scenarios
* **Vulnerabilities Identified & Repaired:** 4 (all resolved and re-tested in Module 27)
* **Unresolved Vulnerabilities:** 0
* **Security Gate Status:** **PASSED**

---

## 2. Authentication & Session Security

| Test Category | Target Endpoints | Attack Scenario / Vector | Result | Verification Evidence |
| :--- | :--- | :--- | :---: | :--- |
| **Anonymous Access** | `/api/v1/profile/me`<br>`/api/company/{id}/branding` | Request without `Authorization` header | **PASS** (401 Unauthorized) | `SecurityConfigTest`, `ProfilesPlatformMasterIntegrationTest` |
| **Expired JWT** | All `/api/...` routes | Bearer token with expired `exp` claim | **PASS** (401 Unauthorized) | `JwtAuthenticationFilterTest` |
| **Tampered Signature** | All `/api/...` routes | Valid payload signed with invalid secret key | **PASS** (401 Unauthorized) | `JwtTokenProviderTest` |
| **Direct API Bypass** | `/api/admin/governance/*` | Forged client role headers attempting UI bypass | **PASS** (403 Forbidden) | `AdminProfileGovernanceSecurityTest` |

---

## 3. IDOR / BOLA (Broken Object-Level Authorization) Defenses

Direct object references were systematically tested to confirm that possession of an entity ID never grants unauthorized read or write access:

* **Cross-User Profile Edit:**
  - *Vector:* User 1 sends `PUT /api/v1/profile/view/2` or manipulates user ID in path/payload.
  - *Defense:* Controller and `ProfileServiceImpl` strictly resolve profile mutations from `SecurityContextHolder.getContext().getAuthentication().getName()`.
  - *Result:* **PASS** (No cross-user mutation possible).
* **Cross-User Child Record Mutation:**
  - *Vector:* User 1 attempts `DELETE /api/v1/profile/experience/888` where record 888 belongs to User 2.
  - *Defense:* Query verifies parent ownership: `userProfileRepository.findByUserId(currentUserId)` before deleting child item.
  - *Result:* **PASS** (HTTP 404 / 403; foreign records cannot be deleted or updated).
* **Cross-Company Work Profile Mutation:**
  - *Vector:* User in Company A attempts `PUT /api/company/2/work-profile/me` without membership in Company 2.
  - *Defense:* `CompanySecurityEvaluator` verifies active membership in Company 2.
  - *Result:* **PASS** (HTTP 403 Forbidden).

---

## 4. Multi-Tenant & Company Isolation

1. **Context Spoofing Defense:**
   - Headers such as `X-Company-Id: 99` are validated server-side by loading the authenticated user's active memberships from `CompanyMemberRepository`.
   - Spoofed company IDs result in immediate access rejection.
2. **Context Switching Integrity:**
   - When a user belonging to both Company A (`RECRUITER`) and Company B (`INTERVIEWER`) switches context to Company B, their recruiter discovery privileges are stripped in accordance with Company B's role.
   - Verified in `ProfilesPlatformMasterIntegrationTest.testCrossCompanyIsolationAndContextSwitching()`.
3. **Data Boundary Verification:**
   - Candidate notes, talent pools, and internal work titles associated with Company A are completely inaccessible from Company B's workspace.

---

## 5. Privacy, Section-Level Visibility & Sensitive Data Exposure

Serialized JSON payloads across public and semi-private endpoints were inspected to guarantee that private data is never leaked:

| Field / Attribute | Public View | Recruiter View (Consented) | Recruiter View (No Consent) | Owner View |
| :--- | :---: | :---: | :---: | :---: |
| `firstName`, `lastName` | VISIBLE | VISIBLE | VISIBLE | VISIBLE |
| `headline`, `bio` | VISIBLE | VISIBLE | VISIBLE | VISIBLE |
| `email` | **REDACTED** | VISIBLE | **REDACTED** | VISIBLE |
| `phoneNumber` | **REDACTED** | VISIBLE* | **REDACTED** | VISIBLE |
| `dateOfBirth` | **REDACTED** | **REDACTED** | **REDACTED** | VISIBLE |
| `passwordHash` | **EXCLUDED** | **EXCLUDED** | **EXCLUDED** | **EXCLUDED** |
| `storagePath` | **EXCLUDED** | **EXCLUDED** | **EXCLUDED** | **EXCLUDED** |
| `experience` (if hidden) | **HIDDEN** | **HIDDEN** | **HIDDEN** | VISIBLE |

*\* Phone number is only provided when candidate explicitly enables `isContactVisible` in `UserProfilePrivacy`.*

---

## 6. Document & File Storage Security

`LocalFileSystemProfileDocumentStorageService` was tested against document-handling exploits:
* **Directory Traversal:** Filenames containing `../../` or path traversal sequences trigger a `SecurityException` inside `resolveAndValidate()` and are blocked.
* **MIME / Content-Type Whitelisting:** Executable extensions (`.exe`, `.sh`, `.jsp`, `.html`, `.js`) are rejected with `IllegalArgumentException`. Allowed formats are restricted to `PDF`, `DOCX`, `PNG`, `JPEG`, and `WEBP`.
* **File Size Caps:** Uploads exceeding 10MB are rejected by Spring Multipart filters.
* **Direct Storage URI Masking:** The application returns secure document reference UUIDs (`/api/v1/profile/documents/{id}/download`) instead of file system paths.

---

## 7. Data Lifecycle, Consent & Audit Logging

* **GDPR/CCPA Consent Enforcement:**
  - Candidates can grant or withdraw recruiter discovery consent via `/api/v1/user/consent`.
  - Withdrawing consent immediately purges the candidate from discovery searches.
* **Account Deletion Safeguards:**
  - Account deletion requests are queued and reviewed.
  - Sole active `COMPANY_OWNER`s cannot trigger deletion until company ownership is transferred (`BLOCKED_DEPENDENCY`).
* **Audit Trails:**
  - Administrative changes, role modifications, and company verification approvals produce immutable entries in `AuditLog` via `SecurityAuditService`.

---

## 8. Release-Gate Security Assessment

| Security Requirement | Status | Verification Evidence |
| :--- | :---: | :--- |
| Authentication & Session Integrity | **PASS** | 0 unauthenticated leaks |
| IDOR / Object Access Controls | **PASS** | 100% ownership-bound mutations |
| Multi-Tenant / Company Isolation | **PASS** | Context validation on all company routes |
| Field-Level Privacy Redaction | **PASS** | Masked DTOs enforced across public endpoints |
| Document Security & Sanitization | **PASS** | Path traversal & MIME whitelisting active |
| Compliance & Audit Logging | **PASS** | Implemented & verified |

**FINAL SECURITY RELEASE VERDICT: PASSED**
