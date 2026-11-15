# Support Agent Ownership, Ticket Transfer & Collaborative Case Handling (Module 33)
## Enterprise Architectural Specification & Operating Model

---

### 1. Architectural Mission & Domain Boundaries

Module 33 delivers the authoritative **Support Agent Ownership, Ticket Transfer & Collaborative Case Handling Service** for the HirrApp Enterprise Support System (Phase 7, Module 3 of 5).

The primary responsibilities of Module 33 are:
1. **Authoritative Individual Ownership:** Establishing a single, unambiguous agent assignee (`assigned_agent_id`, `assigned_agent_name`, `assigned_agent_email`, `assigned_at`) on support tickets, distinct from the organizational queue assignment governed by Module 32.
2. **Controlled Reassignment & Unassignment:** Providing atomic, validated workflows to assign unassigned tickets, reassign tickets to peer specialists, or explicitly unassign tickets back to queue intake when justified.
3. **Collaborative Ticket Transfers (Same-Queue & Cross-Queue):** Enabling seamless handoffs between specialists within the same queue or cross-queue transfers to specialized functional queues (e.g., Technical Escalations, Billing, VIP) with required operational rationale and handoff notes.
4. **Queue Membership & Tenant Isolation Enforcement:** Guaranteeing that assignees belong to the ticket's active queue and operate within authorized company boundaries (strictly isolating multi-tenant enterprise data).
5. **Auditable Ownership Ledger & Non-Destructive Invariants:** Logging immutable, append-only history records (`support_ticket_ownership_history`) and mirroring lifecycle timeline entries (`AGENT_ASSIGNED`, `AGENT_UNASSIGNED`, `TICKET_TRANSFERRED`) without altering the ticket's lifecycle state or destroying case history.

> [!IMPORTANT]
> **Strict Roadmap Non-Contamination:**
> Module 33 owns **Individual Agent Ownership, Reassignment, Unassignment, and Collaborative Ticket Transfers**.
> It intentionally does **NOT** own internal team discussions / threaded private notes (Module 34: *Internal Notes, Private Discussions & Controlled Case Collaboration*), nor agent capacity / real-time availability / shift productivity tracking (Module 35: *Agent Workload, Availability, Skills & Productivity Management*).

---

### 2. Core Architectural Invariants

| Invariant | Principle | Enforcement Mechanism |
|---|---|---|
| **Authoritative Individual Ownership** | At most one active agent assignee per ticket at any instant. Assignee is separate from organizational queue. | Single `assigned_agent_id` column on `support_tickets`, indexed via `idx_st_assigned_agent`. |
| **Queue-Bounded Agent Eligibility** | An agent can only be assigned to a ticket if they are an active member of the ticket's current queue, or of the target queue during an authorized cross-queue transfer. | Validated in `SupportAssignmentServiceImpl` against queue membership registry and active agent directory. |
| **Tenant-Bounded Scope Isolation** | An agent can only take ownership of tickets belonging to their organizational company scope or platform-wide `GLOBAL` scope. Cross-tenant claims are rejected with HTTP 403. | Checked against `ticket.companyId` and `agent.companyScope`. |
| **Audit-Preserving Ownership History** | Every assignment, reassignment, unassignment, and transfer generates an immutable, append-only history record capturing previous/new agent, previous/new queue, actor, reason, handoff notes, and timestamp. | Persisted in `support_ticket_ownership_history` and mirrored to `support_ticket_history`. |
| **Optimistic Concurrency & Lifecycle Preservation** | Concurrent reassignments reject stale requests via optimistic version checks. Ownership operations do not mutate ticket lifecycle status or public reference code. | `expectedVersion` checking against `ticket.version`, preserving status. |

---

### 3. Supported Operational Actions

The catalog `support-agent-ownership-transfer-catalog.json` defines five authoritative operational workflows:

1. **`ASSIGN` (Initial Assignment):**
   - **Preconditions:** Ticket has no active assignee (`assignedAgentId == null`). Target agent must be an active member of ticket's current queue and share matching company scope.
   - **Effects:** Sets `assigned_agent_id`, `assigned_agent_name`, `assigned_agent_email`, `assigned_at = NOW()`. Increments ticket version. Records `ASSIGN` history.
2. **`REASSIGN` (Peer Reassignment):**
   - **Preconditions:** Ticket already has an active assignee. Target agent must be an active member of ticket's current queue.
   - **Effects:** Replaces assignee details, refreshes `assigned_at = NOW()`. Records `REASSIGN` history with operational reason.
3. **`UNASSIGN` (Return to Queue Pool):**
   - **Preconditions:** Ticket has an active assignee. Operator has manager/admin or assigned agent privileges. Explicit operational reason required.
   - **Effects:** Clears `assigned_agent_id`, `assigned_agent_name`, `assigned_agent_email`, `assigned_at = null`. Ticket remains in its current queue as unassigned. Records `UNASSIGN` history.
4. **`TRANSFER_SAME_QUEUE` (Collaborative Specialist Handoff):**
   - **Preconditions:** Destination queue omitted or matches current queue. Target specialist is an active member of current queue. Required transfer reason.
   - **Effects:** Updates assignee, records handoff notes and operational reason in `support_ticket_ownership_history`.
5. **`TRANSFER_CROSS_QUEUE` (Functional Queue Escalation/Transfer):**
   - **Preconditions:** Destination queue differs from current queue. Target queue must be enabled and match company scope. Target specialist must be an active member of destination queue. Required transfer reason.
   - **Effects:** Coordinates with `SupportQueueService` to decrement source queue ticket counter and increment target queue ticket counter. Updates `assigned_queue_id` and assignee on ticket. Records `TRANSFER_CROSS_QUEUE` history with source/destination queues and handoff notes.

---

### 4. REST API Contract & Security Controls

All assignment and transfer endpoints require authenticated session tokens with appropriate roles (`ROLE_SUPPORT_AGENT`, `ROLE_SUPPORT_SPECIALIST`, `ROLE_SUPPORT_MANAGER`, `ROLE_SUPPORT_ADMIN`, `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`):

- **`GET /api/v1/support/tickets/{ticketReference}/assignment`**:
  Retrieves current individual ownership state and queue placement.
- **`PUT /api/v1/support/tickets/{ticketReference}/assignment`**:
  Assigns or reassigns ticket to target agent (`agentUserId`, `reason`, `expectedVersion`).
- **`DELETE /api/v1/support/tickets/{ticketReference}/assignment`**:
  Unassigns ticket back to unassigned queue pool (`reason`, `expectedVersion`).
- **`POST /api/v1/support/tickets/{ticketReference}/transfer`**:
  Executes collaborative ticket transfer (`targetAgentId`, `targetQueueId`, `reason`, `handoffNotes`, `expectedVersion`).
- **`GET /api/v1/support/tickets/{ticketReference}/ownership-history`**:
  Retrieves immutable, ordered chronological ledger of all ownership transfers and reassignments.
- **`GET /api/v1/support/agents/eligible`**:
  Lists eligible support specialists filtered by optional `queueId` and `companyScope`.
- **`GET /api/v1/support/queues/{queueId}/eligible-agents`**:
  Lists eligible specialists specifically authorized for the given queue.

---

### 5. Database Schema & Migration

Migration `V246_1__support_agent_ownership_ticket_transfer_and_collaboration.sql`:

```sql
-- Extended support_tickets table
ALTER TABLE support_tickets
    ADD COLUMN IF NOT EXISTS assigned_agent_id BIGINT,
    ADD COLUMN IF NOT EXISTS assigned_agent_name VARCHAR(150),
    ADD COLUMN IF NOT EXISTS assigned_agent_email VARCHAR(255),
    ADD COLUMN IF NOT EXISTS assigned_at TIMESTAMP WITH TIME ZONE;

CREATE INDEX IF NOT EXISTS idx_st_assigned_agent ON support_tickets (assigned_agent_id);
CREATE INDEX IF NOT EXISTS idx_st_agent_status ON support_tickets (assigned_agent_id, status);

-- Audit Ledger: support_ticket_ownership_history
CREATE TABLE IF NOT EXISTS support_ticket_ownership_history (
    id BIGSERIAL PRIMARY KEY,
    ticket_reference VARCHAR(50) NOT NULL,
    previous_agent_id BIGINT,
    previous_agent_name VARCHAR(150),
    new_agent_id BIGINT,
    new_agent_name VARCHAR(150),
    previous_queue_id VARCHAR(100),
    new_queue_id VARCHAR(100),
    operation VARCHAR(50) NOT NULL,
    actor_user_id BIGINT,
    actor_name VARCHAR(150),
    actor_role VARCHAR(100),
    reason TEXT,
    handoff_notes TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_stoh_ticket_ref ON support_ticket_ownership_history (ticket_reference);
CREATE INDEX IF NOT EXISTS idx_stoh_new_agent ON support_ticket_ownership_history (new_agent_id);
CREATE INDEX IF NOT EXISTS idx_stoh_actor ON support_ticket_ownership_history (actor_user_id);
CREATE INDEX IF NOT EXISTS idx_stoh_operation ON support_ticket_ownership_history (operation);
```

---

### 6. User Interface & Operator Experience

1. **Unified Inbox Integration:**
   - Adds an **Assignee** column to the unified ticket inbox displaying assigned agent name or styled "Unassigned" pill.
   - Shows assignee email in secondary metadata.
2. **Ticket Inspection Drawer:**
   - Displays prominent Assigned Agent metadata badge.
   - Action buttons: **Assign / Reassign Agent** and **Transfer Ticket**.
3. **Assign / Reassign Modal:**
   - Pre-loads eligible agents authorized for the ticket's active queue.
   - Allows changing assignment or one-click **Unassign Agent** back to queue triage.
   - Provides optional operational rationale field.
4. **Collaborative Transfer Modal:**
   - Provides optional Destination Queue dropdown for cross-queue escalation.
   - Dynamically reloads eligible specialists when target queue changes.
   - Requires explicit transfer reason and captures detailed handoff notes.

