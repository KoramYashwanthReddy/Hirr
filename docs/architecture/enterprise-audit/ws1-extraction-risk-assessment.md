# WS1 Extraction Risk Assessment: Application Submission

## Decision

**Not ready to extract.** The reviewed candidate-submission workflow is not an independently owned application boundary today. It writes a job-owned row (`job_postings.applications_count`) in the same local transaction as application data and shares user, resume, form, notification and outbox persistence. Application and interview are also coupled by entity mappings and a database cascade FK.

This is a source-based readiness assessment, not a service extraction plan or approval to migrate data.

## Evidence-backed coupling

| Coupling | Evidence | Consequence if split now |
|---|---|---|
| Shared `job_postings` writes | Application submission increments the job row. Company job service and super-admin service also save the same `JobPosting` entity/table. Multiple other company/admin components read/use `JobPostingRepository`. | Independent databases create stale counters, ownership ambiguity, or dual authoritative writers. A remote call cannot preserve the present single-DB atomic commit. |
| Application transaction crosses logical contexts | It reads auth user, job, dynamic form and user document; writes application, status history and job counter; may create notification and outbox records. | Network failure can leave a created application without count/event/notification, or a count/event without application, unless an explicit durable workflow is designed. |
| Relational links and delete rules | V68 adds FKs from applications to `job_postings` (`ON DELETE SET NULL`), companies (`ON DELETE SET NULL`), and job form versions (`ON DELETE SET NULL`). Application references `users`; history FK cascades from application; interviews FK to application and cascades on delete. Entity maps application interviews with cascade/orphan removal. Resume is a scalar ID in the application entity; reconcile actual FK policy. | Data movement order, identity mapping, deletion/retention and application/interview ownership must be decided before splitting schemas. |
| Duplicate and counter concurrency | Service performs read-before-insert duplicate detection. V68 adds a partial `(job_id,user_id)` index for active rows, but it is not unique. `JobPosting` has no observed optimistic `@Version`. | Concurrent submits can race absent another deployed constraint/locking strategy; concurrent increments may overwrite. Existing service tests do not prove database serialization. |
| Event and notification paths | Explicit transactional envelope plus optional legacy domain event; direct notification and Spring event listener path may overlap. Event payload contains candidate PII and resume reference. | Requires one event contract, privacy/minimization, idempotency, replay, delivery and consumer ownership; cannot assume current in-process behavior equals remote delivery. |
| Cache | Spring cache keys are evicted after writes, outside DB commit semantics. | A split needs explicit invalidation/TTL and stale-read policy. |
| Runtime/deployment | WS1 baseline identifies one root Spring application, one Maven artifact, one persistence unit/data source and no independent process/deployment proof. | No evidence that a candidate can build, deploy, operate or roll back independently. |

## Minimum evidence and decisions before reconsideration

1. Reconcile `schema.sql`, all migration scripts and deployed PostgreSQL state for application/job/document/form/outbox tables, including constraints, indexes, triggers, FK actions, backfills and duplicate data.
2. Establish an authoritative writer for `job_postings.applications_count`. Decide whether the count is exact, derived, eventually consistent or recomputed; make submit handling idempotent and define reconciliation.
3. Verify duplicate application semantics under concurrent requests and decide on a database-enforced invariant or an alternative serialization/idempotency design.
4. Trace complete application status, recruiter pipeline, interview, analytics/reporting, notification and deletion consumers; define which aggregate owns each write and FK.
5. Approve versioned API/event schemas, tenant/user identity propagation, PII minimization, consumer idempotency, ordering, retry/dead-letter and replay policies.
6. Choose migration/backfill/cutover/reconciliation/rollback procedure, including write freeze or a safe single-writer transition. Rehearse restore and cutover against disposable PostgreSQL with production-shaped data.
7. Demonstrate independent build, tests, deployment, secrets/TLS, observability, SLO, on-call and rollback for the proposed process.

## Compatibility, migration and rollback constraints

- Preserve both current apply route aliases and their HTTP 201 response contract until clients are inventoried and a versioned replacement is approved.
- Current authoritative persistence is the monolith's shared PostgreSQL datasource. No evidence establishes a separate service database or production cutover state.
- The current workflow relies on one DB transaction for application/history/job-count/outbox writes. A new owner cannot be introduced as a second simultaneous writer. Prefer a controlled single-writer handoff with measured backfill/reconciliation; if a write freeze is chosen, define its duration and replay handling.
- Rollback after writes land in a new store needs reverse replication/replay or a bounded write freeze plus reconciliation. Routing back alone cannot restore writes or counters made only in the new store. The exact mechanism is undecided.
- Required acceptance evidence includes PostgreSQL constraint inspection, concurrent-submit/counter tests, idempotent replay tests, API compatibility tests, data parity and restore rehearsal. None ran in this documentation review.

## Safest transition shape once those decisions exist

Preserve one authoritative writer while introducing a versioned application command/API and transactional outbox contract. Shadow-read or reconcile counts and application state before directing writes. Cut over behind a reversible routing switch with idempotency keys, delivery metrics and a documented reconciliation path. Keep rollback to a single writer; do not enable dual writes to two databases. The exact design depends on product decisions about job-count consistency and aggregate ownership, so this is a prerequisite checklist, not an implementation prescription.

## Evidence limits

The review inspects this working tree's source, schema excerpt and service tests. The worktree is dirty and not attributable to a clean release tag. There is no live PostgreSQL catalog, production traffic/telemetry, deployment topology, data-volume/SLO evidence, or owner approval in this repository review. Accordingly, the recommendation is “not ready,” not an assertion that extraction is never appropriate.
