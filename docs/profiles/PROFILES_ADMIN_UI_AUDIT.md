# HIRRAPP PROFILES MODULE 21 — ADMIN AND SUPER_ADMIN UI AUDIT & RECONCILIATION PLAN

## EXECUTIVE SUMMARY

As part of the **Profiles Platform (Modules 01–28)**, Module 21 delivers authorized, secure, role-specific administration and governance interfaces for `ADMIN` and `SUPER_ADMIN` roles. This audit evaluates existing backend controllers, security configurations, database persistence, and frontend UI templates across the `ADMIN` and `SUPER_ADMIN` consoles.

The core mandate of Module 21 is to **strictly delineate and enforce the boundary between `ADMIN` and `SUPER_ADMIN`**:
1. `ADMIN` and `SUPER_ADMIN` must not automatically receive identical permissions.
2. All displayed data must originate from actual authorized backend APIs and persistent storage.
3. No hardcoded mock metrics, fabricated companies/users, or toast-only actions are permitted.
4. Private personal information and sensitive credentials (passwords, JWT tokens, documents) must not be exposed to unauthorized administrators or in audit logs.
5. Administrative governance over profiles, account lifecycles (suspension, reactivation), data lifecycle (account deletions, data corrections), company verifications, and audit trails must be fully integrated.

---

## 1. REPOSITORY AND UI AUDIT FINDINGS

### 1.1 Administrative Page Inventory

| UI View Path | Target Role | Key Capabilities | Audit Findings & Deficiencies |
|---|---|---|---|
| `/static/app/admin/dashboard/` | `ADMIN` | High-level metrics, user growth chart, role breakdown, system activity | Hardcoded placeholder numbers (`18`, `8`, `42`) in HTML template; lacks dedicated profile governance KPIs (pending deletions, pending corrections, verification queue). |
| `/static/app/admin/users/` | `ADMIN` | User list, search, filter by role/status, toggle active status, reset password, email notification | **Critical Security Flaws Found**: Action dropdown included "Login As User" (`impersonateUser`) and Edit modal allowed changing user roles (`#um-edit-role`), violating the `ADMIN` vs `SUPER_ADMIN` security boundary. |
| `/static/app/admin/companies/` | `ADMIN` | Company directory, verification badge viewing | `api.js` contained a fallback fabricating mock company data from job applications if the company table was empty. Must be removed. |
| `/static/app/admin/audit-logs/` | `ADMIN` | System audit trail, event filtering | Read-only audit log viewer. Audit logs did not reliably mask sensitive tokens/secrets in event details. |
| `/static/app/superadmin/dashboard/` | `SUPER_ADMIN` | Executive platform metrics, user trends, company statistics, audit logs | Functional API connector (`DashboardAPI`), but lacked direct profile governance aggregates (pending deletion requests, pending data correction requests). |
| `/static/app/superadmin/users/` | `SUPER_ADMIN` | Full user administration, role assignment, impersonation session, permanent purge | Rich Super Admin user console. Backend endpoints must enforce `hasRole('SUPER_ADMIN')` on destructive/privileged actions. |
| `/static/app/superadmin/verification/` & `/verification-workflow/` | `SUPER_ADMIN` / `ADMIN` | Company verification queue, document inspection, multi-stage approval | Well-developed verification console backed by `CompanyApprovalService` and `CompanyVerificationRepository`. |
| `/static/app/superadmin/audit-logs/` | `SUPER_ADMIN` | Full audit trail, statistics, search and filtering | Audit log deletion endpoint existed in backend without proper governance protection; sensitive details must be masked. |

---

### 1.2 Backend API & Security Audit

#### 1. Security Configuration (`SecurityConfig.java`)
- **Vulnerability**: Lines 139–140 configured:
  ```java
  .requestMatchers("/api/super-admin/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
  .requestMatchers("/api/admin/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
  ```
  This allowed any authenticated user with `ROLE_ADMIN` to hit `/api/super-admin/**` unless specifically guarded by method security.
- **Remediation**:
  - Restrict `/api/super-admin/**` to `hasRole('SUPER_ADMIN')`, keeping only shared verification queue review paths (e.g. `/api/super-admin/verifications/**`) accessible to `hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR')`.
  - Maintain `@PreAuthorize` method annotations on sensitive service methods.

#### 2. User Administration Controller (`AdminUserController.java`)
- **Vulnerabilities**:
  1. `@PatchMapping("/{id}/role")`: Did not enforce `SUPER_ADMIN` role check. An `ADMIN` could escalate any user (or themselves) to `SUPER_ADMIN`.
  2. `@PostMapping("/{id}/impersonate")`: Permitted an `ADMIN` to generate impersonation JWT tokens for any user, including `SUPER_ADMIN`.
  3. `@DeleteMapping("/{id}/purge")`: Permitted an `ADMIN` to permanently purge accounts, bypassing retention and Super Admin governance.
  4. Status update, deletion, and password reset lacked hierarchical checks: an `ADMIN` could deactivate or reset the password of a `SUPER_ADMIN`!
  5. Hardcoded text `"Koram Charanya (Super Admin)"` was found in report export generators (lines 331, 439, 543, 619, 620).
- **Remediation**:
  - Add `@PreAuthorize("hasRole('SUPER_ADMIN')")` to `/role`, `/impersonate`, and `/purge`.
  - Add server-side check preventing `ADMIN` from mutating `SUPER_ADMIN` accounts.
  - Dynamically inject the authenticated principal's name and role into report generators.

#### 3. Data Lifecycle & Profile Governance (`UserDataLifecycleService.java`)
- **Current State**: Endpoints exist for user-facing consent, data inventory, export downloads, deletion requests, and correction requests (`/api/profile/**`).
- **Gaps**: Missing administrative governance endpoints for `ADMIN` and `SUPER_ADMIN` to:
  - Query the queue of pending account deletion requests (`UserDeletionRequest`).
  - Query the queue of pending data correction requests (`UserCorrectionRequest`).
  - Review, approve, or reject data correction requests.
  - Cancel or process account deletion requests.
  - Retrieve aggregated profile completion statistics.

---

## 2. EVIDENCE-BASED ROLE-PERMISSION MATRIX

| Capability / Action | Target Resource | `ADMIN` Permitted? | `SUPER_ADMIN` Permitted? | Mutating? | Enforcing Layer & Required Authorization | Audit Log Required? |
|---|---|---|---|---|---|---|
| View user directory (paginated, searched) | `User` | **Yes** | **Yes** | Read-only | `AdminUserController.getAllUsers`, `SuperAdminService.getAllUsers` | No |
| View user detail & profile metadata | `User` / `UserProfile` | **Yes** (Masked credentials) | **Yes** | Read-only | `AdminUserController.getUserDetail` | Yes (for privileged access) |
| View profile completion metrics | `UserProfile` | **Yes** | **Yes** | Read-only | `ProfileCompletionService` | No |
| Toggle user active status (suspend/reactivate) | `User` | **Yes** (Cannot target `SUPER_ADMIN`) | **Yes** | Mutating | `UserService.updateUserStatus` (`@PreAuthorize`) | Yes (`USER_STATUS_UPDATED`) |
| Send notification email to user | `User` | **Yes** | **Yes** | Mutating | `EmailCommunicationService.sendEmail` | Yes (`ADMIN_EMAIL_SENT`) |
| Trigger password reset | `User` | **Yes** (Cannot target `SUPER_ADMIN`) | **Yes** | Mutating | `AdminUserController.resetUserPassword` | Yes (`USER_PASSWORD_RESET`) |
| Move user to deleted pool (soft delete) | `User` | **Yes** (Cannot target `SUPER_ADMIN`) | **Yes** | Mutating | `UserService.deleteUser` | Yes (`USER_DELETED`) |
| Restore user from deleted pool | `User` | **Yes** | **Yes** | Mutating | `UserService.restoreUser` | Yes (`USER_RESTORED`) |
| **Change user role (e.g. promote to Admin)** | `User` | **NO (403 Forbidden)** | **Yes** | Mutating | `AdminUserController.updateUserRole` (`hasRole('SUPER_ADMIN')`) | Yes (`USER_ROLE_CHANGED`) |
| **Impersonate user session** | `User` | **NO (403 Forbidden)** | **Yes** (Cannot target `SUPER_ADMIN`) | Mutating | `AdminUserController.impersonateUser` (`hasRole('SUPER_ADMIN')`) | Yes (`USER_IMPERSONATION_STARTED`) |
| **Permanently purge user account** | `User` | **NO (403 Forbidden)** | **Yes** | Mutating | `AdminUserController.purgeUser` (`hasRole('SUPER_ADMIN')`) | Yes (`USER_PERMANENTLY_PURGED`) |
| Create Admin account | `User` | **NO (403 Forbidden)** | **Yes** | Mutating | `SuperAdminController.createAdmin` (`hasRole('SUPER_ADMIN')`) | Yes (`ADMIN_CREATED`) |
| View company directory & verification status | `Company` | **Yes** | **Yes** | Read-only | `CompanyApprovalService.getVerifications` | No |
| Perform verification review actions | `CompanyVerification` | **Yes** (within admin scope) | **Yes** (final authority) | Mutating | `CompanyApprovalService.handleAdminReviewAction` | Yes (`COMPANY_VERIFICATION_REVIEW`) |
| View pending Data Governance requests | `UserDeletionRequest` / `UserCorrectionRequest` | **Yes** (Read-only queue) | **Yes** | Read-only | `ProfileGovernanceService.getPendingRequests` | No |
| Approve / Reject Data Correction request | `UserCorrectionRequest` | **Yes** | **Yes** | Mutating | `ProfileGovernanceService.reviewCorrectionRequest` | Yes (`DATA_CORRECTION_REVIEWED`) |
| Cancel / Override Account Deletion request | `UserDeletionRequest` | **NO (403 Forbidden)** | **Yes** | Mutating | `ProfileGovernanceService.reviewDeletionRequest` | Yes (`DATA_DELETION_REVIEWED`) |
| View audit logs | `SuperAdminAuditLog` | **Yes** (Masked tokens/PII) | **Yes** (Masked tokens/PII) | Read-only | `AdminAuditLogController.getAuditLogs` | No |
| Modify platform settings / diagnostics | Platform Config | **NO (403 Forbidden)** | **Yes** | Mutating | `SuperAdminController.updatePlatformSettings` (`hasRole('SUPER_ADMIN')`) | Yes (`PLATFORM_SETTINGS_UPDATED`) |

---

## 3. IDENTIFIED GAPS AND SECURITY RISKS

1. **Privilege Escalation Risk (IDOR & RBAC bypass)**:
   - An ordinary `ADMIN` calling `PATCH /api/admin/users/{id}/role` could grant themselves or any other user `ROLE_SUPER_ADMIN`.
   - An `ADMIN` could deactivate or delete a `SUPER_ADMIN` account via `PUT /api/admin/users/{id}/status` or `DELETE /api/admin/users/{id}`.
2. **Account Takeover via Impersonation**:
   - `POST /api/admin/users/{id}/impersonate` was exposed to all administrators, generating an unmonitored JWT token without role restriction.
3. **Data Protection & PII Exposure in Audit Logs**:
   - Raw details in `SuperAdminAuditLog` were returned directly to UI without regex masking for authorization tokens, bearer tokens, or password strings.
4. **Mock Fallbacks in UI API Clients**:
   - `adminCompaniesApi` in `static/app/admin/companies/api.js` fabricated mock companies when the database had no company records.
5. **Missing Administrative Data-Governance Queue**:
   - Neither Admin nor SuperAdmin consoles had dedicated backend APIs to inspect, review, and act on user data deletion requests (`UserDeletionRequest`) or user data correction requests (`UserCorrectionRequest`).

---

## 4. IMPLEMENTATION PLAN

1. **Backend Security & Boundary Hardening**:
   - Update `SecurityConfig.java`: Restrict `/api/super-admin/**` to `hasRole('SUPER_ADMIN')` while permitting `/api/super-admin/verifications/**` for authorized verification reviewers (`ADMIN`, `SUPER_ADMIN`, `MODERATOR`).
   - Secure `AdminUserController.java`:
     - Annotate `/role`, `/impersonate`, and `/purge` with `@PreAuthorize("hasRole('SUPER_ADMIN')")`.
     - Block any attempt by an `ADMIN` to modify, suspend, reset password of, or delete a `SUPER_ADMIN` account (hierarchical protection).
     - Forbid impersonation of `SUPER_ADMIN` accounts.
     - Replace hardcoded author strings in reports with authenticated user details.
2. **Profile Governance & Data Lifecycle Administration Service**:
   - Implement `ProfileGovernanceService` and `AdminProfileGovernanceController`:
     - Endpoints for pending account deletion requests: retrieve paginated queue, review/cancel requests.
     - Endpoints for pending profile correction requests: retrieve paginated queue, approve/reject correction with field update.
     - Profile completion aggregate statistics (average completion percentage, section breakdown).
   - Enrich `AdminDashboardStatsResponse` and `SuperAdminDashboardResponse` with real counts for pending deletions, pending corrections, and verification queue.
3. **Audit Log Masking & Sanitization**:
   - Enhance `AuditLogResponse` and `SuperAdminAuditLogServiceImpl` with a sensitive-details sanitizer to mask JWT tokens, authorization headers, passwords, and sensitive keys.
4. **UI Reconciliation & Hardening**:
   - `static/app/admin/users/`:
     - Remove "Login As User" (impersonation) from Admin action dropdown.
     - Make Role field read-only in Edit modal for ordinary Admins.
     - Remove permanent purge action for Admins.
   - `static/app/admin/dashboard/`:
     - Bind real backend stats from `/api/admin/dashboard/stats`, replacing hardcoded placeholder numbers.
     - Display governance KPIs (pending deletions, pending corrections, verification queue).
   - `static/app/admin/companies/api.js`:
     - Remove fabricated mock company generator; display real database records or empty state.
   - `static/app/superadmin/dashboard/` & `users/`:
     - Add governance status metrics and link to Data Governance review queue.
5. **Automated Verification Tests**:
   - Write comprehensive tests in `AdminProfileGovernanceSecurityTest.java` verifying:
     - `USER` denied access to admin/superadmin APIs (401/403).
     - `ADMIN` permitted to view users, suspend/reactivate non-superadmin users, view verification queue, view masked audit logs.
     - `ADMIN` denied role updates (403), impersonation (403), permanent purge (403), and mutating SuperAdmins (403).
     - `SUPER_ADMIN` permitted to change roles, impersonate non-superadmins, purge, and govern deletion/correction requests.
     - Persistence of all state mutations in PostgreSQL/H2 database.
