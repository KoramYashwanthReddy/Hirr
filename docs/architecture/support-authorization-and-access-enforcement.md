# HirrApp Enterprise Support System Architecture
## Module 17: Fine-Grained Authorization, Permission Policies & Access Enforcement

### 1. Architectural Scope & Purpose
Module 17 establishes a centralized, server-enforced authorization subsystem for the HirrApp Enterprise Support platform. 

While authentication (Module 16) verifies principal identity via canonical `users` records and signed JWTs, authorization determines what an authenticated user is permitted to do across support domains (Tickets, Conversations, Internal Notes, Attachments, Support Identity, Authorization Policies, and Audit Logs).

The core objectives are:
- **Server-Side Authoritative Enforcement:** Security decisions are evaluated on the backend using live database state and server-managed policies. Client-supplied roles, scopes, or decisions are never trusted.
- **Fail-Closed & Deny by Default:** Where no policy explicitly grants access to a requested operation on a resource, the request is denied immediately.
- **Support-Role Aware RBAC + Fine-Grained Permissions:** Standardized role taxonomy mapped to explicit permission identifiers (`support.<domain>.<action>`).
- **Resource Ownership & Multi-Tenant Boundary Protection:** Agents assigned `COMPANY` scope are strictly isolated to tickets belonging to their assigned tenant, eliminating Insecure Direct Object References (IDOR).
- **Immediate State Enforcement:** Suspended, revoked, or expired support assignments immediately fail access evaluations without relying on token lifespan.
- **Audit Logging of Access Denials:** All denied attempts are recorded for compliance forensics.

---

### 2. Conceptual Architecture

```
+---------------------------------------------------------------------------------------------------------+
|                                    CLIENT REQUEST INGESTION                                             |
|                                                                                                         |
|   Inbound Request -> JWT Authentication Filter -> SecurityContextHolder (UserPrincipal)                 |
+---------------------------------------------------------------------------------------------------------+
                                                     |
                                                     v
+---------------------------------------------------------------------------------------------------------+
|                                    SECURITY BOUNDARY ENFORCEMENT                                        |
|                                                                                                         |
|   1. URL Matchers (SecurityConfig): .hasAnyRole("ADMIN", "SUPER_ADMIN")                                 |
|   2. SpEL Evaluator (@supportSecurity.hasPermission('support.ticket.read', #companyId))                |
|   3. Domain Service Enforce Boundary: authorizationService.enforce(userId, perm, scopeType, scopeId)   |
+---------------------------------------------------------------------------------------------------------+
                                                     |
                                                     v
+---------------------------------------------------------------------------------------------------------+
|                              SUPPORT AUTHORIZATION EVALUATION ENGINE                                    |
|                                                                                                         |
|   Step 1: Check Canonical User Account State (enabled, non-locked, non-expired)                         |
|   Step 2: Check Permission Registry (is permission valid? If unknown -> DENY)                          |
|   Step 3: Query Support Role Assignments (supportIdentityService):                                      |
|           - Is status == 'ACTIVE'? (If SUSPENDED or REVOKED -> DENY)                                    |
|           - Is expires_at in the future? (If expired -> DENY)                                           |
|   Step 4: Check Role-to-Permission Mapping (is permission granted to role? If no -> DENY)               |
|   Step 5: Check Scope Constraints:                                                                      |
|           - GLOBAL: Allowed across all companies.                                                       |
|           - COMPANY: Resource companyId MUST match assignment scopeId (If mismatch -> DENY)            |
|   Step 6: Return Decision (PERMITTED vs DENIED). If DENIED -> Log to support_access_denials             |
+---------------------------------------------------------------------------------------------------------+
```

---

### 3. Canonical Permission Taxonomy (18 Permissions)

The support authorization system manages 18 distinct permissions across 8 functional domains:

| Permission Identifier | Domain | Action | Description | Sensitivity | Supported Scopes | Default Roles |
|:---|:---:|:---:|:---|:---:|:---:|:---|
| `support.dashboard.read` | DASHBOARD | READ | View support KPIs, metrics, and throughput | LOW | GLOBAL, COMPANY | AGENT, SPECIALIST, MANAGER, ADMIN, AUDITOR |
| `support.ticket.read` | TICKET | READ | View ticket details, metadata, status | STANDARD | GLOBAL, COMPANY | AGENT, SPECIALIST, MANAGER, ADMIN, AUDITOR |
| `support.ticket.create` | TICKET | CREATE | Open new intake tickets on behalf of users | STANDARD | GLOBAL, COMPANY | AGENT, SPECIALIST, MANAGER, ADMIN |
| `support.ticket.update` | TICKET | UPDATE | Modify ticket status, priority, categorization | STANDARD | GLOBAL, COMPANY | AGENT, SPECIALIST, MANAGER, ADMIN |
| `support.ticket.assign` | TICKET | ASSIGN | Route tickets to agents or queues | HIGH | GLOBAL, COMPANY | MANAGER, ADMIN |
| `support.ticket.escalate` | TICKET | ESCALATE | Trigger SLA escalations or engineering review | HIGH | GLOBAL, COMPANY | SPECIALIST, MANAGER, ADMIN |
| `support.ticket.close` | TICKET | CLOSE | Resolve and conclude ticket workflow | HIGH | GLOBAL, COMPANY | MANAGER, ADMIN |
| `support.conversation.read` | CONVERSATION | READ | View candidate and user conversation messages | STANDARD | GLOBAL, COMPANY | AGENT, SPECIALIST, MANAGER, ADMIN, AUDITOR |
| `support.conversation.reply` | CONVERSATION | REPLY | Send messages to users on open tickets | STANDARD | GLOBAL, COMPANY | AGENT, SPECIALIST, MANAGER, ADMIN |
| `support.internal_note.read` | NOTE | READ | Read internal collaboration notes | STANDARD | GLOBAL, COMPANY | AGENT, SPECIALIST, MANAGER, ADMIN, AUDITOR |
| `support.internal_note.create` | NOTE | CREATE | Append internal staff-only diagnostic notes | STANDARD | GLOBAL, COMPANY | AGENT, SPECIALIST, MANAGER, ADMIN |
| `support.attachment.read` | ATTACHMENT | READ | Download case attachments and logs | STANDARD | GLOBAL, COMPANY | AGENT, SPECIALIST, MANAGER, ADMIN, AUDITOR |
| `support.attachment.upload` | ATTACHMENT | UPLOAD | Upload screenshots and diagnostic files | STANDARD | GLOBAL, COMPANY | AGENT, SPECIALIST, MANAGER, ADMIN |
| `support.identity.read` | IDENTITY | READ | View active and historical support role grants | HIGH | GLOBAL, COMPANY | MANAGER, ADMIN, AUDITOR |
| `support.identity.manage` | IDENTITY | MANAGE | Grant, suspend, reinstate, and revoke roles | CRITICAL | GLOBAL | ADMIN |
| `support.authorization.read` | AUTHORIZATION | READ | View permissions, matrix, and access rules | HIGH | GLOBAL | MANAGER, ADMIN, AUDITOR |
| `support.authorization.manage` | AUTHORIZATION | MANAGE | Modify mappings, simulate, flush cache | CRITICAL | GLOBAL | ADMIN |
| `support.audit.read` | AUDIT | READ | View immutable support audit trail | HIGH | GLOBAL, COMPANY | SPECIALIST, MANAGER, ADMIN, AUDITOR |

---

### 4. Role Hierarchy & Mapping Matrix

- **`SUPPORT_AGENT` (Tier 1):** Operational triage. Permissions: `dashboard.read`, `ticket.read`, `ticket.create`, `ticket.update`, `conversation.read`, `conversation.reply`, `internal_note.read`, `internal_note.create`, `attachment.read`, `attachment.upload`.
- **`SUPPORT_SPECIALIST` (Tier 2):** Technical troubleshooting. Inherits Agent permissions + `ticket.escalate`, `audit.read`.
- **`SUPPORT_MANAGER` (Tier 3 / Team Lead):** Operations and routing. Inherits Specialist permissions + `ticket.assign`, `ticket.close`, `identity.read`, `authorization.read`.
- **`SUPPORT_ADMIN` (Platform Ops):** Full operational authority. Holds all 18 permissions including `identity.manage` and `authorization.manage`.
- **`SUPPORT_AUDITOR` (Compliance):** Read-only governance. Permissions: `dashboard.read`, `ticket.read`, `conversation.read`, `internal_note.read`, `attachment.read`, `identity.read`, `authorization.read`, `audit.read`.
- **`ADMIN` & `SUPER_ADMIN`:** Full platform administration. All 18 support permissions mapped globally.

---

### 5. Multi-Tenant Scoping & Resource Boundaries

Support assignments enforce two canonical scope boundaries:
1. **`GLOBAL` Scope:** Allows handling tickets and operations across all companies. Restricted to designated HirrApp platform support staff (`SUPPORT_ADMIN`, `SUPPORT_MANAGER`, `SUPPORT_SPECIALIST`).
2. **`COMPANY` Scope:** Restricted strictly to operations where the resource's `companyId` matches the assignment's `scopeId`. Dedicated contractor agents or partner representatives can never view or update tickets belonging to other companies.
3. **`TEAM` Scope (Extension Hook):** Prepared architectural extension point for Module 18 (Team Membership & Organizational Scope).

---

### 6. Caching & Safe Invalidation Guarantee
- Decisions are cached in an in-memory TTL map (`userId:perm:scopeType:scopeId`) for up to 120 seconds to minimize redundant queries during high-throughput requests.
- When an assignment status is updated in Module 16 (e.g. suspended, revoked, or granted), `invalidateUserCache(userId)` immediately purges all cached decisions for that principal.
- If cache encounters any error, the system safely falls through to the authoritative database lookup (Fail-Safe / Zero False Positives).

