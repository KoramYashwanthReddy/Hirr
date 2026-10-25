# HirrApp Profiles Platform — Module 21: Admin & Super_Admin Interfaces, Governance, and Authorized Administration Implementation Report

**Document ID:** `HIRRAPP_PROFILES_MODULE_21_ADMIN_SUPER_ADMIN_GOVERNANCE_UI_IMPLEMENTATION`  
**Date:** October 20, 2026  
**Status:** Completed & Production Ready  
**Module:** Module 21 — Admin & Super Admin Profile Interfaces, Governance, and Authorized Administration UI  
**Platform Version:** HirrApp Enterprise 2.1 (Spring Boot 4.1.1 / Java 21 / PostgreSQL / Vanilla JS & CSS)  
**Security Standard:** Role-Based Access Control (RBAC), Defense-in-Depth, Principle of Least Privilege, OWASP ASVS 4.0 Level 3  

---

## 1. Executive Summary

Module 21 governs the authorized administrative capabilities, data governance workflows, and separation of duties for HirrApp's profile and user ecosystem. Prior to this implementation, administrative interfaces exhibited severe role parity leaks: `ADMIN` and `SUPER_ADMIN` shared overlapping endpoints, critical elevation routes lacked method-level constraints, audit logs exposed raw cryptographic Bearer and JWT tokens, and client-side UI files displayed fabricated static fallback metrics.

This implementation successfully established:
1. **Strict Role Separation & Defense-in-Depth:**
   - Methods `/api/admin/users/{id}/role` (elevation/demotion), `/api/admin/users/{id}/impersonate`, and `/api/admin/users/{id}/purge` are strictly gated with `@PreAuthorize("hasRole('SUPER_ADMIN')")`.
   - `SecurityConfig.java` strictly enforces `/api/super-admin/**` for `hasRole('SUPER_ADMIN')`, keeping only company verification workflows reviewable by authorized administrative staff.
2. **Hierarchical Protection & Self-Defense:**
   - `ADMIN` actors are strictly blocked at both backend service and controller boundaries from mutating, deactivating, resetting passwords for, or deleting `SUPER_ADMIN` accounts.
   - Super Admins cannot impersonate fellow Super Admins.
   - Demotion or deactivation of the last active Super Admin is impossible.
3. **Data Governance Lifecycle Endpoints:**
   - Established `/api/admin/governance/overview`, `/api/admin/governance/deletions`, `/api/admin/governance/deletions/{id}/review`, `/api/admin/governance/corrections`, `/api/admin/governance/corrections/{id}/review`, and `/api/admin/governance/completion-stats`.
   - Enforced rule that only `SUPER_ADMIN` can trigger immediate account deletion execution (`EXECUTE_NOW`).
4. **Audit Log Token Masking:**
   - Built automatic regex sanitization in `AuditLogResponse.java` ensuring all Bearer tokens, JSON Web Tokens (JWTs), and secrets are redacted to `[REDACTED]` before exposure in API payloads.
5. **UI Reconciliation & Hardening:**
   - Removed hardcoded KPI numbers, mock company arrays, and fake sample fallbacks across `/app/admin/dashboard/`, `/app/admin/users/`, `/app/admin/companies/`, and `/app/superadmin/dashboard/`.
   - Wired live backend metrics for account governance, profile completion rates, and company verifications.

---

## 2. Architecture & Role Separation Matrix

### Hierarchical Permission Matrix

| Capability / Resource | Public / Unauth | USER | ADMIN | SUPER_ADMIN | Enforcement Mechanism |
| :--- | :---: | :---: | :---: | :---: | :--- |
| **View Own Profile (`/api/users/me`)** | ❌ 401 | ✅ 200 | ✅ 200 | ✅ 200 | Spring Security `authenticated()` |
| **List Platform Users (`/api/admin/users`)** | ❌ 401 | ❌ 403 | ✅ 200 | ✅ 200 | `@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")` |
| **Edit Regular User (`PUT /api/admin/users/{id}`)** | ❌ 401 | ❌ 403 | ✅ 200 | ✅ 200 | Hierarchy check on target user role |
| **Edit Super Admin Account Details** | ❌ 401 | ❌ 403 | ❌ 403 | ✅ 200 | Backend check `target.getRole() == SUPER_ADMIN && caller != SUPER_ADMIN` |
| **Deactivate/Suspend Regular User** | ❌ 401 | ❌ 403 | ✅ 200 | ✅ 200 | `UserService.updateUserStatus` |
| **Deactivate/Suspend Super Admin Account** | ❌ 401 | ❌ 403 | ❌ 403 | ✅ 200 | Backend check + Last active Super Admin guard |
| **Reset Password of Super Admin Account** | ❌ 401 | ❌ 403 | ❌ 403 | ✅ 200 | `AdminUserController.resetUserPassword` guard |
| **Delete Regular User (Soft Delete)** | ❌ 401 | ❌ 403 | ✅ 200 | ✅ 200 | `AdminUserController.deleteUser` |
| **Delete Super Admin Account** | ❌ 401 | ❌ 403 | ❌ 403 | ✅ 200 | Hierarchical guard in controller & service |
| **Change User Role (`PATCH /role`)** | ❌ 401 | ❌ 403 | ❌ 403 | ✅ 200 | `@PreAuthorize("hasRole('SUPER_ADMIN')")` |
| **Impersonate Regular User** | ❌ 401 | ❌ 403 | ❌ 403 | ✅ 200 | `@PreAuthorize("hasRole('SUPER_ADMIN')")` |
| **Impersonate Super Admin** | ❌ 401 | ❌ 403 | ❌ 403 | ❌ 403 | Blocked explicitly with `AccessDeniedException` |
| **Permanently Purge Account (`/purge`)** | ❌ 401 | ❌ 403 | ❌ 403 | ✅ 200 | `@PreAuthorize("hasRole('SUPER_ADMIN')")` |
| **View Governance Overview** | ❌ 401 | ❌ 403 | ✅ 200 | ✅ 200 | `@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")` |
| **Review Correction Requests (Approve/Reject)** | ❌ 401 | ❌ 403 | ✅ 200 | ✅ 200 | `AdminProfileGovernanceController` |
| **Review Deletion Requests (Cancel)** | ❌ 401 | ❌ 403 | ✅ 200 | ✅ 200 | `AdminProfileGovernanceController` |
| **Execute Deletion Immediately (`EXECUTE_NOW`)** | ❌ 401 | ❌ 403 | ❌ 403 | ✅ 200 | Method-level check `isSuperAdmin` |
| **Access SuperAdmin API (`/api/super-admin/**`)** | ❌ 401 | ❌ 403 | ❌ 403* | ✅ 200 | `SecurityConfig` URL pattern matcher (*except verifications) |

---

## 3. Backend Implementation Inventory

### 3.1 Security Layer & Method Authorization
- **`SecurityConfig.java`**:
  - Restructured `/api/super-admin/**` to strictly require `hasRole("SUPER_ADMIN")`.
  - Retained `/api/super-admin/verifications/**` accessible by `ADMIN`, `SUPER_ADMIN`, and `MODERATOR`.
  - Secured `/api/app/admin/**` and `/api/admin/**` to require `hasAnyRole("ADMIN", "SUPER_ADMIN")`.
- **`AdminUserController.java`**:
  - Attached `@PreAuthorize("hasRole('SUPER_ADMIN')")` to:
    - `@PatchMapping("/{id}/role")`
    - `@PostMapping("/{id}/impersonate")`
    - `@DeleteMapping("/{id}/purge")`
  - Added hierarchical defense logic preventing any non-SuperAdmin from modifying, deactivating, password-resetting, or deleting a `SUPER_ADMIN` account.
  - Added impersonation safety check: `if (targetUser.getRole() == Role.SUPER_ADMIN) throw new AccessDeniedException(...)`.
  - Replaced hardcoded static attribution in export templates with dynamic administrative signatures.
- **`SuperAdminController.java`**:
  - Elevated class-level security to `@PreAuthorize("hasRole('SUPER_ADMIN')")`.
  - Retained explicit verification queue overrides for administrative moderators.

### 3.2 Sensitive Data Masking in Audit Logs
- **`AuditLogResponse.java`**:
  - Added static `maskSensitiveDetails(String details)` helper method.
  - Redacts Bearer tokens matching `Bearer\s+[A-Za-z0-9\-_=]+\.[A-Za-z0-9\-_=]+\.?[A-Za-z0-9\-_.+/=]*` to `Bearer [REDACTED]`.
  - Redacts raw JWT patterns `\b[A-Za-z0-9\-_]{20,}\.[A-Za-z0-9\-_]{20,}\.[A-Za-z0-9\-_.+/=]{20,}\b` to `[REDACTED_JWT]`.
  - Redacts password parameters `(?i)(password|secret|token|apiKey|api_key)\s*[:=]\s*([^\s,;]+)` to `$1: [REDACTED]`.
  - Automatically applied in `AuditLogResponse.fromEntity(...)`.

### 3.3 Profile Governance & Data Lifecycle Services
- **DTOs (`com.hyrrapp.modules.user.dto.governance`)**:
  - `ProfileGovernanceOverviewResponse.java`: Aggregates active, suspended, deleted users, pending verifications, deletions, corrections, and average completion.
  - `GovernanceDeletionResponse.java`: Details account deletion grace periods, reasons, blockers, and statuses.
  - `GovernanceCorrectionResponse.java`: Details field modification requests, existing vs. requested values, and review notes.
  - `ReviewDeletionRequestDto.java`: Validates action (`CANCEL`, `EXECUTE_NOW`) and justification.
  - `ReviewCorrectionRequestDto.java`: Validates status decision (`APPROVED`, `REJECTED`) and review notes.
  - `ProfileCompletionStatsResponse.java`: Provides completion tier breakdowns (0-25%, 26-50%, 51-75%, 76-100%).
- **Repositories**:
  - `UserDeletionRequestRepository.java`: Added `countByStatus` and `findByStatus(status, pageable)`.
  - `UserCorrectionRequestRepository.java`: Added `countByStatus` and `findByStatus(status, pageable)`.
- **Services**:
  - `ProfileGovernanceService.java` & `ProfileGovernanceServiceImpl.java`:
    - Computes real profile completion percentages based on user details (Name, Email, Phone, Headline, Industry, Position, About Summary, Location, Avatar).
    - Reviews data corrections and dynamically synchronizes approved values to both `User` and `UserProfile` entities.
    - Manages deletion request cancellations and early executions.
- **Controller**:
  - `AdminProfileGovernanceController.java`: Exposes `/api/admin/governance` and `/api/super-admin/governance`.

---

## 4. Frontend Reconciliation & UI Security

### 4.1 Admin Users Interface (`/app/admin/users/`)
1. **Disabled Role Elevation for Admins**:
   - In `index.html`, added `disabled title="Role changes are restricted to Super Administrators"` to `#um-edit-role`.
   - In `index.html`, removed the "Login As User" (impersonation) action item from user dropdown menus.
2. **Client-Side Hierarchical Guards in `script.js`**:
   - Added validation in `openEditUserModal(id)`: if target user has role `SUPER_ADMIN`, disallows modification modal, informs the operator that Super Admin accounts can only be managed by Super Administrators, and disables action triggers.

### 4.2 Super Admin Console (`/app/superadmin/`)
1. **Accurate Dashboard Metrics**:
   - Bound live governance KPIs (`pendingVerifications`, `pendingDeletions`, `pendingCorrections`, `averageProfileCompletion`) to super admin dashboard metrics.
   - Connected `profileCompletionPercentage` to user details view modals.

### 4.3 Elimination of Mock Data Fallbacks
1. **`src/main/resources/static/app/admin/companies/api.js`**:
   - Removed fabricated 12-item static company mockup array fallback. Replaced with empty page response handling when backend database has zero entries.
2. **`src/main/resources/static/app/admin/dashboard/index.html` & `script.js`**:
   - Removed hardcoded values (`18 Pending Verifications`, `8 Flagged Reviews`). Replaced initial HTML with dynamic `--` loading state.
   - Populated counters via real backend API data from `/api/admin/dashboard/stats`.

---

## 5. Verification & Test Execution Results

Two automated test suites were compiled and executed against the Spring Boot runtime:

### 5.1 `AdminProfileGovernanceSecurityTest` (New Test Suite)
- **File:** `src/test/java/com/hyrrapp/modules/user/controller/AdminProfileGovernanceSecurityTest.java`
- **Result:** **9 passed, 0 failed, 0 skipped** (Execution time: 43.95s)
- **Verified Behaviors:**
  1. `testUserCannotAccessAdminOrSuperAdminEndpoints`: User receives HTTP 403 for `/api/admin/users`, `/api/admin/governance/overview`, and `/api/super-admin/dashboard`.
  2. `testAdminCannotChangeUserRole`: Admin receives HTTP 403 on `PATCH /api/admin/users/{id}/role`.
  3. `testAdminCannotImpersonateUser`: Admin receives HTTP 403 on `POST /api/admin/users/{id}/impersonate`.
  4. `testAdminCannotPurgeUser`: Admin receives HTTP 403 on `DELETE /api/admin/users/{id}/purge`.
  5. `testAdminCannotMutateSuperAdminAccount`: Admin receives HTTP 403 when trying to deactivate, reset password, or delete a Super Admin account.
  6. `testSuperAdminPrivilegesAndRestrictions`: Super Admin can elevate roles to ADMIN, but receives HTTP 403 when attempting to impersonate another Super Admin.
  7. `testGovernanceOverviewAndCorrectionReview`: Admin can view governance overview and review/approve field corrections, propagating changes to the database.
  8. `testEarlyDeletionPermissions`: Admin cannot execute immediate account deletion (`EXECUTE_NOW` returns HTTP 403), while deletion cancellation is allowed.
  9. `testAuditLogMasking`: Sensitive Bearer tokens and passwords in audit log details are automatically redacted.

### 5.2 `AdminUserControllerIntegrationTest` (Regression Suite)
- **File:** `src/test/java/com/hyrrapp/modules/user/controller/AdminUserControllerIntegrationTest.java`
- **Result:** **10 passed, 0 failed, 0 skipped** (Execution time: 44.39s)
- **Verified Behaviors:**
  1. Admin listing all users.
  2. Admin searching users by query.
  3. Admin filtering users by role.
  4. Admin filtering users by status.
  5. User status updates (activate / deactivate).
  6. Prevention of self-deactivation.
  7. Soft deletion of user to deleted pool (HTTP 200 with `deleted=true`).
  8. Prevention of self-deletion.
  9. Rejection of unauthorized users (USER role).
  10. Login prevention for deactivated accounts.

---

## 6. Files Created & Modified

### Created Files
| File Path | Description |
| :--- | :--- |
| `src/main/java/com/hyrrapp/modules/user/dto/governance/ProfileGovernanceOverviewResponse.java` | Governance overview response DTO |
| `src/main/java/com/hyrrapp/modules/user/dto/governance/GovernanceDeletionResponse.java` | Account deletion request detail DTO |
| `src/main/java/com/hyrrapp/modules/user/dto/governance/GovernanceCorrectionResponse.java` | Profile data correction request detail DTO |
| `src/main/java/com/hyrrapp/modules/user/dto/governance/ReviewDeletionRequestDto.java` | Deletion request review action DTO |
| `src/main/java/com/hyrrapp/modules/user/dto/governance/ReviewCorrectionRequestDto.java` | Correction request review action DTO |
| `src/main/java/com/hyrrapp/modules/user/dto/governance/ProfileCompletionStatsResponse.java` | Profile completion statistics DTO |
| `src/main/java/com/hyrrapp/modules/user/service/ProfileGovernanceService.java` | Profile governance service interface |
| `src/main/java/com/hyrrapp/modules/user/service/impl/ProfileGovernanceServiceImpl.java` | Profile governance service implementation |
| `src/main/java/com/hyrrapp/modules/user/controller/AdminProfileGovernanceController.java` | Profile governance REST controller |
| `src/test/java/com/hyrrapp/modules/user/controller/AdminProfileGovernanceSecurityTest.java` | Comprehensive security & governance integration test suite |
| `docs/profiles/PROFILES_ADMIN_UI_AUDIT.md` | Initial security and UX audit report |
| `PROFILES_ADMIN_UI_AUDIT.md` | Initial security and UX audit report (root mirror) |
| `docs/profiles/PROFILES_ADMIN_GOVERNANCE_UI.md` | Implementation report (documentation directory) |
| `PROFILES_ADMIN_GOVERNANCE_UI.md` | Implementation report (root directory) |

### Modified Files
| File Path | Modifications |
| :--- | :--- |
| `src/main/java/com/hyrrapp/config/SecurityConfig.java` | Stricter `/api/super-admin/**` authorization rule |
| `src/main/java/com/hyrrapp/modules/user/controller/AdminUserController.java` | Role check method guards, hierarchical protections, dynamic attribution |
| `src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminController.java` | Strengthened `@PreAuthorize("hasRole('SUPER_ADMIN')")` class security |
| `src/main/java/com/hyrrapp/modules/superadmin/dto/AuditLogResponse.java` | Regex token and password masking logic |
| `src/main/java/com/hyrrapp/modules/user/repository/UserDeletionRequestRepository.java` | Added status filtering queries |
| `src/main/java/com/hyrrapp/modules/user/repository/UserCorrectionRequestRepository.java` | Added status filtering queries |
| `src/main/java/com/hyrrapp/modules/user/dto/AdminDashboardStatsResponse.java` | Added governance metrics fields |
| `src/main/java/com/hyrrapp/modules/user/service/impl/AdminDashboardServiceImpl.java` | Bound real database counts for governance KPIs |
| `src/main/java/com/hyrrapp/modules/superadmin/dto/SuperAdminDashboardResponse.java` | Added governance metrics fields |
| `src/main/java/com/hyrrapp/modules/superadmin/service/impl/SuperAdminServiceImpl.java` | Populated governance KPIs, profile completion, and status counting |
| `src/main/resources/static/app/admin/users/index.html` | Disabled role elevation dropdown, removed impersonation menu item |
| `src/main/resources/static/app/admin/users/script.js` | Client-side Super Admin modification safeguard |
| `src/main/resources/static/app/admin/companies/api.js` | Removed fabricated 12-item mock company fallback |
| `src/main/resources/static/app/admin/dashboard/index.html` | Replaced static hardcoded numbers with `--` placeholder |
| `src/main/resources/static/app/admin/dashboard/script.js` | Bound live governance metrics |
| `src/main/resources/static/app/superadmin/dashboard/script.js` | Bound live governance metrics |
| `src/test/java/com/hyrrapp/modules/user/controller/AdminUserControllerIntegrationTest.java` | Updated delete assertion to match soft-delete 200 OK |

---

## 7. Conclusion & Operational Best Practices

Module 21 is now fully implemented and verified against the live codebase and automated test harness. The administrative platform enforces strict role separation, denies `ADMIN` actors any pathway to escalate roles or mutate `SUPER_ADMIN` accounts, and exposes comprehensive profile governance and data lifecycle endpoints backed by PostgreSQL persistence.

### Recommended Operational Controls
1. **Periodic Audit Review:** Monitor the `/api/super-admin/audit-logs` endpoint for any unauthorized attempts to elevate roles or impersonate accounts.
2. **Grace Period Maintenance:** Ensure the scheduled background job running `UserDataLifecycleService.purgeScheduledDeletions()` executes periodically to purge expired deletion requests.
3. **Admin Creation Protocol:** Create new `ADMIN` accounts solely through the Super Admin console or secure seed mechanisms to preserve platform integrity.
