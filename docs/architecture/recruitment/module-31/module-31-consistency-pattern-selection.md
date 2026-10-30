# Module 31: Consistency Pattern Selection & Trade-Off Analysis

## 1. Architectural Pattern Evaluation
When addressing distributed consistency in enterprise recruitment platforms, several patterns present distinct trade-offs between latency, data consistency, operational complexity, and regulatory compliance.

| Pattern | Feasibility | Strengths | Weaknesses | Adoption in HirrApp |
| :--- | :--- | :--- | :--- | :--- |
| **Two-Phase Commit (2PC / XA)** | Rejected | Immediate consistency across resources | Extreme latency, blocking locks, unavailable across SaaS APIs (Google/MSFT) | **Rejected:** Incompatible with external calendar APIs and high throughput |
| **Choreographed Events** | Partial | Decoupled services, simple publishers | Difficult to trace end-to-end status, cyclic dependencies, complex compensation | Used for simple unidirectional domain notifications |
| **Orchestrated Saga Pattern** | **Adopted** | Explicit centralized workflow state, well-defined compensation order, clear auditability | Requires orchestrator state management | **Adopted:** Reused `com.hyrrapp.common.saga.*` for multi-step onboarding |
| **Transactional Outbox + Inbox** | **Adopted** | Guaranteed at-least-once delivery, zero lost messages, DB-level atomicity | Requires deduplication and polling/push mechanisms | **Adopted:** Implemented in Modules 29 & 30; leveraged by Module 31 |
| **Scheduled Reconciliation Sweeps** | **Adopted** | Heals partitioned states, self-healing background recovery, guarantees eventual consistency | Delayed convergence (seconds to minutes) | **Adopted:** Implemented in `RecruitmentDistributedConsistencyService` |

---

## 2. Decision Rationale: Orchestration vs. Reconciliation

### 2.1 Why Saga Orchestration?
For complex composite flows—such as end-to-end candidate onboarding—relying purely on choreographed events makes observability and failure handling fragile. The Orchestrated Saga pattern:
1. Provides a single point of truth for workflow execution state via `saga_instances` and `saga_steps`.
2. Encapsulates business context in `RecruitmentOnboardingContext`.
3. Coordinates sequential execution and automated step rollback if an intermediate step fails.

### 2.2 Why Scheduled Reconciliation Sweeps?
Even with robust saga orchestration and transactional outboxes, edge conditions exist:
- Outbox workers crash during a network split.
- Direct database updates bypass event triggers.
- External API calls time out with unknown delivery status.

Scheduled reconciliation acts as the **ultimate safety net**:
- It queries the database for authoritative states lacking downstream projections (e.g. `JobOffer` ACCEPTED where `NOT EXISTS (SELECT 1 FROM pre_hire_workflows ...)`).
- It applies idempotent forward recovery to heal discrepancies without human intervention.
- It records all detections in `recruitment_reconciliation_logs` for compliance auditability.

---

## 3. Compensation Guard Policy
Unlike e-commerce (where reserving inventory can simply be released upon credit card failure), recruitment involves legal and reputational commitments:
- **Rule 1: Offers cannot be un-accepted.** If downstream staging fails, the solution is forward recovery (provision pre-hire workflow), never backward rollback.
- **Rule 2: Hires cannot be un-confirmed.** Once confirmed, any revocation requires human legal review.
- **Rule 3: Interviews can be cancelled.** If an interview is cancelled, auxiliary calendar events are authorized for compensation.

