# Support Agent Workspace & Unified Ticket Inbox Architecture Specification

**Module:** Module 31 — Phase 7: Agent Workspace & Queue Management (Module 1 of 5)  
**System:** HirrApp Enterprise Support System  
**Status:** Implemented & Verified  

---

## 1. Domain Overview & Architectural Intent

Module 31 introduces a high-performance **Support Agent Workspace and Unified Ticket Inbox** designed for front-line support engineers, triage specialists, and support administrators. 

### Core Architectural Invariants:
1. **Zero Duplicate Storage:** The unified inbox operates directly over the canonical support ticket store (`SupportTicketService`), avoiding secondary ticket entity tables or de-synchronized mirror persistence.
2. **Server-Side Enforcement of Search & Bounded Pagination:** Full-text searching (matching ticket reference, subject, and description), multi-dimensional filtering, and allowlisted sorting are strictly processed and capped on the backend (default size 10, max 100).
3. **Strict Sort Whitelisting & Deterministic Tie-Breaking:** Allowed sort properties are constrained to `updatedAt`, `createdAt`, `priority`, `severity`, `status`, and `id`. In all queries, `id DESC` serves as the secondary tie-breaker to prevent pagination jitter.
4. **Tenant Isolation & Scope Boundary:** Company-scoped support agents are strictly restricted to tickets belonging to their organizational company. Cross-tenant access attempts trigger an authoritative `AccessDeniedException` (HTTP 403). Global administrators (`ROLE_ADMIN`, `ROLE_SUPER_ADMIN`, `ROLE_SUPPORT_ADMIN`) have global multi-tenant visibility.
5. **Real-Time Authoritative Counts:** Fast aggregate counts for `ALL`, `OPEN`, `IN_PROGRESS`, `WAITING`, `RESOLVED`, `CLOSED`, `CRITICAL`, and `SEV-1` are derived directly within the caller's tenant boundary.

---

## 2. Component Architecture

```
com.hyrrapp.modules.support.agent.workspace
├── controller
│   └── AgentWorkspaceController.java      # REST API endpoints for agent inbox
├── dto
│   ├── AgentInboxCountsDto.java           # Authoritative queue metric counts
│   ├── AgentInboxSearchCriteria.java      # Search, filter, sort & pagination parameters
│   └── AgentInboxTicketDto.java           # Enriched inbox presentation DTO
└── service
    ├── AgentWorkspaceService.java         # Interface contract
    └── impl
        └── AgentWorkspaceServiceImpl.java # Core search, filtering, slicing & scope validation
```

---

## 3. Dedicated REST API Endpoints

| Method | Endpoint | Authorization | Description |
|---|---|---|---|
| `GET` | `/api/v1/support/agent/inbox` | `ROLE_SUPPORT_AGENT`, `ROLE_ADMIN`, etc. | Paginated search across agent tickets within scope |
| `GET` | `/api/v1/support/agent/inbox/counts` | `ROLE_SUPPORT_AGENT`, `ROLE_ADMIN`, etc. | Authoritative inbox status & severity counts |
| `GET` | `/api/v1/support/agent/tickets/{reference}` | `ROLE_SUPPORT_AGENT`, `ROLE_ADMIN`, etc. | Detailed ticket view with tenant boundary check |
| `GET` | `/api/v1/support/agent/tickets/{reference}/history` | `ROLE_SUPPORT_AGENT`, `ROLE_ADMIN`, etc. | Auditable activity timeline events for ticket |

---

## 4. Database Optimization Indexes

Migration script: `src/main/resources/db/manual/V244_1__support_agent_workspace_and_unified_ticket_inbox.sql`

```sql
CREATE INDEX IF NOT EXISTS idx_st_status_updated ON support_tickets (status, updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_st_company_status ON support_tickets (company_id, status);
CREATE INDEX IF NOT EXISTS idx_st_priority_updated ON support_tickets (priority, updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_st_updated_at ON support_tickets (updated_at DESC);
```

Matching entries are synchronized in `src/main/resources/db/schema.sql`.

---

## 5. Scope Isolation Matrix

- **Global Administrators** (`ROLE_SUPER_ADMIN`, `ROLE_ADMIN`, `ROLE_SUPPORT_ADMIN`):
  - Accessible tickets: Entire platform pool across all tenants.
  - Can optionally filter by `companyId`.
- **Company Support Agents** (`ROLE_SUPPORT_AGENT`, `ROLE_SUPPORT_SPECIALIST`, `ROLE_SUPPORT_MANAGER`):
  - Accessible tickets: Automatically constrained to `user.companyMembers[0].companyId`.
  - Supplying an out-of-scope `companyId` throws `AccessDeniedException`.
- **Customers & Unauthenticated Users**:
  - Direct access to `/api/v1/support/agent/**` is denied with HTTP 403 / 401.

