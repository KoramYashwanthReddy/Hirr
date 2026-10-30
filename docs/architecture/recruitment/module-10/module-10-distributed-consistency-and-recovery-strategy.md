# HirrApp Module 10 — Distributed Consistency & Recovery Strategy

**Document Reference:** `docs/architecture/recruitment/module-10/module-10-distributed-consistency-and-recovery-strategy.md`  
**Module ID:** Module 10  
**Module Name:** Recruitment Reliability, Integration & Implementation Governance  
**Phase:** Phase 2 — Database, Security & Core Engine Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal Distributed Systems Reliability Architect & Lead Database Specialist  

---

## 1. Consistency Model & Architectural Strategy

In a modern distributed recruitment platform, balancing data consistency, availability, and low latency requires a hybrid approach:
- **Strong Consistency (ACID):** Enforced for all state-mutating operations within bounded domain contexts (e.g. updating an application status, recording a hiring decision, extending an offer).
- **Eventual Consistency (BASE):** Applied across decoupled service boundaries (e.g. updating recruiter analytics dashboards, delivering candidate email notifications, synchronizing calendar invites, and updating search indexes).

```
[ CLIENT REQUEST ]
        |
        v
[ Local ACID Transaction Boundary ]
  1. Validate Business Invariants & Locks
  2. Mutate Authoritative Entity (e.g. job_applications)
  3. Insert Domain Event into outbox_events (Status = PENDING)
  4. COMMIT
        |
   (Eventual Consistency Boundary)
        |
        v
[ Outbox Poller / CDC Debezium ]
        |
        v
[ Kafka / Redis Stream Broker ] (Partition Key: "app-{applicationId}")
        |
   +----+--------------------+--------------------+
   |                         |                    |
   v                         v                    v
[ Notification Consumer ]  [ Calendar Consumer ]  [ Analytics Projector ]
(Consumer Inbox Dedup)     (Idempotent Replay)    (Read Model Table)
```

---

## 2. Comprehensive Distributed Consistency Matrix

| Business Operation | Authoritative Data Owner | Local Transaction Boundary | Cross-Service Dependencies | Consistency Model | Idempotency Strategy | Retry Policy | Compensation / Recovery | User-Visible Behavior | Verification Scenario |
| :--- | :--- | :--- | :--- | :---: | :--- | :--- | :--- | :--- | :--- |
| **Apply for Job** | Application Ingestion Domain | Insert `job_applications` + Insert `outbox_events` | Screening Service, Notification Service | Strong locally; Eventual for downstream | HTTP header `Idempotency-Key` (UUID); unique constraint on `(user_id, job_id)` in active cooldown. | Client retries safely; backend serves cached response. | If outbox event publishing fails, DB transaction remains committed; outbox poller retries delivery. | Instant confirmation banner with application number. | Concurrency clash test submitting 20 parallel requests with same key. |
| **Move Kanban Stage** | Pipeline Domain | Update `job_applications` + Insert `job_application_status_history` + Insert `outbox_events` | Task Dispatcher, Recruiter Notification | Strong locally; Eventual for tasks | Optimistic locking via `expectedVersion`; HTTP 409 Conflict on mismatch. | Client halts optimistic animation; reloads server state. | Rollback transaction if version mismatch occurs; zero outbox event emitted. | Card updates immediately; reverts on 409 conflict toast. | Two recruiters moving same card simultaneously. |
| **Schedule Interview** | Interview Domain | Insert `interviews` + Update `job_applications.stage` + Insert `outbox_events` | External Google/Microsoft Calendar API | Strong locally; Eventual for Calendar Sync | Header `Idempotency-Key`; Redlock on interviewer time slot. | Outbox worker retries external calendar API up to 5 times with exponential backoff. | If calendar API permanently fails, round marked `SCHEDULED_OFFLINE`; recruiter prompted for manual link. | Round appears in Interviewer calendar; meeting link marked "Generating...". | Simulated 503 response from Google Meet API during scheduling. |
| **Submit Final Scorecard** | Evaluation Domain | Insert `interview_evaluations` + Update `interviews.status` | Hiring Decision Subsystem | Strong locally; Eventual for decision checks | Unique constraint on `(interview_id, interviewer_user_id)`. | Client retries safe; duplicate submission returns HTTP 403. | Immutable lock applied on submit (REC-005); edits require formal admin override log. | Scorecard form locks; green completion checkmark rendered. | Reviewer double-clicking submit button rapidly. |
| **Approve Hiring Decision** | Hiring Collaboration Domain | Update `hiring_decisions.status` + Insert `outbox_events` | Offer Subsystem, Finance Approval | Strong locally; Eventual for offer unlock | Two-person rule check; unique active decision per application. | 0 retries on validation failure (fail-fast). | Decision submitter cannot approve own decision (REC-003); rollback on violation. | Decision badge updates to "APPROVED"; "Draft Offer" button enabled. | Hiring manager attempting to approve their own recommendation. |
| **Extend Job Offer** | Offer Management Domain | Insert `job_offers` + Update `job_applications.status` + Insert `outbox_events` | Candidate Notification, Pre-Hire Subsystem | Strong locally; Eventual for email | Header `Idempotency-Key`; check requisition salary boundary. | Outbox poller retries email delivery up to 5 times. | If salary outside budget band, transaction aborted; compensation override required. | Offer state displays "EXTENDED"; candidate receives notification. | Attempting to extend offer with negative salary or outside band. |
| **Candidate Accept Offer** | Offer Management Domain | Update `job_offers.status` + Update `job_applications.status` + Insert `outbox_events` | Pre-Hire Subsystem, Requisition Headcount | Strong locally; Eventual for background check | Candidate signature hash + `Offer-ID` verification. | Candidate client retries safe; duplicate submission returns 200 with cached acceptance. | Requisition headcount decremented; if headcount exhausted, closes requisition. | Candidate portal displays signed offer; onboarding checklist displayed. | Candidate accepting offer after expiry date has passed. |

---

## 3. Event Ordering & Out-of-Order Delivery Strategy

In distributed message brokers (Kafka, Redis Streams), messages can arrive out of order if partitioned incorrectly or after consumer retry delays.

### 3.1 Strict Partition Keying
- **Mandate:** Every recruitment domain event MUST set `partitionKey = "app-" + applicationId`.
- **Guarantee:** Because all lifecycle events for a given candidate application (`ApplicationSubmitted`, `StageChanged`, `InterviewScheduled`, `OfferExtended`, `CandidateHired`) share the same partition key, Kafka guarantees that they are delivered in strict sequential order to single-threaded consumer instances.

### 3.2 Consumer Version Gating & Buffering
Downstream consumers processing stateful read models must compare `event.entityVersion` against local state:
```
[ Incoming Event: StageChanged (Version 4) ]
                     |
                     v
  [ Check Local Read-Model Version: localVersion ]
                     |
         +-----------+-----------+
         |                       |
  (localVersion == 3)     (localVersion < 3)
         |                       |
         v                       v
[ Apply Mutation ]      [ Version Gap Detected! ]
[ Increment to 4 ]      [ Buffer Event in Redis (TTL 15s) ]
                                 |
                        (Wait for Version 3)
```
If Version 3 arrives within the 15-second TTL, buffered Version 4 is released and processed. If the TTL expires, the consumer triggers a self-healing REST reconciliation fetch from the authoritative service.

---

## 4. Replay Exhaustion, DLQ & Daily Reconciliation

1. **Dead-Letter Queue (DLQ):** When an outbox event consumer fails 5 times, it is routed to `automation_dlq`. PagerDuty alert `REC_EVENT_DLQ_CRITICAL` fires immediately.
2. **Daily Consistency Reconciliation Cron (`@Scheduled(cron = "0 0 3 * * ?")`):**
   - Runs nightly at 3:00 AM UTC.
   - Scans all `job_applications` modified in the last 24 hours.
   - Compares `current_stage_id` against `job_application_status_history.to_stage`.
   - Identifies and auto-heals any discrepancies, logging `RECONCILIATION_AUTO_HEALED` to the security audit ledger.

---

**Next Artifact:** `module-10-implementation-module-execution-plan.md`

