# WS1.2 Job Application Counter Consistency Review

## Finding

`job_postings.applications_count` is persisted on `JobPosting`. The only production increment operation found is in `JobApplicationServiceImpl.applyForJob`. Company and Super Admin service creation initialize it to zero. **A legacy `RecruiterController.createJob` endpoint accepts the `JobPosting` entity as its JSON request body and saves it without resetting `applicationsCount`, so an authorized recruiter request can directly choose the initial counter value.** No production decrement, atomic SQL update, trigger, or scheduled recalculation was found. Other lifecycle writes (legacy application create, withdrawal, rejection, delete) do not adjust it.

**Ownership disposition:** the application service is the only discovered incrementer, but there is no declared, enforced authoritative counter owner. Job management also initializes the field and many modules read it. Counter semantics—total submissions, active applications, or distinct candidates—are not defined. Do not name a permanent owner or add a unique constraint until that invariant is agreed.

## Read and write inventory

| Access | Source | Behavior |
|---|---|---|
| Increment | `JobApplicationServiceImpl.applyForJob` | Loads `JobPosting`, computes `currentCount + 1` in Java, saves whole entity in same transaction as application/history/outbox. No atomic SQL, row lock or `@Version` on `JobPosting` observed. |
| Initialization | `CompanyJobServiceImpl.createJob`; `SuperAdminJobServiceImpl.createJob` | Explicitly sets count to zero. These are job-management writers, not counter-maintenance after application lifecycle. |
| Other `JobPosting` writes | `CompanyJobServiceImpl.updateJob`, update/publish/pause/close/archive/delete, view count; `SuperAdminJobServiceImpl.updateJobStatus/deleteJob`; `SuperAdminModerationServiceImpl` suspends; `CompanyVerificationStatusSynchronizationService.deactivateActiveJobPostings`; `RecruiterController.createJob/updateJob` direct controller saves. | Writes unrelated job fields but share the row. `RecruiterController.createJob` binds client-provided `applicationsCount` through the entity and saves it as-is. Other full-entity writes/dirty checking can race with counter increments and overwrite concurrent values depending ORM update strategy; no lock/version guarantee is visible. |
| Direct count reads | `CompanyJobServiceImpl` sort/summary/DTO; company job/team/view DTOs; `SuperAdminJobServiceImpl` response; `UserJobController` returns `JobPosting`; `JobSearchServiceImpl` and `JobSearchSpecification` ranking/early-applicant threshold; recommendation sorting in `SimilarJobRecommendationServiceImpl` and `HiringActionRecommendationServiceImpl`; `DepartmentServiceImpl`; several dashboard/DTO projections. | Reads the stored counter, so stale/lost increments flow to job ranking and displayed applicant metrics. |
| Derived application metrics | `RecruitmentAnalyticsServiceImpl`, `RecruitmentPipelineServiceImpl`/application repositories and analytics queries | Count application rows/statuses directly in several metrics. These may disagree with `job_postings.applications_count`; these are not a counter reconciliation job. |
| Recalculation | Production Java, schema and manual SQL search | No scheduled counter recomputation, trigger, or count-repair query found. |

The above is lexical source discovery of direct field/property usage and saves. Dynamic SQL, deployed triggers, database jobs, external writers, and historical scripts beyond the checked repository remain unverified.

## Database and entity evidence

- `JobPosting` maps `job_postings.applications_count` as an integer and has no observed `@Version`.
- `JobApplication` has `@Version` for stale application updates; that does not serialize inserts for the same `(job_id,user_id)` nor protect a separate `JobPosting` row.
- V68 migration creates `idx_job_applications_active_dup` on `(job_id,user_id)` with `WHERE status NOT IN ('WITHDRAWN','REJECTED')`. It is a regular partial index, not `UNIQUE`.
- The same migration adds application FKs to `job_postings`/company/form version; no DB constraint for one active application per candidate/job appears in that migration.
- `JobPosting` entity has no application collection or derived count expression. Counter is stored, not calculated at read time.
- No live PostgreSQL catalog was inspected. The repository's `schema.sql` and migration files do not prove the deployed schema matches them.

## Duplicate-submission identity and semantics

The job-apply path checks `existsByJobIdAndUserIdAndStatusNotIn(jobId,userId,[WITHDRAWN,REJECTED])` and then inserts. This is application-level check-then-insert. Withdrawn or rejected applicants may submit again because those states are excluded. There is no request idempotency key on this controller path, and the V68 partial index does not prevent duplicates.

The correct DB invariant is a product/data decision: should the system allow multiple historical attempts after rejection/withdrawal, and should the counter include them? If one active application is the invariant, historical rows and statuses must be checked before adding a filtered unique constraint. No constraint was added.

## Scenario analysis

| Scenario | Current protection/effect | Assessment |
|---|---|---|
| Two different candidates apply concurrently to one job | Each reads the same `applications_count`, increments Java value and saves job. | Application and count are in one DB transaction individually, but no `@Version`/lock/atomic increment on job row is shown. Lost count update is possible. PostgreSQL execution not tested. |
| Same candidate submits twice sequentially | Second request normally sees active application and returns bad request. | Application-level behavior only; no DB uniqueness guarantee. |
| Same candidate submits simultaneously | Both may pass the `exists` query before either insert commits. Partial index is non-unique. | Duplicate active applications and excess counter increment possible. No concurrency test found. |
| Client retries after unknown response | If first commit succeeded, later retry generally gets “already applied”; no idempotent response replay. If first rolled back, retry can create. | Retry is not safely idempotent at the API contract. Sequential duplicate rejected; race can still duplicate. |
| Application created but notification delivery fails | Direct notification is caught/logged; application/history/counter/outbox continue unless joined transaction was marked rollback-only. Event-driven notification is also present on some routes. | Notification can be absent or duplicated; direct notification and event listener have different idempotency handling. |
| Main DB transaction fails after counter update call | Both application and job row update are in the same `@Transactional` DB transaction. | Relational writes should roll back together. Synchronous email/provider or event effects may not roll back. No DB rollback test against PostgreSQL was run. |
| Application withdrawn | Sets status and timestamp and writes history/event. No decrement. | Counter remains as a lifetime submitted count if that is its meaning; wrong if it is intended to count active applications. Meaning unresolved. |
| Application deleted by candidate/admin | Deletes application. History/interviews cascade per schema; no counter decrement. | Count drifts if defined as current rows; no reconciliation found. Company deletion of job FK may set app.job_id null per V68. |
| Job management modifies job while application increments count | Multiple services load/save same `JobPosting`; no observed `@Version`. | A concurrent stale update can conflict or overwrite data depending generated update behavior. No conflict test. |
| Outbox worker retries processed event | Local relay uses claim/retry and delivery outcome; event consumers/webhook delivery can be replayed. | Does not increment application counter on replay: counter increment is inline submit code, not an event consumer. Other event side effects need idempotency. |

## Additional confirmed counter-integrity issue

`RecruiterController.createJob` (`POST /api/recruiter/jobs`) accepts `@RequestBody JobPosting`, has class-level authenticated recruiter/company roles and company recruitment-access validation, then saves the bound entity. It sets company ID and status but does not reset `applicationsCount`. This permits an authorized caller to supply an arbitrary starting count. The behavior conflicts with other creation services, which explicitly initialize to zero, though the intended policy should be confirmed. **Proposed narrow fix for review:** accept a creation DTO that excludes server-maintained counters (or explicitly force `applicationsCount = 0` before save), plus a controller test that submits a nonzero count and observes zero. No code change was made.

## Candidate consistency options (not selected)

1. **Stored counter with atomic update:** use a dedicated `applications_count = applications_count + 1` update in the same transaction and define decrement/reversal rules; protect application duplicates separately with an agreed DB invariant and request idempotency.
2. **Derived count:** compute from authoritative application rows (or a materialized read model) and remove synchronous job-row mutation; evaluate query cost and definition of withdrawn/rejected attempts.
3. **Asynchronous projection:** application outbox event updates a counter projection with idempotent event ID and periodic reconciliation; explicitly accept lag and expose freshness semantics.

Before choosing: define count semantics, reapplication rules, deletion/retention, public display expectations and reconciliation cadence. Do not mix authoritative DB count and independent event updates as dual writers.

## Required tests and PostgreSQL checks

- Add barrier-controlled concurrent tests for same candidate/job and many candidates/same job; assert row count, one active application if policy says so, and expected counter.
- Test duplicate retry/idempotency semantics and withdrawn/rejected reapplication rules.
- Test rollback after application/history/counter/outbox writes and notification failure behavior through Spring proxies.
- Test concurrent job edit/status change during counter increment and the selected optimistic/atomic strategy.
- Test withdrawal and deletion against the chosen count definition and verify reconciliation repairs drift.
- On disposable PostgreSQL, read `pg_indexes`, `pg_constraint`, `pg_trigger`, `pg_class`/partition metadata and deployed schema migration history; inspect the active duplicate index's `indisunique` and predicate; search job-specific triggers and scheduled database jobs. Run concurrent integration tests against PostgreSQL. Do not use production or run destructive DDL.

## Evidence references

`JobApplicationServiceImpl`, `CompanyJobServiceImpl`, `SuperAdminJobServiceImpl`, `SuperAdminModerationServiceImpl`, `CompanyVerificationStatusSynchronizationService`, `RecruiterController`; `JobPosting`; `JobApplicationRepository`; `src/main/resources/schema.sql`; migrations `V45_1`, `V68_1`; tests `JobApplicationLifecycleIntegrationTest`, `JobApplicationServiceTest`, `RecruitmentPipelineIntegrationTest`.

No code or migration changes were made. No focused tests were run as part of this documentation review; production PostgreSQL state remains unknown.
