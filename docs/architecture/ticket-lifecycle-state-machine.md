# HirrApp Enterprise Support System — Module 24 Architecture

## Domain: Ticket Lifecycle State Machine & Validated Status Transitions
**Module Reference:** Module 24 of 120 (Phase 5, Module 4 of 5)  
**Status:** Frozen Roadmap Implementation  
**Technology Stack:** Java 21, Spring Boot 3.x, Spring Security, Spring Data JPA, PostgreSQL, Vanilla ES Modules

---

### 1. Executive Architectural Overview

Module 24 establishes a deterministic, centralized finite state machine (FSM) governing support ticket lifecycle transitions across HirrApp. Prior to Module 24, support tickets held a rudimentary status attribute subject to arbitrary mutation. Module 24 introduces strict server-enforced transition gating, multi-role authorization, optimistic concurrency control, and domain invariant validation.

### 2. Canonical Status Model

The lifecycle defines exactly six canonical operational statuses:

| Status Code | Display Name | Terminal State | Display Color | Rank | Operational Description |
|---|---|---|---|---|---|
| `OPEN` | Open | No | `#3B82F6` (Blue) | 1 | Ticket received; awaiting triage, categorization, or assignment. |
| `IN_PROGRESS` | In Progress | No | `#F59E0B` (Amber) | 2 | Actively being investigated, reproduced, or worked on by an authorized agent. |
| `WAITING_FOR_CUSTOMER` | Waiting for Customer | No | `#8B5CF6` (Purple) | 3 | Work blocked pending additional reproduction context, logs, or verification from requester. Requires mandatory `waitingReason`. |
| `WAITING_FOR_SUPPORT` | Waiting for Support | No | `#EC4899` (Pink) | 4 | Investigation paused on internal engineering fix, infrastructure change, or vendor escalation. Requires mandatory `waitingReason`. |
| `RESOLVED` | Resolved | No | `#10B981` (Green) | 5 | Solution or workaround deployed; verified by support. Requires mandatory authoritative `resolutionSummary`. |
| `CLOSED` | Closed | Yes | `#6B7280` (Gray) | 6 | Final immutable terminal state; archived following customer confirmation or inactivity window. |

### 3. Transition Matrix (14 Server-Enforced Transitions)

```mermaid
stateDiagram-v2
    [*] --> OPEN: Ingestion (v0)
    
    OPEN --> IN_PROGRESS: Agent Triage
    OPEN --> WAITING_FOR_CUSTOMER: Request Context (Reason Req)
    OPEN --> WAITING_FOR_SUPPORT: Internal Hold (Reason Req)
    OPEN --> RESOLVED: Triage Fix (Resolution Req)
    
    IN_PROGRESS --> OPEN: Requeue
    IN_PROGRESS --> WAITING_FOR_CUSTOMER: Request Clarification (Reason Req)
    IN_PROGRESS --> WAITING_FOR_SUPPORT: Internal Hold (Reason Req)
    IN_PROGRESS --> RESOLVED: Conclude Solution (Resolution Req)
    
    WAITING_FOR_CUSTOMER --> IN_PROGRESS: Customer / Agent Response
    WAITING_FOR_CUSTOMER --> RESOLVED: Direct Resolution
    
    WAITING_FOR_SUPPORT --> IN_PROGRESS: Dependency Cleared
    WAITING_FOR_SUPPORT --> RESOLVED: Upstream Remediation
    
    RESOLVED --> CLOSED: Requester / Agent Confirmation
    RESOLVED --> IN_PROGRESS: Reopen (Reason Req)
    
    CLOSED --> [*]: Terminal State
```

### 4. Security Invariants & Guardrails

1. **Server-Enforced State Machine Invariant**: No endpoint or internal service may alter `support_tickets.status` directly via generic update paths. All mutations route through `TicketLifecycleService.transitionTicket` / `SupportTicketService.transitionTicketStatus`.
2. **Optimistic Concurrency Control Invariant**: Transition requests specify `expectedCurrentStatus` and/or `expectedVersion`. Concurrent collisions or race conditions trigger an immediate HTTP 409 Conflict (`ErrorCode.CONCURRENCY_CONFLICT`).
3. **Role & Identity-Aware Transition Gating**: Customers are restricted to requester-authorized transitions (`WAITING_FOR_CUSTOMER` -> `IN_PROGRESS`, `RESOLVED` -> `CLOSED`, `RESOLVED` -> `IN_PROGRESS`). Only verified support agents and administrators can triage, hold, or resolve tickets.
4. **State-Specific Precondition Enforcement**: Transitions into `WAITING_*` states require a non-empty `waitingReason`. Transitions into `RESOLVED` require a non-empty `resolutionSummary`.
5. **Terminal Closed State Protection**: `CLOSED` status is immutable under standard operational workflows. Exceptional reopening requires `ADMIN` / `SUPER_ADMIN` authority with explicit documented justification.

### 5. Database Schema & Migration Governance

Database Migration `V240_1__ticket_lifecycle_state_machine_and_status_transitions.sql`:
- Table `support_ticket_status_definitions`: Canonical status definitions, ranks, colors, and terminal flags.
- Table `support_ticket_allowed_transitions`: Allowed transition definitions, role restrictions, and precondition flags.
- Alterations on `support_tickets`:
  - `resolution_summary TEXT`
  - `waiting_reason TEXT`
  - `resolved_at TIMESTAMP WITHOUT TIME ZONE`
  - `closed_at TIMESTAMP WITHOUT TIME ZONE`
  - Leverages existing `version BIGINT NOT NULL DEFAULT 0` for optimistic locking.

