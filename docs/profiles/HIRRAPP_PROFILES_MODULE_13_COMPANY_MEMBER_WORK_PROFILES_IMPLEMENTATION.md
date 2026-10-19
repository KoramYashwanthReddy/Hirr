# HIRRAPP — MODULE 13 IMPLEMENTATION REPORT

## Company-Specific Member Work Profiles and Professional Identity

---

### 1. Executive Summary

Module 13 establishes the canonical separation between **Personal Profile Identity** (`User` and `UserProfile`), **Company-Specific Work Profiles** (`CompanyMember`), and **Global Application Roles vs Company-Scoped Roles** across HirrApp. 

In a multi-organization platform, an individual user may participate in multiple companies with completely distinct professional identities:
- For example, in **Company A**, an individual may hold the title **Lead Talent Partner** in the **Talent Acquisition** department, with work email `yashwanth.lead@acme.com`.
- In **Company B**, that same user may be a **Technical Interviewer** in the **Engineering & Infra** department with a separate corporate email or work phone.
- Meanwhile, the user's **Personal Profile** (personal email, personal headline, skills, education, employment history, and resume) remains authoritative across the platform and is never mutated by company-specific work actions.

This implementation extends the canonical `CompanyMember` model without redundant parallel tables, implements strict server-side validation, enforces company-boundary isolation and role authorization, reconciles the existing role-specific user interfaces (Company Owner, Company Admin, Recruiter, Team Management), and verifies the implementation with 41 passing backend and security test cases.

---

### 2. Existing Membership and Work-Profile Architecture

Before Module 13, the repository contained:
- `com.hyrrapp.modules.auth.entity.User`: Root authentication identity (`id`, `name`, `email`, `role`, `status`).
- `com.hyrrapp.modules.user.entity.UserProfile`: Canonical personal profile (`firstName`, `lastName`, `headline`, `phone`, `aboutSummary`, `profilePhotoUrl`, etc.).
- `com.hyrrapp.modules.superadmin.entity.Company`: Authoritative organization entity.
- `com.hyrrapp.modules.company.entity.CompanyMember`: Membership join entity connecting `User` to `Company` with `role`, `status`, `department`, `title`, `phone`, `location`, `timeZone`, `about`, `accessType`, `permissions`, `emergencyContactName`, `emergencyContactPhone`, `emergencyContactRelation`.

#### Architectural Gap Analysis & Corrections:
1. **Missing Work-Profile Fields**: `work_email` (allowing separate corporate email from login email), `employment_type` (`FULL_TIME`, `PART_TIME`, `CONTRACTOR`, `INTERN`), `department_id` (foreign key reference to canonical `Department`), and `reports_to_member_id` (reporting hierarchy).
2. **Hardcoded Fallbacks in Service Layer**: `CompanyTeamServiceImpl.java` previously contained hardcoded mock fallbacks (e.g., `"Koram Bhupal Reddy"`, `"Rajesh Reddy"`, `"+91 98765 43210"`). These were removed and replaced with dynamic persisted entity fields.
3. **Endpoint Gaps**: Recruiters and individual members had no dedicated self-service work-profile endpoints (`GET/PUT /api/company/{companyId}/work-profile/me` and `/api/recruiter/profile`), causing recruiter UIs to fall back to static data.
4. **Emergency Contact Privacy**: Emergency contacts belong to confidential HR/workspace data and must never be exposed to regular colleagues.

---

### 3. Existing UI Inventory

| UI Page / Location | Prior State | Audit Findings | Module 13 Correction |
| :--- | :--- | :--- | :--- |
| **Recruiter Profile**<br>`src/main/resources/static/app/recruiter/profile/` | Static/Fallback | Fetched from nonexistent `/api/recruiter/profile`, fell back to hardcoded demo recruiter | Replaced fallback with live `/api/recruiter/profile` API, added Edit Work Profile modal, wired work email, title, department, location, timezone, and work bio. |
| **Company Owner Profile**<br>`src/main/resources/static/app/company-owner/profile/` | Hardcoded Fallback Object | `profile.js` contained default object with `"Koram Bhupal Reddy"` and `"Rajesh Reddy"` | Replaced hardcoded demo values with clean dynamic initialization from `/api/company/owner-profile`, removed mock emergency contacts. |
| **Company Admin Profile**<br>`src/main/resources/static/app/company-admin/profile/` | Disconnected UI | `profile.api.js` returned mock object; save button fired `alert()` without backend call | Connected `profile.api.js` and `profile.js` to `/api/company/{companyId}/canonical-profile` with toast feedback. |
| **Team Management & Invitations**<br>`src/main/resources/static/app/company-owner/organization/team-invitations/` | Incomplete Edit Modal | `setupEditRoleModal` only allowed editing role, department, and scope; title, work email, phone, and employment type were missing | Added title, work email, phone, and employment type to edit modal and wired persistence to `/api/company/{companyId}/team/{memberId}`. |
| **User Personal Profile**<br>`src/main/resources/static/app/user/profile/` | Working Canonical | Personal identity, education, experience, portfolio, skills | Retained unchanged; verified personal contact data is strictly isolated from company work contacts. |

---

### 4. Data-Model Decisions

1. **No Duplicate Membership Tables**: Reused `CompanyMember` (`company_members` table) as the single source of truth for company membership and company-specific work identity.
2. **Contact Separation**:
   - `User.email`: Platform authentication identity.
   - `UserProfile.phone`: Personal contact phone.
   - `CompanyMember.workEmail`: Company-specific corporate email address.
   - `CompanyMember.phone`: Company-specific work phone number.
   - *Rule*: Updating `workEmail` or `phone` on a work profile never overwrites `User.email` or `UserProfile.phone`.
3. **Department Reference**:
   - Supported both `department` (display string) and `departmentId` (reference to canonical `Department`).
   - When `departmentId` is supplied, verified that the department belongs to the same `companyId` and synchronized `department` name.
4. **Reporting Hierarchy Safety**:
   - Self-reporting is rejected (`reportsToMemberId == memberId`).
   - Reporting manager must belong to the same company.
   - Direct circular reporting (A reports to B while B reports to A) is rejected.

---

### 5. Files Created

1. `src/main/java/com/hyrrapp/modules/company/dto/CompanyWorkProfileResponse.java`: Canonical response DTO for company-specific work profile.
2. `src/main/java/com/hyrrapp/modules/company/dto/UpdateMyCompanyWorkProfileRequest.java`: DTO for self-service updates to permitted member work-profile fields.
3. `src/main/java/com/hyrrapp/modules/company/dto/UpdateMemberWorkProfileAdminRequest.java`: DTO for admin/owner updates to member official work profile, role, status, and reporting manager.
4. `src/main/java/com/hyrrapp/modules/company/service/CompanyWorkProfileService.java`: Service interface for member work-profile operations.
5. `src/main/java/com/hyrrapp/modules/company/service/impl/CompanyWorkProfileServiceImpl.java`: Comprehensive service implementation with authorization, validation, and privacy masking.
6. `src/main/java/com/hyrrapp/modules/company/controller/CompanyWorkProfileController.java`: REST controller exposing scoped work-profile endpoints.
7. `src/test/java/com/hyrrapp/modules/company/controller/CompanyWorkProfileManagementTest.java`: 14 comprehensive unit and security test cases.

---

### 6. Files Modified

1. `src/main/java/com/hyrrapp/modules/company/entity/CompanyMember.java`: Added `departmentId`, `workEmail`, `employmentType`, and `reportsTo`.
2. `src/main/java/com/hyrrapp/modules/company/dto/TeamMemberResponse.java`: Added `departmentId`, `workEmail`, `employmentType`, `reportsToMemberId`, `reportsToMemberName`.
3. `src/main/java/com/hyrrapp/modules/company/dto/TeamMemberDetailResponse.java`: Added `departmentId`, `workEmail`, `employmentType`, `reportsToMemberId`, `reportsToMemberName`.
4. `src/main/java/com/hyrrapp/modules/company/dto/UpdateMemberRoleRequest.java`: Added `departmentId`, `workEmail`, `employmentType`, `reportsToMemberId`.
5. `src/main/java/com/hyrrapp/modules/company/service/impl/CompanyTeamServiceImpl.java`: Removed hardcoded mock fallbacks; updated `mapToResponse`, `mapToDetailResponse`, and `updateMemberRole` to handle new work-profile fields.
6. `src/main/resources/static/app/company-owner/organization/team-invitations/team-invitations.html`: Added job title, work email, phone, and employment type inputs to edit modal.
7. `src/main/resources/static/app/company-owner/organization/team-invitations/team-invitations.js`: Wired edit modal to read and submit work-profile fields.
8. `src/main/resources/static/app/company-owner/profile/profile.js`: Removed hardcoded mock fallbacks.
9. `src/main/resources/static/app/company-admin/profile/profile.api.js`: Replaced mock object with real API call to `/api/company/{companyId}/canonical-profile`.
10. `src/main/resources/static/app/company-admin/profile/profile.js`: Replaced placeholder alert with real API persistence and toast notification.
11. `src/main/resources/static/app/recruiter/profile/profile.api.js`: Added real `getProfile()` and `updateProfile()` calling `/api/recruiter/profile`.
12. `src/main/resources/static/app/recruiter/profile/profile.html`: Added Edit Work Profile button, work profile fields, and edit modal.
13. `src/main/resources/static/app/recruiter/profile/profile.js`: Implemented live data loading and edit form submission.

---

### 7. Database Migrations and Schema Changes

The entity `CompanyMember` maps to table `company_members`:
- Added column `department_id` (`BIGINT`, references `departments(id)`).
- Added column `work_email` (`VARCHAR(150)`).
- Added column `employment_type` (`VARCHAR(50)`).
- Added column `reports_to_member_id` (`BIGINT`, references `company_members(id)`).

These columns are non-destructive and nullable, preserving all existing records.

---

### 8. APIs Added or Modified

| HTTP Method | Route | Auth / Role | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/company/{companyId}/work-profile/me` | Authenticated Active Member | Retrieves the authenticated user's work profile in the specified company. |
| `PUT` | `/api/company/{companyId}/work-profile/me` | Authenticated Active Member | Updates the authenticated user's permitted self-service work-profile fields. |
| `GET` | `/api/company/{companyId}/members/{memberId}/work-profile` | Active Colleague / Admin | Retrieves another company member's work profile (emergency contacts masked for colleagues). |
| `PUT` | `/api/company/{companyId}/members/{memberId}/work-profile` | Company Owner / Admin | Administratively updates member work profile, title, role, department, and reporting manager. |
| `GET` | `/api/company/work-profiles/me` | Authenticated User | Lists all company work profiles across user's active company memberships. |
| `GET` | `/api/recruiter/profile` | Authenticated Recruiter | Convenience endpoint retrieving recruiter's active company work profile. |
| `PUT` | `/api/recruiter/profile` | Authenticated Recruiter | Updates recruiter's active company work profile. |
| `PUT` | `/api/company/{companyId}/team/{memberId}` | Company Owner / Admin | Extended to update work email, title, employment type, and reporting manager. |

---

### 9. Validation Rules

- **Email Format**: Validated via `@Email` on `workEmail` (max 150 chars).
- **String Lengths**: `title` (max 100), `department` (max 100), `phone` (max 30), `location` (max 100), `timeZone` (max 50), `about` (max 2000), `employmentType` (max 50).
- **Department Existence**: When `departmentId` is supplied, validated that the department exists and belongs to the specified `companyId`.
- **Reporting Hierarchy**:
  - `reportsToMemberId` cannot equal target `memberId` (no self-reporting).
  - Reporting manager must belong to the same `companyId`.
  - Circular reporting relationships (e.g. A reports to B while B reports to A) are rejected.
- **Protected Fields**: Self-service endpoints reject any attempts to elevate role, change membership status, or reassign company.

---

### 10. Authorization and Company-Isolation Rules

1. **Company Isolation**: A user belonging to Company A cannot view or modify Company B member profiles. All queries and checks explicitly scope by `companyId`.
2. **Membership Status Restriction**: Only `ACTIVE` members can view and update work profiles. Suspended, inactive, or removed memberships return `403 Forbidden`.
3. **Emergency Contact Privacy**: Emergency contacts (`emergencyContactName`, `emergencyContactPhone`, `emergencyContactRelation`) are masked (`null`) when viewed by standard colleagues, and exposed only to the member themselves or company administrators/owners.
4. **Ownership Protection**: Non-owner members cannot modify a `COMPANY_OWNER` work profile. Ownership transfer remains strictly within the dedicated ownership transfer workflow.

---

### 11. Role-Specific UI Corrections

- **Recruiter Profile**:
  - Real database integration replacing static mock fallback.
  - Interactive "Edit Work Profile" modal allowing recruiters to update their company title, department, work email, phone, location, timezone, and internal bio.
  - Distinct display of Personal Email vs Company Work Email.
- **Company Admin Profile**:
  - Replaced mock responses with live calls to `/api/company/{companyId}/canonical-profile`.
  - Replaced browser `alert()` with API request and toast notifications.
- **Team Management (Company Owner & Admin)**:
  - Added Job Title, Work Email, Phone, and Employment Type fields into `co-edit-role-form`.
  - Successfully wired save operations to update both RBAC and work-profile metadata.

---

### 12. Tests Created and Executed

Test Suite: `src/test/java/com/hyrrapp/modules/company/controller/CompanyWorkProfileManagementTest.java`
- `testGetMyWorkProfile_Success`: Verifies retrieval of active work profile.
- `testGetMyWorkProfile_InactiveMembership_ThrowsAccessDenied`: Verifies inactive members cannot access work profiles.
- `testGetMyWorkProfile_NotFound_Throws404`: Verifies 404 on nonexistent membership.
- `testUpdateMyWorkProfile_Success`: Verifies updating permitted fields without mutating `User.email`.
- `testUpdateMyWorkProfile_DepartmentSync`: Verifies synchronization of department name from `departmentId`.
- `testUpdateMyWorkProfile_InvalidDepartment`: Verifies bad request on invalid department ID.
- `testGetMemberWorkProfile_ColleagueHidesEmergencyContacts`: Verifies privacy masking for colleagues.
- `testGetMemberWorkProfile_AdminCanViewEmergencyContacts`: Verifies admins can view emergency contact details.
- `testUpdateMemberWorkProfileByAdmin_Success`: Verifies administrative work profile updates.
- `testUpdateMemberWorkProfileByAdmin_NonAdmin_ThrowsAccessDenied`: Verifies recruiters cannot administratively update others.
- `testUpdateMemberWorkProfileByAdmin_SelfReporting_ThrowsBadRequest`: Verifies self-reporting prevention.
- `testUpdateMemberWorkProfileByAdmin_CrossCompanyReporting_ThrowsBadRequest`: Verifies cross-company manager assignment rejection.
- `testGetAllMyWorkProfiles_MultiCompany`: Verifies multi-company work-profile retrieval.
- `testGetRecruiterDefaultWorkProfile`: Verifies `/api/recruiter/profile` convenience endpoint.

---

### 13. Exact Build and Test Results

```
[INFO] Running com.hyrrapp.modules.company.controller.CompanyWorkProfileManagementTest
[INFO] Tests run: 14, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.724 s
[INFO] Running com.hyrrapp.modules.company.controller.PublicCompanyProfileAndCareersTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.158 s
[INFO] Running com.hyrrapp.modules.company.controller.CanonicalCompanyProfileManagementTest
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.180 s
[INFO] Running com.hyrrapp.modules.company.controller.CompanyBrandingAndMediaManagementTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.160 s
[INFO] ------------------------------------------------------------------------
[INFO] Results:
[INFO] Tests run: 41, Failures: 0, Errors: 0, Skipped: 0
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] Total time: 01:11 min
```

---

### 14. Known Limitations & Unverified Behavior

1. **Complex Multi-level Reporting Cycles**: The reporting validator prevents direct 2-node circular dependencies (A -> B -> A). Deep multi-tier graph cycles (A -> B -> C -> A) will be integrated with enterprise org-chart graphing in future organization hierarchy modules.
2. **Company Switcher Integration**: Active company switching across topbar dropdowns is scoped to Module 14.

---

### 15. Acceptance-Criteria Checklist

- [x] Canonical user and company membership entities reused (`User`, `UserProfile`, `CompanyMember`).
- [x] Personal-profile fields remain separate from company work-profile fields.
- [x] Work-profile information is scoped to the correct membership.
- [x] Multiple company memberships work correctly.
- [x] Department references use the canonical department architecture.
- [x] No unnecessary duplicate entities or tables introduced.
- [x] Work-profile retrieval works end-to-end.
- [x] Permitted work-profile updates work.
- [x] Validation is enforced server-side.
- [x] Protected fields cannot be modified through unauthorized DTO fields.
- [x] Membership status rules are enforced.
- [x] Cross-company isolation is verified.
- [x] Role-specific UIs inspected and reconciled.
- [x] Missing work-profile fields added to recruiter and team edit UIs.
- [x] Hardcoded mock defaults removed.
- [x] All 41 company profile tests passing with zero errors.

---

### 16. Confirmation of Preserved Working Features

- Existing personal profile features (education, experience, portfolio, resume) preserved without modification.
- Existing company branding, media, and careers page functionality (Modules 11 and 12) tested and passing.
- Existing team invitation, activation, and role-permission systems preserved.
- Company Owner 4-file structure rule (`.html`, `.css`, `.js`, `.api.js`) strictly adhered to.

---

### 17. Recommended Next Step

**Module 14: Company Membership Management, Active Company Context and Company Switcher**
- Build topbar multi-organization company switcher.
- Implement explicit active company session context resolution.
- Enable seamless navigation across multiple employer workspaces.
