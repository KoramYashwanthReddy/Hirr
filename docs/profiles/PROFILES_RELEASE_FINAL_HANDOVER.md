# HIRRAPP PROFILES PLATFORM — MODULE 28 FINAL HANDOVER & OPERATIONAL GUIDE

**Document:** Engineering Handover, Operations & Deployment Runbook  
**Project:** HirrApp Recruitment & Job-Management Platform  
**Scope:** Complete Profiles Platform (Modules 01–28)  
**Date:** October 20, 2026  
**Status:** COMPLETE & READY FOR DEPLOYMENT  

---

## 1. Handover Overview & Scope Verified

The Profiles Platform provides the unified personal, professional, company, and governance identity layer for HirrApp. Through Modules 01 to 28, the platform has been fully designed, implemented, secured, integrated, and verified.

### Scope of Verified Capabilities
* **Personal & Professional Identity:** Core bio, employment experience, educational history, skills inventory, projects portfolio, certifications, and achievements.
* **Document & Resume Management:** Multi-format document uploads, MIME validation, path traversal prevention, download authorization.
* **Career & Job Preferences:** Target roles, desired locations, remote work preferences, salary expectations, recruiter availability flags.
* **Company Platform & Branding:** Canonical profile, logos, cover banners, social links, public careers pages, company verification lifecycle, ownership transfer.
* **Company Workspaces & Memberships:** Company-scoped work profiles, role-scoped active context switching (`X-Company-Id`), member invites.
* **Privacy & Consent Engine:** Granular section visibility (experience, education, contact), public profile masking, GDPR/CCPA data export, correction requests, and deletion workflows.
* **Recruiter Search & Discovery:** Multi-filter candidate discovery (skills, locations, status), real-time profile completion calculations, privacy filtering.
* **Role-Specific Frontends:** Dedicated workspaces for Candidates, Company Owners, Company Admins, Recruiters, Hiring Managers, Interviewers, and Platform Admins.

---

## 2. Key Architecture & File Artifacts

### Core Backend Packages
* `com.hyrrapp.modules.user.controller`: `ProfileController`, `AdminProfileGovernanceController`, `UserDataLifecycleController`, `ProfileCompletionController`
* `com.hyrrapp.modules.user.service.impl`: `ProfileServiceImpl`, `ProfileCompletionServiceImpl`, `UserDataLifecycleServiceImpl`, `ProfileGovernanceServiceImpl`
* `com.hyrrapp.modules.company.controller`: `CompanyProfileController`, `CompanyWorkProfileController`, `CompanyMemberController`, `CompanyVerificationController`
* `com.hyrrapp.modules.company.service.impl`: `CompanyProfileServiceImpl`, `CompanyWorkProfileServiceImpl`, `CompanySecurityEvaluator`
* `com.hyrrapp.modules.recommendation.service.impl`: `CandidateDiscoveryServiceImpl`
* `com.hyrrapp.modules.profile.storage`: `LocalFileSystemProfileDocumentStorageService`

### Frontend Application Structure (`src/main/resources/static/app/`)
* `/user/profile/`: Candidate profile dashboard, modal editors, document manager.
* `/user/view-profile/`: Public and preview personal profile viewer.
* `/company-owner/organization/company-profile/`: Strict 4-file Company Owner profile editor (`.html`, `.css`, `.js`, `.api.js`).
* `/company-admin/profile/`: Company Admin profile workspace.
* `/recruiter/candidate-profile/`: Recruiter discovery search and candidate evaluation.
* `/hiring-manager/candidates/`: Scoped candidate review for hiring managers.
* `/admin/`: Admin user governance, company verification review, and platform audits.

---

## 3. Test Execution Commands & Baseline Verification

### Full Profiles Automated Test Suite
```powershell
.\mvnw.cmd test "-Dtest=com.hyrrapp.modules.profile.**.*Test,com.hyrrapp.modules.company.controller.*ProfileIntegrationTest,com.hyrrapp.modules.user.controller.AdminProfileGovernanceSecurityTest"
```
* **Executed:** 262 tests across 21 test classes
* **Passed:** 262 (100%)
* **Failures / Errors:** 0
* **Build Status:** `BUILD SUCCESS`

### Full Application Compile
```powershell
.\mvnw.cmd compile
```
* **Status:** `BUILD SUCCESS` (Compiled all resources and source files cleanly).

---

## 4. Database Migrations & Schema Setup

The database schema is managed via Flyway. The Profiles platform relies on migrations `V1__init.sql` through `V35__candidate_discovery_indexes.sql`.

### Migration Execution
* **Automatic on Startup:** Spring Boot executes pending Flyway migrations automatically when `spring.flyway.enabled=true`.
* **Manual Execution:**
  ```powershell
  .\mvnw.cmd flyway:migrate
  ```

### Key Relational Tables
* `user_profiles`: Canonical candidate profile root.
* `profile_experience`, `profile_education`, `profile_skills`, `profile_projects`, `profile_certifications`: Cascade-managed child tables.
* `user_profile_privacy`: Field and section-level privacy flags.
* `profile_documents`: Uploaded resumes and portfolio files.
* `company_profiles`: Canonical company organization data, branding, and verification status.
* `company_members`: Multi-tenant company memberships and scoped roles.
* `company_work_profiles`: Per-company professional work identities.
* `candidate_career_preferences`: Recruiter search matching preferences.

---

## 5. Startup & Run Instructions

### 1. Configure Environment Variables
Set the following environment variables (do not commit secrets to Git):
* `SPRING_PROFILES_ACTIVE`: `prod` or `dev`
* `SPRING_DATASOURCE_URL`: `jdbc:postgresql://<host>:5432/<database>`
* `SPRING_DATASOURCE_USERNAME`: `<db_user>`
* `SPRING_DATASOURCE_PASSWORD`: `<db_password>`
* `JWT_SECRET`: High-entropy 256-bit signing secret
* `APP_STORAGE_BASE_PATH`: Path to persistent file storage directory (e.g., `/var/data/hyrrapp/storage`)

### 2. Run Application
```powershell
.\mvnw.cmd spring-boot:run
```
The server will start on port `8080` (or `server.port`).

---

## 6. Manual Smoke-Test Checklist

| Step | Area | Action | Expected Outcome |
| :---: | :--- | :--- | :--- |
| **1** | Auth | Login as candidate (`USER`) | JWT token issued with `ROLE_USER`. |
| **2** | Personal Profile | Navigate to `/app/user/profile/profile.html` | Profile dashboard loads; completion percentage displays accurately. |
| **3** | Profile Editing | Edit headline and bio in modal; click Save | Toast indicates success; fresh reload reflects saved headline. |
| **4** | Documents | Upload a PDF resume | Resume appears in documents table; secure download link works. |
| **5** | Privacy | Toggle `isContactVisible` to `false` | Visiting public profile hides email and phone number. |
| **6** | Company Switcher | Login as multi-company user; select Company B | Header passes `X-Company-Id`; workspace reloads with Company B context. |
| **7** | Company Owner | Edit company branding at `/app/company-owner/` | Logo and social links save cleanly. |
| **8** | Recruiter Search | Search candidates by keyword at `/app/recruiter/` | Discovery results show permitted candidates; private profiles omitted. |
| **9** | Admin Governance | Navigate to `/app/admin/users/` as `ADMIN` | User listing and verification queue load; actions log audit records. |

---

## 7. Security & Privacy Highlights

1. **Strict Context Validation:** Client-supplied company IDs are never trusted blindly; all requests are validated through `CompanySecurityEvaluator`.
2. **Object Ownership:** Personal profile mutations are tied to the authenticated user's token; foreign IDOR mutations are blocked.
3. **Data Redaction:** Public endpoints return sanitized DTOs without sensitive personal contact details or password hashes.
4. **File Protection:** Traversal attacks (`../../`) and dangerous extensions are rejected before reaching disk.

---

## 8. Handover Confirmation

All 28 Modules of the HirrApp Profiles platform are fully integrated, tested, and ready for deployment.
