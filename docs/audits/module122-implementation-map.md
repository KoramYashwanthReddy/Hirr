# Module 122 — Advanced Identity Security, Privileged Access & Authorization Verification
## Implementation Map & IAM Security Governance Specification

**Project:** HirrApp Ultimate Enterprise Support System  
**Phase:** 25 — Enterprise Tenant Security, Advanced Isolation & Cross-Company Governance  
**Module:** 122 — Advanced Identity Security, Privileged Access & Authorization Verification  
**Catalog:** `src/main/resources/architecture/advanced-identity-security-privileged-access-catalog.json`  

---

## 1. Executive Summary & Purpose

Module 122 delivers enterprise-grade identity security, privileged access management (PAM), step-up reauthentication verification, and anti-privilege escalation controls across the HirrApp platform. Building upon Module 121's tenant isolation foundation, Module 122 ensures that privileged operations (administrative role assignment, account suspension, security policy alterations, and company ownership transfers) are strictly governed by least privilege, dual-control approvals, step-up authentication challenges, and an append-only SHA-256 cryptographic audit ledger.

---

## 2. Invariant Traceability & Enforcement Matrix

| Invariant Code | Invariant Name | Architectural Specification | Enforcement Point |
|---|---|---|---|
| `INV-IAM-01` | Authoritative Multi-Layer Permission Enforcement | Frontend UI role checks are for presentation only. All authorization and permission decisions are strictly enforced on backend HTTP security filters, REST controller pre-authorizations, and service-layer business boundaries. | `SecurityConfig`, `SupportSecurityEvaluator`, `AdvancedIdentitySecurityService` |
| `INV-IAM-02` | Anti-Privilege Escalation & Self-Promotion Guard | Users cannot assign themselves a higher role, modify their own protected permissions, change roles via profile updates, promote themselves to administrator, or retain revoked privileges. | `AdvancedIdentitySecurityServiceImpl.assertPrivilegedOperation()`, `assignPrivilegedRole()` |
| `INV-IAM-03` | Privileged Operations & Least Privilege Governance | High-impact administrative actions require explicitly defined minimal permissions, dual-control approval for critical operations, and auditable justifications. | `iam_privileged_operation_policies`, `PrivilegedAccessRequest` |
| `INV-IAM-04` | Critical Administrative Account Protection | Safeguards prevent accidental or malicious removal/demotion of the last active platform Super Admin, disabling critical administrative accounts, or self-approving privilege changes. | `SuperAdminServiceImpl`, `AdvancedIdentitySecurityServiceImpl.assertLastAdminProtection()` |
| `INV-IAM-05` | Step-Up Reauthentication Assurance | High-risk administrative operations require backend-verified recent reauthentication within 15 minutes (900 seconds) or an explicit step-up authentication challenge. | `iam_step_up_authorizations` repository & token verification engine |
| `INV-IAM-06` | Real-Time Account Lifecycle & Immediate Revocation Enforcement | Suspended, locked, or deleted accounts, as well as revoked company memberships, are immediately blocked on subsequent authenticated requests without waiting for JWT expiration. | `JwtAuthenticationFilter`, `CustomUserDetailsService`, `assertAccountActive()` |
| `INV-IAM-07` | Token, Session & Device Security | Enforces strict token signing algorithms, tracks active user sessions, and immediately revokes all existing sessions when credentials or roles are modified. | `UserSessionService`, `TokenBlacklistService`, `revokeAllUserSessionsOnCredentialChange()` |
| `INV-IAM-08` | Immutable Cryptographic IAM Security Audit Ledger | All privilege modifications, authentication failures, escalation attempts, and step-up validations are recorded into an append-only ledger with SHA-256 event chaining. | `iam_security_audit_ledger` persistence |

---

## 3. Sensitive Operations Authorization Inventory

| Operation | Required Role / Permission | Tenant Restriction | Existing / Enhanced Enforcement | Test Coverage |
|---|---|---|---|---|
| **Assign Administrative Role** | `SUPER_ADMIN`, `ADMIN` (`iam.admin.assign`) | Platform Scope / Global | Multi-layer check, step-up reauth required, self-promotion blocked | Scenario 01, 03, 04, 08 |
| **Demote / Remove Admin Role** | `SUPER_ADMIN` (`iam.admin.remove`) | Platform Scope / Global | Last active Super Admin protection guard, audit logging | Scenario 05 |
| **Suspend User Account** | `SUPER_ADMIN`, `ADMIN`, `SUPPORT_ADMIN` | Global / Tenant Scope | Step-up reauth required, immediate session revocation | Scenario 07, 11 |
| **Modify Security Configuration** | `SUPER_ADMIN` (`iam.config.modify`) | Platform Scope | Step-up reauth within 900s required, Auditor Zero-Mutation Guard | Scenario 07, 08, 14 |
| **Transfer Company Ownership** | `COMPANY_OWNER`, `SUPER_ADMIN` | Scoped to Owned Tenant | Dual-control verification, step-up reauth required | Scenario 08, 16 |
| **Privileged Access Approval** | `SUPER_ADMIN` (`iam.access.approve`) | Platform Scope | Dual-control: approver cannot be requester (self-approval blocked) | Scenario 06, 16 |
| **Bulk Session Revocation** | `SUPER_ADMIN`, Account Owner | User Scope | Immediate blacklist invalidation & token blacklisting | Scenario 12, 13 |
| **View IAM Security Dashboard** | `SUPER_ADMIN`, `ADMIN`, `SUPPORT_AUDITOR` | Read-Only for Auditor | Auditor Zero-Mutation Guard enforced | Scenario 14 |

---

## 4. Database Schema Specification (Migration V295_36)

Tables:
1. `iam_privileged_operation_policies`: Policies governing high-impact operations, step-up timeouts, and self-modification blocks.
2. `iam_step_up_authorizations`: Single-use, time-bounded (15 min) step-up authentication tokens.
3. `iam_privileged_access_requests`: Workflow requests for elevated permissions with dual-control approval tracking.
4. `iam_security_audit_ledger`: Append-only immutable audit trail storing SHA-256 digests.
5. `iam_user_security_profiles`: Extended security attributes (MFA enforcement, session revocation timestamps, lockout status).

---

## 5. Security & Route Protection

- **Endpoint Prefix:** `/api/v1/support/iam-security/**`
- **SecurityConfig:** Fully authenticated access required.
- **SupportSecurityEvaluator:**
  - `canViewIamSecurityDashboard`: `SUPER_ADMIN`, `ADMIN`, `SUPPORT_ADMIN`, `SUPPORT_AUDITOR`, `SUPPORT_QUALITY_AUDITOR`.
  - `canManagePrivilegedAccess`: `SUPER_ADMIN`, `ADMIN`, `SUPPORT_ADMIN` (Auditor Zero-Mutation Guard enforced).
  - `canApprovePrivilegedAccess`: `SUPER_ADMIN`, `ADMIN` (Auditor Zero-Mutation Guard enforced).

