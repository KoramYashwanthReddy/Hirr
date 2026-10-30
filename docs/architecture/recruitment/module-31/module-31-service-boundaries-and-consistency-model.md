# Module 31: Service Boundaries & Consistency Model

## 1. Domain Boundary Architecture
HirrApp's recruitment domain spans multiple bounded contexts. While these modules reside in a modular monolith sharing a PostgreSQL cluster, their consistency semantics mirror a distributed microservices architecture due to asynchronous event boundaries and external SaaS dependencies.

```
+---------------------------------------------------------------------------------------------------+
|                                       HirrApp Domain Core                                         |
|                                                                                                   |
|  +--------------------+     Acceptance Event      +---------------------+                         |
|  |     Module 26      | ------------------------> |      Module 27      |                         |
|  |   Job Offer &      |                           | Pre-Hire & Final    |                         |
|  |   Acceptance       | <.......................  | Confirmation        |                         |
|  +--------------------+     Reconciliation        +---------------------+                         |
|            |                                                 |                                    |
|            |                                                 | Hired Event                        |
|            v                                                 v                                    |
|  +--------------------+                          +---------------------+                          |
|  |     Module 29      |                          |      Module 14      |                          |
|  | Transactional      |                          | Application         |                          |
|  | Outbox             |                          | Pipeline Status     |                          |
|  +--------------------+                          +---------------------+                          |
|            |                                                 ^                                    |
|            v                                                 |                                    |
|  +--------------------+    Asynchronous Forward Recovery     |                                    |
|  |     Module 30      | -------------------------------------+                                    |
|  | Consumer Inbox &   |                                                                           |
|  | Idempotency        |                                                                           |
|  +--------------------+                                                                           |
+---------------------------------------------------------------------------------------------------+
                                              |
                                              v External Sync
                                   +---------------------+
                                   |    Module 21 & 22   |
                                   | Calendar Integration|
                                   +---------------------+
                                              |
                                              v
                              [ Google Calendar / MS Graph ]
```

---

## 2. Consistency Models by Boundary

### 2.1 Intra-Aggregate (ACID)
- **Scope:** State transitions within a single aggregate root (e.g., updating an `Interview` entity and writing an `outbox_events` record).
- **Consistency Guarantee:** Strict ACID transactional consistency enforced by Spring `@Transactional` and PostgreSQL multi-version concurrency control (MVCC).

### 2.2 Inter-Module Asynchronous Workflows (BASE / Eventually Consistent)
- **Scope:** Propagation of state between recruitment modules (e.g., `JobOffer` ACCEPTED -> `PreHireWorkflow` INITIATED).
- **Consistency Guarantee:** Eventual consistency mediated by the Transactional Outbox (Module 29), Consumer Inbox (Module 30), and Saga Orchestrator (Module 31).
- **SLA:** Standard eventual consistency convergence within < 500ms; guaranteed reconciliation convergence via periodic background sweep within 15 minutes.

### 2.3 External Third-Party Calendar Integrations (Best-Effort with Compensating Actions)
- **Scope:** Synchronizing scheduled interviews and cancellations with external calendar APIs.
- **Consistency Guarantee:** At-least-once synchronization with idempotent retry and authorized compensation (cancellation mapping).
- **Failure Boundary:** External rate limits or outages do not fail the local interview reservation. The internal state remains canonical; external synchronization retries with exponential backoff.

---

## 3. Authoritative Source of Truth vs. Downstream Projections
To prevent split-brain states and conflicting reconciliation updates, HirrApp strictly designates authoritative sources of truth:

| Business Fact | Authoritative Record | Subordinate Projections / Projections |
| :--- | :--- | :--- |
| **Candidate Offer Decision** | `job_offers.status` | `pre_hire_workflows`, candidate email notifications |
| **Hiring Pipeline Status** | `final_hiring_confirmations` | `job_applications.status`, reporting marts |
| **Interview Schedule** | `interviews.status` / `start_time` | `external_calendar_events`, calendar invites |
| **Verification State** | `pre_hire_verifications.status` | `pre_hire_workflows.overall_status` |

---

## 4. Isolation & Tenant Integrity
Every reconciliation query, saga execution, and compensation command requires strict tenant isolation:
- All queries must filter by `tenant_id` or `company_id`.
- Foreign key traversals must guarantee that candidate applications, job postings, and offers belong to the same organizational tenant.
- Cross-tenant data leaks during reconciliation sweeps are strictly prevented by parameterizing reconciliation sweeps on tenant boundaries.

