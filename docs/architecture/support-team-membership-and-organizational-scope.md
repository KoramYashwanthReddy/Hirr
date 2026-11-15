# HirrApp Enterprise Support System Architecture
## Module 18: Support Team Membership, Organizational Scope & Agent Access Management

### 1. Purpose & Architectural Principles
Module 18 establishes a secure, maintainable system for managing support teams, agent rosters, departmental boundaries, and multi-tenant organizational scope.

While:
- **Authentication (Module 16)** establishes *who the user is* (canonical `users` record).
- **Support Identity (Module 16)** establishes *which support roles* the user holds (`support_role_assignments`).
- **Authorization (Module 17)** establishes *which fine-grained permissions* the user is granted (`support_permissions`, `support_role_permissions`).
- **Team Governance (Module 18)** establishes *which operational teams and organizational scopes* the user belongs to (`support_teams`, `support_team_memberships`).

**Cardinal Rule:** Team membership does not automatically grant every permission or unrestricted access to every company's support records. Permissions remain strictly governed by Module 17, and tenant access is bounded by organizational scope (`GLOBAL` vs `COMPANY`).

---

### 2. Conceptual Architecture

```
+---------------------------------------------------------------------------------------------------------+
|                                    CANONICAL USER IDENTITY                                              |
|                                                                                                         |
|   `users` Table (com.hyrrapp.modules.auth.entity.User)                                                  |
|   Single source of truth for identity, authentication credentials, and user lifecycle.                 |
+---------------------------------------------------------------------------------------------------------+
                    |                                                    |
                    v                                                    v
+----------------------------------------+           +----------------------------------------+
|      MODULE 16: ROLE LIFECYCLE         |           |       MODULE 18: TEAM GOVERNANCE       |
|                                        |           |                                        |
|   `support_role_assignments`           |           |   `support_teams`                      |
|   Role: SUPPORT_AGENT, MANAGER, etc.   |           |   - Scope: GLOBAL or COMPANY           |
|   Scope: GLOBAL or COMPANY             |           |   - Department: CS, Tech, Billing, etc.|
|   Status: ACTIVE, SUSPENDED, REVOKED   |           |   - Manager: designated user_id        |
+----------------------------------------+           +----------------------------------------+
                    |                                                    |
                    |                                                    v
                    |                                +----------------------------------------+
                    |                                |      `support_team_memberships`        |
                    |                                |                                        |
                    |                                |   - team_id + user_id (UNIQUE)         |
                    |                                |   - team_role: LEAD, SPECIALIST, MEMBER|
                    |                                |   - status: ACTIVE, SUSPENDED, REMOVED |
                    |                                +----------------------------------------+
                    \                                                    /
                     \                                                  /
                      v                                                v
+---------------------------------------------------------------------------------------------------------+
|                            MODULE 17: FINE-GRAINED ACCESS DECISION POINT                                |
|                                                                                                         |
|   Operation allowed ONLY IF:                                                                            |
|     1. Canonical user account is active & non-locked.                                                   |
|     2. Support role assignment is ACTIVE and non-expired.                                               |
|     3. Required permission (support.ticket.update) is mapped to user's role.                            |
|     4. Team membership is ACTIVE.                                                                       |
|     5. Team scope and user role scope match target resource company ID.                                 |
+---------------------------------------------------------------------------------------------------------+
```

---

### 3. Support Team Model & Lifecycle

#### Team Attributes
- `team_id`: Unique identifier (`STM-...`).
- `name`: Human-readable team title.
- `description`: Operational charter and responsibilities.
- `department`: Classification (`CUSTOMER_SUPPORT`, `TECHNICAL_OPERATIONS`, `BILLING_OPERATIONS`, `ENTERPRISE_ACCOUNTS`, `COMPLIANCE`).
- `scope_type`: `GLOBAL` (all platform tenants) or `COMPANY` (isolated to a specific tenant).
- `scope_id`: Target company ID when `scope_type` is `COMPANY`.
- `manager_user_id`: Reference to canonical user acting as operational lead.
- `status`: Lifecycle state (`ACTIVE`, `INACTIVE`, `ARCHIVED`).

#### Lifecycle Transitions
- `ACTIVE -> INACTIVE`: Temporary operational pause (e.g. night shift rotation). Can be reactivated.
- `INACTIVE -> ACTIVE`: Reinstatement of operational readiness.
- `ACTIVE/INACTIVE -> ARCHIVED`: Permanent deactivation. Archived teams cannot accept new members or tickets. Historical records and audits are preserved.

---

### 4. Team Membership Lifecycle

#### Membership Attributes
- `membership_id`: Unique identifier (`MEM-...`).
- `team_id`: Foreign key reference to `support_teams(team_id)`.
- `user_id`: Foreign key reference to canonical `users(id)`.
- `team_role`: Operational duty within team (`LEAD`, `SPECIALIST`, `MEMBER`).
- `status`: Lifecycle state (`ACTIVE`, `SUSPENDED`, `REMOVED`, `EXPIRED`).
- `effective_from` & `expires_at`: Temporal validity bounds.
- `added_by` & `reason`: Compliance attribution.

#### Lifecycle Transitions
- `ACTIVE -> SUSPENDED`: Access frozen immediately during investigation or leave.
- `SUSPENDED -> ACTIVE`: Reinstatement with managerial reason.
- `ACTIVE/SUSPENDED -> REMOVED`: Offboarding from team. Terminal state.
- `ACTIVE -> EXPIRED`: Evaluated dynamically when `expires_at < Instant.now()`.

---

### 5. Multi-Tenant Organizational Scope Isolation
- **Global Scope:** Teams handling platform-wide triage or core technical escalations. Members must possess a `GLOBAL` support role assignment in Module 16.
- **Company Scope:** Teams dedicated to enterprise partners (e.g. Acme Corp). Members are restricted strictly to tickets bearing that company's ID.
- **Cross-Company Contamination Prevention:** A user with a company-scoped assignment is blocked from joining or accessing global teams or foreign company teams.

---

### 6. Audit Trail & Governance Logging
Every team creation, status update, member assignment, suspension, and removal writes an immutable audit record to `support_team_audit_log` with actor ID, entity ID, action, before/after state, and business justification.

