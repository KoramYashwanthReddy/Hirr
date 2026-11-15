# Module 35: Agent Workload, Availability, Skills & Productivity Management

## Architectural Overview

Module 35 delivers the enterprise workload balancing, dynamic capacity tracking, agent presence/availability management, and competency-aware recommendation engine for the HirrApp Unified Support System. Positioned as Module 5 of 5 in Phase 7 (*Agent Workspace & Queue Management*), Module 35 establishes real-time operational equilibrium without compromising ticket ownership sovereignty or multi-tenant isolation.

```
+--------------------------------------------------------------------------------------------------+
|                                    MODULE 35 ARCHITECTURE                                        |
+--------------------------------------------------------------------------------------------------+
|                                                                                                  |
|   +--------------------------+     +--------------------------+     +------------------------+   |
|   | Agent Availability       |     | Skills & Competency      |     | Dynamic Workload       |   |
|   | Management               |     | Catalog & Verification   |     | Calculation Engine     |   |
|   | (AVAILABLE/BUSY/AWAY/    |     | (Audited proficiencies,  |     | (Derived from active   |   |
|   |  OFFLINE presence state) |     |  supervisor sign-off)    |     |  ticket lifecycle)     |   |
|   +-------------+------------+     +------------+-------------+     +-----------+------------+   |
|                 |                               |                               |                |
|                 +-------------------------------+-------------------------------+                |
|                                                 |                                                |
|                                                 v                                                |
|                         +-----------------------------------------------+                        |
|                         | Deterministic Capacity-Aware Recommendation   |                        |
|                         | (Scoring: Availability, Remaining Slots,      |                        |
|                         |  Verified Skills, Queue Membership, Tenant)   |                        |
|                         +-----------------------+-----------------------+                        |
|                                                 |                                                |
|                   +-----------------------------+-------------------------------+                |
|                   | Non-Mutating Recommendation Output                          |                |
|                   v                                                             v                |
|   +------------------------------------+              +------------------------------------+     |
|   | Module 33: Authoritative Assignment|              | Supervisor Workload Roster &       |     |
|   | (Assign / Transfer Execution)      |              | Capacity Optimization Dashboard    |     |
|   +------------------------------------+              +------------------------------------+     |
|                                                                                                  |
+--------------------------------------------------------------------------------------------------+
```

---

## Core Security & Operational Invariants

1. **Canonical Workload Derivation**:
   Active workload metrics are computed dynamically from `support_tickets.assigned_agent_id` matching active lifecycle statuses (`OPEN`, `IN_PROGRESS`, `PENDING_CUSTOMER`, `WAITING_EXTERNAL`), strictly excluding terminal statuses (`RESOLVED`, `CLOSED`, `CANCELLED`). No drifting counter columns are maintained.

2. **Server-Enforced Availability & Self-Management**:
   Support personnel can modify their own presence state (`AVAILABLE`, `BUSY`, `AWAY`, `OFFLINE`). Cross-agent overrides and capacity adjustments are restricted to supervisors and administrators (`ROLE_SUPPORT_MANAGER`, `ROLE_SUPPORT_ADMIN`, `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`).

3. **Audited Skill Verification**:
   Agent self-enrollments register skills with `PROPOSED` verification status. Only supervisors can promote proficiencies to `VERIFIED` with audited timestamp and manager identity. Unverified skills are never treated as qualified qualifications in high-severity ticket matching.

4. **Capacity-Aware Recommendation & Non-Mutation**:
   The recommendation engine computes a deterministic suitability score (0–100) based on availability (+40), remaining capacity bonus (+25 max), and verified skill alignment (+35 max). Recommendations are read-only and never mutate ticket ownership directly; dispatch is delegated to Module 33's authoritative assignment workflow.

5. **Tenant Scope Isolation**:
   Workload calculations and recommendation candidate filtering strictly respect tenant scopes (`GLOBAL` vs dedicated tenant IDs such as `COMP-ACME-CORP`), preventing cross-tenant ticket leakage or unauthorized agent exposure.

---

## Database Schema Parity (`V248_1`)

- `support_agent_availability`: Stores presence state, status reason, max capacity, version, and actor metadata.
- `support_skills`: Catalog of enterprise competencies and domains (billing, security, APIs, databases, VIP handling, triage).
- `support_agent_skills`: Agent skill associations with proficiency level (`NOVICE`, `INTERMEDIATE`, `EXPERT`) and verification status (`PROPOSED`, `VERIFIED`, `REJECTED`).
- `support_availability_history`: Immutable audit trail of agent presence transitions and capacity changes.

---

## REST Endpoints Summary

| Method | Endpoint | Authorization | Description |
|---|---|---|---|
| `GET` | `/api/v1/support/agent/me/availability` | Support Roles | Retrieve current agent's availability & live capacity |
| `PUT` | `/api/v1/support/agent/me/availability` | Support Roles | Update personal presence state (AVAILABLE, BUSY, AWAY, OFFLINE) |
| `GET` | `/api/v1/support/manager/agents/availability` | Manager / Admin | Retrieve team availability roster across tenant scopes |
| `PUT` | `/api/v1/support/manager/agents/{agentId}/availability` | Manager / Admin | Supervisor presence override for an agent |
| `PUT` | `/api/v1/support/manager/agents/{agentId}/capacity` | Manager / Admin | Supervisor adjustment of agent max ticket capacity |
| `GET` | `/api/v1/support/skills` | Support Roles | List active skills catalog |
| `GET` | `/api/v1/support/agent/me/skills` | Support Roles | Retrieve personal enrolled skills |
| `POST` | `/api/v1/support/agent/me/skills` | Support Roles | Self-enroll in skill (proposes proficiency) |
| `GET` | `/api/v1/support/manager/agents/{agentId}/skills` | Manager / Admin | Retrieve agent skill profile |
| `PUT` | `/api/v1/support/manager/agents/{agentId}/skills/{code}/verify` | Manager / Admin | Verify or reject proposed agent skill |
| `DELETE` | `/api/v1/support/manager/agents/{agentId}/skills/{code}` | Manager / Admin | Remove skill from agent profile |
| `GET` | `/api/v1/support/agent/me/workload` | Support Roles | Personal real-time workload stats & breakdowns |
| `GET` | `/api/v1/support/manager/workload` | Manager / Admin | Team-wide capacity, utilization & workload distribution |
| `GET` | `/api/v1/support/tickets/{ticketReference}/assignment-recommendations` | Support Roles | Deterministic explainable candidate ranking & top recommendation |

