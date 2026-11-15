# HirrApp Architecture Specification: Support Identity Integration & Role Lifecycle Management

**Module:** 16 of 120  
**Phase:** Phase 4 — Core Support Service Foundations & Identity  
**Status:** Approved & Implemented  
**Date:** November 2026  

---

## 1. Executive Summary & Identity Invariant

Module 16 establishes the identity integration and support role lifecycle architecture for the HirrApp Enterprise Support System.

### Cardinal Architectural Rule:
**Support personnel are canonical HirrApp users.** The platform **strictly forbids** creating a secondary user entity, independent credentials table, or distinct password hashing platform for support staff. All support assignments link via foreign key `user_id REFERENCES users(id)`.

Authentication and password validation remain exclusively governed by `com.hyrrapp.modules.auth` (BCrypt password encoder, Spring Security JWT filter chain, two-factor authentication, device trust). The support domain owns solely the **support-specific role assignments, scope constraints, and lifecycle state transitions**.

---

## 2. Canonical Identity & Support Separation Model

```
┌─────────────────────────────────────────────────────────────┐
│                    CANONICAL IDENTITY                       │
│             com.hyrrapp.modules.auth.entity.User            │
│               Table: users (PostgreSQL 16)                  │
│       - id (BIGINT PRIMARY KEY)                             │
│       - email (VARCHAR UNIQUE)                              │
│       - password (BCrypt hash)                              │
│       - active / locked / deleted flags                     │
└──────────────────────────────┬──────────────────────────────┘
                               │
                REFERENCES via user_id
                               │
                               ▼
┌─────────────────────────────────────────────────────────────┐
│                 SUPPORT ROLE ASSIGNMENT                     │
│         Table: support_role_assignments (PostgreSQL)        │
│       - assignment_id (VARCHAR UNIQUE)                      │
│       - support_role (SUPPORT_AGENT, SUPPORT_SPECIALIST...) │
│       - scope_type (GLOBAL, COMPANY)                        │
│       - status (ACTIVE, SUSPENDED, REVOKED, EXPIRED)        │
│       - effective_from, expires_at                          │
│       - assignment_reason, assigned_by                      │
└──────────────────────────────┬──────────────────────────────┘
                               │
                 Status Change Triggers Audit
                               │
                               ▼
┌─────────────────────────────────────────────────────────────┐
│                 SUPPORT ROLE AUDIT TRAIL                    │
│             Table: support_role_audit_log                   │
│       - audit_id, assignment_id, action                     │
│       - previous_status, new_status                         │
│       - acting_admin, reason, timestamp                     │
└─────────────────────────────────────────────────────────────┘
```

---

## 3. Support Role Catalog

The support role catalog defines five standardized enterprise roles:

| Role Identifier | Title | Eligible Users | Supported Scopes | Approval Required | Primary Restrictions |
|---|---|---|---|---|---|
| `SUPPORT_AGENT` | Tier 1 Support Agent | Verified internal support reps | `GLOBAL`, `COMPANY` | No | No ticket deletion; read-only financial data |
| `SUPPORT_SPECIALIST` | Tier 2 Technical Specialist | Technical support engineers | `GLOBAL`, `COMPANY` | Yes | Cannot assign/modify support roles |
| `SUPPORT_MANAGER` | Support Team Lead | Operations managers | `GLOBAL` | Yes | Cannot grant `SUPPORT_ADMIN` without dual approval |
| `SUPPORT_ADMIN` | Support Operations Admin | Designated security & IT admins | `GLOBAL` | Yes | Self-assignment blocked; all actions audited |
| `SUPPORT_AUDITOR` | Support Compliance Auditor | Legal, compliance, and audit officers | `GLOBAL`, `COMPANY` | No | Strictly read-only across all support records |

---

## 4. Lifecycle State Machine & Transition Rules

1. **`ACTIVE`:** The assignment is in effect. The user has active support privileges within the assigned scope.
2. **`SUSPENDED`:** Access is temporarily revoked (e.g. pending security review or leave of absence). Authoritative permission checks immediately reject operations. Can be reinstated to `ACTIVE` with documented justification.
3. **`REVOKED`:** Access is permanently terminated (e.g. contractor departure). **Irreversible:** A revoked record cannot be reactivated; a new assignment must be created if re-granted.
4. **`EXPIRED`:** Temporary assignment reached `expires_at`. Checked dynamically at request time.

---

## 5. Security & Revocation Invariants

1. **Immediate Revocation Guarantee:** Privileged support endpoints do not rely solely on JWT expiration. An authoritative database check validates assignment status at request execution time.
2. **Self-Promotion Prevention:** A support user cannot grant themselves higher roles or modify their own assignment status.
3. **Scope Enforcement:** `COMPANY` scoped assignments can only access tickets and data for their assigned tenant `scope_id`.

---

## 6. Management APIs & UI Center

- **REST APIs:** `/api/v1/support/identity/*` requiring `ROLE_ADMIN` or `ROLE_SUPER_ADMIN`.
- **UI Center:** `frontend/app/admin/support-identity/` integrated into the Admin Portal navigation.

---

## 7. Deferred to Module 17

- Endpoint-level granular permissions (e.g. `support:ticket:create`, `support:ticket:close`).
- Dynamic ABAC (Attribute-Based Access Control) evaluation policies.
- Policy evaluation engines and permission caching.

