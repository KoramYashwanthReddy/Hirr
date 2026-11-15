# HirrApp Enterprise Support Business Rules & Decision Register

## 1. Business Rules Catalog

### Rule SUP-BR-0001: Automatic Ticket Closure & Reopen Windows
- **Rule Scope:** Ticket Lifecycle & Inactivity Management
- **Rule Statement:**
  1. When a ticket enters `WAITING_ON_CUSTOMER`, a reminder is dispatched at 48 hours.
  2. If no response is received by 72 hours, ticket transitions automatically to `RESOLVED`.
  3. If no further reply within 120 hours of `RESOLVED`, the ticket transitions permanently to `CLOSED`.
  4. A customer may reopen a ticket within 14 calendar days of closure; subsequent messages after 14 days generate a new follow-up ticket linked to the predecessor.

### Rule SUP-BR-0002: Refund & Billing Dispute Dual-Control Governance
- **Rule Scope:** Billing Adjustments & Customer Financial Operations
- **Rule Statement:**
  1. A Tier 1 agent may never execute direct monetary adjustments or invoice credits.
  2. A Billing Specialist may approve credit adjustments up to $250 without secondary approval.
  3. Adjustments between $251 and $1,000 require dual-control sign-off from a Support Lead.
  4. Adjustments exceeding $1,000 require explicit authorization from Platform Super Admin or Finance Director.
  5. Every adjustment records the financial transaction ID, justification memo, and approving authority.

---

## 2. Architectural Decisions & Conflict Register

| Code | Type | Title | Status | Decision & Resolution | Architectural Trade-Offs & Rationale |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`DEC-SUP-001`** | ADR | In-Process Modular Monolith Initial Strategy | `APPROVED` | Implement initial support modules within the existing Spring Boot monolithic runtime using strict package boundaries prior to microservice extraction. | Avoids premature distributed complexity, network hops, and distributed transaction overhead while Phase 1-5 domain models stabilize. |
| **`DEC-SUP-002`** | ADR | Eventual Consistency via Transactional Outbox | `APPROVED` | All domain events (ticket created, SLA breach, queue assignment) persist into a transactional outbox table in PostgreSQL before dispatch to Redis/Kafka. | Guarantees zero message loss during database crashes at the cost of slight asynchronous event latency (~100-200ms). |
| **`CONF-SUP-001`** | Conflict | Multi-Tenant Data vs Cross-Tenant Global Agent Views | `RESOLVED` | Company users and admins are strictly scoped to `company_id`. Support agents have global queue visibility through an internal role filter with auditable tenant impersonation tokens. | Balances operational support efficiency across thousands of customer tenants with absolute tenant data isolation and compliance. |
| **`ADR-SUP-002`** | ADR | Vanilla JS Admin UI Integration Strategy | `APPROVED` | Implement support admin dashboards directly within the existing `frontend/app/admin/` structure using modular ES6 scripts and vanilla DOM manipulation. | Maintains 100% compatibility with existing HirrApp navigation, authentication tokens, and buildless frontend asset pipeline. |

