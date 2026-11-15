# Support Queue Management, Routing & Assignment Service (Module 32)
## Enterprise Architectural Specification & Operating Model

---

### 1. Architectural Mission & Domain Boundaries

Module 32 delivers the authoritative **Support Queue Management, Routing & Assignment Service** for the HirrApp Enterprise Support System (Phase 7, Module 2 of 5).

The primary responsibilities of Module 32 are:
1. **Support Queues Directory & Lifecycle:** Defining multi-tenant support queues (`GLOBAL` platform-wide or isolated `COMPANY` tenant queues), membership associations, allowed roles, and active capacity telemetry.
2. **Deterministic Routing Rules Engine:** Evaluating newly created and updated tickets across configurable condition criteria (`category`, `subcategory`, `priority`, `severity`, `customerImpact`, `companyId`, `channel`) using strict ascending priority rank and deterministic tie-breaking.
3. **Execution & Fallback Safety:** Ensuring every ticket deterministically lands in an authorized, enabled queue, with graceful fallback to `QUEUE-GENERAL-INTAKE` if no explicit rule matches.
4. **Authorized Manual Re-routing:** Permitting support specialists and admins to transfer tickets across queues with mandated reason recording and tenant-boundary isolation checks.
5. **Authoritative Routing Auditability:** Logging immutable routing audit records in `support_ticket_routing_history` and mirroring events in `support_ticket_history` (`QUEUE_ROUTED`).

> [!IMPORTANT]
> **Strict Roadmap Non-Contamination:** Module 32 owns **Queue Placement & Routing Rules**. It intentionally does **NOT** own individual agent ownership/transfer (Module 33: *Agent Ownership & Ticket Transfer*), internal staff notes (Module 34), or agent productivity tracking (Module 35).

---

### 2. Standard Queues & Priority Routing Matrix

The catalog `support-queue-routing-catalog.json` defines standard queues and deterministic rules:

#### Standard Queues:
| Queue ID | Name | Scope Type | Company ID | Supported Categories | Default |
|---|---|---|---|---|---|
| `QUEUE-GENERAL-INTAKE` | General Intake & Triage | `GLOBAL` | `null` | `ALL` | **Yes** |
| `QUEUE-TECHNICAL-ESCALATIONS` | Technical Escalations & Defect Triage | `GLOBAL` | `null` | `BUG_DEFECT, SYSTEM_OUTAGE, API_INTEGRATION` | No |
| `QUEUE-BILLING-FINANCE` | Billing, Payments & Invoices | `GLOBAL` | `null` | `BILLING, PAYMENTS, SUBSCRIPTIONS` | No |
| `QUEUE-ACCOUNT-VERIFICATION` | Identity & Account Verification | `GLOBAL` | `null` | `VERIFICATION, AUTHENTICATION, SECURITY` | No |
| `QUEUE-ENTERPRISE-ACME` | Acme Corp Dedicated Support | `COMPANY` | `COMP-ACME-CORP` | `ALL` | No |
| `QUEUE-VIP-HIGH-IMPACT` | High Severity & Critical Incident Queue | `GLOBAL` | `null` | `ALL` | No |

#### Deterministic Precedence Rules:
1. **Rule 10 (`RULE-CRITICAL-SEV1`):** `severity == 'SEV_1'` $\rightarrow$ `QUEUE-VIP-HIGH-IMPACT` (Stop processing: true)
2. **Rule 20 (`RULE-ENTERPRISE-ACME`):** `companyId == 'COMP-ACME-CORP'` $\rightarrow$ `QUEUE-ENTERPRISE-ACME` (Stop processing: true)
3. **Rule 30 (`RULE-BILLING-CATEGORY`):** `category IN [BILLING, PAYMENTS, SUBSCRIPTIONS]` $\rightarrow$ `QUEUE-BILLING-FINANCE` (Stop processing: true)
4. **Rule 40 (`RULE-VERIFICATION-CATEGORY`):** `category IN [VERIFICATION, AUTHENTICATION, SECURITY]` $\rightarrow$ `QUEUE-ACCOUNT-VERIFICATION` (Stop processing: true)
5. **Rule 50 (`RULE-TECH-DEFECTS`):** `category IN [BUG_DEFECT, SYSTEM_OUTAGE, API_INTEGRATION]` $\rightarrow$ `QUEUE-TECHNICAL-ESCALATIONS` (Stop processing: true)
6. **Rule 60 (`RULE-HIGH-PRIORITY-GENERAL`):** `priority IN [CRITICAL, URGENT]` $\rightarrow$ `QUEUE-TECHNICAL-ESCALATIONS` (Stop processing: true)
7. **Rule 999 (`RULE-DEFAULT-FALLBACK`):** Match all $\rightarrow$ `QUEUE-GENERAL-INTAKE` (Default fallback)

---

### 3. REST API Contract & Security Controls

All endpoints are secured via Spring Security and JWT:

- `GET /api/v1/support/queues`: Lists accessible support queues (scoped by user's company or global).
- `GET /api/v1/support/queues/{queueId}`: Retrieves full queue definition and telemetry.
- `POST /api/v1/support/queues`: Admin creates a new support queue (`ROLE_ADMIN`, `ROLE_SUPER_ADMIN`, `ROLE_SUPPORT_ADMIN`).
- `PUT /api/v1/support/queues/{queueId}`: Admin updates queue metadata or enabled status.
- `DELETE /api/v1/support/queues/{queueId}`: Soft-disables queue (blocks disabling the default fallback queue).
- `GET /api/v1/support/queues/{queueId}/members`: Retrieves active agents and specialists assigned to the queue.
- `POST /api/v1/support/queues/{queueId}/members`: Adds an agent/specialist to the queue.
- `DELETE /api/v1/support/queues/{queueId}/members/{userId}`: Removes user from queue.
- `GET /api/v1/support/routing-rules`: Retrieves ordered routing rules.
- `POST /api/v1/support/tickets/{ticketReference}/reroute`: Authorized manual queue reroute with audit logging.
- `GET /api/v1/support/tickets/{ticketReference}/routing-history`: Retrieves full routing timeline for a ticket.

---

### 4. Database Schema & Migration

Migration `V245_1__support_queue_management_routing_and_assignment.sql`:
- `support_queues`: Stores queue definitions with unique constraints on `queue_id`.
- `support_queue_memberships`: Tracks agent memberships with unique `(queue_id, user_id)` constraint.
- `support_routing_rules`: Stores rule configurations and JSON serialized conditions with `idx_srr_eval_order`.
- `support_ticket_routing_history`: Immutable ledger of every automatic and manual routing decision.
- Column `assigned_queue_id` added to `support_tickets` table with index `idx_st_queue_updated`.

