# Module 31 Acceptance Checklist: Support Agent Workspace & Unified Ticket Inbox

**Module Number:** 31  
**Phase:** Phase 7 — Agent Workspace & Queue Management (Module 1 of 5)  
**System:** HirrApp Enterprise Support System  
**Verification Date:** November 13, 2026  
**Status:** FULLY ACCEPTED & VERIFIED  

---

## 1. Scope & Roadmap Compliance

- [x] **Strict Scope Adherence:** Only Module 31 implemented. Module 32 (*Queue Routing & Assignment*), Module 33 (*Ownership & Transfer*), Module 34 (*Internal Notes*), and Module 35 (*Workload & Productivity*) are completely unstarted.
- [x] **Frozen Roadmap:** Exactly 120 modules preserved without reordering, renaming, or pruning.
- [x] **Canonical Technology Stack:** Java 21, Spring Boot, Maven, Spring Security JWT, PostgreSQL, vanilla HTML/CSS/JavaScript (zero third-party UI frameworks added).

---

## 2. Backend & API Verification

- [x] **No Duplicate Storage:** Unified inbox maps directly across existing canonical tickets via `SupportTicketService.getAgentTickets()`. Zero mirror ticket tables or dual-source divergence.
- [x] **Dedicated Endpoints:**
  - `GET /api/v1/support/agent/inbox` (Query, filter, allowlisted sort, bounded pagination).
  - `GET /api/v1/support/agent/inbox/counts` (Operational metrics: `ALL`, `OPEN`, `IN_PROGRESS`, `WAITING`, `RESOLVED`, `CLOSED`, `CRITICAL`, `SEV-1`).
  - `GET /api/v1/support/agent/tickets/{reference}` (Full ticket detail with tenant scoping).
  - `GET /api/v1/support/agent/tickets/{reference}/history` (Activity timeline events with tenant scoping).
- [x] **Authorization & Isolation:**
  - Role-aware authorization: `ROLE_SUPPORT_AGENT`, `ROLE_SUPPORT_SPECIALIST`, `ROLE_SUPPORT_MANAGER`, `ROLE_SUPPORT_ADMIN`, `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`, and `support.ticket.read` permission.
  - Multi-tenant boundary enforcement: Company-scoped agents cannot access foreign tenant tickets (throws `AccessDeniedException`).
- [x] **Search & Sorting Whitelist:**
  - Allowed fields: `updatedAt`, `createdAt`, `priority`, `severity`, `status`, `id`.
  - Secondary tie-breaker: `id DESC` enforced deterministically.
  - Server-side bounded pagination: Default 10, max 100.

---

## 3. Database & Optimization

- [x] **Migration Script:** `V244_1__support_agent_workspace_and_unified_ticket_inbox.sql` created in `src/main/resources/db/manual/`.
- [x] **Schema Synchronization:** Appended matching index DDL to `src/main/resources/db/schema.sql` with `^^^` delimiter.
- [x] **Indexes:** `idx_st_status_updated`, `idx_st_company_status`, `idx_st_priority_updated`, `idx_st_updated_at`.

---

## 4. Frontend & User Experience

- [x] **Agent Console Tab (`tab-agent-console`):** Integrated in `frontend/app/admin/support-tickets/index.html`.
- [x] **Quick View Filter Tabs:** `All`, `Open`, `In Progress`, `Waiting`, `Resolved`, `Closed`.
- [x] **Operational Metric KPI Cards:** Authoritative live counts for all views, critical priority, and SEV-1.
- [x] **Search & Filter Toolbar:** Free-text query input, status select, priority select, severity select, sort field, sort direction, and company scope.
- [x] **Server-Side Pagination:** Per-page sizing (10, 25, 50, 100), Prev/Next buttons, item counter, and page indicators.
- [x] **Ticket Inspector Drawer:** Detailed view with subject, description, metadata attributes, and activity history stream.
- [x] **Backwards Compatibility:** Classification triage modal and lifecycle state transition modal accessible directly from inbox rows.

---

## 5. Automated Test Results

- [x] **Backend Unit & Controller Tests:**
  - `AgentWorkspaceServiceTest`: 7 tests passing.
  - `AgentWorkspaceControllerTest`: 4 tests passing.
- [x] **Frontend Governance Tests:**
  - `agent-workspace-governance.test.mjs`: 5 tests passing.
- [x] **Support Domain Regressions:**
  - Backend support test suite: **399/399 tests passing** (`com.hyrrapp.modules.support.**.*Test`).
  - Frontend support test suites: **81/81 tests passing** across 15 suites.

