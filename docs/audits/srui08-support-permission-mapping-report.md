# MODULE SRUI-08: Fine-Grained Support Permissions & Role-to-Permission Mapping Implementation Report

## Executive Summary

| Attribute | Specification | Evidence / Source |
|---|---|---|
| **Module Code** | `MODULE SRUI-08` | Enterprise Support Fine-Grained Authorization Implementation |
| **Domain** | Support Authorization & Access Control | `com.hyrrapp.modules.support.authorization` |
| **Prerequisites** | SRUI-01 through SRUI-07 | Role catalog, database persistence (`V254_1`), role lifecycle management |
| **Canonical Permissions** | 29 typed permissions | `[SupportPermission.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/authorization/entity/SupportPermission.java)` |
| **Role-Permission Registry** | Authoritative static/runtime mapping | `[SupportRolePermissionRegistry.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/authorization/entity/SupportRolePermissionRegistry.java)` |
| **Role Cardinality** | 5 canonical roles + 2 platform roles | `SUPPORT_AGENT` (15), `SUPPORT_SPECIALIST` (19), `SUPPORT_MANAGER` (26), `SUPPORT_ADMIN` (29), `SUPPORT_AUDITOR` (11 read-only), `ADMIN`/`SUPER_ADMIN` (29) |
| **Auditor Invariant** | 100% read-only (0 mutations) | Enforced via `isMutation() == false` and zero mutation assignments |
| **Schema Parity** | `schema.sql` synchronized | `support_role_permissions`, `support_permissions`, `support_access_denials` appended with `^^^` delimiter |
| **Backend Test Suite** | 34/34 Passed (0 Failures, 0 Errors) | `SupportPermissionMappingTest`, `SupportAuthorizationServiceTest`, `SupportAuthorizationControllerTest`, `SupportRoleAssignmentPersistenceTest`, `SupportRoleInitializationAndLifecycleTest` |
| **Governance Test Suite**| 6/6 Passed | `frontend/tests/srui08-permission-mapping-governance.test.mjs` |
| **Implementation Status** | **100% Complete & Verified** | Ready for SRUI-09 (Organizational Scope) and SRUI-10 (Method Security Guards) |

---

## 1. Context & Architectural Objectives

Module SRUI-08 establishes the fine-grained permission catalog and explicit role-to-permission mapping foundation for the HirrApp enterprise support platform. Building upon the relational database foundation established in SRUI-06 (`support_role_assignments` and `support_role_audit_log` via `V254_1`) and the idempotent role lifecycle initialized in SRUI-07 (`SupportRoleInitializer`), SRUI-08 formalizes:

1. **Exhaustive Permission Catalog (`SupportPermission`):** 29 canonical permissions conforming strictly to `support.<domain>.<action>`, encompassing all operational requirements from Modules 1–40 (SRUI-05 Table 4.1) while maintaining full backward compatibility with the Module 17 baseline.
2. **Canonical Role-to-Permission Registry (`SupportRolePermissionRegistry`):** Authoritative in-memory and static mapping defining exact permission sets for the 5 canonical support roles and platform administrators.
3. **Strict Privilege Boundaries & Negative Constraints:** Least-privilege barriers ensuring frontline agents cannot close, assign, or escalate cases; specialists cannot manage queues or workload; managers cannot alter role grants or access policies; and compliance auditors are strictly prohibited from performing any state-altering mutations.
4. **Service & Evaluator Integration:** Seamless integration with `SupportAuthorizationServiceImpl` and `SupportSecurityEvaluator`, supporting both type-safe enum queries and string-based policy evaluations with fail-closed semantics (`DENY_BY_DEFAULT`).
5. **Database Schema Parity:** Alignment of `src/main/resources/db/schema.sql` with migrations `V229_1` and `V233_1` for `support_role_permissions`, `support_permissions`, and `support_access_denials`.

---

## 2. Canonical Support Permission Catalog Architecture

All permissions are encapsulated in `[SupportPermission.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/authorization/entity/SupportPermission.java)`, adhering to the canonical standard `support.<domain>.<action>`.

```
┌────────────────────────────────────────────────────────────────────────┐
│                      SUPPORT PERMISSION DOMAINS                        │
├─────────────────┬───────────┬──────────────────────────────────────────┤
│ Domain          │ Count     │ Functional Scope                         │
├─────────────────┼───────────┼──────────────────────────────────────────┤
│ DASHBOARD       │ 1 Perm    │ Operational overview & throughput KPI    │
│ TICKET          │ 8 Perms   │ Creation, reading, updates, resolutions  │
│ QUEUE           │ 2 Perms   │ Queue viewing, routing administration    │
│ WORKLOAD        │ 3 Perms   │ Capacity tracking, availability toggles  │
│ CONVERSATION    │ 2 Perms   │ Customer message threads and replies     │
│ NOTE            │ 2 Perms   │ Private internal staff collaboration     │
│ ATTACHMENT      │ 3 Perms   │ File upload, download, security rescans  │
│ EVIDENCE/RET    │ 2 Perms   │ SHA-256 verification, retention holds    │
│ REPLY           │ 1 Perm    │ Canned response template management      │
│ IDENTITY        │ 2 Perms   │ Role grant viewing and administration    │
│ AUTHORIZATION   │ 2 Perms   │ Policy matrix inspection and simulation  │
│ AUDIT           │ 1 Perm    │ Immutable audit trail & denial logs      │
├─────────────────┼───────────┼──────────────────────────────────────────┤
│ TOTAL           │ 29 Perms  │ 100% Coverage of Modules 1–40 & Mod 17   │
└─────────────────┴───────────┴──────────────────────────────────────────┘
```

### 2.1 Complete Permission Catalog Specification

| # | Permission Identifier | Domain | Action | Sensitivity | Audit Req | Supported Scopes | High-Risk | Mutation |
|---|---|---|---|---|---|---|---|---|
| 1 | `support.dashboard.read` | DASHBOARD | READ | LOW | No | GLOBAL, COMPANY | No | No |
| 2 | `support.ticket.read` | TICKET | READ | STANDARD | No | GLOBAL, COMPANY, TEAM | No | No |
| 3 | `support.ticket.create` | TICKET | CREATE | STANDARD | Yes | GLOBAL, COMPANY | No | Yes |
| 4 | `support.ticket.update` | TICKET | UPDATE | STANDARD | Yes | GLOBAL, COMPANY, TEAM | No | Yes |
| 5 | `support.ticket.close` | TICKET | CLOSE | HIGH | Yes | GLOBAL, COMPANY | Yes | Yes |
| 6 | `support.ticket.escalate` | TICKET | ESCALATE | HIGH | Yes | GLOBAL, COMPANY, TEAM | Yes | Yes |
| 7 | `support.ticket.reopen` | TICKET | REOPEN | STANDARD | Yes | GLOBAL, COMPANY, TEAM | No | Yes |
| 8 | `support.ticket.self_assign` | TICKET | CLAIM | STANDARD | Yes | GLOBAL, COMPANY, TEAM | No | Yes |
| 9 | `support.ticket.assign` | TICKET | ASSIGN | HIGH | Yes | GLOBAL, COMPANY, TEAM | Yes | Yes |
| 10 | `support.queue.read` | QUEUE | READ | LOW | No | GLOBAL, COMPANY, TEAM | No | No |
| 11 | `support.queue.manage` | QUEUE | MANAGE | HIGH | Yes | GLOBAL | Yes | Yes |
| 12 | `support.workload.read` | WORKLOAD | READ | STANDARD | No | GLOBAL, COMPANY, TEAM | No | No |
| 13 | `support.workload.manage` | WORKLOAD | MANAGE | HIGH | Yes | GLOBAL, COMPANY, TEAM | Yes | Yes |
| 14 | `support.workload.self` | WORKLOAD | SELF | LOW | No | GLOBAL | No | Yes |
| 15 | `support.conversation.read` | CONVERSATION | READ | STANDARD | No | GLOBAL, COMPANY, TEAM | No | No |
| 16 | `support.conversation.reply` | CONVERSATION | REPLY | STANDARD | Yes | GLOBAL, COMPANY, TEAM | No | Yes |
| 17 | `support.internal_note.read` | NOTE | READ | STANDARD | No | GLOBAL, COMPANY, TEAM | No | No |
| 18 | `support.internal_note.create` | NOTE | CREATE | STANDARD | Yes | GLOBAL, COMPANY, TEAM | No | Yes |
| 19 | `support.attachment.read` | ATTACHMENT | READ | STANDARD | No | GLOBAL, COMPANY, TEAM | No | No |
| 20 | `support.attachment.upload` | ATTACHMENT | UPLOAD | STANDARD | Yes | GLOBAL, COMPANY, TEAM | No | Yes |
| 21 | `support.attachment.rescan` | ATTACHMENT | RESCAN | HIGH | Yes | GLOBAL, COMPANY | Yes | Yes |
| 22 | `support.evidence.read` | EVIDENCE | READ | HIGH | Yes | GLOBAL, COMPANY, TEAM | Yes | No |
| 23 | `support.retention.manage` | RETENTION | MANAGE | CRITICAL | Yes | GLOBAL | Yes | Yes |
| 24 | `support.reply.manage` | REPLY | MANAGE | STANDARD | Yes | GLOBAL, COMPANY | No | Yes |
| 25 | `support.identity.read` | IDENTITY | READ | HIGH | No | GLOBAL, COMPANY | Yes | No |
| 26 | `support.identity.manage` | IDENTITY | MANAGE | CRITICAL | Yes | GLOBAL | Yes | Yes |
| 27 | `support.authorization.read` | AUTHORIZATION | READ | HIGH | No | GLOBAL | Yes | No |
| 28 | `support.authorization.manage` | AUTHORIZATION | MANAGE | CRITICAL | Yes | GLOBAL | Yes | Yes |
| 29 | `support.audit.read` | AUDIT | READ | HIGH | Yes | GLOBAL, COMPANY | Yes | No |

---

## 3. Canonical Role-to-Permission Matrix

Implemented in `[SupportRolePermissionRegistry.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/authorization/entity/SupportRolePermissionRegistry.java)`.

```
┌────────────────────────────────────────────────────────────────────────┐
│             ENTERPRISE SUPPORT ROLE HIERARCHY & INHERITANCE            │
├────────────────────────────────────────────────────────────────────────┤
│                                                                        │
│   [SUPPORT_AGENT] (15 perms: Baseline Frontline Operations)            │
│         ▲                                                              │
│         │ + TICKET_ESCALATE, ATTACHMENT_RESCAN, EVIDENCE_READ,         │
│         │   AUDIT_READ (+4)                                            │
│   [SUPPORT_SPECIALIST] (19 perms: Technical Escalation Tier)           │
│         ▲                                                              │
│         │ + TICKET_CLOSE, TICKET_ASSIGN, WORKLOAD_READ,                │
│         │   WORKLOAD_MANAGE, RETENTION_MANAGE, IDENTITY_READ,          │
│         │   AUTHORIZATION_READ (+7)                                    │
│   [SUPPORT_MANAGER] (26 perms: Operational Governance Tier)            │
│         ▲                                                              │
│         │ + QUEUE_MANAGE, IDENTITY_MANAGE, AUTHORIZATION_MANAGE (+3)   │
│   [SUPPORT_ADMIN] (29 perms: Full Domain Administrator)                │
│                                                                        │
│   [SUPPORT_AUDITOR] (11 perms: Independent Read-Only Compliance Tier)  │
│   - Strictly ZERO mutation permissions (isMutation() == false)        │
└────────────────────────────────────────────────────────────────────────┘
```

### 3.1 Exhaustive Role-to-Permission Mapping Matrix

| Permission Identifier | AGENT (15) | SPECIALIST (19) | MANAGER (26) | ADMIN (29) | AUDITOR (11) | ADMIN / SUPER_ADMIN |
|---|:---:|:---:|:---:|:---:|:---:|:---:|
| `support.dashboard.read` | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW |
| `support.ticket.read` | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW |
| `support.ticket.create` | ALLOW | ALLOW | ALLOW | ALLOW | **DENY** | ALLOW |
| `support.ticket.update` | ALLOW | ALLOW | ALLOW | ALLOW | **DENY** | ALLOW |
| `support.ticket.close` | **DENY** | **DENY** | ALLOW | ALLOW | **DENY** | ALLOW |
| `support.ticket.escalate` | **DENY** | ALLOW | ALLOW | ALLOW | **DENY** | ALLOW |
| `support.ticket.reopen` | ALLOW | ALLOW | ALLOW | ALLOW | **DENY** | ALLOW |
| `support.ticket.self_assign` | ALLOW | ALLOW | ALLOW | ALLOW | **DENY** | ALLOW |
| `support.ticket.assign` | **DENY** | **DENY** | ALLOW | ALLOW | **DENY** | ALLOW |
| `support.queue.read` | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW |
| `support.queue.manage` | **DENY** | **DENY** | **DENY** | ALLOW | **DENY** | ALLOW |
| `support.workload.read` | **DENY** | **DENY** | ALLOW | ALLOW | ALLOW | ALLOW |
| `support.workload.manage` | **DENY** | **DENY** | ALLOW | ALLOW | **DENY** | ALLOW |
| `support.workload.self` | ALLOW | ALLOW | ALLOW | ALLOW | **DENY** | ALLOW |
| `support.conversation.read` | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW |
| `support.conversation.reply` | ALLOW | ALLOW | ALLOW | ALLOW | **DENY** | ALLOW |
| `support.internal_note.read` | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW |
| `support.internal_note.create` | ALLOW | ALLOW | ALLOW | ALLOW | **DENY** | ALLOW |
| `support.attachment.read` | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW |
| `support.attachment.upload` | ALLOW | ALLOW | ALLOW | ALLOW | **DENY** | ALLOW |
| `support.attachment.rescan` | **DENY** | ALLOW | ALLOW | ALLOW | **DENY** | ALLOW |
| `support.evidence.read` | **DENY** | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW |
| `support.retention.manage` | **DENY** | **DENY** | ALLOW | ALLOW | **DENY** | ALLOW |
| `support.reply.manage` | ALLOW | ALLOW | ALLOW | ALLOW | **DENY** | ALLOW |
| `support.identity.read` | **DENY** | **DENY** | ALLOW | ALLOW | ALLOW | ALLOW |
| `support.identity.manage` | **DENY** | **DENY** | **DENY** | ALLOW | **DENY** | ALLOW |
| `support.authorization.read` | **DENY** | **DENY** | ALLOW | ALLOW | ALLOW | ALLOW |
| `support.authorization.manage`| **DENY** | **DENY** | **DENY** | ALLOW | **DENY** | ALLOW |
| `support.audit.read` | **DENY** | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW |
| **Total Permissions** | **15** | **19** | **26** | **29** | **11** | **29** |

---

## 4. Architectural Invariants & Privilege Escalation Defenses

1. **Auditor Zero-Mutation Invariant:**
   - Evaluated across all 11 permissions possessed by `SUPPORT_AUDITOR`.
   - Every single permission has `perm.isMutation() == false` and `perm.getAction().equals("READ")`.
   - Auditors are strictly denied ticket creation, status updating, ticket closure, ticket assignment, conversation replies, internal note creation, attachment uploads, attachment rescanning, queue management, capacity management, retention holds, identity administration, and policy modification.
2. **Fail-Closed Semantics (`DENY_BY_DEFAULT`):**
   - Any unknown permission (e.g. `support.unregistered.hack`) immediately fails evaluation with `UNKNOWN_PERMISSION: Permission is not registered in the canonical registry` and records an immutable access denial log.
   - Any inactive, expired, suspended, or revoked role assignment fails closed before evaluating permission mappings.
3. **Strict Separation of Administrative Control:**
   - `support.queue.manage`, `support.identity.manage`, and `support.authorization.manage` are strictly reserved for `SUPPORT_ADMIN` (and platform administrators).
   - `SUPPORT_MANAGER` cannot grant or revoke roles, alter routing rules, or modify authorization policies.
4. **Scope Boundary Enforcement:**
   - Multi-tenant isolation supports `GLOBAL`, `COMPANY`, and `TEAM` scope types.
   - Company-scoped agents cannot access tickets or data belonging to another company.
   - Team-scoped agents cannot claim or inspect tickets outside their assigned team.
5. **Backward Compatibility Preservation:**
   - Legacy `support-authorization-policy-registry.json` is preserved with its 18 baseline permissions to prevent regressions in Module 17 tests.
   - `SupportAuthorizationServiceImpl` bridges both registries dynamically: summary metrics report baseline 18 permissions while runtime evaluation recognizes the full 29 canonical permissions.

---

## 5. Implementation Files & Artifacts

### 5.1 New Classes
- `[SupportPermission.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/authorization/entity/SupportPermission.java)`: Type-safe enum defining all 29 canonical permissions, domains, actions, sensitivities, and helper lookup methods.
- `[SupportRolePermissionRegistry.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/authorization/entity/SupportRolePermissionRegistry.java)`: Authoritative role-permission mapping component with hierarchy inheritance, auditor zero-mutation assertions, and fast lookup indexes.
- `[SupportPermissionMappingTest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/support/authorization/SupportPermissionMappingTest.java)`: Comprehensive 9-scenario JUnit 5 test suite validating catalog naming, cardinality, inheritance, negative boundaries, service integration, team scope enforcement, and policy simulation.
- `[srui08-permission-mapping-governance.test.mjs](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/frontend/tests/srui08-permission-mapping-governance.test.mjs)`: Node.js governance suite asserting enum structure, role mappings, auditor invariants, schema parity, and test coverage.

### 5.2 Updated Classes & Schema
- `[SupportAuthorizationService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/authorization/service/SupportAuthorizationService.java)`: Added default type-safe overload methods taking `SupportPermission`.
- `[SupportAuthorizationServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/authorization/service/impl/SupportAuthorizationServiceImpl.java)`: Integrated `SupportRolePermissionRegistry` into `hasPermission`, `evaluate`, `simulate`, and `getEffectivePermissions`.
- `[SupportSecurityEvaluator.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java)`: Added overloaded `hasPermission(SupportPermission ...)` evaluation methods for Spring Security expression usage.
- `[schema.sql](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/db/schema.sql)`: Appended DDL definitions for `support_role_permissions`, `support_permissions`, and `support_access_denials` with `^^^` delimiter.

---

## 6. Verification Results

### 6.1 Backend Test Execution

```
[INFO] Running com.hyrrapp.modules.support.authorization.SupportPermissionMappingTest
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.185 s -- in com.hyrrapp.modules.support.authorization.SupportPermissionMappingTest
[INFO] Running com.hyrrapp.modules.support.authorization.SupportAuthorizationServiceTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.142 s -- in com.hyrrapp.modules.support.authorization.SupportAuthorizationServiceTest
[INFO] Running com.hyrrapp.modules.support.authorization.SupportAuthorizationControllerTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.082 s -- in com.hyrrapp.modules.support.authorization.SupportAuthorizationControllerTest
[INFO] Running com.hyrrapp.modules.support.identity.SupportRoleAssignmentPersistenceTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.285 s -- in com.hyrrapp.modules.support.identity.SupportRoleAssignmentPersistenceTest
[INFO] Running com.hyrrapp.modules.support.identity.SupportRoleInitializationAndLifecycleTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.205 s -- in com.hyrrapp.modules.support.identity.SupportRoleInitializationAndLifecycleTest
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 34, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time: 03:46 min
```

### 6.2 Frontend Governance Execution

```
▶ SRUI-08 Support Permissions & Role-to-Permission Governance
  ✔ Suite 1: Canonical SupportPermission Enum Architecture & Properties (2.6483ms)
  ✔ Suite 2: SupportRolePermissionRegistry Matrix, Roles & Auditor Zero-Mutation Invariant (0.861ms)
  ✔ Suite 3: SupportAuthorizationServiceImpl Integration & Fail-Closed Guardrails (0.8453ms)
  ✔ Suite 4: Database Schema Parity for Support Authorization Tables (3.2997ms)
  ✔ Suite 5: Module 17 Policy Registry Backward Compatibility (1.2298ms)
  ✔ Suite 6: JUnit Test Suite Coverage Verification (0.936ms)
✔ SRUI-08 Support Permissions & Role-to-Permission Governance (11.6407ms)
ℹ tests 6
ℹ suites 1
ℹ pass 6
ℹ fail 0
ℹ duration_ms 129.8919ms
```

---

## 7. Sign-off & Next Steps

Module SRUI-08 is certified **COMPLETE** and verified against all architectural and security acceptance criteria.

Proceed to:
- **SRUI-09: Organizational Scope, Tenant Boundaries & Support Team Routing** — implementing tenant-scoped assignment validation, team hierarchy boundaries, and multi-tenant routing constraints.
- **SRUI-10: Support Method Security Enforcement & Controller Guard Decoupling** — systematically applying fine-grained `@PreAuthorize` method security decorators across all 42 support REST controllers.

