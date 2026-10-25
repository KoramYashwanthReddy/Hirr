# WS1.4 — Job Application Counter Consistency and PostgreSQL Verification

**Date:** 2026-10-22  
**Scope:** `job_postings.applications_count` and its relationship to application records. This review does not authorize Module 06 or service extraction.

## Executive summary

The repository establishes that `JobApplicationServiceImpl.applyForJob` increments the persisted job counter after inserting an application and its initial status history, in one `@Transactional` method. It does not establish what the count means. Withdrawals, rejections, reopening, hard deletion, and reapplication create conflicting interpretations. There is no database trigger, atomic SQL counter update, background reconciliation, or database uniqueness guarantee for an active candidate/job pair in the inspected schema and SQL scripts.

The current read/modify/save counter update can lose increments when distinct candidates apply concurrently to the same job. Concurrent requests from the same candidate can both pass the application-level duplicate check because V68's partial index is not unique. No production PostgreSQL endpoint or disposable PostgreSQL environment was available: Docker, `psql`, and `pg_isready` were not installed, and no database connection variables were present. PostgreSQL behavior and deployed catalog state therefore remain unverified.

**Disposition:** no Java, SQL, migration, or test changes are justified before product semantics and a disposable PostgreSQL environment are available. The counter issue is unresolved. **Module 06 is NO-GO** because application/job ownership, counter meaning, deployed schema state, and PostgreSQL concurrency behavior are not established.

## Semantics and lifecycle findings

`applications_count` is an `Integer` field on `JobPosting`; `schema.sql` declares `INT DEFAULT 0`. Neither Java nor SQL documents a definition. Observed behavior is:

| Behavior | Evidence in current code | Counter effect |
|---|---|---|
| Create job | Company, recruiter, and super-admin create paths initialize to zero (recruiter initialization was corrected in WS1.3). | Initialize only. |
| Submit through job-specific flow | `JobApplicationServiceImpl.applyForJob` inserts one `job_applications` row with `job_id`, writes initial history, then increments the job field. | `+1` once in the method. |
| Create legacy/manual application | `JobApplicationServiceImpl.createApplication` creates a free-form application without `job_id`. | No effect on a job counter. |
| Withdraw | Application status and withdrawal timestamp/history are updated. | No decrement. |
| Reject/status transition | Multiple service/controller routes update status. | No increment/decrement. |
| Reopen | `ApplicationPipelineServiceImpl.reopenApplication` changes an existing rejected/withdrawn row to APPLIED. | No increment. |
| Reapply | Submission duplicate check excludes WITHDRAWN and REJECTED, so a new row can be submitted after either status. | A new submission increments once. |
| Delete application | Candidate and admin paths hard-delete application rows. | No decrement. |
| Delete job | V68 job FK specifies `ON DELETE SET NULL` for `job_applications.job_id`. | Rows can remain without a job link; no counter repair. |
| Import/admin/scheduled creation | Repository-wide application construction/save search found no separate application import or scheduled creation path. Job import creates `JobPosting`, not application rows. | None found. |

These behaviors do not distinguish lifetime successful submissions from current application rows, active applications, or distinct candidates. In particular, hard deletion conflicts with a current-row count, reapplication conflicts with distinct-candidate counting, and reopen does not add a new row. Archived job status does not itself remove application rows. There is no application soft-delete field in the inspected entity/schema. The product must decide treatment of WITHDRAWN, REJECTED, HIRED, reopened, duplicate/historical, hard-deleted, and archived records before a canonical count or repair can be defined.

## Writer and lifecycle inventory

The table describes application-row changes and the counter. `@Transactional` annotations are on the listed service methods except where stated. Role/tenant checks vary by route; their application does not make counter updates tenant-scoped. Company identity for job-specific submission comes from the persisted job.

| File / operation | Application row change | Counter change | Idempotency and concurrency notes |
|---|---|---|---|
| `JobApplicationServiceImpl.createApplication` | Inserts legacy free-form row (`job_id` unset) and history; transactional. | None. | No job-specific duplicate identity to enforce. Notification failure is caught; domain event publication follows. |
| `JobApplicationServiceImpl.applyForJob` | Checks job status/deadline and `existsByJobIdAndUserIdAndStatusNotIn`; inserts row/history; writes outbox event; transactional. | Reads entity count, adds one in Java, saves full `JobPosting`. | Sequential active duplicate rejected, but check/insert has a race; partial DB index is non-unique. No idempotency key or job-row lock/version is evident. Count update is vulnerable to lost updates. |
| `JobApplicationServiceImpl.withdrawApplication`, status update/admin status methods, `advanceStage`, `rejectApplication` | Updates an existing row; transactional. | None. | Repeated withdrawal is rejected in some paths; status transition rules differ among routes. No counter policy. |
| `JobApplicationServiceImpl.deleteMyApplication`, `deleteApplicationAdmin` | Hard-delete existing row; transactional. | None. | Deletion is not a count-safe inverse of submit. |
| `ApplicationPipelineServiceImpl.updateStatus`, `withdrawApplication`, `reopenApplication` | Candidate status updates; transactional. WS1.3 restricts candidate status endpoint to withdrawal. | None. | Reopen mutates the existing row; no count change. |
| `RecruitmentPipelineServiceImpl.moveApplicationStage` | Updates status after optional expected-version check; transactional. | None. | `JobApplication` has `@Version`; caller's expected version is optional. Does not lock the job counter. |
| `RecruitmentPipelineServiceImpl.assignRecruiter` / `unassignRecruiter` | Updates assignment fields/history/outbox; transactional. | None. | Metadata-only update. |
| `RecruiterController.updateApplicationStatus` | Updates status in a controller `@Transactional` method. | None. | Direct status path, not a counter-maintenance path. |
| `RecruiterController` interview scheduling block | May change application to INTERVIEW; transactional controller path. | None. | Existing row status only. |
| `HiringManagerController.makeHiringDecision` | Updates status/notes and saves; no method transaction annotation observed. | None. | Status shortcut; persistence transaction is repository-call scoped absent an enclosing transaction. |
| Job writers: `CompanyJobServiceImpl`, `RecruiterController`, `SuperAdminJobServiceImpl`, moderation/verification synchronization, recommendation/search view/save code | Write job fields; create/update/delete, moderation, view/saved counters. | Only create paths initialize `applicationsCount`; no other direct counter mutation found. | They share `job_postings`; full entity dirty checking may race with submission counter update. `JobPosting` has no `@Version`. WS1.3 removed recruiter-supplied initial count. |

`RecruitmentImportService` imports job postings, not applications. Repository searches found no `JobApplication` entity listener, scheduled recalculation, event handler increment, bulk update, JPQL/native counter update, or separate application import path. This is source evidence, not proof of all deployed runtime writers.

## Reader inventory

Direct stored-counter readers include:

- Company job listing sort, company summaries, and job DTOs: `CompanyJobServiceImpl`, `CompanyTeamServiceImpl`, `CompanyViewController`.
- Search ranking and “early applicant” behavior: `JobSearchSpecification` and `JobSearchServiceImpl`.
- Super-admin job/company responses: `SuperAdminJobServiceImpl`, `SuperAdminCompanyServiceImpl`, `UserDetailResponse`.
- Recommendation comparison/DTO fields: `RecommendationIntegrationServiceImpl` and related DTOs.
- Analytics and performance DTOs: `RecruitmentAnalyticsServiceImpl`, `JobPerformanceMetricsDto`.

Application repositories also derive counts directly by row/status for analytics, candidate dashboards, company totals, pipeline summaries, and hiring-manager metrics. Those derived values are not reconciliation jobs and can disagree with the stored field. The field is externally observable through API/DTO responses and influences ranking; changing its definition may change UI ordering and displayed metrics even without changing endpoint shapes.

## Schema and migration findings

- `src/main/resources/schema.sql` defines `job_postings.applications_count INT DEFAULT 0`; it is nullable and has no nonnegative check constraint.
- `JobPosting.applicationsCount` is an `Integer` with builder default zero. There is no `@Version` or derived relationship to applications.
- The initial `schema.sql` `job_applications` table has `user_id NOT NULL`, user FK `ON DELETE CASCADE`, and status `NOT NULL`. The Java `JobApplication` mapping marks its user relationship optional and `user_id` join nullable, and marks status nullable. Confirm migration/deployed schema before relying on either contract.
- `job_id` and `company_id` are later additions in schema tail and V68. V68 adds nullable `job_id`, version, and related fields; its job FK uses `ON DELETE SET NULL`.
- V68 creates indexes on job/company/status and a **non-unique partial index** `(job_id,user_id) WHERE status NOT IN ('WITHDRAWN','REJECTED')`. It does not prevent concurrent active duplicates. SQL `NOT IN` also does not match NULL statuses; status nullability differs between the base SQL and entity mapping.
- Repository search found no `applications_count` trigger, unique application/job constraint, counter repair SQL, or atomic increment SQL. The only other counter declaration is in V45.1, which creates `job_postings` if absent.
- The repository has 66 manually named SQL files under `src/main/resources/db/manual` plus `schema.sql`. The reviewed build/config has no Flyway/Liquibase migration runner evidence. Filenames alone do not establish deployment order, applied scripts, or live catalog state.
- No disposable PostgreSQL was available, so declared SQL was not applied and catalog metadata, constraint validity, migration ordering, and existing-row duplicates/drift were not verified.

## Transaction, idempotency, and concurrency analysis

`applyForJob` is annotated `@Transactional`; its application insert, initial status-history insert, job count save, and transactional outbox record are intended to share the relational transaction. A database rollback should roll all of those database writes back if the same transaction manager/connection is used. The outbox service integration was inspected as part of the existing WS1 transaction review; no PostgreSQL rollback test was run here. The notification call is caught and logged and may execute before transaction commit; cache eviction is likewise an external effect. Those effects are not reversed by a later database rollback. No exactly-once guarantee is established.

| Scenario | Evidence-based assessment |
|---|---|
| Two different candidates submit to one job | Both can read the same count; entity read/modify/save can lose one increment. |
| Submissions to different jobs | Different job rows avoid this specific row contention. |
| Same candidate submits concurrently | Both can pass `exists` before insert; non-unique partial index permits both. Counter then increments twice for two rows, but product may regard one as duplicate. |
| Application submission concurrent with withdrawal/rejection | Existing row can become excluded while a new insert passes; no unique constraint/serialization establishes a single outcome. `@Version` on the old application does not protect the job row or the absence predicate. |
| Submission concurrent with job close/archive | Submit checks a previously read status without locking. A close can commit while submission continues; ordering/acceptance policy is unspecified. |
| Submission concurrent with job delete | FK `ON DELETE SET NULL` is declared in V68; database locking determines write ordering, but no operation-level policy/test establishes whether an in-flight application should be accepted. |
| Failure after counter save / outbox failure | If exception escapes and all writes join the same DB transaction, relational writes roll back. Notifications/cache/provider side effects may not. No PostgreSQL failure injection evidence. |
| Request retry after timeout | No submission idempotency key was found. If first commit succeeded but response was lost, retry may be rejected as existing active application, or may create a second row after a terminal status. |
| Repeated internal event delivery | Counter increment is inline, not an event consumer, so replay of the submission event does not itself increment the counter again. Other event effects have their own delivery semantics. |
| Existing drift | No repair/reconciliation routine exists. Actual drift cannot be measured without a database and approved counting semantics. |

## Remediation options and recommendation

No implementation is selected while the invariant is undefined.

| Option | Assessment against current evidence |
|---|---|
| Atomic SQL increment | Best narrow defense against lost increments for a defined insert-counting invariant. Must be in the same transaction and clear/refresh the managed `JobPosting` to prevent stale entity state from overwriting it. Does not solve duplicate submissions, decrements, retries, or meaning. |
| Pessimistic job lock | Can serialize submissions/job closure for one job if all paths lock the same row and use a consistent lock order. Adds contention and still requires duplicate/terminal semantics. Not justified before defining race policy. |
| Optimistic lock on `JobPosting` | Detects stale writes only if every update participates and conflicts are retried safely. Existing shared job writes and absent retry policy make adding `@Version` alone unsafe/incomplete. |
| Derive count at read time | Avoids stored-counter drift and resolves row-count definition in one query, but may add query cost and API meaning still requires a predicate. It does not guarantee unique candidates. |
| Transactional transition-based counter maintenance | Supports active/current counts only after defining terminal states, reapplication, reopen, delete, and idempotent transitions. Requires coordinating every writer and preventing duplicate concurrent active rows if that is the invariant. |
| Reconciliation query/repair | Read-only audit can be prepared now; automatic repair cannot. Repair must follow a chosen predicate and serialize with live submissions (for example, controlled maintenance window or per-job lock with the same locking discipline). |

### Read-only diagnostic SQL (candidate measures, not a canonical reconciliation)

This query compares the stored value with raw linked rows and reports status buckets. It intentionally does not label any one count as correct. Run read-only against an approved disposable/replica database after confirming the database identity; do not run an UPDATE based on this output.

```sql
SELECT j.id AS job_id,
       j.applications_count AS stored_count,
       COUNT(a.id) AS linked_row_count,
       COUNT(a.id) FILTER (WHERE a.status IS NULL) AS null_status_count,
       COUNT(a.id) FILTER (WHERE a.status = 'WITHDRAWN') AS withdrawn_count,
       COUNT(a.id) FILTER (WHERE a.status = 'REJECTED') AS rejected_count,
       COUNT(a.id) FILTER (WHERE a.status = 'HIRED') AS hired_count,
       COUNT(DISTINCT a.user_id) AS distinct_nonnull_user_count
FROM job_postings j
LEFT JOIN job_applications a ON a.job_id = j.id
GROUP BY j.id, j.applications_count
ORDER BY j.id;
```

The status converter persists enum names in current code. A separate `GROUP BY status` should be reviewed for unexpected/legacy values. `COUNT(DISTINCT user_id)` ignores null users; the base schema declares user ID non-null, while the entity mapping permits optional users. No soft-delete column was found in the inspected `JobApplication` mapping/base schema. Because job deletion sets `job_id` to NULL, applications detached from deleted jobs cannot be attributed to their former job by this query. If semantics mean active rows, product must explicitly name included statuses; neither `ACTIVE` nor “non-withdrawn” can be inferred safely from the code.

**Safe procedure:** verify host/database/user and that the target is disposable or an approved read replica; use a read-only transaction and capture the query timestamp, application revision, and row/status totals; compare with product-approved semantics; escalate discrepancies with the raw breakdown; do not repair until a reviewed migration/runbook defines the invariant, backups, per-job serialization against writers, audit logging, and post-repair validation. No production connection or write was attempted.

## Tests and PostgreSQL environment

- No tests were added or run in WS1.4. Business semantics remain unresolved, and H2 cannot establish PostgreSQL locking, isolation, SQL behavior, migration results, or catalog constraints.
- Prior WS1.3 focused H2 tests (77 passed, no failures/errors/skips) and full H2 suite (4,622 passed, 0 failures, 0 errors, 3 skipped) are historical evidence for WS1.3 only; they are not WS1.4 or PostgreSQL verification.
- PostgreSQL verification status: **NOT RUN — environment blocked**. `docker`, `psql`, and `pg_isready` were unavailable; no PostgreSQL/database connection environment variables were found. No database was contacted.
- Required next verification: provision a newly created disposable PostgreSQL database with an explicitly verified host, database name, and non-production credentials; apply `schema.sql` and the relevant manual scripts in the deployment-supported order (after establishing that order); inspect `information_schema.columns`, `pg_constraint`, `pg_indexes`, and trigger catalogs; seed fixtures covering every status and duplicate case; run concurrent same-job/different-job/same-candidate submissions, close/delete races, rollback/outbox failure, and reconciliation checks. Capture server version, migration order/checksums, test counts, and catalog output. Do not reuse or recreate an existing database.

## Decisions, defects, and Module 06 gate

Product decision required: choose whether the visible metric means (a) all successful job-specific submission rows, including terminal rows, (b) currently active applications with an explicit status set, (c) distinct candidates under an explicit reapplication rule, or another definition. Also decide how withdrawal, rejection, hire, reopen, hard deletion/privacy deletion, archived jobs, duplicates, and application re-submission affect the value. Then name the authoritative writer and API label/compatibility expectation.

Defect register update: EA-15 records the unresolved semantic and consistency risk; EA-14 remains the WS1.3 server-owned initialization fix. Existing decisions and Phase 1 plan are appended with the WS1.4 gate. No counter issue is claimed resolved.

**Module 06: NO-GO.** WS1.4 does not establish a stable application/counter owner, a product invariant, live PostgreSQL constraints/migration state, or race behavior. First resolve semantics and run disposable PostgreSQL verification; then choose one maintenance strategy and targeted tests. Safest next workstream: obtain the product decision and make a PostgreSQL-capable disposable test target available, while keeping the monolith and preserving the current working tree.
