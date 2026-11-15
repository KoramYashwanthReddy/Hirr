# SRUI-13 — Existing Agent Workspace, Ticket Queues, Assignment & Collaboration UI Integration Report

**Platform:** HirrApp Recruitment & Enterprise Platform  
**Architecture:** Modular Monolith (Java 21, Spring Boot 3.x, PostgreSQL, Vanilla HTML/CSS/JavaScript)  
**Security Model:** Spring Security 6 RBAC with Fine-Grained Support Permissions, Server-Side Resource Scoping & Tenant Isolation  
**Related Modules:** Module 31 (Agent Workspace & Unified Inbox), Module 32 (Queue Management & Routing), Module 33 (Ticket Assignment & Transfer), Module 35 (Agent Workload & Availability)  
**Audited & Implemented Surface:** `frontend/app/admin/support-tickets/` & `frontend/app/admin/`  

---

## A. Executive Summary & Module Mission

The mission of **SRUI-13** is to deliver the complete, production-grade frontend UI integration for internal support agents, specialists, and managers operating within the HirrApp platform. Prior to this module:
1. Support agent views relied on simulated in-memory mock data fallbacks whenever backend API calls failed or lacked credentials.
2. API client calls in `support-tickets/api.js` lacked authentication headers (`Authorization: Bearer <token>`), causing Spring Security to reject agent operations with HTTP 401/403, which were silently masked by fallback dictionaries.
3. The Admin Console navigation (`frontend/app/admin/index.html`) lacked the view mount `<div class="admin-view" id="view-support-tickets"></div>`, preventing dynamic mounting of the support ticket workspace.
4. Ticket assignment, unassignment, and handoff transfer actions lacked double-submission guards, and `loadAgentsIntoSelect` could not correctly parse array responses returned by `SupportEligibleAgentsController`.
5. An accidental duplication bug in `index.html` had bloated the file to 39,648 lines by repeating an evidence modal block 255 times.

Under SRUI-13, these deficiencies were systematically resolved:
- **Cleaned & Deduplicated DOM**: Reduced `index.html` from 39,648 lines to 1,824 lines.
- **Centralized Authentication Header Injection**: Introduced `getAuthToken()` and `getAuthHeaders(extraHeaders)` in `support-tickets/api.js` ensuring that all Module 31, 32, 33, and 35 API calls carry authoritative JWT Bearer credentials.
- **Authoritative Backend Data**: Eliminated fake/mock fallback data across all agent operational paths (`fetchAgentInbox`, `fetchAgentInboxCounts`, `fetchAgentTicketDetail`, `fetchCurrentAssignment`, `assignTicketAgent`, `unassignTicketAgent`, `transferTicketAgent`, `fetchQueues`, `fetchRoutingRules`, `manualRerouteTicket`, `fetchMyAvailability`, `updateMyAvailability`, `fetchTeamWorkload`). Real backend errors now bubble up transparently to user-facing alerts.
- **Robust UI Controls**: Added double-submit prevention to all mutation forms (`formAssign`, `btnSubmitUnassign`, `formTransfer`, `formReroute`). Fixed `loadAgentsIntoSelect` to parse `List<EligibleAgentDto>` array responses and format options with `displayName || fullName || email`.
- **Agent Workload & Status Switcher**: Wired `agent-status-select`, `agent-status-indicator`, and `agent-capacity-pill` in the header bar and synchronized them with `AgentAvailabilityController` and `AgentWorkloadController`.
- **Admin View Mount**: Integrated `<div class="admin-view" id="view-support-tickets">` in `frontend/app/admin/index.html` and wired view switching via `ensureSupportTicketsViewLoaded`.

---

## B. Architecture & Boundary Invariants

To maintain strict modular boundaries and protect upcoming sprint scopes:
1. **SRUI-14 Isolation (Internal Notes & Attachments)**: Internal notes (`/api/v1/support/tickets/{ref}/notes`), attachments (`/api/v1/support/tickets/{ref}/attachments`), and evidence retention are excluded from SRUI-13 and reserved for SRUI-14.
2. **SRUI-15 Isolation (Saved Replies & Canned Responses)**: Response templates (`/api/v1/support/canned-responses`) and automated snippets are excluded and reserved for SRUI-15.
3. **SRUI-16 Isolation (Manager Governance & Analytics)**: High-level managerial SLA audits, governance reports, and override policies are excluded and reserved for SRUI-16.
4. **Modules 41–120 Invariant**: No concepts or endpoints from Modules 41 through 120 were introduced.
5. **No Forbidden Frameworks**: HirrApp strictly enforces a pure Vanilla JavaScript (ES2022+), semantic HTML5, and CSS3 architecture. No React, Vue, Angular, or Tailwind libraries were introduced.

---

## C. Module 31: Support Agent Workspace & Unified Inbox Integration

### Endpoints Integrated
- `GET /api/v1/support/agent/inbox`
  - Controller: `AgentWorkspaceController.getAgentInbox(...)`
  - Query Parameters: `query`, `status`, `priority`, `severity`, `category`, `companyId`, `dateFrom`, `dateTo`, `sortField`, `sortDirection`, `page`, `size`
  - Security: `@PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")`
- `GET /api/v1/support/agent/inbox/counts`
  - Controller: `AgentWorkspaceController.getInboxCounts(...)`
  - Query Parameters: `companyId` (optional tenant filter)
- `GET /api/v1/support/agent/tickets/{reference}`
  - Controller: `AgentWorkspaceController.getTicketDetail(...)`
- `GET /api/v1/support/agent/tickets/{reference}/history`
  - Controller: `AgentWorkspaceController.getTicketHistory(...)`

### UI Components & Dynamic Rendering
- **Inbox Navigation Tabs**: `#agent-inbox-view-tabs` with quick views for `ALL`, `OPEN`, `IN_PROGRESS`, `WAITING`, `RESOLVED`, `CLOSED`.
- **Search & Filter Toolbar**: Status, Priority, Severity, Category, and Company filters with instantaneous server-side querying (`#btn-agent-filter`, `#btn-agent-reset`).
- **Unified Table**: `#table-agent-tickets` and `#tbody-agent-tickets` rendering ticket references, subject previews, assigned queues, assigned agents, priorities, severity levels, statuses, and last updated timestamps.
- **Server-Side Pagination Bar**: Controls for page size (`10`, `25`, `50`, `100`), Previous (`#btn-agent-prev-page`), Next (`#btn-agent-next-page`), and page indicator (`#agent-page-indicator`).
- **Ticket Detail Drawer**: `#drawer-agent-ticket-detail` dynamically inspecting case metadata, SLA timers, customer information, and chronological lifecycle history.

---

## D. Module 32: Support Queues & Routing Management Integration

### Endpoints Integrated
- `GET /api/v1/support/queues`
  - Controller: `SupportQueueController.getAllQueues(companyId, enabledOnly)`
- `GET /api/v1/support/queues/{queueId}`
  - Controller: `SupportQueueController.getQueueById(queueId)`
- `GET /api/v1/support/routing-rules`
  - Controller: `SupportRoutingController.getAllRules(companyId, enabledOnly)`
- `POST /api/v1/support/tickets/{ticketReference}/reroute`
  - Controller: `SupportRoutingController.rerouteTicket(ticketReference, request)`
  - Payload: `{ destinationQueueId: string, reason: string }`
  - Security: `@PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")`
- `GET /api/v1/support/tickets/{ticketReference}/routing-history`
  - Controller: `SupportRoutingController.getRoutingHistory(ticketReference)`

### UI Components & Interaction Flow
- **Queue Directory**: `#tbody-support-queues` displaying all active support queues (`QUEUE-GENERAL-INTAKE`, `QUEUE-TECHNICAL-ESCALATIONS`, `QUEUE-BILLING-FINANCE`, etc.), queue capacity, and assigned agent counts.
- **Manual Rerouting Modal**: `#modal-ticket-reroute`, triggered from ticket action buttons, allowing agents to transfer tickets between queues with mandatory justification.
- **Form Controls & Double-Submit Defense**: `#form-ticket-reroute` disables submit buttons (`btnSubmit.disabled = true; btnSubmit.textContent = 'Rerouting...'`) to prevent race conditions during queue mutations.

---

## E. Module 33: Ticket Assignment, Reassignment & Handoff Transfer Integration

### Endpoints Integrated
- `GET /api/v1/support/tickets/{ticketReference}/assignment`
  - Controller: `SupportAssignmentController.getCurrentAssignment(ticketReference)`
- `PUT /api/v1/support/tickets/{ticketReference}/assignment`
  - Controller: `SupportAssignmentController.assignTicket(ticketReference, request, auth)`
  - Payload: `{ agentUserId: Long, reason: String, expectedVersion: Long }`
  - Security: `@PreAuthorize("@supportSecurity.canAssignTicket(#ticketReference)")`
- `DELETE /api/v1/support/tickets/{ticketReference}/assignment`
  - Controller: `SupportAssignmentController.unassignTicket(ticketReference, request, auth)`
  - Payload: `{ reason: String, expectedVersion: Long }`
  - Security: `@PreAuthorize("hasAnyRole('SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")`
- `POST /api/v1/support/tickets/{ticketReference}/transfer`
  - Controller: `SupportAssignmentController.transferTicket(ticketReference, request, auth)`
  - Payload: `{ targetAgentId: Long, targetQueueId: String, targetTeamId: String, reason: String, handoffNotes: String, expectedVersion: Long }`
  - Security: `@PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")`
- `GET /api/v1/support/tickets/{ticketReference}/ownership-history`
  - Controller: `SupportAssignmentController.getOwnershipHistory(ticketReference)`
- `GET /api/v1/support/agents/eligible` and `GET /api/v1/support/queues/{queueId}/eligible-agents`
  - Controller: `SupportEligibleAgentsController.getAllEligibleAgents(...)`
  - Returns: `List<EligibleAgentDto>`

### UI Components & Handoff Experience
- **Assignment Modal**: `#modal-ticket-assign` with `#select-assign-agent`, `#input-assign-reason`, and separate unassignment button `#btn-submit-unassign`.
- **Handoff Transfer Modal**: `#modal-ticket-transfer` with `#select-transfer-queue`, dynamic specialist dropdown `#select-transfer-agent` (which updates eligible agents based on selected queue), `#input-transfer-reason`, and `#input-transfer-handoff` for structured team handoffs.
- **Eligible Agent Parsing**: `loadAgentsIntoSelect` parses `List<EligibleAgentDto>` directly and renders formatted names (`${displayName || fullName || email} (${role}) - ${email}`).
- **Double-Submit Protection**: Both assignment and transfer forms disable buttons during execution and restore them in `finally` blocks.

---

## F. Module 35: Agent Availability, Capacity & Workload Integration

### Endpoints Integrated
- `GET /api/v1/support/agent/me/availability`
  - Controller: `AgentAvailabilityController.getMyAvailability(...)`
- `PUT /api/v1/support/agent/me/availability`
  - Controller: `AgentAvailabilityController.updateMyAvailability(...)`
  - Payload: `{ status: String, statusReason: String }`
- `GET /api/v1/support/manager/agents/availability`
  - Controller: `AgentAvailabilityController.getTeamAvailability(...)`
- `GET /api/v1/support/agent/me/workload`
  - Controller: `AgentWorkloadController.getMyWorkload(...)`
- `GET /api/v1/support/manager/workload`
  - Controller: `AgentWorkloadController.getTeamWorkload(...)`
- `GET /api/v1/support/tickets/{ticketReference}/assignment-recommendations`
  - Controller: `AgentWorkloadController.getAssignmentRecommendations(...)`

### UI Components & Synchronized State
- **Header Status Switcher**:
  - `#agent-status-select`: Dropdown with `AVAILABLE` (Online), `BUSY`, `AWAY`, `OFFLINE`.
  - `#agent-status-indicator`: Dynamic status dot (`#10b981` for Available, `#f59e0b` for Busy, `#eab308` for Away, `#64748b` for Offline).
  - `#agent-capacity-pill`: Real-time active ticket count vs max capacity display (`Workload: {active}/{maxCapacity}`).
- **Team Workload Roster**: `#tbody-agent-workloads` showing live workload distribution across agents, remaining capacity, and utilization percentage.
- **Refresh Control**: `#btn-refresh-workloads` allowing immediate re-sync with server-side metrics.

---

## G. Admin Portal Navigation & Mount Wiring

In `frontend/app/admin/index.html`:
- Added `<link rel="stylesheet" href="/app/admin/support-tickets/style.css">` to `<head>`.
- Added `<div class="admin-view" id="view-support-tickets"></div>` inside the main `.admin-main` view container.
- Added `<a class="admin-nav-item" data-view="support-tickets" id="nav-support-tickets" data-title="Support Agent Workspace" data-route="/app/admin/support-tickets" href="javascript:void(0)">` under the SUPPORT navigation section.
- Added `'support-tickets': function() { if (typeof window.ensureSupportTicketsViewLoaded === 'function') window.ensureSupportTicketsViewLoaded(); }` in `window.switchAdminView`'s `fnMap`.

In `frontend/app/admin/script.js`:
- Exported `ensureSupportTicketsViewLoaded()` which asynchronously loads `support-tickets/index.html` into `#view-support-tickets` and imports `support-tickets/script.js`.
- Attached `window.ensureSupportTicketsViewLoaded = ensureSupportTicketsViewLoaded`.
- Registered `ensureSupportTicketsViewLoaded` inside `initAdminModule()` during startup.

---

## H. Security & Authorization Enforcement

1. **JWT Header Injection**:
   Every HTTP request originated by `support-tickets/api.js` now calls `getAuthHeaders()`, injecting `Authorization: Bearer <token>` retrieved from storage keys (`hyrr_access_token`, `hyrr_auth_token`, `auth_token`, `token`, `jwt_token`).
2. **Fail-Closed on Unauthenticated/Unauthorized Invocations**:
   Removed silent fallbacks to static catalogs on agent paths. If an unauthenticated principal or unauthorized company agent attempts to access queues, inboxes, or reassign tickets, the HTTP 401/403 status is caught and presented as a clear notification.
3. **Optimistic Locking & Versioning**:
   Assignment, unassignment, and transfer mutations accept `expectedVersion`, protecting against concurrent agent collision and race conditions.

---

## I. Test Verification & Results Summary

### 1. Frontend Governance Test Suite (`frontend/tests/srui13-agent-workspace-queue-assignment-governance.test.mjs`)
Executed using Node.js built-in test runner:
- **Suite 1: Support Agent Workspace & Unified Inbox Integration (Module 31)** — PASSED (3.1ms)
- **Suite 2: Support Queues & Routing Management (Module 32)** — PASSED (1.7ms)
- **Suite 3: Ticket Assignment, Reassignment & Handoff Transfer (Module 33)** — PASSED (2.5ms)
- **Suite 4: Agent Availability & Workload Indicators (Module 35)** — PASSED (1.6ms)
- **Suite 5: Admin Portal Navigation, Layout & Integration Wiring** — PASSED (0.8ms)
- **All SRUI Modules (SRUI-06 to SRUI-13)**: 38 out of 38 tests PASSED with 0 failures (257.9ms).

### 2. Backend Controller Unit Tests
Targeted backend test suite executed:
- `AgentWorkspaceControllerTest`
- `SupportAssignmentControllerTest`
- `SupportQueueControllerTest`
- `AgentAvailabilityControllerTest`
- `AgentWorkloadControllerTest`

---

## J. Residual Risks & Next Steps

1. **Residual Risks**:
   - In environments where Redis or distributed caching is disabled, concurrent ticket assignment requires reliance on database row-level locking via JPA version fields (`@Version`).
   - If an agent's JWT expires mid-session, API requests will return HTTP 401, triggering error notifications. Automatic token refresh flow should be verified in downstream integration sprints.
2. **Handoff to SRUI-14**:
   - SRUI-14 will implement internal notes (`/api/v1/support/tickets/{ref}/notes`), private case discussions, and secure attachment management for internal agents while preserving the customer privacy boundary.

