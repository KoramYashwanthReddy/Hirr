# HIRRAPP — PROFILES PLATFORM MODULES 02–28 IMPLEMENTATION MAP
## AUTHORITATIVE ROADMAP, FILE-SPECIFIC CHANGES, SECURITY REQUIREMENTS, AND ACCEPTANCE CRITERIA

**Date:** 2026-10-19  
**Repository:** `careertrack-backend`  
**Purpose:** Provide the comprehensive, file-by-file implementation plan for the remaining 27 roadmap modules (Modules 02–28). Each module specifies existing files, modifications, prospective creations, database changes, API changes, frontend changes, security requirements, tests, acceptance criteria, and known risks.

---

### MODULE 02 — Canonical Personal Profile, Company Profile and Membership Data Architecture
- **Focus:** Establish unified domain model; harmonize global vs. company role split; resolve field duplication across `User`, `UserProfile`, and `CompanyMember`.
- **Required Existing Files:**
  - `com/hyrrapp/modules/auth/entity/User.java`
  - `com/hyrrapp/modules/user/entity/UserProfile.java`
  - `com/hyrrapp/modules/company/entity/CompanyMember.java`
  - `com/hyrrapp/modules/superadmin/entity/Company.java`
  - `com/hyrrapp/modules/auth/entity/Role.java`
  - `com/hyrrapp/modules/company/entity/CompanyRole.java`
- **Expected Files to Modify:**
  - `User.java`: Annotate deprecated redundant profile fields; establish explicit canonical ownership of identity vs profile data.
  - `UserProfile.java`: Ensure all personal candidate attributes are cleanly mapped.
  - `Company.java`: Add missing entity fields (`tagline`, `bannerUrl`, `socialInstagram`, `socialYoutube`).
  - `CompanyMember.java`: Cleanly separate membership credentials from work profile presentation.
- **Potential Files to Create:**
  - `com/hyrrapp/modules/profile/domain/CanonicalProfileIdentity.java`
- **Dependencies:** None (foundation module).
- **API Changes:** None (data model layer).
- **Database Changes:** Draft entity mapping changes.
- **Security Requirements:** Immutable user ID linkage; explicit tenant segregation.
- **Tests:** Domain model mapping unit tests; bidirectional entity association tests.
- **Acceptance Criteria:** Zero field collisions between personal candidate profile and enterprise member profile; clean entity hierarchy.
- **Known Risks:** Modifying `User.java` must not break authentication filters or existing session deserialization.

---

### MODULE 03 — Profile API Contracts, DTOs, Validation and Error Handling
- **Focus:** Define secure request/response contracts; implement PII redaction projections; eliminate dropped update fields.
- **Required Existing Files:**
  - `com/hyrrapp/modules/user/dto/profile/FullProfileResponse.java`
  - `com/hyrrapp/modules/user/dto/profile/ProfileRequests.java`
  - `com/hyrrapp/modules/company/dto/CompanyProfileResponse.java`
  - `com/hyrrapp/modules/company/dto/UpdateCompanyProfileRequest.java`
  - `com/hyrrapp/modules/company/dto/CompanyOwnerProfileResponse.java`
- **Expected Files to Modify:**
  - `FullProfileResponse.java`: Create scoped views: `SelfProfileView`, `PublicCandidateView`, `RecruiterCandidateView`.
  - `UpdateCompanyProfileRequest.java`: Add validation annotations (`@Size`, `@URL`, `@Email`).
  - `CompanyProfileResponse.java`: Include legal name, tagline, branding banners, and verified dates.
- **Potential Files to Create:**
  - `com/hyrrapp/modules/user/dto/profile/PublicProfileResponse.java`
  - `com/hyrrapp/modules/user/dto/profile/RecruiterProfileResponse.java`
- **Dependencies:** Module 02.
- **API Changes:** Standardize error response payloads on `ApiResponse<T>`.
- **Database Changes:** None.
- **Security Requirements:** Sensitive PII (email, phone, birthday, IM) omitted by default in public DTOs.
- **Tests:** DTO serialization tests; Bean validation constraint tests.
- **Acceptance Criteria:** Request DTOs exactly match persisted fields; no silent field drops.
- **Known Risks:** Frontend expecting broad `FullProfileResponse` must handle redacted fields gracefully.

---

### MODULE 04 — Profile Database Schema, Migrations, Constraints and Data Integrity
- **Focus:** Align PostgreSQL schema with JPA entities; generate clean DDL migrations for missing child tables and columns.
- **Required Existing Files:**
  - `src/main/resources/schema.sql`
  - `src/main/resources/db/manual/`
- **Expected Files to Modify:**
  - `schema.sql`: Add definitions for `user_experiences`, `user_educations`, `user_certifications`, `user_projects`, `user_volunteers`, `user_honors`, `user_publications`, `user_patents`, `user_test_scores`, `user_courses`, `user_organizations`, `user_causes`, `user_career_breaks`.
  - `schema.sql`: Add 15 missing columns to `user_profiles` with `ALTER TABLE ... ADD COLUMN IF NOT EXISTS`.
  - `schema.sql`: Add `tagline`, `banner_url`, `social_instagram`, `social_youtube` to `companies`.
- **Potential Files to Create:**
  - `src/main/resources/db/manual/V62_1__profile_platform_tables.sql`
- **Dependencies:** Module 02, Module 03.
- **API Changes:** None.
- **Database Changes:** DDL execution for all child tables, foreign keys, and indexes.
- **Security Requirements:** All foreign keys must enforce `ON DELETE CASCADE` or restrict based on retention policies.
- **Tests:** Database schema initialization test with `ddl-auto: validate`.
- **Acceptance Criteria:** `schema.sql` runs cleanly on fresh PostgreSQL database without errors; Hibernate validation passes.
- **Known Risks:** Must use `IF NOT EXISTS` syntax to prevent conflicts on existing developer databases.

---

### MODULE 05 — Core Personal Profile and Account Identity Management
- **Focus:** Complete candidate header, intro, bio, contact information, and avatar/banner photo management.
- **Required Existing Files:**
  - `com/hyrrapp/modules/user/controller/ProfileController.java`
  - `com/hyrrapp/modules/user/service/impl/ProfileServiceImpl.java`
  - `com/hyrrapp/modules/user/repository/UserProfileRepository.java`
- **Expected Files to Modify:**
  - `ProfileController.java`: Header intro, about, contact info handlers.
  - `ProfileServiceImpl.java`: Synchronize name changes to `User` and `UserProfile` safely.
- **Potential Files to Create:** None.
- **Dependencies:** Modules 02–04.
- **API Changes:** Verified endpoints for avatar and banner image uploads.
- **Database Changes:** None.
- **Security Requirements:** Caller can only update their own profile; sanitize HTML from bio.
- **Tests:** Service unit tests for header updates; controller integration tests with mock authentication.
- **Acceptance Criteria:** Photo upload persists URL; header updates reflect across user account and profile.
- **Known Risks:** Image URL payload size limits.

---

### MODULE 06 — Professional Experience, Employment History and Education Management
- **Focus:** Complete CRUD for candidate employment history, internships, degrees, institutions, and dates.
- **Required Existing Files:**
  - `com/hyrrapp/modules/user/entity/UserExperience.java`
  - `com/hyrrapp/modules/user/entity/UserEducation.java`
  - `com/hyrrapp/modules/user/repository/UserExperienceRepository.java`
  - `com/hyrrapp/modules/user/repository/UserEducationRepository.java`
  - `com/hyrrapp/modules/user/service/impl/ProfileServiceImpl.java`
  - `com/hyrrapp/modules/user/controller/ProfileController.java`
- **Expected Files to Modify:**
  - `ProfileServiceImpl.java`: Enforce date chronology (`startYear <= endYear`); verify item ownership before update/delete.
  - `ProfileController.java`: Add update endpoints (`PUT /api/profile/experiences/{id}`).
- **Potential Files to Create:** None.
- **Dependencies:** Modules 04–05.
- **API Changes:** Add PUT routes for individual experience and education editing.
- **Database Changes:** None.
- **Security Requirements:** Ownership check: User A cannot delete or modify User B's experience item ID (prevent IDOR).
- **Tests:** IDOR security tests on experience/education delete and update.
- **Acceptance Criteria:** Chronological sorting; proper handling of `currentlyWorking = true`.
- **Known Risks:** Date format handling between frontend strings and backend integers.

---

### MODULE 07 — Skills, Projects, Certifications, Achievements and Portfolio Management
- **Focus:** Complete CRUD for skills catalog associations, portfolio projects, certifications, honors, patents, and courses.
- **Required Existing Files:**
  - `com/hyrrapp/modules/user/repository/UserSkillRepository.java`
  - `com/hyrrapp/modules/user/repository/UserProjectRepository.java`
  - `com/hyrrapp/modules/user/repository/UserCertificationRepository.java`
  - `com/hyrrapp/modules/user/service/impl/ProfileServiceImpl.java`
- **Expected Files to Modify:**
  - `ProfileServiceImpl.java`: Add project, certification, and skill CRUD logic with ownership verification.
- **Potential Files to Create:** None.
- **Dependencies:** Modules 04–06.
- **API Changes:** Consistent `/api/profile/*` endpoints.
- **Database Changes:** None.
- **Security Requirements:** URL validation for project links and certification credential URLs.
- **Tests:** Skill association tests; duplicate skill prevention tests.
- **Acceptance Criteria:** Skills link cleanly to global catalog; projects display links safely.
- **Known Risks:** Unsanitized external URLs in portfolio links.

---

### MODULE 08 — Resume, CV, Profile Documents and Secure File Management
- **Focus:** Dedicated candidate resume and document entity, secure binary/cloud file storage, virus scanning, and access control.
- **Required Existing Files:**
  - `com/hyrrapp/modules/company/service/CompanyDocumentService.java` (reuse document storage patterns)
- **Expected Files to Modify:**
  - `com/hyrrapp/config/SecurityConfig.java`: Route matching for resume access.
- **Potential Files to Create:**
  - `com/hyrrapp/modules/user/entity/UserResume.java`
  - `com/hyrrapp/modules/user/repository/UserResumeRepository.java`
  - `com/hyrrapp/modules/user/service/ResumeService.java`
  - `com/hyrrapp/modules/user/service/impl/ResumeServiceImpl.java`
  - `com/hyrrapp/modules/user/controller/ResumeController.java`
- **Dependencies:** Modules 04–07.
- **API Changes:** `POST /api/profile/resumes/upload`, `GET /api/profile/resumes`, `GET /api/profile/resumes/{id}/download`.
- **Database Changes:** Create `user_resumes` table (`id`, `user_id`, `file_name`, `file_type`, `file_size`, `file_data`, `is_primary`, `created_at`).
- **Security Requirements:** Content-Type validation (PDF, DOCX only); file size limit 10MB; access restricted to owner and authorized recruiters.
- **Tests:** File upload tests; unauthorized resume download tests.
- **Acceptance Criteria:** Candidates can upload, designate primary resume, and download resumes securely.
- **Known Risks:** High database storage footprint if storing large binaries directly; ensure chunked streaming.

---

### MODULE 09 — Candidate Career Preferences, Job Preferences and Recruiter Availability
- **Focus:** Career preferences, salary expectations, relocation, work modes, and availability for recruiter outreach.
- **Required Existing Files:**
  - `com/hyrrapp/modules/user/entity/UserJobPreference.java`
  - `com/hyrrapp/modules/user/repository/UserJobPreferenceRepository.java`
  - `com/hyrrapp/modules/user/controller/JobPreferenceController.java`
  - `com/hyrrapp/modules/user/service/impl/JobPreferenceServiceImpl.java`
- **Expected Files to Modify:**
  - `JobPreferenceServiceImpl.java`: Wire visibility preference to recruiter discovery flags.
- **Potential Files to Create:** None.
- **Dependencies:** Modules 04–08.
- **API Changes:** `GET /api/preferences/job`, `PUT /api/preferences/job`.
- **Database Changes:** None.
- **Security Requirements:** Confidential salary expectations never exposed to public viewers.
- **Tests:** Preference persistence tests; salary range validation tests.
- **Acceptance Criteria:** Preferences save accurately; `recruiter_signal` toggle functions.
- **Known Risks:** Inconsistent enum values between frontend and backend for work modes.

---

### MODULE 10 — Canonical Company Profile and Organization Information Management
- **Focus:** Organization canonical details, legal name, CIN/GSTIN, founded date, industry, size, and address.
- **Required Existing Files:**
  - `com/hyrrapp/modules/superadmin/entity/Company.java`
  - `com/hyrrapp/modules/superadmin/repository/CompanyRepository.java`
  - `com/hyrrapp/modules/company/controller/CompanyManagementController.java`
  - `com/hyrrapp/modules/company/dto/UpdateCompanyProfileRequest.java`
- **Expected Files to Modify:**
  - `CompanyManagementController.java`: Update `updateCompanyProfile` to persist all 18 fields without dropping data.
  - `Company.java`: Ensure all corporate fields are populated.
- **Potential Files to Create:** None.
- **Dependencies:** Modules 02–04.
- **API Changes:** `PUT /api/company/{companyId}/profile` accepts and returns full profile.
- **Database Changes:** None (schema created in Module 04).
- **Security Requirements:** Caller must be active `COMPANY_OWNER` or `COMPANY_ADMIN` of specified `companyId`.
- **Tests:** Company profile update persistence test; cross-tenant update rejection test.
- **Acceptance Criteria:** Zero fields dropped on update; exact data returned on reload.
- **Known Risks:** Validation of statutory identifiers (GSTIN/CIN format).

---

### MODULE 11 — Company Branding, Logo, Cover Banner, Media and Social Links Management
- **Focus:** Brand assets, logo upload, cover banner, brand color palette, office photo gallery, and social media links.
- **Required Existing Files:**
  - `com/hyrrapp/modules/superadmin/entity/Company.java`
  - `com/hyrrapp/modules/company/controller/CompanyManagementController.java`
- **Expected Files to Modify:**
  - `CompanyManagementController.java`: Add multipart logo and banner upload endpoints.
  - `Company.java`: Persist banner URL, Instagram, YouTube.
- **Potential Files to Create:**
  - `com/hyrrapp/modules/company/dto/CompanyBrandingDto.java`
- **Dependencies:** Module 10.
- **API Changes:** `POST /api/company/{companyId}/branding/logo`, `POST /api/company/{companyId}/branding/banner`.
- **Database Changes:** None.
- **Security Requirements:** Image MIME type verification; file size limits.
- **Tests:** Branding upload tests; invalid format rejection tests.
- **Acceptance Criteria:** Uploaded logo and banner display immediately on company page.
- **Known Risks:** Corrupted image uploads or remote URL injection.

---

### MODULE 12 — Public Company Profile, Employer Branding and Company Careers Page
- **Focus:** Eliminating synthetic Google fallbacks; public-facing verified company profile, active job listings, culture showcase.
- **Required Existing Files:**
  - `com/hyrrapp/modules/company/controller/CompanyViewController.java`
  - `com/hyrrapp/modules/superadmin/repository/CompanyRepository.java`
- **Expected Files to Modify:**
  - `CompanyViewController.java`: Remove `buildDefaultCompany()` synthetic Google fallback; throw `ResourceNotFoundException` when company ID is invalid. Return real verification status.
- **Potential Files to Create:** None.
- **Dependencies:** Modules 10–11.
- **API Changes:** Clean REST semantics on `GET /api/companies/public/{id}` (404 on missing, not fake Google).
- **Database Changes:** None.
- **Security Requirements:** Only public employer branding fields exposed; internal admin notes redacted.
- **Tests:** 404 verification for nonexistent company IDs; real active job count tests.
- **Acceptance Criteria:** Authentic company profile rendered; verification badge reflects real database state.
- **Known Risks:** Frontend pages relying on default Google data breaking on invalid IDs.

---

### MODULE 13 — Company-Specific Member Work Profiles and Professional Identity
- **Focus:** Member job title, department, work location, timezone, internal bio, skills, and emergency contact details.
- **Required Existing Files:**
  - `com/hyrrapp/modules/company/entity/CompanyMember.java`
  - `com/hyrrapp/modules/company/service/impl/CompanyTeamServiceImpl.java`
  - `com/hyrrapp/modules/company/controller/CompanyManagementController.java`
- **Expected Files to Modify:**
  - `CompanyTeamServiceImpl.java`: Remove hardcoded fallback defaults ("Koram Bhupal Reddy", "Rajesh Reddy").
  - `CompanyManagementController.java`: Add scoped member profile endpoint `GET/PUT /api/company/{companyId}/members/me`.
- **Potential Files to Create:**
  - `com/hyrrapp/modules/company/dto/MemberWorkProfileDto.java`
- **Dependencies:** Modules 02, 10.
- **API Changes:** Scoped work profile CRUD for members.
- **Database Changes:** None.
- **Security Requirements:** Emergency contacts visible only to member and organization admins/owners.
- **Tests:** Work profile update tests; emergency contact authorization tests.
- **Acceptance Criteria:** Real member work profile persisted; no hardcoded names or mock values.
- **Known Risks:** Multi-company member updating wrong company context.

---

### MODULE 14 — Company Membership Management, Active Company Context and Company Switcher
- **Focus:** Multi-organization membership, invitation acceptance, active company session context, and topbar company switcher.
- **Required Existing Files:**
  - `com/hyrrapp/modules/company/service/impl/CompanyAccessPolicyServiceImpl.java`
  - `com/hyrrapp/modules/company/repository/CompanyMemberRepository.java`
  - `com/hyrrapp/modules/auth/security/JwtTokenProvider.java`
- **Expected Files to Modify:**
  - `CompanyAccessPolicyServiceImpl.java`: Support explicit active company ID parameter instead of arbitrary `findFirst()`.
  - Topbar navigation scripts: Add company switcher dropdown.
- **Potential Files to Create:**
  - `com/hyrrapp/modules/company/dto/ActiveCompanyContextDto.java`
- **Dependencies:** Modules 10, 13.
- **API Changes:** `POST /api/company/switch-context/{companyId}`, `GET /api/company/active-context`.
- **Database Changes:** None.
- **Security Requirements:** User can only switch to a company where they hold an `ACTIVE` membership.
- **Tests:** Company switcher authorization tests; session token enrichment tests.
- **Acceptance Criteria:** Multi-company owner can toggle between organizations seamlessly.
- **Known Risks:** Stale company ID stored in browser `localStorage`.

---

### MODULE 15 — Personal Profile Visibility, Section-Level Privacy and Contact Privacy
- **Focus:** Resolve critical privacy leak; enforce section-level visibility (public, connections, recruiters only, private).
- **Required Existing Files:**
  - `com/hyrrapp/modules/user/controller/ProfileController.java`
  - `com/hyrrapp/modules/user/service/impl/ProfileServiceImpl.java`
  - `com/hyrrapp/modules/user/entity/UserProfile.java`
- **Expected Files to Modify:**
  - `ProfileServiceImpl.java`: In `getFullProfileByUserId`, check `publicVisibility`. If `false` and viewer is not owner/admin/authorized recruiter, throw `AccessDeniedException` or return redacted public profile. Redact email, phone, birthday, IM.
- **Potential Files to Create:**
  - `com/hyrrapp/modules/user/service/ProfilePrivacyEnforcer.java`
- **Dependencies:** Modules 03, 05.
- **API Changes:** `GET /api/profile/view/{userId}` returns privacy-filtered DTO.
- **Database Changes:** Add section-level privacy flags if required.
- **Security Requirements:** Zero PII leakage on unauthorized profile queries; enforce `publicVisibility`.
- **Tests:** Cross-user profile query privacy tests; private profile access denial tests.
- **Acceptance Criteria:** Private profiles cannot be viewed by unauthorized users; sensitive contact info hidden.
- **Known Risks:** Existing client pages expecting email on public candidate view must adapt.

---

### MODULE 16 — Consent Management, Personal Data Access, Export, Correction, Deletion and Retention Policies
- **Focus:** GDPR/DPDP personal data export (JSON/ZIP), account deletion, audit consent tracking, and retention rules.
- **Required Existing Files:**
  - `com/hyrrapp/modules/user/controller/UserController.java`
  - `com/hyrrapp/modules/auth/entity/User.java`
- **Expected Files to Modify:**
  - `UserController.java`: Implement data export and account closure workflows.
- **Potential Files to Create:**
  - `com/hyrrapp/modules/user/service/UserDataExportService.java`
  - `com/hyrrapp/modules/user/service/impl/UserDataExportServiceImpl.java`
- **Dependencies:** Modules 05, 15.
- **API Changes:** `GET /api/users/me/data-export`, `POST /api/users/me/delete-account`.
- **Database Changes:** Add `consent_records` table if missing.
- **Security Requirements:** Password confirmation required for data export and account deletion.
- **Tests:** Data export package generation tests; soft-deletion and cascade verification tests.
- **Acceptance Criteria:** Candidate can download complete data archive; deleted account disabled immediately.
- **Known Risks:** Large export payload generation timing out.

---

### MODULE 17 — Global and Company-Scoped Role-Based Access Control and Profile Authorization
- **Focus:** Harmonize 8 roles; bridge global Spring Security `User.role` with company-scoped `CompanyRole`.
- **Required Existing Files:**
  - `com/hyrrapp/config/SecurityConfig.java`
  - `com/hyrrapp/modules/auth/security/JwtAuthenticationFilter.java`
  - `com/hyrrapp/modules/company/service/CompanyAccessPolicyService.java`
- **Expected Files to Modify:**
  - `SecurityConfig.java`: Update request matchers to allow tenant-scoped authorization.
  - `JwtAuthenticationFilter.java`: Populate company-scoped authorities into `SecurityContext` when company context is active.
- **Potential Files to Create:**
  - `com/hyrrapp/modules/auth/security/CompanySecurityExpressionRoot.java`
- **Dependencies:** Modules 02, 14.
- **API Changes:** None.
- **Database Changes:** None.
- **Security Requirements:** User with global role `USER` can access `/api/recruiter/**` when acting within an active company where they are a `RECRUITER`.
- **Tests:** Multi-role cross-tenant authorization tests.
- **Acceptance Criteria:** Clean separation of platform governance vs tenant operational roles.
- **Known Risks:** SecurityContext authority pollution across concurrent requests.

---

### MODULE 18 — Company Verification, Business Identity Governance and Ownership Controls
- **Focus:** Document verification workflow, business entity validation, owner identity controls, and ownership handover.
- **Required Existing Files:**
  - `com/hyrrapp/modules/company/service/CompanyVerificationEngine.java`
  - `com/hyrrapp/modules/company/service/CompanyOwnershipTransferService.java`
  - `com/hyrrapp/modules/company/controller/CompanyManagementController.java`
- **Expected Files to Modify:**
  - `CompanyManagementController.java`: Ensure verification status changes synchronize with company profile badge.
- **Potential Files to Create:** None.
- **Dependencies:** Modules 10, 14.
- **API Changes:** Verified endpoints for ownership transfer acceptance.
- **Database Changes:** None.
- **Security Requirements:** Only current active company owner can initiate transfer; requires 2FA confirmation.
- **Tests:** Ownership transfer acceptance tests; multi-owner conflict tests.
- **Acceptance Criteria:** Verified badge displayed only when verification case is officially approved.
- **Known Risks:** Orphaned company when owner account is deleted without transfer.

---

### MODULE 19 — Profile Security, Sensitive Data Protection, Audit Logging and Privacy Enforcement
- **Focus:** Profile access audit logging, rate limiting on profile viewing, XSS sanitization, and PII masking.
- **Required Existing Files:**
  - `com/hyrrapp/modules/user/controller/AdminAuditLogController.java`
  - `com/hyrrapp/modules/company/entity/CompanyActivityLog.java`
- **Expected Files to Modify:**
  - `ProfileServiceImpl.java`: Log profile view audit events (`VIEWED_PROFILE`).
- **Potential Files to Create:**
  - `com/hyrrapp/modules/profile/audit/ProfileAuditLogger.java`
- **Dependencies:** Modules 15, 17.
- **API Changes:** `GET /api/profile/audit-logs`.
- **Database Changes:** Create `profile_view_audit_logs` table.
- **Security Requirements:** Rate limit `GET /api/profile/view/*` to prevent automated scraping.
- **Tests:** Scraping rate limit tests; audit log generation tests.
- **Acceptance Criteria:** All third-party profile accesses logged with timestamp and viewer ID.
- **Known Risks:** Audit log table growing rapidly without archival partition.

---

### MODULE 20 — USER/Candidate Profile Dashboard, Professional Profile and Profile Editor UI
- **Focus:** Candidate dashboard UI, experience/education cards, skills chips, edit modals, and responsive layout.
- **Required Existing Files:**
  - `src/main/resources/static/app/user/profile/user-profile-main/profile-main.html`
  - `src/main/resources/static/app/user/profile/user-profile-main/profile-main.js`
  - `src/main/resources/static/app/user/profile/user-profile-main/profile-main.css`
  - `src/main/resources/static/app/user/profile/*-modal/*-modal.html`
- **Expected Files to Modify:**
  - Wire all 14 child section modals to validated API calls with real-time UI refresh.
- **Potential Files to Create:** None.
- **Dependencies:** Modules 05–09.
- **API Changes:** None (frontend consumer).
- **Database Changes:** None.
- **Security Requirements:** Form validation matches backend bean validation.
- **Tests:** Frontend modal submit and render verification.
- **Acceptance Criteria:** All sections editable; additions and deletions immediately update UI without full page reload.
- **Known Risks:** CSS conflicts between modal overlays and topbar z-index.

---

### MODULE 21 — ADMIN and SUPER_ADMIN Profile Interfaces, Governance and Authorized Administration UI
- **Focus:** Platform governance profiles, administrator identity, privilege management, and moderation interfaces.
- **Required Existing Files:**
  - `src/main/resources/static/app/admin/profile/index.html`
  - `src/main/resources/static/app/admin/profile/script.js`
  - `src/main/resources/static/app/admin/profile/api.js`
  - `src/main/resources/static/app/superadmin/administrators/`
- **Expected Files to Modify:**
  - Replace broken `/api/app/admin/profile` call with verified admin profile API.
  - Create dedicated superadmin personal profile view.
- **Potential Files to Create:**
  - `src/main/resources/static/app/superadmin/profile/profile.html`
  - `src/main/resources/static/app/superadmin/profile/profile.js`
  - `src/main/resources/static/app/superadmin/profile/profile.css`
  - `src/main/resources/static/app/superadmin/profile/profile.api.js`
- **Dependencies:** Modules 17, 19.
- **API Changes:** `GET/PUT /api/admin/profile`, `GET/PUT /api/super-admin/profile`.
- **Database Changes:** None.
- **Security Requirements:** Accessible exclusively to `ROLE_ADMIN` and `ROLE_SUPER_ADMIN`.
- **Tests:** Admin profile authorization tests.
- **Acceptance Criteria:** Platform admins can manage their administrative credentials and audit profile.
- **Known Risks:** Accidental privilege escalation via profile update.

---

### MODULE 22 — COMPANY_OWNER and COMPANY_ADMIN Profiles, Company Workspace and Company Profile Editor UI
- **Focus:** Complete company owner & admin workspace, organization profile editor, brand settings, and team management UI.
- **Required Existing Files:**
  - `src/main/resources/static/app/company-owner/organization/company-profile/company-profile.html`
  - `src/main/resources/static/app/company-owner/organization/company-profile/company-profile.js`
  - `src/main/resources/static/app/company-owner/profile/profile.html`
  - `src/main/resources/static/app/company-owner/profile/profile.js`
- **Expected Files to Modify:**
  - `company-profile.js`: Replace DOM-only modal save (`handleSaveModal`) and stub save button with real `companyProfileApi.updateProfile()` calls.
  - `profile.js`: Remove hardcoded fallback data; bind real authenticated owner profile.
- **Potential Files to Create:** None (comply with strict 4-file rule).
- **Dependencies:** Modules 10, 11, 13, 14.
- **API Changes:** None (wire existing APIs).
- **Database Changes:** None.
- **Security Requirements:** Enforce strict Company Owner 4-file rule (`.html`, `.css`, `.js`, `.api.js`).
- **Tests:** Modal save API dispatch tests; company branding persist tests.
- **Acceptance Criteria:** Real company settings persist across reloads; zero stubbed saves.
- **Known Risks:** Regressing existing team or verification tabs.

---

### MODULE 23 — RECRUITER, HIRING_MANAGER and INTERVIEWER Profiles and Role-Specific Workspaces
- **Focus:** Implement real profile pages and workspace identity for Recruiters, Hiring Managers, and Interviewers.
- **Required Existing Files:**
  - `src/main/resources/static/app/recruiter/profile/`
  - `src/main/resources/static/app/interviewer/profile/`
- **Expected Files to Modify:**
  - `recruiter/profile/profile.api.js`: Wire to real `/api/recruiter/profile`.
  - `interviewer/profile/profile.api.js`: Wire to real `/api/interviewer/profile`.
- **Potential Files to Create:**
  - Backend controller endpoints in `RecruiterController` and `InterviewerController`.
  - `src/main/resources/static/app/hiring-manager/profile/` (HTML, JS, CSS, API).
- **Dependencies:** Modules 13, 17.
- **API Changes:** `GET/PUT /api/recruiter/profile`, `GET/PUT /api/hiring-manager/profile`, `GET/PUT /api/interviewer/profile`.
- **Database Changes:** None.
- **Security Requirements:** Scoped to active company membership role.
- **Tests:** Recruiter and Interviewer profile retrieval and update tests.
- **Acceptance Criteria:** Fake hardcoded "Koram Yashwanth Reddy" mocks eliminated; real member profiles loaded.
- **Known Risks:** Discrepancy between candidate profile and recruiter work profile.

---

### MODULE 24 — Public Personal Profile Pages, Public Company Pages and Responsive Profile Viewing UI
- **Focus:** External responsive viewing experience for candidate public profiles and company careers pages.
- **Required Existing Files:**
  - `src/main/resources/static/app/user/view-profile/view-profile.html`
  - `src/main/resources/static/app/user/view-company/view-company.html`
- **Expected Files to Modify:**
  - `view-profile.html`: Render privacy-aware public candidate view (conceal private sections).
  - `view-company.html`: Render authentic employer branding without synthetic Google fallbacks.
- **Potential Files to Create:** None.
- **Dependencies:** Modules 12, 15.
- **API Changes:** Consume public endpoints.
- **Database Changes:** None.
- **Security Requirements:** Public view contains zero secret tokens, cookies, or hidden PII in DOM attributes.
- **Tests:** Public page rendering tests; mobile responsive layout tests.
- **Acceptance Criteria:** Responsive at `320px`, `768px`, `1024px`, and `1440px`; SEO meta tags populated.
- **Known Risks:** Unauthenticated scrapers consuming high traffic.

---

### MODULE 25 — Complete Profile Editing Forms, Field Validation, Save Operations and Data Persistence
- **Focus:** Complete end-to-end form lifecycle: validation, duplicate prevention, optimistic concurrency, and dirty-state warnings.
- **Required Existing Files:**
  - All profile editing forms across User, Company Owner, Recruiter, and Admin.
- **Expected Files to Modify:**
  - Add client-side validation reflecting backend constraints.
  - Implement unsaved changes prompt (`beforeunload`).
  - Add loading spinners and disable submit buttons during in-flight requests.
- **Potential Files to Create:** None.
- **Dependencies:** Modules 03, 20, 22, 23.
- **API Changes:** None.
- **Database Changes:** Add `@Version` optimistic locking if required.
- **Security Requirements:** Prevent duplicate form submission replay attacks.
- **Tests:** Form validation error rendering tests; concurrent edit conflict tests.
- **Acceptance Criteria:** Every profile form validates fields, shows server errors, and refreshes UI on confirmed success.
- **Known Risks:** Slow network requests causing users to double-click submit buttons.

---

### MODULE 26 — Profile Completion, Professional Discovery, Recruiter Search and Privacy-Aware Profile Visibility
- **Focus:** Profile completeness scoring engine, recruiter talent search filters, and visibility gating.
- **Required Existing Files:**
  - `com/hyrrapp/modules/user/service/impl/ProfileCompletionServiceImpl.java`
  - `com/hyrrapp/modules/search/controller/CandidateSearchController.java`
- **Expected Files to Modify:**
  - `CandidateSearchController.java`: Ensure candidates with `publicVisibility = false` or `recruiterSignal = false` are excluded from discovery feeds unless applied to company jobs.
- **Potential Files to Create:** None.
- **Dependencies:** Modules 09, 15, 20.
- **API Changes:** Gated candidate search endpoints.
- **Database Changes:** Optimized search indexes on `user_skills`, `user_profiles.headline`, `user_profiles.city`.
- **Security Requirements:** Candidate search results redact direct contact information until candidate accepts contact.
- **Tests:** Privacy-aware search filtering tests; completion score calculation tests.
- **Acceptance Criteria:** Private profiles excluded from search; completion score accurately reflects filled sections.
- **Known Risks:** Complex multi-table search joins causing slow query performance without indexing.

---

### MODULE 27 — Complete Profiles API, Database, Frontend, Authorization and Privacy Test Suite
- **Focus:** Comprehensive automated test suite covering all profile endpoints, migrations, and UI flows.
- **Required Existing Files:**
  - `src/test/java/com/hyrrapp/modules/user/`
  - `src/test/java/com/hyrrapp/modules/company/`
- **Expected Files to Modify:** None.
- **Potential Files to Create:**
  - `src/test/java/com/hyrrapp/modules/user/controller/ProfileControllerIntegrationTest.java`
  - `src/test/java/com/hyrrapp/modules/user/security/ProfilePrivacySecurityTest.java`
  - `src/test/java/com/hyrrapp/modules/company/controller/CompanyProfilePersistenceIntegrationTest.java`
  - `src/test/java/com/hyrrapp/modules/company/security/MultiTenantCompanyRoleSecurityTest.java`
- **Dependencies:** Modules 02–26.
- **API Changes:** None.
- **Database Changes:** Test fixtures.
- **Security Requirements:** 100% automated regression coverage for SEC-01 through SEC-05.
- **Tests:** Full JUnit 5 test suite execution.
- **Acceptance Criteria:** All profile tests execute and pass cleanly in CI environment.
- **Known Risks:** Flaky tests relying on static data or unmanaged database states.

---

### MODULE 28 — Full Application Integration, Cross-Role Verification, Security Regression and Release Readiness
- **Focus:** Final cross-role integration verification across all 8 roles, performance benchmarking, security regression, and sign-off.
- **Required Existing Files:**
  - Entire application codebase across backend and static frontend.
- **Expected Files to Modify:**
  - Final documentation and release notes.
- **Potential Files to Create:**
  - `HIRRAPP_PROFILES_PLATFORM_RELEASE_VERIFICATION.md`
- **Dependencies:** Modules 01–27.
- **API Changes:** None.
- **Database Changes:** None.
- **Security Requirements:** Zero high or critical vulnerabilities remaining in security findings register.
- **Tests:** Full application end-to-end regression pass.
- **Acceptance Criteria:** All 8 roles verified; all 28 modules complete; zero fake data or stubbed saves remaining.
- **Known Risks:** Late discovery of third-party integration incompatibilities.
