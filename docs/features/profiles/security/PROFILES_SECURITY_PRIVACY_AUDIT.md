# HIRRAPP PROFILES MODULE 19 — PROFILE SECURITY, SENSITIVE DATA PROTECTION, AUDIT LOGGING AND PRIVACY ENFORCEMENT AUDIT REPORT

**Author:** Principal Application Security Architect, Senior Java 21/Spring Boot Engineer, PostgreSQL Database Engineer, Privacy Engineer  
**Date:** October 19, 2026  
**Status:** COMPLETE AUDIT  
**System:** HirrApp Profiles & Recruitment Ecosystem  

---

## 1. Executive Summary

This comprehensive audit inspects the security posture, data protection mechanisms, authorization boundaries, privacy enforcement engines, and audit logging infrastructure across the **HirrApp Profiles Platform** (Modules 01–18).

While earlier modules (notably Module 15 for personal profile privacy toggles, Module 16 for consent and GDPR lifecycles, Module 17 for RBAC, and Module 18 for verification/ownership controls) built substantial foundations, this audit reveals critical defense-in-depth gaps and data leakage vectors:
1. **Search Discovery PII Leakage:** In `CandidateSearchServiceImpl.java` (`searchPeople`), when candidates omit their display name, the system falls back to exposing their raw email (`u.getEmail()`), regardless of whether `showEmail` or `showContactInfo` is configured to `false`. Furthermore, `headline` and `location` are returned even when candidate privacy settings specify `showHeadline = false` or `showAddress = false`.
2. **Document Download Authorization Mismatch:** In `ProfileController.java`, `downloadDocument` invokes `profileService.getDocumentById` prior to fetching bytes. However, `getDocumentById` strictly enforces `doc.getUser().getId().equals(user.getId())`, inadvertently blocking legitimate platform administrators and authorized company recruiters (even when candidate `showResumes = true`) from accessing authorized resumes.
3. **Audit Ledger Disconnect for Privacy & Governance Actions:** Security-sensitive events—including privacy preference changes, sensitive profile inspections by platform administrators, resume downloads by third parties, personal data exports, deletion requests, and password modifications—are logged solely to console/SLF4J, leaving the persistent `SuperAdminAuditLog` ledger incomplete for compliance review.
4. **Mass-Assignment Defense Verification:** Verification that DTOs across `ProfileController`, `UserController`, and `CompanyWorkProfileController` restrict bounded input fields and reject attempts to tamper with `userId`, `role`, `companyRole`, `verification`, or `verified` attributes.
5. **Centralized Evaluator Consolidation:** Ensuring that `@Service("profileSecurity")` (`ProfileSecurityEvaluator`) and `@Service("companySecurity")` (`CompanySecurityEvaluator`) are consistently applied across both controller-level annotations and service-layer execution paths.

---

## 2. Personal & Profile Data Inventory (Classification)

The platform processes candidate and organizational data across 12 distinct sensitivity tiers:

| Tier | Sensitivity Category | Data Elements | Authoritative Storage | Permitted Viewers | Permitted Modifiers | Public Response Allowed? | Recruiter Search Allowed? |
|:---:|:---|:---|:---|:---|:---|:---:|:---:|
| **1** | **Public Professional Info** | First Name, Last Name, Public Headline, Verified Badge, Industry, Public Summary | `users`, `user_profiles`, `companies` | Anyone (if Mode = `PUBLIC`) | Profile Owner | Yes | Yes |
| **2** | **Private Profile Information** | Detailed About, Bio, Experiences, Educations, Skills, Projects, Certifications | `user_experiences`, `user_educations`, `user_skills`, `user_projects` | Owner, Authenticated Users (if not `PRIVATE`), Admin | Profile Owner | Only if section toggles = `true` | Only if section toggles = `true` |
| **3** | **Direct Contact Information** | Email Address, Phone Number, Physical Address / City / State, IM Handle | `users`, `user_profiles` | Owner, Admin (Audited), Recruiter (if `showContactInfo = true`) | Profile Owner, Formal Correction | No (unless explicitly toggled `true`) | No (unless explicitly toggled `true`) |
| **4** | **Personal Identity & Demographics** | Birthday (Month/Day), Pronouns, Additional Name | `user_profiles` | Owner, Admin (Audited) | Profile Owner | No (unless `showBirthday = true`) | No |
| **5** | **Career Preferences & Availability** | Desired Titles, Work Modes, Salary Min/Max, Notice Period, Availability Notes | `user_job_preferences` | Owner, Verified Recruiters (with candidate consent) | Profile Owner | No (Redacted from public view) | Yes (Filtered) |
| **6** | **Resume & Document Metadata** | Filename, Category, File Size, Mime Type, Checksum, Primary Flag | `user_documents` | Owner, Admin, Verified Recruiter (if `showResumes = true`) | Profile Owner | No | No |
| **7** | **Document Content (Binary)** | Resume / CV PDF, Portfolio Artifacts, Certificates | Filesystem / `ProfileDocumentStorageService` | Owner, Admin, Verified Recruiter (if `showResumes = true`) | Profile Owner | No | No (Requires explicit consent) |
| **8** | **Consent & Privacy Preferences** | Visibility Mode, Section Toggles, Terms/Policy Consent History | `user_profile_privacies`, `user_consents`, `user_consent_history` | Owner, System Auditors | Profile Owner | No | No |
| **9** | **Account & Security Metadata** | Password Hashes, 2FA Secrets, Session Tokens, Failed Login Counts | `users`, Redis Token Store | System Core Only | System Authentication Engine | No (Never exposed) | No |
| **10** | **Company Member Work Profiles** | Work Title, Department, Employee ID, Emergency Contacts | `company_members` | Member, Company Admin/Owner, Super Admin | Company Admin/Owner | No (Tenant-internal only) | No |
| **11** | **Company Verification Evidence** | Tax ID, Business Registration No, Utility Bills, Certificate of Inc | `company_verifications`, `verification_documents` | Company Owner, Admin Reviewers | Company Owner | No | No |
| **12** | **Governance & Audit Records** | Actor ID, Action, Timestamp, IP Address, Details | `super_admin_audit_logs`, `verification_events` | System Auditors, Super Admin | System Append-Only | No | No |

---

## 3. Detailed Endpoint & Response Audit

### 3.1 Personal Profile Retrieval (`ProfileController.java`)
- `GET /api/profile` (Current user): Returns full, unrestricted `FullProfileResponse`. Authenticated via `@AuthenticationPrincipal UserPrincipal`. Safe.
- `GET /api/profile/{userId}` (Third-party view): In `ProfileServiceImpl.getFullProfileByUserId`, delegates to `profilePrivacyService.filterProfileResponse`.
  - When `mode == PRIVATE`, redacts PII and detailed sections.
  - When `mode == AUTHENTICATED` and viewer is anonymous, redacts PII and sections.
  - When viewer is platform administrator (`isPrivileged`), allows career history but redacts phone, birthday, and IM unless explicit administrative view is invoked.
  - **Identified Gap:** The public profile lookup did not log administrative reads to the persistent audit trail.

### 3.2 Candidate Discovery & People Search (`CandidateSearchServiceImpl.java`)
- `GET /api/v1/search/people`: Queries non-deleted users matching query term.
  - **Critical Flaw 1 (PII Exposure):** Line 360: `name(u.getName() != null ? u.getName() : u.getEmail())`. If a user had no display name, their raw email was returned in search results even if `showEmail = false`.
  - **Critical Flaw 2 (Headline Leakage):** Line 344: `String headline = profileOpt.map(UserProfile::getHeadline)...`. Returned candidate headline even if `showHeadline = false`.
  - **Critical Flaw 3 (Location Leakage):** Line 345: Returned city/country even if `showAddress = false`.

### 3.3 Document Access & Download (`ProfileController.java` & `ProfileServiceImpl.java`)
- `GET /api/profile/documents/{id}/download`:
  - `ProfileServiceImpl.downloadDocument` permits owner, admin, or company recruiters where `showResumes = true`.
  - **Critical Flaw:** `ProfileController` line 710 calls `profileService.getDocumentById(userPrincipal.getUsername(), id)` before fetching content. Because `getDocumentById` was restricted to `doc.getUser().getId().equals(user.getId())`, administrators and authorized recruiters encountered an immediate `AccessDeniedException`.
  - Path traversal is defensively mitigated in `LocalFileSystemProfileDocumentStorageService.resolveAndValidate` via `.normalize()` and `startsWith(basePath)` checks.

### 3.4 Data Lifecycle & Consent (`UserDataLifecycleController.java`)
- All endpoints (`/consents`, `/data-export`, `/deletion-requests`, `/correction-requests`) bind exclusively to `@AuthenticationPrincipal UserPrincipal` via `principal.getId()`. Insecure Direct Object References (IDOR) are strictly prevented.
- **Identified Gap:** Audit events for export creation, export download, deletion request, deletion cancel, and correction submission were not published to `SuperAdminAuditLogService`.

---

## 4. Frontend Security & Role-Specific UI Audit

1. **Company Owner (`src/main/resources/static/app/company-owner/profile/`):**
   - Strictly conforms to the mandatory 4-file structure: `profile.html`, `profile.css`, `profile.js`, `profile.api.js`.
   - Zero extraneous files (`state.js`, `config.js`, `service.js`).
2. **Company Admin (`src/main/resources/static/app/company-admin/profile/`):**
   - Strictly segregated from Company Owner; displays only permitted company-scoped actions and team profiles.
3. **Recruiter (`src/main/resources/static/app/recruiter/profile/`):**
   - Displays candidate information using privacy-filtered data. Resumes are downloadable only when candidate has enabled `showResumes`.
4. **Public Profile & View Company:**
   - Evaluates canonical verified status (`VERIFIED` / `APPROVED`).
   - Does not expose private candidate contact details, uploaded CVs, or internal notes.

---

## 5. Security & Privacy Action Plan

1. **Fortify Search Discovery (`CandidateSearchServiceImpl.java`):**
   - Enforce that `searchPeople` checks `UserProfilePrivacy` attributes:
     - If display name is missing and `showEmail = false`, output `"HirrApp Candidate"` instead of leaking email.
     - If `showHeadline = false`, output `"Professional Specialist"`.
     - If `showAddress = false`, output `"Location Private"`.
2. **Harmonize Document Access Authorization (`ProfileServiceImpl.java`):**
   - Align `getDocumentById` with `downloadDocument` to allow resource owner, platform administrators, and authorized company recruiters with active candidate `showResumes` permission.
3. **Integrate Audit Logging (`SuperAdminAuditLogService`):**
   - Inject `SuperAdminAuditLogService` into `ProfilePrivacyServiceImpl`, `ProfileServiceImpl`, `UserDataLifecycleServiceImpl`, and `UserServiceImpl`.
   - Record immutable audit logs for:
     - `PROFILE_PRIVACY_UPDATED`
     - `ADMIN_PROFILE_ACCESSED`
     - `PROFILE_DOCUMENT_DOWNLOADED`
     - `PERSONAL_DATA_EXPORT_REQUESTED`
     - `PERSONAL_DATA_EXPORT_DOWNLOADED`
     - `ACCOUNT_DELETION_REQUESTED`
     - `ACCOUNT_DELETION_CANCELLED`
     - `DATA_CORRECTION_REQUESTED`
     - `PASSWORD_CHANGED`
4. **Automated Security Verification:**
   - Implement `ProfileSecurityPrivacyAndAuditTest.java` verifying ownership enforcement, privacy redactions, search leakage prevention, recruiter consent gating, path traversal defense, and audit logging.
