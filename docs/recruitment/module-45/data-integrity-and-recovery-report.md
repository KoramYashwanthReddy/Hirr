# HirrApp Module 45: Data Integrity, Concurrency & Recovery Acceptance Report

## 1. Relational Integrity & Schema Management

HirrApp enforces strict relational data integrity backed by PostgreSQL 16+ engine constraints, ACID transactional boundaries, and manual forward-only migration scripts.

### 1.1 Database Migration Catalog (V91–V109)

The recruitment subsystem schema is governed by manual SQL migration scripts located in `src/main/resources/db/manual/`:
* **V91_1:** Foundation recruitment tables, core enums, foreign keys, and indexes.
* **V92_1:** Application submission ledger and candidate cooldown partial indexes.
* **V93_1:** Document and evidence storage metadata tables.
* **V94_1 / V95_1:** Interview planning, panels, availability, and scheduling tables.
* **V96_1:** External calendar integration and webhook synchronization logs.
* **V97_1:** Structured interview scorecard evaluation models.
* **V98_1 / V99_1:** Hiring decisions, dual approval ledgers, and job offer structures.
* **V100_1 / V101_1:** Candidate offer responses, negotiations, and pre-hire background checks.
* **V102_1:** Candidate communication history and email audit trails.
* **V105_1:** Transactional outbox, consumer inbox, and event idempotency ledgers.
* **V108_1 / V109_1:** Read-model reporting projections and multi-tier caching structures.

### 1.2 Non-Destructive Forward-Only Policy

* **Expand-Contract Architecture:** Columns and tables are added additively. Deprecated columns remain nullable until phased out.
* **Strict Prohibition of Down-Migrations:** Destructive schema rollbacks (`DROP TABLE`, `DROP COLUMN`) are strictly prohibited in production to prevent irrecoverable data loss. All schema fixes are applied via forward-only migration scripts.
* **Port Preservation:** PostgreSQL runtime port `5432` and active databases are strictly preserved without any resets or truncations.

---

## 2. Concurrency Control & Race Condition Prevention

Under concurrent multi-user load, HirrApp deploys a hybrid locking model:

| Workload Area | Concurrency Mechanism | Implementation | Failure Mode & Recovery |
|---|---|---|---|
| **Candidate Stage Transitions** | Optimistic Locking | `@Version private Long version;` on `JobApplication` | Throws `OptimisticLockingFailureException` on conflict; client retries with fresh state. |
| **Interview Slot Reservation** | Pessimistic Locking | `SELECT ... FOR UPDATE` via `InterviewRepository` | Blocks concurrent threads until slot committed or released; prevents double-booking. |
| **Application Submission** | Idempotency Key + Ledger | `Idempotency-Key` header + unique constraint on submission hash | Returns cached 201 response snapshot without second database insertion. |
| **Offer Negotiation** | Optimistic Locking | `@Version` on `JobOffer` entity | Prevents concurrent candidate accept/counter-offer races. |

---

## 3. Transactional Outbox & Reliable Messaging

* **The Dual-Write Problem:** To eliminate distributed dual-write inconsistency between the database and message broker, HirrApp implements the **Transactional Outbox Pattern** (Module 29).
* **Atomic Publishing:**
  ```
  BEGIN TRANSACTION;
    UPDATE job_applications SET status = 'OFFER' WHERE id = 361;
    INSERT INTO outbox_events (event_id, event_type, payload, status)
      VALUES ('evt-1092', 'APPLICATION_OFFER_EXTENDED', '{...}', 'PENDING');
  COMMIT;
  ```
* **Guarantees:**
  - Events are guaranteed to be published if and only if the underlying database mutation commits.
  - At-least-once delivery guarantee: Outbox publisher polls `PENDING` events with exponential backoff on broker failure.

---

## 4. Consumer Inbox Deduplication & Idempotency

* **Consumer Deduplication:** Asynchronous message consumers process events through `consumer_inbox` (Module 30).
* **Lifecycle States:** `PENDING` &rarr; `PROCESSED` (or `FAILED` after max retries).
* **Duplicate Protection:** Replayed or re-delivered events with existing `message_id` are identified immediately and safely acknowledged without re-executing downstream business logic.
* **Poison Pill Handling:** Events that fail repeatedly are quarantined with error diagnostics for SRE inspection.

