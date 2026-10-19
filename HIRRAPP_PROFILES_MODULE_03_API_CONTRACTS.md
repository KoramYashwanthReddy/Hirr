# HIRRAPP — PROFILES PLATFORM MODULE 03

## Profile API Contracts, DTOs, Validation and Error Handling

**Date:** 2026-10-19  
**Module:** 03 of 28  
**Scope:** Canonical profile API contracts, request and response DTO definitions, server-side validation rules, standardized error handling, and frontend compatibility.  
**Author:** Senior Java Backend Architect, Spring Boot Engineer, API Designer, Application Security Engineer  

---

### Section A — Implementation Summary

Module 03 establishes comprehensive, secure, and backwards-compatible API contracts for the three distinct profile concepts in HirrApp:
1. **Personal Profile:** The canonical professional identity of a candidate/user account (`UserProfile`).
2. **Company Profile:** The organization identity of an enterprise tenant (`Company`).
3. **Company-Specific Work Profile:** The workplace role, title, department, contact, and permissions of a member within a specific company (`CompanyMember`).

#### Key Accomplishments:
* **Privacy Defect Remediation:** Completely resolved the critical PII leak in `GET /api/profile/view/{userId}` and its aliases (`/api/profile/{userId}`, `/api/profile/user/{userId}`). For third-party viewers, direct contact PII (`email`, `phone`, `phoneType`, `birthdayMonth`, `birthdayDay`, `instantMessaging`) is strictly redacted (`null`). If `publicVisibility` is set to `false`, career history sections and narratives are also completely redacted.
* **Server-Side Jakarta Bean Validation:** Added explicit validation annotations (`@NotBlank`, `@Size`, `@Pattern`, `@Min`, `@Max`, `@Email`) across all request DTOs (`HeaderIntroRequest`, `AboutRequest`, `ContactInfoRequest`, `CustomUrlRequest`, `CausesRequest`, `PhotoRequest`, `CoverPhotoRequest`, `UpdateCompanyProfileRequest`, `UpdateCompanyOwnerProfileRequest`, `UpdateMemberRoleRequest`, and `FullProfileResponse` inner DTOs).
* **Controller Validation Enforcement:** Added `@Valid` to all `@RequestBody` controller parameters in `ProfileController` and `CompanyManagementController`.
* **Standardized Error Responses:** Wired validation exceptions to the existing `GlobalExceptionHandler` returning `ErrorResponse.ofValidation(...)` with HTTP 400, `ErrorCode.VALIDATION_ERROR`, safe human-readable messages, and structured `fieldErrors` map with zero stack trace leakage.
* **Protected Field Guardrails:** Added uniqueness verification on owner profile email updates (`existsByEmailAndIdNot`), preventing account hijacking or duplicate email collisions.
* **Frontend Compatibility:** Preserved all existing frontend contracts across `view-profile`, `user-profile`, `view-company`, and `company-profile` pages without changing visual designs, and respecting the strict 4-file convention for Company Owner feature folders.

---

### Section B — Existing API Inventory

| HTTP Method | Route | Controller | Handler Method | Domain Scope |
|---|---|---|---|---|
| `GET` | `/api/profile` | `ProfileController` | `getFullProfile` | Personal Profile (Authenticated Self) |
| `GET` | `/api/users/me/profile` | `ProfileController` | `getFullProfile` | Personal Profile (Self Alias) |
| `GET` | `/api/profile/view/{userId}` | `ProfileController` | `getProfileByUserId` | Personal Profile (Third-Party / Public Discovery) |
| `GET` | `/api/profile/{userId}` | `ProfileController` | `getProfileByUserId` | Personal Profile (Direct ID Alias) |
| `GET` | `/api/profile/user/{userId}` | `ProfileController` | `getProfileByUserId` | Personal Profile (Frontend API Alias) |
| `PUT` | `/api/profile/header-intro` | `ProfileController` | `updateHeaderIntro` | Personal Profile (Names, Headline, Location) |
| `PUT` | `/api/profile/about` | `ProfileController` | `updateAbout` | Personal Profile (About Summary) |
| `PUT` | `/api/profile/contact-info` | `ProfileController` | `updateContactInfo` | Personal Profile (Phone, Birthday, Website, IM) |
| `PUT` | `/api/profile/preferences` | `ProfileController` | `updatePreferences` | Personal Profile (Privacy & Recruiter Signal) |
| `PUT` | `/api/profile/custom-url` | `ProfileController` | `updateCustomUrl` | Personal Profile (Vanity Slug) |
| `PUT` | `/api/profile/causes` | `ProfileController` | `updateCauses` | Personal Profile (Causes List) |
| `PUT`/`POST` | `/api/profile/photo` | `ProfileController` | `updateProfilePhoto` | Personal Profile (Avatar URL) |
| `DELETE` | `/api/profile/photo` | `ProfileController` | `deleteProfilePhoto` | Personal Profile (Remove Avatar) |
| `PUT`/`POST` | `/api/profile/cover-photo` | `ProfileController` | `updateCoverPhoto` | Personal Profile (Banner URL) |
| `DELETE` | `/api/profile/cover-photo` | `ProfileController` | `deleteCoverPhoto` | Personal Profile (Remove Banner) |
| `POST` | `/api/profile/experiences` | `ProfileController` | `saveExperience` | Personal Career (Work Experience) |
| `DELETE` | `/api/profile/experiences/{id}` | `ProfileController` | `deleteExperience` | Personal Career (Work Experience) |
| `POST` | `/api/profile/educations` | `ProfileController` | `saveEducation` | Personal Career (Education) |
| `DELETE` | `/api/profile/educations/{id}` | `ProfileController` | `deleteEducation` | Personal Career (Education) |
| `POST` | `/api/profile/certifications` | `ProfileController` | `saveCertification` | Personal Career (Certifications) |
| `DELETE` | `/api/profile/certifications/{id}` | `ProfileController` | `deleteCertification` | Personal Career (Certifications) |
| `POST` | `/api/profile/projects` | `ProfileController` | `saveProject` | Personal Career (Projects) |
| `DELETE` | `/api/profile/projects/{id}` | `ProfileController` | `deleteProject` | Personal Career (Projects) |
| `POST` | `/api/profile/skills` | `ProfileController` | `saveSkill` | Personal Career (Skills) |
| `DELETE` | `/api/profile/skills/{id}` | `ProfileController` | `deleteSkill` | Personal Career (Skills) |
| `GET` | `/api/company/{companyId}/profile` | `CompanyManagementController` | `getCompanyProfile` | Company Organization Profile |
| `PUT` | `/api/company/{companyId}/profile` | `CompanyManagementController` | `updateCompanyProfile` | Company Organization Profile |
| `GET` | `/api/companies/public/{companyId}` | `CompanyViewController` | `getCompanyById` | Public Company Profile |
| `GET` | `/api/companies/public/name/{name}` | `CompanyViewController` | `getCompanyByName` | Public Company Profile Search |
| `GET` | `/api/companies/public/similar` | `CompanyViewController` | `getSimilarCompanies` | Public Similar Companies |
| `GET` | `/api/company/owner-profile` | `CompanyManagementController` | `getOwnerProfile` | Company Work Profile (Owner) |
| `PUT` | `/api/company/owner-profile` | `CompanyManagementController` | `updateOwnerProfile` | Company Work Profile (Owner) |
| `GET` | `/api/company/my-memberships` | `CompanyManagementController` | `getMyMemberships` | User Memberships List |
| `GET` | `/api/company/{companyId}/team` | `CompanyManagementController` | `getTeamMembers` | Scoped Team Work Profiles |
| `PUT` | `/api/company/{companyId}/team/{memberId}` | `CompanyManagementController` | `updateMemberRole` | Scoped Team Work Profile Role/Title |

---

### Section C — API Contract Matrix

| Route & Method | Auth / Roles | Request DTO | Response DTO | Expected Statuses | Privacy & Authorization Constraints |
|---|---|---|---|---|---|
| `GET /api/profile` | Authenticated | None | `FullProfileResponse` | 200, 401 | Owner only. Returns full personal profile including contact PII. |
| `GET /api/profile/view/{userId}` | Authenticated | None | `FullProfileResponse` | 200, 401, 404 | If viewer is self/admin, returns full profile. Otherwise, PII is redacted (`null`). If `publicVisibility` is false, career sections are empty. |
| `PUT /api/profile/header-intro` | Authenticated | `HeaderIntroRequest` | `FullProfileResponse` | 200, 400, 401 | Authenticated owner only. Validates `@NotBlank` on names, max lengths on location/headline. |
| `PUT /api/profile/about` | Authenticated | `AboutRequest` | `FullProfileResponse` | 200, 400, 401 | Authenticated owner only. Limits summary to 4000 characters. |
| `PUT /api/profile/contact-info` | Authenticated | `ContactInfoRequest` | `FullProfileResponse` | 200, 400, 401 | Authenticated owner only. Validates phone, birthday, website URL, and IM lengths. |
| `PUT /api/profile/preferences` | Authenticated | `PreferencesRequest` | `FullProfileResponse` | 200, 400, 401 | Authenticated owner only. Modifies `publicVisibility`, `shareUpdates`, `recruiterSignal`. |
| `PUT /api/profile/custom-url` | Authenticated | `CustomUrlRequest` | `FullProfileResponse` | 200, 400, 401 | Authenticated owner only. Enforces regex `^[a-zA-Z0-9_-]+$` and 3–100 char length. |
| `GET /api/company/{companyId}/profile` | Authenticated (Member) | None | `CompanyProfileResponse` | 200, 401, 403, 404 | Enforces active membership in target company. Returns branding, stats, and socials. |
| `PUT /api/company/{companyId}/profile` | `COMPANY_OWNER`, `COMPANY_ADMIN` | `UpdateCompanyProfileRequest` | `CompanyProfileResponse` | 200, 400, 401, 403, 404 | Requires owner or admin role in target company. Persists all 18 organization fields. |
| `GET /api/company/owner-profile` | Authenticated | None | `CompanyOwnerProfileResponse` | 200, 401, 403 | Returns owner workplace identity within their active organization. |
| `PUT /api/company/owner-profile` | Authenticated (`COMPANY_OWNER`) | `UpdateCompanyOwnerProfileRequest` | `CompanyOwnerProfileResponse` | 200, 400, 401, 403, 409 | Validates email collision. Updates owner work profile (`CompanyMember`) without mutating other memberships. |
| `GET /api/company/my-memberships` | Authenticated | None | `List<TeamMemberResponse>` | 200, 401 | Returns active memberships belonging strictly to caller's `userId`. |
| `PUT /api/company/{companyId}/team/{memberId}` | `COMPANY_OWNER`, `COMPANY_ADMIN` | `UpdateMemberRoleRequest` | `TeamMemberResponse` | 200, 400, 401, 403, 404 | Enforces target member belongs to `companyId`. Validates role not null. |

---

### Section D — DTO Inventory

1. **`FullProfileResponse`:**
   - **Direction:** Response.
   - **Responsibility:** Returns the canonical personal candidate profile. Used by owner for self-editing, and by third parties with automatic PII redaction.
2. **`ProfileRequests.HeaderIntroRequest`:**
   - **Direction:** Request.
   - **Responsibility:** Carries candidate names, headline, pronouns, industry, current position, and location coordinates.
3. **`ProfileRequests.AboutRequest`:**
   - **Direction:** Request.
   - **Responsibility:** Carries candidate biography narrative (`aboutSummary`).
4. **`ProfileRequests.ContactInfoRequest`:**
   - **Direction:** Request.
   - **Responsibility:** Carries personal phone, phone type, birthday, website URL, and IM handle.
5. **`ProfileRequests.PreferencesRequest`:**
   - **Direction:** Request.
   - **Responsibility:** Controls candidate discovery flags (`publicVisibility`, `shareUpdates`, `recruiterSignal`).
6. **`ProfileRequests.CustomUrlRequest`:**
   - **Direction:** Request.
   - **Responsibility:** Configures the public candidate vanity URL slug.
7. **`CompanyProfileResponse`:**
   - **Direction:** Response.
   - **Responsibility:** Represents canonical enterprise tenant identity (name, tagline, branding, contact, size, socials, jobs count).
8. **`UpdateCompanyProfileRequest`:**
   - **Direction:** Request.
   - **Responsibility:** Updates 18 organization branding and operational fields on `Company`.
9. **`CompanyOwnerProfileResponse`:**
   - **Direction:** Response.
   - **Responsibility:** Represents the contextual work profile and administrative account status of an organization owner.
10. **`UpdateCompanyOwnerProfileRequest`:**
    - **Direction:** Request.
    - **Responsibility:** Updates owner workplace attributes (`title`, `department`, `location`, `bio`, `emergencyContact*`) on `CompanyMember`.
11. **`TeamMemberResponse`:**
    - **Direction:** Response.
    - **Responsibility:** Carries scoped workplace attributes for team member cards and multi-company membership switches.
12. **`UpdateMemberRoleRequest`:**
    - **Direction:** Request.
    - **Responsibility:** Updates company-scoped role, department, title, permissions, and active status of a team member.

---

### Section E — Validation Matrix

| Field | DTO | Rule | Error Message / Code |
|---|---|---|---|
| `firstName` | `HeaderIntroRequest` | `@NotBlank`, `@Size(max = 50)` | "First name is required" / `VALIDATION_ERROR` |
| `lastName` | `HeaderIntroRequest` | `@NotBlank`, `@Size(max = 50)` | "Last name is required" / `VALIDATION_ERROR` |
| `headline` | `HeaderIntroRequest` | `@Size(max = 255)` | "Headline must not exceed 255 characters" |
| `aboutSummary` | `AboutRequest` | `@Size(max = 4000)` | "About summary must not exceed 4000 characters" |
| `phone` | `ContactInfoRequest` | `@Size(max = 30)` | "Phone number must not exceed 30 characters" |
| `customUrl` | `CustomUrlRequest` | `@NotBlank`, `@Size(min = 3, max = 100)`, `@Pattern` | "Custom URL may only contain alphanumeric characters, underscores, and hyphens" |
| `email` | `UpdateCompanyProfileRequest` | `@Email`, `@Size(max = 255)` | "Company email must be a valid email address" |
| `foundedYear` | `UpdateCompanyProfileRequest` | `@Min(1800)`, `@Max(2100)` | "Founded year must be 1800 or later" |
| `tagline` | `UpdateCompanyProfileRequest` | `@Size(max = 500)` | "Tagline must not exceed 500 characters" |
| `description` | `UpdateCompanyProfileRequest` | `@Size(max = 2000)` | "Description must not exceed 2000 characters" |
| `role` | `UpdateMemberRoleRequest` | `@NotNull` | "Role is required" / `VALIDATION_ERROR` |
| `email` | `UpdateCompanyOwnerProfileRequest` | `@Email`, `@Size(max = 100)`, Uniqueness check | `DuplicateResourceException` if email belongs to another user |

---

### Section F — Error Contract

All validation and business exceptions produce a standardized, structured JSON payload handled centrally by [GlobalExceptionHandler.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/exception/GlobalExceptionHandler.java):

```json
{
  "success": false,
  "status": 400,
  "error": "Bad Request",
  "code": "VALIDATION_ERROR",
  "message": "Validation failed for one or more fields",
  "path": "/api/profile/header-intro",
  "fieldErrors": {
    "firstName": "First name is required",
    "headline": "Headline must not exceed 255 characters"
  },
  "timestamp": "2026-10-19T17:15:00.000000"
}
```

#### Common Handled Exceptions:
* `MethodArgumentNotValidException` -> HTTP 400 with `fieldErrors` map.
* `ConstraintViolationException` -> HTTP 400 with parameter-level `errors` map.
* `ResourceNotFoundException` -> HTTP 404 with safe message (`"User not found with id: '101'"`).
* `DuplicateResourceException` -> HTTP 409 Conflict (`"User already exists with email: '...'"`).
* `AccessDeniedException` -> HTTP 403 Forbidden with security context logging.

---

### Section G — Security and Privacy Findings

1. **Profile Privacy Enforcement:**
   * Before Module 03, `GET /api/profile/view/{userId}` leaked full email, phone, birthday, and career history regardless of `publicVisibility`.
   * Now, `ProfileServiceImpl.getFullProfileByUserId` inspects the viewer principal:
     - If the viewer is the profile owner or platform administrator (`ROLE_ADMIN`, `ROLE_SUPER_ADMIN`), full access is granted.
     - For third-party viewers, contact PII (`email`, `phone`, `phoneType`, `birthdayMonth`, `birthdayDay`, `instantMessaging`) is set to `null`.
     - If `publicVisibility` is `false`, career histories, educations, certifications, skills, and projects are converted to empty lists (`Collections.emptyList()`).
2. **Protected Field Immutability:**
   * Global `role`, `active` status, and `userId` cannot be injected or modified via normal profile requests.
   * `updateOwnerProfile` checks `userRepository.existsByEmailAndIdNot`, preventing an owner from taking another user's email address.
3. **Tenant & Membership Boundary:**
   * `CompanyManagementController` enforces `accessPolicyService.enforceCompanyMembership` on all company profile and team endpoints, preventing cross-tenant data access.

---

### Section H — Frontend Compatibility

* **`src/main/resources/static/app/user/view-profile/`:**
  - Tested compatibility with `view-profile.api.js` and `view-profile.js`.
  - Verified that `currentProfileData` renders cleanly even when contact PII is redacted (`null`).
* **`src/main/resources/static/app/user/user-profile/`:**
  - Verified `user-profile.api.js` calling `/api/profile/user/{userId}` works cleanly through the added route alias.
* **`src/main/resources/static/app/user/view-company/`:**
  - Verified `view-company.api.js` calling `/api/companies/public/{companyId}` and `/api/companies/public/name/{name}` preserves contract compatibility.
* **`src/main/resources/static/app/company-owner/organization/company-profile/`:**
  - Verified `company-profile.api.js` calling `GET` and `PUT` on `/api/company/{companyId}/profile` matches the 18 organization fields.
  - Preserved the strict 4-file convention: `.html`, `.css`, `.js`, `.api.js`.

---

### Section I — Test Results

Executed automated test suite via Maven:
`.\mvnw.cmd test "-Dtest=ProfileApiContractsAndValidationTest,CanonicalProfileDataArchitectureTest"`

#### Results:
```
[INFO] Running Module 02: Canonical Personal Profile, Company Profile, and Membership Data Architecture Tests
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running Module 03: Profile API Contracts, Validation, and Privacy Regression Tests
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0
[INFO] Results:
[INFO] Tests run: 16, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

#### Detailed Test Verification:
1. `headerIntroRequestValidation`: **PASSED** (Validates `@NotBlank` on names and string lengths).
2. `customUrlRequestValidation`: **PASSED** (Validates regex pattern `^[a-zA-Z0-9_-]+$` and min/max length).
3. `updateCompanyProfileRequestValidation`: **PASSED** (Validates `@Email`, `@Min`, `@Max`, and description length).
4. `updateMemberRoleRequestValidation`: **PASSED** (Enforces `@NotNull` on `CompanyRole`).
5. `ownerViewingOwnProfileReceivesFullPII`: **PASSED** (Owner receives all personal contact fields).
6. `thirdPartyViewingPublicProfileHasPIIRedacted`: **PASSED** (Third party cannot access candidate email, phone, birthday, or IM).
7. `thirdPartyViewingPrivateProfileHasEverythingRedacted`: **PASSED** (Private profile completely hides career history and bio).
8. `administratorViewingProfileRetainsFullAccess`: **PASSED** (Platform admin retains full audit visibility).
9. `updateOwnerProfilePreventsDuplicateEmailHijacking`: **PASSED** (Throws `DuplicateResourceException` on email collision).

---

### Section J — Remaining Work (Roadmap Modules 04–28)

* **Module 04 (Company Organization Profile Contract & Validation):** Formalize corporate verification document validation, SLA tracking, and branding asset upload pipelines.
* **Module 05 (Company Member Work Profile Service & Scoped Access):** Implement multi-tenant invitation redemption, department-level RBAC, and ownership transfer workflows.
* **Module 06 (Candidate Career, Experience & Education Sub-Domain):** Dedicated nested controllers and verification workflows for employment and degree claims.
