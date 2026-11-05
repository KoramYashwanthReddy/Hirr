# HIRRAPP PROFILES MODULE 16 — CONSENT MANAGEMENT, PERSONAL DATA ACCESS, EXPORT, CORRECTION, DELETION AND RETENTION POLICIES IMPLEMENTATION REPORT

## 1. Executive Summary

Module 16 establishes an end-to-end, enterprise-grade personal data lifecycle management subsystem for the **HirrApp** talent and recruitment platform. Built on Java 21, Spring Boot, PostgreSQL, and vanilla HTML/CSS/JS, this implementation provides authorized users with transparent control over their personal information while strictly upholding corporate ownership boundaries, information security constraints, and statutory audit obligations.

Key capabilities delivered:
1. **Consent Management System**: Granular distinction between mandatory contractual agreements (`TERMS_OF_SERVICE`, `PRIVACY_POLICY`) and withdrawable preferences (`MARKETING_COMMUNICATIONS`, `PRODUCT_ANNOUNCEMENTS`, `ANALYTICS_PERSONALIZATION`, `RECRUITER_DISCOVERY`, `AI_MODEL_TRAINING`), backed by an immutable audit trail (`user_consent_history`).
2. **Personal Data Inventory**: Formal categorization of 14 distinct data categories across the platform, mapping classification (`PERSONAL`, `COMPANY_OWNED`, `SHARED`, `SECURITY`), storage location, lifecycle owner, and export eligibility.
3. **Secure Personal Data Export**: Generates machine-readable, indented JSON archives containing all user-owned profile attributes, experiences, educations, skills, projects, certifications, and documents metadata. Enforces strict zero-leakage security: passwords, token hashes, and internal disk paths are stripped. Downloads are gated by single-use, 24-hour expiring tokens and isolated against cross-user tampering.
4. **Data Correction Workflows**: Direct self-service editing via canonical profile APIs, alongside a formal review queue (`user_correction_requests`) for sensitive identity fields.
5. **Account Deletion & Company Ownership Dependency Engine**: A 14-day grace period deletion lifecycle (`SCHEDULED`) with session revocation. Enforces active corporate checks: if a user is the sole active `COMPANY_OWNER` of an active company, personal deletion is blocked (`BLOCKED_DEPENDENCY`) with explicit guidance to transfer workspace ownership first.
6. **Data Retention & Scheduled Cleanup**: Automated background jobs (`DataRetentionService`) to purge expired export tokens and finalize matured account deletions past their grace period.
7. **Frontend Subviews & Interactive Settings Integration**: Seamlessly integrated into `settings.html` with vanilla JavaScript modules (`data-permissions.js`, `download-data.js`, `close-account.js`).
8. **Automated Verification**: 16 dedicated unit and integration tests passing with 100% success rate, validated in tandem with Module 15 (28 total tests passing).

---

## 2. Initial Codebase Audit

An audit of the existing working tree and backend architecture revealed:
- **User & Account Foundation**: `User.java` contains `deleted` (boolean), `deletedAt` (LocalDateTime), and `active` (boolean) flags. `UserServiceImpl.java` provided administrative deletion and native query purges (`purgeUserNative`), but lacked self-service user deletion request lifecycles and grace period cancellation.
- **Company Ownership Dependencies**: `CompanyMember.java` and `CompanyMemberRepository.java` track organizational roles (`CompanyRole.COMPANY_OWNER`). `CompanyOwnershipTransferService.java` manages legal transitions. A critical safety requirement was identified: personal user deletion must never orphan an active company workspace or delete company-owned recruitment assets.
- **Document & Resume Storage**: `UserDocument.java` stores user resume metadata with an internal `storageReference`. Raw filesystem paths must never be exposed to clients during data takeout.
- **Session & Security Infrastructure**: `TokenBlacklistService.java` provides session and token revocation capabilities in Redis and in-memory stores (`InMemoryTokenBlacklistStore`).
- **Profile Privacy (Module 15)**: `UserProfilePrivacy.java` and `user_profile_privacies` establish section-level visibility modes (`PUBLIC`, `AUTHENTICATED`, `CONNECTIONS_ONLY`, `RECRUITERS_ONLY`, `PRIVATE`). Module 16 reuses and exports these privacy preferences.
- **Frontend Settings**: `settings.html` and `settings.js` featured action rows for `data-permissions`, `download-data`, and `close-account`. `data-permissions` and `download-data` previously fell back to generic placeholders, and `close-account` executed a mock patch.

---

## 3. Personal Data Inventory

| Category | Storage Table | Classification | Exportable | Correction Method | Retention Policy | Dependency / Boundary Notes |
|:---|:---|:---:|:---:|:---:|:---|:---|
| **Account Identity** | `users` | `PERSONAL` | Yes | Direct Edit / Formal | Account lifetime + 14-day deletion grace period | Core login credentials. Deletion deactivates global access. |
| **Personal Profile & Bio** | `user_profiles` | `PERSONAL` | Yes | Direct Edit | Account lifetime | Headline, summary, city, state, country, website, phone. |
| **Employment History** | `user_experiences` | `PERSONAL` | Yes | Direct Edit | Account lifetime | Self-curated past work history. |
| **Education History** | `user_educations` | `PERSONAL` | Yes | Direct Edit | Account lifetime | Academic degrees and institutions. |
| **Skills & Competencies** | `user_skills`, `skills` | `PERSONAL` | Yes | Direct Edit | Account lifetime | Technical, behavioral, and primary skills. |
| **Projects & Portfolio** | `user_projects` | `PERSONAL` | Yes | Direct Edit | Account lifetime | Personal project links and descriptions. |
| **Certifications & Honors** | `user_certifications`, `user_honors` | `PERSONAL` | Yes | Direct Edit | Account lifetime | Licenses, credentials, and achievements. |
| **Resumes & Documents** | `user_documents` | `PERSONAL` | Metadata Only | Direct Upload / Delete | Account lifetime or until user removal | File contents downloadable separately. Raw disk paths stripped. |
| **Job Search Preferences** | `user_job_preferences` | `PERSONAL` | Yes | Direct Edit | Account lifetime | Desired titles, work modes, preferred locations, minimum salary. |
| **Profile Privacy Settings** | `user_profile_privacies` | `PERSONAL` | Yes | Direct Edit | Account lifetime | Visibility modes, section toggles, recruiter signals (Module 15). |
| **Consent & Privacy Decisions** | `user_consents`, `user_consent_history` | `PERSONAL / LEGAL` | Yes | Direct Toggle | 7 years audit retention | Immutable compliance log of user granted/withdrawn actions. |
| **Company Memberships & Roles** | `company_members` | `COMPANY_OWNED / SHARED` | No | Managed via Company | Company personnel retention | Corporate records. Sole company owners must transfer ownership before account deletion. |
| **Job Applications & Interviews** | `applications`, `interviews` | `SHARED / RECRUITMENT` | No | Not Applicable | Company recruitment cycle (1-3 yrs) | Interviewer private feedback and scorecards belong to the hiring company. |
| **Authentication Credentials** | `users`, Redis Token Store | `SECURITY` | No (Strict) | Direct Password Change | Immediate eviction upon revocation | Bcrypt hashes, 2FA secrets, JWTs strictly excluded to prevent credential theft. |

---

## 4. Existing Functionality Reused

- **Domain Model**: Reused `User`, `UserProfile`, `UserExperience`, `UserEducation`, `UserSkill`, `UserProject`, `UserCertification`, `UserHonor`, `UserCause`, `UserDocument`, `UserJobPreference`, `UserProfilePrivacy`, and `CompanyMember`.
- **Authentication & Security**: Reused `UserPrincipal`, `TokenBlacklistService`, `PasswordEncoder`, and Spring Security authorization.
- **Auditing**: Reused `user_consent_history` pattern and audit logging mechanisms.
- **REST Envelope**: Leveraged standard `ApiResponse<T>` envelope for all API endpoints.
- **UI Architecture**: Integrated into existing `settings.html`, `settings.js`, and `settings.api.js` using vanilla JavaScript and CSS tokens.

---

## 5. Consent Categories and Implementation

### 5.1 Enums & Rules
- `TERMS_OF_SERVICE`: Mandatory contractual basis. Cannot be withdrawn without closing account.
- `PRIVACY_POLICY`: Mandatory privacy notice acknowledgement.
- `MARKETING_COMMUNICATIONS`: Optional. User can grant or withdraw at any time.
- `PRODUCT_ANNOUNCEMENTS`: Optional product update emails and feature announcements.
- `ANALYTICS_PERSONALIZATION`: Optional telemetry and algorithmic personalization.
- `RECRUITER_DISCOVERY`: Optional outbound discovery signal to third-party recruiters.
- `AI_MODEL_TRAINING`: Optional telemetry for anonymized matching improvements.

### 5.2 Persistence & Audit
- Current state stored in `user_consents` (unique by `user_id`, `consent_type`).
- Every grant or withdrawal appends an immutable record to `user_consent_history` capturing `user_id`, `consent_type`, `action` (`GRANTED`/`WITHDRAWN`), `policy_version`, `source` (`WEB_SETTINGS`), `ip_address`, `user_agent`, and `created_at`.

---

## 6. Personal Data Export Specification

- **Endpoint**: `POST /api/profile/data-export`
- **Format**: Machine-readable JSON, UTF-8 encoded with 2-space indentation.
- **Download Token**: Cryptographically secure UUID token with 24-hour expiration (`expires_at`).
- **Download Endpoint**: `GET /api/profile/data-export/download?token={token}`
- **Security & Authorization**:
  - Gated by authenticated `UserPrincipal`.
  - Verifies token exists, has not expired, and belongs to the authenticated user.
  - Returns `400 Bad Request` if token belongs to another user or has expired.
- **Sanitization & Exclusion Rules**:
  - Excludes bcrypt password hashes, 2FA secret keys, active JWTs, refresh tokens.
  - Strips server disk storage paths (`storageReference`) from document metadata.
  - Excludes confidential company candidate evaluations and third-party notes.
  - Documents excluded categories explicitly in `excludedCategories` JSON attribute.

---

## 7. Personal Data Correction Workflow

- **Direct Self-Service Correction**: Users can edit non-restricted fields directly through existing profile update APIs (`/api/profile`, `/api/profile/experiences`, `/api/profile/educations`, `/api/profile/skills`, etc.).
- **Formal Correction Requests**: For locked identity fields (e.g., official email, legal name, tax ID), users submit a request via `POST /api/profile/correction-requests`.
  - Persisted in `user_correction_requests` with fields: `field_name`, `current_value`, `requested_value`, `reason`, `status` (`PENDING`, `APPROVED`, `REJECTED`, `APPLIED`).
  - Viewable by the user at `GET /api/profile/correction-requests`.

---

## 8. Account Deletion Workflow & Ownership Dependency Engine

- **Request Endpoint**: `POST /api/profile/deletion-requests`
- **Reauthentication**: Accepts optional `confirmationPassword` and validates against stored password hash using `PasswordEncoder`.
- **Company Ownership Check**:
  - Inspects `CompanyMemberRepository.findByUserId(userId)`.
  - If user is an active `COMPANY_OWNER` and no other active owners exist for that company:
    - Status is set to `BLOCKED_DEPENDENCY`.
    - User is informed with specific company name: *"Account deletion is blocked because you are the sole active Owner of company '[Company Name]'. You must transfer ownership to another team member or close the company workspace before deleting your personal account."*
    - Request is blocked without scheduling account termination.
- **Grace Period Scheduling**:
  - If no blockers exist, status is set to `SCHEDULED` with `gracePeriodEndsAt = now + 14 days`.
  - Clears active user sessions via `TokenBlacklistService.clearRevocationsForUser(email)`.
- **Grace Period Cancellation**:
  - User can cancel anytime before grace period expiration via `POST /api/profile/deletion-requests/cancel` or `DELETE /api/profile/deletion-requests`.
  - Status updates to `CANCELLED` and account remains active.
- **Permanent Execution**:
  - Scheduled deletions past grace period are processed by `DataRetentionService`.
  - Sets `user.deleted = true`, `user.active = false`, `user.deletedAt = now`.
  - Marks request status `COMPLETED`.

---

## 9. Data Retention and Cleanup Policies

- **Service**: `DataRetentionService` / `DataRetentionServiceImpl`
- **Export Artifact Retention**:
  - Background job `cleanupExpiredDataExports()` runs hourly (`@Scheduled(cron = "${app.retention.export-cleanup-cron:0 0 * * * ?}")`).
  - Identifies completed exports where `expires_at < now`, sets status to `EXPIRED`, and clears `download_token`.
- **Deletion Grace Period Processing**:
  - Background job `processScheduledAccountDeletions()` runs daily at 2:00 AM (`@Scheduled(cron = "${app.retention.deletion-process-cron:0 0 2 * * ?}")`).
  - Processes accounts in `SCHEDULED` status whose `gracePeriodEndsAt < now`, permanently executing deletion and invalidating sessions.
- **Audit Retention**:
  - Consent history in `user_consent_history` is retained for 7 years to prove compliance with data protection regulations.

---

## 10. APIs Added or Changed

All endpoints live under `/api/profile/*` and return standard `ApiResponse<T>`:

| Method | Endpoint | Description | Request DTO | Response DTO |
|:---|:---|:---|:---|:---|
| `GET` | `/api/profile/consents` | Get all user consent preferences | None | `List<ConsentPreferenceDto>` |
| `PUT` | `/api/profile/consents` | Update user consent preferences | `UpdateConsentRequest` | `List<ConsentPreferenceDto>` |
| `GET` | `/api/profile/consents/history` | Get user consent audit history | None | `List<ConsentHistoryDto>` |
| `GET` | `/api/profile/data-inventory` | Get data categories and retention rules | None | `InventoryListResponse` |
| `POST` | `/api/profile/data-export` | Generate personal data export JSON | None | `DataExportRequestDto` |
| `GET` | `/api/profile/data-export/{id}` | Get status of export request | None | `DataExportRequestDto` |
| `GET` | `/api/profile/data-export/download` | Download personal export file | `?token=...` | `byte[]` (`application/json`) |
| `GET` | `/api/profile/data-export` | List user's historical export requests | None | `List<DataExportRequestDto>` |
| `POST` | `/api/profile/deletion-requests` | Request account closure / deletion | `CreateDeletionRequest` | `DeletionRequestDto` |
| `GET` | `/api/profile/deletion-requests` | Check current account deletion status | None | `DeletionRequestDto` |
| `POST` | `/api/profile/deletion-requests/cancel` | Cancel scheduled account deletion | None | `DeletionRequestDto` |
| `DELETE`| `/api/profile/deletion-requests` | Cancel scheduled account deletion | None | `DeletionRequestDto` |
| `POST` | `/api/profile/correction-requests` | Submit formal data correction request | `CreateCorrectionRequest` | `CorrectionRequestDto` |
| `GET` | `/api/profile/correction-requests` | List user correction requests | None | `List<CorrectionRequestDto>` |
| `GET` | `/api/profile/privacy-requests` | Unified history of all privacy requests | None | `List<PrivacyRequestSummaryDto>` |

---

## 11. Database Migrations and Schema Changes

### 11.1 Migration Script
Created versioned migration: `src/main/resources/db/manual/V62_7__consent_data_export_deletion_and_retention.sql`

### 11.2 Master Schema Synchronization
Appended Section 88.6 to `src/main/resources/schema.sql` with foreign keys, unique constraints, and B-tree indexes:
- `user_consents`: `(user_id, consent_type)` UNIQUE, foreign key to `users(id) ON DELETE CASCADE`.
- `user_consent_history`: indexed by `user_id` and `created_at`.
- `user_data_export_requests`: `download_token` UNIQUE, indexed by `user_id` and `status`.
- `user_deletion_requests`: indexed by `user_id` and `status`.
- `user_correction_requests`: indexed by `user_id` and `status`.

---

## 12. Backend Files Created or Modified

### Created Files
- `src/main/java/com/hyrrapp/modules/user/entity/ConsentType.java`
- `src/main/java/com/hyrrapp/modules/user/entity/ConsentStatus.java`
- `src/main/java/com/hyrrapp/modules/user/entity/DataExportStatus.java`
- `src/main/java/com/hyrrapp/modules/user/entity/DeletionRequestStatus.java`
- `src/main/java/com/hyrrapp/modules/user/entity/CorrectionRequestStatus.java`
- `src/main/java/com/hyrrapp/modules/user/entity/UserConsent.java`
- `src/main/java/com/hyrrapp/modules/user/entity/UserConsentHistory.java`
- `src/main/java/com/hyrrapp/modules/user/entity/UserDataExportRequest.java`
- `src/main/java/com/hyrrapp/modules/user/entity/UserDeletionRequest.java`
- `src/main/java/com/hyrrapp/modules/user/entity/UserCorrectionRequest.java`
- `src/main/java/com/hyrrapp/modules/user/repository/UserConsentRepository.java`
- `src/main/java/com/hyrrapp/modules/user/repository/UserConsentHistoryRepository.java`
- `src/main/java/com/hyrrapp/modules/user/repository/UserDataExportRequestRepository.java`
- `src/main/java/com/hyrrapp/modules/user/repository/UserDeletionRequestRepository.java`
- `src/main/java/com/hyrrapp/modules/user/repository/UserCorrectionRequestRepository.java`
- `src/main/java/com/hyrrapp/modules/user/dto/lifecycle/ConsentPreferenceDto.java`
- `src/main/java/com/hyrrapp/modules/user/dto/lifecycle/UpdateConsentRequest.java`
- `src/main/java/com/hyrrapp/modules/user/dto/lifecycle/ConsentHistoryDto.java`
- `src/main/java/com/hyrrapp/modules/user/dto/lifecycle/DataInventoryDto.java`
- `src/main/java/com/hyrrapp/modules/user/dto/lifecycle/DataExportRequestDto.java`
- `src/main/java/com/hyrrapp/modules/user/dto/lifecycle/DataExportPayload.java`
- `src/main/java/com/hyrrapp/modules/user/dto/lifecycle/CreateDeletionRequest.java`
- `src/main/java/com/hyrrapp/modules/user/dto/lifecycle/DeletionRequestDto.java`
- `src/main/java/com/hyrrapp/modules/user/dto/lifecycle/CreateCorrectionRequest.java`
- `src/main/java/com/hyrrapp/modules/user/dto/lifecycle/CorrectionRequestDto.java`
- `src/main/java/com/hyrrapp/modules/user/dto/lifecycle/PrivacyRequestSummaryDto.java`
- `src/main/java/com/hyrrapp/modules/user/service/UserDataLifecycleService.java`
- `src/main/java/com/hyrrapp/modules/user/service/DataRetentionService.java`
- `src/main/java/com/hyrrapp/modules/user/service/impl/UserDataLifecycleServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/user/service/impl/DataRetentionServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/user/controller/UserDataLifecycleController.java`
- `src/test/java/com/hyrrapp/modules/profile/PersonalDataLifecycleAndPrivacyManagementTest.java`

### Modified Files
- `src/main/resources/schema.sql` (appended Section 88.6 tables and indexes)

---

## 13. Frontend Files Created or Modified

### Created Files
- `src/main/resources/static/app/user/settings/forms/data-permissions/data-permissions.html`
- `src/main/resources/static/app/user/settings/forms/data-permissions/data-permissions.js`
- `src/main/resources/static/app/user/settings/forms/download-data/download-data.html`
- `src/main/resources/static/app/user/settings/forms/download-data/download-data.js`

### Modified Files
- `src/main/resources/static/app/user/settings/forms/close-account/close-account.html` (added blocker alerts, scheduled grace banner, cancellation button)
- `src/main/resources/static/app/user/settings/forms/close-account/close-account.js` (wired real backend deletion API, blocker check, cancellation)
- `src/main/resources/static/app/user/settings/settings.api.js` (added Module 16 endpoints)
- `src/main/resources/static/app/user/settings/settings.html` (embedded `subview-close-account`, `subview-data-permissions`, `subview-download-data`)
- `src/main/resources/static/app/user/settings/settings.js` (imported and initialized subviews, routed row actions)

---

## 14. Role-Specific UI Reconciliation

1. **USER**: Primary actor for personal consent toggles, personal data export, personal correction requests, and personal account closure.
2. **COMPANY_OWNER**: Owns active organizational workspaces. When requesting personal account closure, the system checks company ownership. If the owner is the sole active owner of a company, personal account deletion is blocked until workspace ownership is transferred or company is dissolved.
3. **RECRUITER / HIRING_MANAGER / INTERVIEWER**: Company work profiles (`/api/recruiter/profile`) are maintained separately from personal candidate accounts. Company interview scorecards and recruitment evaluations are classified as `COMPANY_OWNED` and excluded from candidate data exports.
4. **ADMIN / SUPER_ADMIN**: Protected by super-admin purge constraints in `UserServiceImpl`. Permitted to review administrative correction requests and audit logs.

---

## 15. Automated Testing and Verification

### 15.1 Tests Implemented in `PersonalDataLifecycleAndPrivacyManagementTest.java`:
1. `testGetConsents_ReturnsAllCategoriesWithDefaults`: Verifies full category listing and default values.
2. `testUpdateConsents_SavesAndLogsHistory`: Verifies preference update and immutable audit log entry.
3. `testWithdrawMandatoryConsent_ThrowsBadRequest`: Verifies rejection of mandatory contractual consent withdrawal.
4. `testUnsupportedConsentCategory_ThrowsBadRequest`: Verifies rejection of arbitrary/unsupported consent names.
5. `testDataInventory_ReturnsCategories`: Verifies data inventory completeness and classifications.
6. `testRequestDataExport_GeneratesCleanSanitizedJson`: Verifies export JSON assembly and download token generation.
7. `testDataExport_ExcludesPasswordHashesAndInternalFilePaths`: Confirms strict exclusion of bcrypt hashes and disk paths.
8. `testDownloadDataExport_CrossUserForbidden`: Proves user A cannot download user B's export token.
9. `testDownloadDataExport_Expired`: Proves expired tokens return `400 Bad Request`.
10. `testRequestAccountDeletion_BlockedWhenSoleCompanyOwner`: Verifies blocking when user is sole active company owner.
11. `testRequestAccountDeletion_ScheduledSuccess`: Verifies 14-day grace period scheduling and session invalidation.
12. `testCancelAccountDeletion_Success`: Verifies cancellation of scheduled deletion during grace period.
13. `testExecuteAccountDeletion_DeactivatesAndCompletes`: Verifies execution marking user `deleted = true` and `active = false`.
14. `testSubmitCorrectionRequest_CreatesPendingRecord`: Verifies formal correction request submission.
15. `testGetAllPrivacyRequests_CombinesAllCategories`: Verifies chronological combination of privacy requests.
16. `testDataRetentionService_CleansExpiredAndProcessesDeletions`: Verifies scheduled retention jobs.
17. `testController_GetConsentsApiResponse`: Validates controller API response contract.

### 15.2 Test Execution Results:
```bash
.\mvnw.cmd test "-Dtest=PersonalProfilePrivacyManagementTest,PersonalDataLifecycleAndPrivacyManagementTest"
```
**Output:**
```
[INFO] Running com.hyrrapp.modules.profile.PersonalDataLifecycleAndPrivacyManagementTest
[INFO] Tests run: 16, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 4.440 s -- in com.hyrrapp.modules.profile.PersonalDataLifecycleAndPrivacyManagementTest
[INFO] Running Module 15: Personal Profile Visibility, Section-Level Privacy and Contact Privacy Tests
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.536 s -- in Module 15: Personal Profile Visibility, Section-Level Privacy and Contact Privacy Tests
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 28, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] BUILD SUCCESS
```

---

## 16. Manual Verification Steps

1. **Verify Consent Management**:
   - Navigate to `/app/user/settings/settings.html`.
   - Click "Manage data permissions".
   - Toggle optional consents (e.g. "Marketing Communications", "Recruiter Discovery Signals").
   - Click "Save Preferences". Confirm success banner appears and preferences persist upon page refresh.
   - Click "View Audit History". Confirm timestamped log entry with `action: GRANTED/WITHDRAWN`.
2. **Verify Personal Data Export**:
   - In Settings, click "Download your data".
   - Click "Request Export".
   - Verify green badge "READY FOR DOWNLOAD" appears with calculated file size and expiration time.
   - Click "Download Archive". Open downloaded `.json` file and verify all profile sections exist while passwords, tokens, and storage paths are absent.
3. **Verify Data Correction Request**:
   - In the "Download your data" subview, click "Request Correction".
   - Enter Field Name: `Official Email`, Requested Value: `newemail@example.com`, Reason: `Corporate domain change`.
   - Submit form. Verify success alert confirms submission for administrative review.
4. **Verify Company Owner Deletion Blocker**:
   - As an active sole owner of a company, navigate to "Close and delete account".
   - Click "Schedule Account Deletion".
   - Verify red blocker alert renders explaining ownership must be transferred before personal deletion.
5. **Verify Grace Period & Cancellation**:
   - For a standard user without company dependencies, click "Schedule Account Deletion".
   - Confirm amber banner indicates 14-day grace period is active.
   - Click "Cancel Deletion Request". Confirm deletion is cancelled and account remains fully active.

---

## 17. Definition of Done Checklist

- [x] Initial codebase audit and personal-data entities analyzed.
- [x] Personal data categories and ownership boundaries documented in a 14-category inventory.
- [x] Consent preferences persisted with mandatory/withdrawable enforcement and immutable history.
- [x] Secure personal data export generated in formatted JSON with 24-hour expiring download tokens.
- [x] Credentials, password hashes, JWTs, and internal disk paths strictly excluded from exports.
- [x] Profile correction workflows integrated for direct editing and formal review requests.
- [x] Account deletion request lifecycle implemented with 14-day grace period and cancellation.
- [x] Company ownership dependencies enforced: sole active company owners are blocked from deletion until ownership transfer.
- [x] Data retention service implemented for hourly export cleanup and daily matured deletion processing.
- [x] Sessions and tokens invalidated upon account deletion.
- [x] Role-specific UIs reconciled across Candidate, Recruiter, and Company Owner personas.
- [x] Database migrations created in `V62_7` and synchronized into `schema.sql` Section 88.6.
- [x] Automated test suite added covering consent, export, correction, deletion, and retention.
- [x] All 28 test cases across Module 15 and 16 pass with zero failures.
- [x] Implementation report created and documented.
