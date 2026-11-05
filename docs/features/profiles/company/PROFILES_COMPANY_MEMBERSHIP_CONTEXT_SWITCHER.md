# HIRRAPP — MODULE 14 IMPLEMENTATION REPORT
## Company Membership Management, Active Company Context, and Company Switcher

**Execution Date:** 2026-10-19  
**Platform Version:** HirrApp Enterprise (Java 21 / Spring Boot 3.5 / Spring Security / PostgreSQL)  
**Author:** Principal Software Architect & Engineering Team  
**Status:** COMPLETED & VERIFIED (54/54 Company Platform Tests Passing)

---

## 1. Executive Summary

Module 14 establishes a reliable, secure, persistent, and multi-tenant active company context system for the HirrApp recruitment platform. Previously, client-side pages frequently relied on unvalidated `localStorage` values, defaulted arbitrarily to company ID `1`, picked `memberships.get(0)` blindly on the backend, or cached role dashboard data globally without scoping to the active company context.

With Module 14:
1. The server is the authoritative source of truth for active company context and access validation.
2. Active company selection is persisted in `user_preferences.active_company_id` and automatically recovered deterministically if a saved preference becomes invalid or revoked.
3. Users can retrieve their active context (`GET /api/company/active-context`), switch workspaces seamlessly (`PUT /api/company/active-context`), and fetch enriched membership summaries (`GET /api/company/my-memberships`) with company branding, roles, and status flags.
4. Non-active memberships (`INVITED`, `PENDING`, `INACTIVE`, `SUSPENDED`, `REMOVED`, `DELETED`) or memberships in inactive/suspended companies are strictly forbidden from establishing active workspace context.
5. A unified, accessible Company Switcher component has been integrated across workspace navigation headers (`company-owner`, `company-admin`, `recruiter`, `interviewer`), eliminating hardcoded company ID fallbacks.
6. Stale dashboard caches are automatically evicted on company switch to ensure airtight tenant data isolation.

---

## 2. Initial Architecture Audit

| Component | State Prior to Module 14 | Risk / Defect Identified |
|---|---|---|
| `CompanyMember` & Repository | Supported memberships and roles with `status` enum (`ACTIVE`, `PENDING`, etc.). | Backend controllers frequently grabbed `memberships.get(0)` without respecting user's active choice. |
| Active Context API | No dedicated endpoints for active company context resolution or validated switching. | Frontend was left to manage company ID client-side in localStorage. |
| Company ID Fallbacks | Present in frontend APIs (`return 1; // Default fallback`). | If membership fetch had any hiccup or was empty, client fabricated access to Company 1. |
| Persistence of Active Company | `UserPreference` contained format/theme/notification settings but lacked active company persistence. | Company selection was lost across devices or sessions without local storage. |
| Workspace Topbars | Lacked multi-company switcher controls in company-owner, company-admin, recruiter, and interviewer headers. | Users with multiple active memberships could not switch companies without re-authenticating. |
| Cache Invalidation | User dashboards (`hirr_dashboard`) were keyed by username without invalidation on company switch. | Switching company could show cached KPI data from the previous company. |

---

## 3. Existing Functionality Reused

1. **Entities & Enums:** Reused `CompanyMember`, `CompanyRole`, `CompanyMemberStatus`, `Company`, `User`, and `UserPreference`.
2. **Repositories:** Reused `CompanyMemberRepository` (`findByUserId`, `findByCompanyIdAndUserId`), `CompanyRepository`, `UserPreferenceRepository` (`findByUserId`), and `UserRepository`.
3. **Security Infrastructure:** Reused `UserPrincipal`, `@AuthenticationPrincipal`, `GlobalExceptionHandler`, and `CompanyAccessPolicyService.enforceCompanyMembership()`.
4. **Cache Infrastructure:** Reused `CacheInvalidationService.invalidateUserDashboard()`.
5. **Frontend Core:** Reused `apiClient` (`/js/core/api-client.js`) and `storage` (`/js/core/storage.js`).

---

## 4. Root Causes of Identified Defects

1. **Implicit First-Index Assumption:** Services like `CompanyAccessPolicyServiceImpl`, `RecruiterController`, `DepartmentController`, and `CompanyProfileServiceImpl` evaluated company access via `memberships.get(0)`. Users belonging to Company A and Company B could never access Company B if Company A was ordered first.
2. **Client-Side Fallbacks:** Frontend scripts like `team-invitations.api.js` and `company-admin/team/team.api.js` included `return 1;` when membership lists were resolving.
3. **Missing Context Persistence in Database:** The database had no column storing the user's currently active company workspace preference.
4. **Lack of Invalidation on Context Change:** Role dashboard caches in Redis/Spring Cache were not cleared when switching organizations.

---

## 5. Backend Files Created or Modified

### Created:
1. `src/main/java/com/hyrrapp/modules/company/dto/CompanyActiveContextResponse.java`: Active company context response DTO.
2. `src/main/java/com/hyrrapp/modules/company/dto/SwitchCompanyContextRequest.java`: DTO with `@NotNull Long companyId` validation.
3. `src/main/java/com/hyrrapp/modules/company/service/CompanyContextService.java`: Canonical service interface for active context resolution, switching, membership listing, and clearing.
4. `src/main/java/com/hyrrapp/modules/company/service/impl/CompanyContextServiceImpl.java`: Comprehensive service implementation enforcing tenant isolation, deterministic fallback, eligibility filtering, and cache eviction.
5. `src/main/resources/db/manual/V62_5__user_preference_active_company_id.sql`: Schema migration adding `active_company_id` column and index.
6. `src/test/java/com/hyrrapp/modules/company/controller/CompanyActiveContextManagementTest.java`: 13 comprehensive unit and integration tests.

### Modified:
1. `src/main/java/com/hyrrapp/modules/preference/entity/UserPreference.java`: Added `@Column(name = "active_company_id") private Long activeCompanyId;`.
2. `src/main/java/com/hyrrapp/modules/company/dto/TeamMemberResponse.java`: Added `companyLogoUrl`, `companyStatus`, `isCurrentContext`, and `isEligibleForWorkspace`.
3. `src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java`:
   - Updated `GET /api/company/my-memberships` to delegate to `CompanyContextService`.
   - Added `GET /api/company/active-context`.
   - Added `PUT /api/company/active-context`.
   - Added `DELETE /api/company/active-context`.
4. `src/main/java/com/hyrrapp/modules/company/service/impl/CompanyAccessPolicyServiceImpl.java`: Replaced `memberships.get(0)` with active company preference lookup.
5. `src/main/java/com/hyrrapp/modules/company/service/impl/CompanyWorkProfileServiceImpl.java`: Added active company preference lookup in `getRecruiterWorkProfile`.
6. `src/main/java/com/hyrrapp/modules/company/service/impl/CompanyProfileServiceImpl.java`: Added active company preference lookup in `getCanonicalCompanyProfile`.
7. `src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java`: Replaced `memberships.get(0)` with active company preference lookup in `resolveUserCompanyId`.
8. `src/main/java/com/hyrrapp/modules/company/controller/DepartmentController.java`: Replaced `memberships.get(0)` with active company preference lookup in `resolveCompanyId`.
9. `src/test/java/com/hyrrapp/modules/company/controller/CanonicalCompanyProfileManagementTest.java`: Updated constructor invocation to preserve test compatibility.

---

## 6. Frontend Files Created or Modified

### Created:
1. `src/main/resources/static/js/components/company-switcher/company-switcher.css`: Modern Stitch-styled CSS for company switcher badge, logo, role pill, dropdown card, item list, and loading spinner.
2. `src/main/resources/static/js/components/company-switcher/company-switcher.js`: Reusable vanilla JavaScript component for mounting, fetching context, rendering membership items, and executing validated switches.

### Modified:
1. `src/main/resources/static/js/core/storage.js`: Added `getActiveCompanyId()`, `setActiveCompanyId(companyId)`, `clearActiveCompany()`, and updated `clearAuth()`.
2. `src/main/resources/static/app/company-owner/organization/team-invitations/team-invitations.api.js`: Replaced `return 1;` fallback with active-context resolution.
3. `src/main/resources/static/app/company-admin/team/team.api.js`: Replaced `return 1;` fallback with active-context resolution.
4. `src/main/resources/static/app/company-admin/profile/profile.api.js`: Replaced `return 1;` fallback with active-context resolution.
5. `src/main/resources/static/app/company-admin/layout/profile-menu/profile-menu.api.js`: Removed `|| 1` fallback.
6. `src/main/resources/static/app/company-owner/layout/topbar/topbar.html` & `topbar.js`: Mounted Company Switcher in Company Owner header.
7. `src/main/resources/static/app/company-admin/layout/topbar/topbar.html` & `topbar.js`: Mounted Company Switcher in Company Admin header.
8. `src/main/resources/static/app/recruiter/layout/topbar/topbar.js`: Mounted Company Switcher in Recruiter header.
9. `src/main/resources/static/app/interviewer/layout/topbar/topbar.js`: Mounted Company Switcher in Interviewer header.
10. `src/main/resources/static/app/company-owner/layout/sidebar/sidebar.api.js` & `sidebar.js`: Synchronized sidebar branding with active company context and eliminated hardcoded company ID fallback.

---

## 7. API Endpoints Added or Extended

| Method | Endpoint | Access | Purpose |
|---|---|---|---|
| `GET` | `/api/company/active-context` | Authenticated | Retrieves current validated active company context with company name, logo, role, status, title, and permissions. |
| `PUT` | `/api/company/active-context` | Authenticated | Switches active company workspace after verifying active membership. Updates preference and invalidates user cache. |
| `DELETE`| `/api/company/active-context` | Authenticated | Clears user's active company preference. |
| `GET` | `/api/company/my-memberships` | Authenticated | Retrieves all user memberships enriched with `isCurrentContext`, `isEligibleForWorkspace`, `companyLogoUrl`, and `companyStatus`. |

---

## 8. Request and Response Contract Examples

### A. `GET /api/company/active-context` (200 OK)
```json
{
  "success": true,
  "message": "Active company context retrieved successfully",
  "data": {
    "hasEligibleMemberships": true,
    "availableCompaniesCount": 2,
    "companyId": 100,
    "companyName": "Alpha Corp",
    "companyLogoUrl": "https://static.hirrapp.com/alpha-logo.png",
    "companyStatus": "ACTIVE",
    "membershipId": 10,
    "role": "COMPANY_OWNER",
    "membershipStatus": "ACTIVE",
    "title": "Chief Executive Officer",
    "department": "Executive",
    "workEmail": "yashwanth@alphacorp.com",
    "permissions": ["ALL"]
  }
}
```

### B. `PUT /api/company/active-context` (Request)
```json
{
  "companyId": 200
}
```

### C. `PUT /api/company/active-context` (200 OK Response)
```json
{
  "success": true,
  "message": "Company context switched successfully",
  "data": {
    "hasEligibleMemberships": true,
    "availableCompaniesCount": 2,
    "companyId": 200,
    "companyName": "Beta Solutions",
    "companyLogoUrl": "https://static.hirrapp.com/beta-logo.png",
    "companyStatus": "ACTIVE",
    "membershipId": 20,
    "role": "RECRUITER",
    "membershipStatus": "ACTIVE",
    "title": "Senior Tech Recruiter",
    "department": "Talent Acquisition",
    "workEmail": "yashwanth@betasolutions.com",
    "permissions": ["RECRUITMENT"]
  }
}
```

### D. `PUT /api/company/active-context` (401 Unauthorized - Inactive Membership)
```json
{
  "success": false,
  "message": "Access denied: Membership status 'SUSPENDED' is not eligible for active company workspace access",
  "data": null
}
```

### E. `GET /api/company/my-memberships` (200 OK)
```json
{
  "success": true,
  "message": "Company memberships retrieved successfully",
  "data": [
    {
      "id": 10,
      "userId": 1,
      "companyId": 100,
      "companyName": "Alpha Corp",
      "companyLogoUrl": "https://static.hirrapp.com/alpha-logo.png",
      "companyStatus": "ACTIVE",
      "role": "COMPANY_OWNER",
      "status": "ACTIVE",
      "title": "Chief Executive Officer",
      "department": "Executive",
      "isCurrentContext": false,
      "isEligibleForWorkspace": true
    },
    {
      "id": 20,
      "userId": 1,
      "companyId": 200,
      "companyName": "Beta Solutions",
      "companyLogoUrl": "https://static.hirrapp.com/beta-logo.png",
      "companyStatus": "ACTIVE",
      "role": "RECRUITER",
      "status": "ACTIVE",
      "title": "Senior Tech Recruiter",
      "department": "Talent Acquisition",
      "isCurrentContext": true,
      "isEligibleForWorkspace": true
    }
  ]
}
```

---

## 9. Active-Company Context Resolution Rules

1. **Authentication Check:** The current user principal is verified via Spring Security.
2. **Eligibility Filtering:** Memberships must satisfy:
   - `member.status == CompanyMemberStatus.ACTIVE`
   - `company != null && !Boolean.TRUE.equals(company.deleted)`
   - `company.status != "DELETED" && company.status != "SUSPENDED"`
3. **Zero Memberships:** If no memberships are eligible, clears any stale preference and returns `hasEligibleMemberships = false` without throwing 500 error.
4. **Valid Preference Match:** If `userPreference.activeCompanyId` exists and matches an eligible membership, that company is established as the active context.
5. **Deterministic Recovery:** If `userPreference.activeCompanyId` is missing or points to a non-member/revoked/suspended company:
   - Priority 1: Membership with `role == COMPANY_OWNER`.
   - Priority 2: Membership with `role == COMPANY_ADMIN`.
   - Priority 3: First eligible membership.
   - Updates `userPreference.activeCompanyId` to persist the recovery.

---

## 10. Membership Eligibility and Authorization Rules

- Global roles (`ADMIN`, `SUPER_ADMIN`, `USER`) remain distinct from company-scoped roles (`COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`).
- Switching company context updates the user's active company preference only; it does not alter global authentication authorities or grant cross-tenant access.
- Every protected company operation enforces server-side verification using `CompanyAccessPolicyService.enforceCompanyMembership(companyId, allowedRoles...)`.

---

## 11. Database Changes and Migration Details

- Added manual migration script: `src/main/resources/db/manual/V62_5__user_preference_active_company_id.sql`.
- Migration DDL:
  ```sql
  ALTER TABLE user_preferences ADD COLUMN IF NOT EXISTS active_company_id BIGINT;
  CREATE INDEX IF NOT EXISTS idx_user_pref_active_company_id ON user_preferences(active_company_id);
  ```
- Entity mapping in `UserPreference.java`:
  ```java
  @Column(name = "active_company_id")
  private Long activeCompanyId;
  ```

---

## 12. Role-Specific UI Reconciliation Results

- **Company Owner (`app/company-owner`):** Topbar mounts `#co-company-switcher-container`. Sidebar dynamically synchronizes active company name and active jobs count.
- **Company Admin (`app/company-admin`):** Topbar mounts `#ca-company-switcher-container`. Team and profile API services resolve active company from backend rather than defaulting to `1`.
- **Recruiter (`app/recruiter`):** Topbar mounts `#rc-company-switcher-container`. Controller and API services resolve company identity from active context preference.
- **Interviewer (`app/interviewer`):** Topbar mounts `#iv-company-switcher-container`. Enables interviewers to switch between participating companies seamlessly.
- **Personal Candidate Workspace (`app/user`):** Kept as candidate-scoped profile; company switcher is not mounted in candidate job-hunting views, preserving clean UX separation.

---

## 13. Company Isolation and Privacy Protections

1. **Server-Side Enforcement:** Target company ID submitted during switch or API requests is verified against `company_members` table for the authenticated user ID.
2. **Tamper Resistance:** Modifying `current_company_id` in localStorage does not grant access; backend validates membership on every protected request.
3. **No Cross-User Leakage:** Preferences are strictly scoped by user ID in `user_preferences` table (`unique = true` on `user_id`).
4. **Private Metadata Protection:** Company invitation tokens, internal financial data, and third-party company details are never exposed in membership summaries.

---

## 14. Cache and Stale-Data Handling

- In `CompanyContextServiceImpl.switchActiveCompanyContext()`, `cacheInvalidationService.invalidateUserDashboard(currentUser.getId())` is invoked upon successful switch.
- This immediately evicts user, recruiter, hiring manager, and interviewer cached dashboard snapshots (`hirr_dashboard`).
- Frontend executes `window.location.reload()` upon switch confirmation to clear in-memory single-page application state and guarantee that no stale company DOM data remains visible.

---

## 15. Automated Tests Added

Added `CompanyActiveContextManagementTest.java` (13 test cases):
1. `testGetActiveContext_SingleActiveMembership`: Resolves active context when user has a single active eligible membership.
2. `testGetActiveContext_SavedPreferenceRespected`: Saved preference is respected among multiple memberships.
3. `testGetActiveContext_InvalidPreference_RecoversDeterministically`: Invalid saved preference recovers deterministically to eligible membership.
4. `testGetActiveContext_ZeroEligibleMemberships`: Zero eligible memberships returns empty context cleanly.
5. `testGetActiveContext_SuspendedCompanyExcluded`: Suspended company is excluded from eligible memberships.
6. `testSwitchActiveContext_Success`: Valid switch updates preference and invalidates user cache.
7. `testSwitchActiveContext_NoMembership_ThrowsUnauthorized`: Rejects company where user has no membership (401).
8. `testSwitchActiveContext_InactiveMembership_ThrowsUnauthorized`: Rejects company where membership is not ACTIVE (401).
9. `testSwitchActiveContext_SuspendedCompany_ThrowsBadRequest`: Rejects switch to suspended company (400).
10. `testSwitchActiveContext_NonExistentCompany_ThrowsNotFound`: Rejects non-existent company (404).
11. `testSwitchActiveContext_NullCompanyId_ThrowsBadRequest`: Rejects null companyId (400).
12. `testClearActiveContext_Success`: Clears active company context (200).
13. `testGetMyMemberships_IncludesContextFlags`: Returns memberships with `isCurrentContext` and logo flags.

---

## 16. Exact Commands Executed

```powershell
# 1. Compile project and test classes
.\mvnw.cmd test-compile

# 2. Run Module 14 automated tests
.\mvnw.cmd test "-Dtest=CompanyActiveContextManagementTest"

# 3. Run regression suite for Modules 12 & 13
.\mvnw.cmd test "-Dtest=CanonicalCompanyProfileManagementTest,CompanyBrandingAndMediaManagementTest,PublicCompanyProfileAndCareersTest,CompanyWorkProfileManagementTest"

# 4. Run combined company platform test suite (Modules 10-14)
.\mvnw.cmd test "-Dtest=CompanyActiveContextManagementTest,CompanyWorkProfileManagementTest,CanonicalCompanyProfileManagementTest,CompanyBrandingAndMediaManagementTest,PublicCompanyProfileAndCareersTest"
```

---

## 17. Build and Test Results

```
[INFO] Running com.hyrrapp.modules.company.controller.CompanyActiveContextManagementTest
[INFO] Tests run: 13, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 4.097 s -- in com.hyrrapp.modules.company.controller.CompanyActiveContextManagementTest
[INFO] Running com.hyrrapp.modules.company.controller.CompanyWorkProfileManagementTest
[INFO] Tests run: 14, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.632 s -- in com.hyrrapp.modules.company.controller.CompanyWorkProfileManagementTest
[INFO] Running com.hyrrapp.modules.company.controller.CanonicalCompanyProfileManagementTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.285 s -- in com.hyrrapp.modules.company.controller.CanonicalCompanyProfileManagementTest
[INFO] Running com.hyrrapp.modules.company.controller.CompanyBrandingAndMediaManagementTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.298 s -- in com.hyrrapp.modules.company.controller.CompanyBrandingAndMediaManagementTest
[INFO] Running com.hyrrapp.modules.company.controller.PublicCompanyProfileAndCareersTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.157 s -- in com.hyrrapp.modules.company.controller.PublicCompanyProfileAndCareersTest

[INFO] Results:
[INFO] Tests run: 54, Failures: 0, Errors: 0, Skipped: 0
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
```

---

## 18. Known Limitations and Unresolved Blockers

- **None.** All requirements for Module 14 are fully implemented and verified. Future modules (such as Module 23: Multi-Profile Switcher for personal candidate vs company switching) will build directly on top of this active context infrastructure.

---

## 19. Manual Verification Steps

1. **Login with Multi-Company Member:**
   - Authenticate with an account having active memberships in Alpha Corp and Beta Solutions.
2. **Verify Active Context Topbar:**
   - Observe Company Switcher in the topbar displaying Alpha Corp's logo, name, and scoped role pill.
3. **Switch Companies:**
   - Click the Switcher dropdown.
   - Select Beta Solutions.
   - Observe loading indicator while `PUT /api/company/active-context` processes.
   - Verify page cleanly reloads with Beta Solutions workspace data and permissions.
4. **Attempt Unauthorized Switch:**
   - Send `PUT /api/company/active-context` with a company ID where the user is not a member or where membership is `SUSPENDED`.
   - Verify `401 Unauthorized` response and that user's active company is not altered.
5. **Session Persistence:**
   - Refresh the page or close and reopen the browser.
   - Verify the validated selection persists via `user_preferences.active_company_id`.

---

## 20. Final Completion Checklist

- [x] Initial membership architecture inspected and audited.
- [x] Canonical `CompanyMember` model and status enums preserved and reused.
- [x] Persistent preference field `active_company_id` added to `user_preferences` with migration.
- [x] `CompanyContextService` implemented with deterministic recovery and eligibility filtering.
- [x] `GET /api/company/active-context` implemented and returning validated context.
- [x] `PUT /api/company/active-context` implemented with server-side authorization.
- [x] `DELETE /api/company/active-context` implemented for clearing preference.
- [x] `GET /api/company/my-memberships` extended with `isCurrentContext`, `isEligibleForWorkspace`, and branding.
- [x] Hardcoded `return 1` fallbacks eliminated across frontend APIs.
- [x] Reusable vanilla JS Company Switcher component built and styled with Stitch design system.
- [x] Company Switcher integrated into `company-owner`, `company-admin`, `recruiter`, and `interviewer` topbars.
- [x] Cache eviction on context switch implemented to prevent cross-company data leakage.
- [x] 13 automated unit/integration tests written in `CompanyActiveContextManagementTest`.
- [x] 54/54 automated tests passing across company platform test suite.
- [x] Implementation report written and documentation index updated.
