# SRUI-07 — Support Role Initialization, Idempotent Seeding & Role Lifecycle Management Report

## 1. Executive Summary

This report documents the completion of **Module SRUI-07: Support Role Initialization, Idempotent Seeding & Role Lifecycle Management** within the HirrApp enterprise recruitment platform.

SRUI-07 operationalizes the approved support roles defined in SRUI-05 and persisted in SRUI-06 by delivering:
1. **Authoritative Canonical Support Roles**: Exactly 5 approved canonical support roles (`SUPPORT_AGENT`, `SUPPORT_SPECIALIST`, `SUPPORT_MANAGER`, `SUPPORT_ADMIN`, `SUPPORT_AUDITOR`) are recognized. All unapproved, rejected, or deferred candidate roles (e.g. `SUPPORT_TEAM_LEAD`, `CUSTOMER_SUCCESS_MANAGER`, `TECHNICAL_SUPPORT_SPECIALIST`, `BILLING_SUPPORT_SPECIALIST`, `TRUST_SAFETY_SPECIALIST`, `ESCALATION_MANAGER`, `MAJOR_INCIDENT_MANAGER`) are strictly rejected.
2. **Idempotent Application Initialization**: `SupportRoleInitializer` (implementing `CommandLineRunner` with `@Order(40)`) runs during application startup to verify the role catalog and check existing assignments. Repeated runs produce zero duplicate records and maintain database integrity.
3. **Privileged Access Safety (Zero Automatic Promotion)**: Regular users, recruiters, company admins, and platform administrators are never automatically promoted to support roles. Bootstrap provisioning of a designated `SUPPORT_ADMIN` is strictly optional, gated behind explicit configuration (`hyrrapp.support.admin.email`), requires the user to already exist in canonical `users` table, and is completely idempotent.
4. **Role Lifecycle State Machine**: Full lifecycle transitions (`ACTIVE` <-> `SUSPENDED`, `ACTIVE`/`SUSPENDED` -> `REVOKED`) with immutable audit trails. Status changes on permanently `REVOKED` assignments are strictly forbidden.
5. **`UserPrincipal` Authority Bridge**: `UserPrincipal` and `CustomUserDetailsService` dynamically resolve active, unexpired support role assignments into `ROLE_SUPPORT_*` granted authorities and provide `principal.hasSupportRole(role)`. Suspended, revoked, or expired assignments are never granted.
6. **Automated Verification**: Verified across 20/20 backend Spring Boot JUnit tests and 69/69 Node governance tests.

---

## 2. Authoritative Role Definitions & Scope Matrix

| Canonical Role | Display Title | Approved Scopes | Requires Approval | Max Concurrent | Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`SUPPORT_AGENT`** | Tier 1 Support Agent | `GLOBAL`, `COMPANY` | No | 50 | Approved |
| **`SUPPORT_SPECIALIST`** | Tier 2 Technical Support Specialist | `GLOBAL`, `COMPANY` | Yes | 20 | Approved |
| **`SUPPORT_MANAGER`** | Support Team Lead & Escalation Manager | `GLOBAL` | Yes | 10 | Approved |
| **`SUPPORT_ADMIN`** | Support Operations Administrator | `GLOBAL` | Yes | 5 | Approved |
| **`SUPPORT_AUDITOR`** | Support Compliance Auditor | `GLOBAL` | Yes | 10 | Approved |

*Candidate roles rejected/deferred:* `SUPPORT_TEAM_LEAD` (subsumed by `SUPPORT_MANAGER`), `TECHNICAL_SUPPORT_SPECIALIST` and `BILLING_SUPPORT_SPECIALIST` (subsumed by `SUPPORT_SPECIALIST`), `CUSTOMER_SUCCESS_MANAGER` (deferred to tenant CRM), `ESCALATION_MANAGER` (subsumed by `SUPPORT_MANAGER`), `MAJOR_INCIDENT_MANAGER` (deferred).

---

## 3. Initialization Architecture & Idempotency Guarantees

### 3.1 Initializer Component
- Class: [SupportRoleInitializer.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/identity/service/SupportRoleInitializer.java)
- Order: `@Order(40)` (runs after core platform configuration, before user traffic).
- Startup Behavior:
  - Validates `APPROVED_SUPPORT_ROLES` set against canonical catalog.
  - Queries `SupportRoleAssignmentRepository.count()`.
  - Inspects `hyrrapp.support.admin.email` configuration.
  - If configured and valid, provisions bootstrap admin assignment `SRA-BOOTSTRAP-ADMIN-{userId}` with audit record.
  - If already provisioned or not configured, safely skips without mutation.
- Idempotency Invariant:
  - Repetitive execution checks existing active assignments via `existsByUserIdAndSupportRoleAndScopeTypeAndScopeIdAndStatus` and `findByAssignmentId`.
  - Database unique constraint `uk_user_support_role_scope` prevents duplicate assignments at the database level.

---

## 4. Role Lifecycle State Management

Assignments adhere to the following deterministic state transitions:

```
[NEW ASSIGNMENT] ──(createAssignment)──> ACTIVE
                                           │   ▲
                                (suspend)  │   │  (reinstate)
                                           ▼   │
                                         SUSPENDED
                                           │
                                (revoke)   │
                                           ▼
                                        REVOKED (Terminal State - Immutable)
```

- **Active**: Grants `ROLE_SUPPORT_*` authority to caller principal during authentication.
- **Suspended**: Suspends privileges immediately; authorities are excluded from `UserPrincipal`; tracks `suspendedBy` and `suspensionReason`.
- **Revoked**: Permanently strips privileges; tracks `revokedBy` and `revocationReason`. Re-activation is strictly prevented (`IllegalStateException`).
- **Expired**: Evaluated dynamically based on `expiresAt < now()`; excluded from active authorities.

---

## 5. Security & Privileged Access Controls

1. **Zero Automatic Promotion**: No user is promoted as a side-effect of application initialization. Existing platform roles (`USER`, `RECRUITER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN`, `SUPER_ADMIN`) remain completely isolated.
2. **Bootstrap Safeguards**:
   - No hardcoded passwords, tokens, or backdoors.
   - Requires existing account in canonical `users` table.
   - Non-existent emails generate an audit warning and are safely ignored.
3. **Audit Immutability**: All lifecycle actions (`ASSIGNED`, `SUSPENDED`, `REVOKED`, `ACTIVE`) generate audit records in `support_role_audit_log`.

---

## 6. Verification Results

### 6.1 Backend JUnit Test Suites
- [SupportRoleInitializationAndLifecycleTest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/support/identity/SupportRoleInitializationAndLifecycleTest.java):
  - `testApprovedRoleCatalogAndCandidateRejection`: Passed (verified 5 canonical roles, rejected 7 candidate roles).
  - `testIdempotentInitialization`: Passed (verified repeated runs create 0 duplicate assignments).
  - `testBootstrapSupportAdminProvisioning`: Passed (verified idempotent bootstrap promotion and unknown user handling).
  - `testRoleLifecycleTransitions`: Passed (verified `ACTIVE` -> `SUSPENDED` -> `ACTIVE` -> `REVOKED` and illegal reactivation prevention).
  - `testUserPrincipalSupportRoleBridge`: Passed (verified `CustomUserDetailsService` authority resolution, active vs suspended/expired).
- [SupportRoleAssignmentPersistenceTest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/support/identity/SupportRoleAssignmentPersistenceTest.java): 5/5 Passed.
- [SupportIdentityControllerTest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/support/identity/controller/SupportIdentityControllerTest.java): 5/5 Passed.
- [SupportIdentityServiceTest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/support/identity/service/SupportIdentityServiceTest.java): 5/5 Passed.
- Total Backend Tests: 20/20 Passed (0 failures, 0 errors).

### 6.2 Node Governance Test Suites
- [srui07-role-initialization-lifecycle-governance.test.mjs](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/frontend/tests/srui07-role-initialization-lifecycle-governance.test.mjs): 3/3 Passed.
- Combined Governance Suites (SRUI-06, SRUI-07, Modules 16, 38, 39, 40): 69/69 Passed (0 failures).

---

## 7. Traceability Matrix

| Requirement | Implementation Artifact | Status |
| :--- | :--- | :--- |
| Authoritative Catalog (5 Roles) | `SupportRoleInitializer.APPROVED_SUPPORT_ROLES` & `SupportRole.java` | Verified |
| Idempotent Initialization | `SupportRoleInitializer.run()` with duplicate checks | Verified |
| Candidate Role Rejection | `isApprovedRole()` & `SupportIdentityServiceImpl.createAssignment()` | Verified |
| Zero Auto Promotion | Explicit bootstrap check against `users` table | Verified |
| Role Lifecycle Safety | `SupportIdentityServiceImpl.updateAssignmentStatus()` with `REVOKED` guard | Verified |
| UserPrincipal Authority Bridge | `UserPrincipal.create()` & `CustomUserDetailsService` | Verified |
| Unit & Integration Tests | `SupportRoleInitializationAndLifecycleTest.java` (5 tests) | 100% Pass |
| Governance Tests | `srui07-role-initialization-lifecycle-governance.test.mjs` (3 tests) | 100% Pass |

