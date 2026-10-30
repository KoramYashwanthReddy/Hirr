# Module 31: Integration Contract with Module 29 & Module 30

## 1. Architectural Relationship
Module 31 (Distributed Consistency, Compensation & Recovery) builds directly on top of the reliability infrastructure established in Module 29 (Transactional Outbox) and Module 30 (Consumer Idempotency & Event Processing):

```
+-----------------------------------------------------------------------------------+
|                        MODULE 29: Transactional Outbox                            |
|  - Guaranteed at-least-once message publication from domain transactions          |
|  - Relational outbox table: outbox_events                                         |
+-----------------------------------------------------------------------------------+
                                          |
                                          v (Publishes Events)
+-----------------------------------------------------------------------------------+
|                        MODULE 30: Consumer Idempotency                            |
|  - Exactly-once processing semantics via consumer inbox                           |
|  - Relational inbox table: outbox_consumer_inbox                                  |
|  - Automatic deduplication and dead-letter routing                                |
+-----------------------------------------------------------------------------------+
                                          |
                                          v (Provides Execution Foundation)
+-----------------------------------------------------------------------------------+
|               MODULE 31: Distributed Consistency & Recovery                       |
|  - Orchestrated Sagas (RecruitmentOnboardingSagaDefinition)                      |
|  - Periodic Reconciliation Sweeps (Offer -> Pre-hire, Hire -> Application)        |
|  - Authoritative Policy Enforcement (RecruitmentCompensationGuard)                |
|  - Dedicated Reconciliation Audit Trail (recruitment_reconciliation_logs)         |
+-----------------------------------------------------------------------------------+
```

---

## 2. Event Types & Contracts Leveraged

| Event Type | Publisher Module | Primary Consumer | Module 31 Reconciliation Role |
| :--- | :--- | :--- | :--- |
| `offer.accepted` | Module 26 | Module 27 (Pre-Hire) | If consumer fails to process event, reconciliation sweep detects orphaned accepted offer and instantiates `PreHireWorkflow`. |
| `candidate.hired` | Module 27 | Module 14 (Pipeline) | If consumer fails or event is dead-lettered, reconciliation sweep forces `job_applications.status = HIRED`. |
| `interview.scheduled` | Module 21 | Module 22 (Calendar) | If external calendar synchronization times out or fails, reconciliation sweep resets sync status for retry. |
| `interview.cancelled` | Module 21 | Module 22 (Calendar) | Triggers authorized compensation marking calendar sync events as `CANCELLED`. |

---

## 3. Data Integrity & Dead-Letter Recovery Contract
When an outbox event fails repeatedly and transitions to `DEAD_LETTER` in Module 30:
1. Module 30 logs the poison message and halts automatic retries to prevent blocking the queue.
2. Module 31's reconciliation sweep does not depend on the dead-letter queue; instead, it inspects the **authoritative database tables**.
3. By comparing authoritative tables (`job_offers`, `final_hiring_confirmations`) directly with subordinate tables (`pre_hire_workflows`, `job_applications`), Module 31 provides **out-of-band self-healing** independent of message broker or outbox table retention policies.

