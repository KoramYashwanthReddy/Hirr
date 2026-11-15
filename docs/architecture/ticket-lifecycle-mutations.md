# Architecture Specification: Ticket Reopening, Cancellation, Follow-Up & Resolution Confirmation (Module 29)

## 1. Executive Summary

Module 29 of the HirrApp Enterprise Support System roadmap — **Ticket Reopening, Cancellation, Follow-Up & Resolution Confirmation** (Phase 6: Customer Support Experience, Module 4 of 5) — implements customer lifecycle mutations that allow candidates and authorized company members to manage their tickets post-creation.

All operations enforce strict ownership checks, tenant isolation, optimistic concurrency locking, and delegation to the authoritative Module 24 lifecycle state machine. Historical resolutions and activity events are preserved via Module 25 append-only audit ledgers.

---

## 2. Supported Lifecycle Operations & Transition Policy

### 2.1 Transition Matrix

| Action | Current Status | Target Status | Allowed Roles | Preconditions & Validation | History Event |
|---|---|---|---|---|---|
| **Reopen** | `RESOLVED` | `IN_PROGRESS` | Customer, Support Agent, Admin | Mandatory reason (min 5 chars), valid optimistic lock version, active resolution preserved | `TICKET_REOPENED` |
| **Cancel** | `OPEN`, `WAITING_FOR_CUSTOMER`, `WAITING_FOR_SUPPORT` | `CANCELLED` | Customer, Support Agent, Admin | Mandatory reason (min 5 chars), ticket not in terminal/resolved state, physical deletion forbidden | `TICKET_CANCELLED` |
| **Follow-Up** | `OPEN`, `IN_PROGRESS`, `WAITING_FOR_CUSTOMER`, `WAITING_FOR_SUPPORT` | Auto-transitions to `IN_PROGRESS` if in `WAITING_FOR_CUSTOMER` | Customer, Support Agent, Admin | Non-empty message (min 5 chars), ticket not in terminal state; no duplicate ticket or message fabricated | `FOLLOW_UP_SUBMITTED` |
| **Confirm (Yes)** | `RESOLVED` | `CLOSED` | Customer, Admin | Outcome = `CONFIRMED_RESOLVED`, active resolution verified, transitions to terminal closed | `RESOLUTION_CONFIRMED` |
| **Confirm (No)** | `RESOLVED` | `IN_PROGRESS` | Customer, Admin | Outcome = `NOT_RESOLVED`, mandatory explanation (min 5 chars), transitions back to work | `RESOLUTION_REJECTED` |

---

## 3. Operational Guarantees

1. **State Machine Integrity:**
   - Client applications never update ticket status directly.
   - Reopening and cancellation invoke `TicketLifecycleService` / `SupportTicketService` state transitions.
2. **Resolution Preservation:**
   - Reopening or rejecting a resolution preserves the original resolution record in the append-only `support_ticket_resolutions` table.
3. **Optimistic Locking & Concurrency Control:**
   - Requests support `expectedVersion` checking against `ticket.getVersion()` to prevent race conditions and mid-air collisions.
4. **Idempotency Protection:**
   - In-memory/database idempotency caches guard against double-clicks and repeated network submissions using `idempotencyKey`.
5. **Anti-IDOR & Tenant Isolation:**
   - Requester ID derived from trusted context (`Authentication`).
   - Cross-tenant and cross-customer operations are blocked with `AccessDeniedException`.

---

## 4. API Endpoints

- `GET /api/v1/support/tickets/{reference}/lifecycle-options`
- `POST /api/v1/support/tickets/{reference}/reopen`
- `POST /api/v1/support/tickets/{reference}/cancel`
- `POST /api/v1/support/tickets/{reference}/follow-ups`
- `GET /api/v1/support/tickets/{reference}/follow-ups`
- `POST /api/v1/support/tickets/{reference}/resolution-confirmations`
- `GET /api/v1/support/tickets/{reference}/resolution-confirmations`

