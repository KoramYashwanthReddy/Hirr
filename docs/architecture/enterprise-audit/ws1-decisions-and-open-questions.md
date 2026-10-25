# WS1 Decisions and Open Questions

**Status:** evidence-backed assessment; no service extraction or build/database change approved. See [bounded-context map](ws1-bounded-context-map.md), [table ownership inventory](ws1-table-ownership-inventory.md), and [transaction and tenant policy map](ws1-transaction-and-tenant-policy-map.md).

## Decisions supported by repository evidence

| Decision | Evidence | Risk if decided prematurely | Required before Module 06? |
|---|---|---|---|
| Keep HirrApp as one modular monolith for now. | One root Maven artifact, one Spring application/context, one JPA persistence unit and one datasource; multiple package import cycles. | Premature extraction creates duplicate writers, inconsistent tenant checks, contract breakage and partially committed workflows. | **Yes.** |
| Retain logical modules and name one owner per aggregate/table. | 294 annotated JPA entities, 295 Spring Data repository interfaces, 66 manual SQL files; shared data plane. | Package names could be mistaken for independent ownership; destructive database split or dual-writer risk. | **Yes.** |
| Do not add broker/discovery infrastructure just to satisfy a module score. | In-process event bus, outbox/inbox, HTTP resolver and gateway forwarding exist; no remote business deployment or broker transport is configured. | New infrastructure adds operational burden without a cross-process use case and may introduce delivery/security failure modes. | **No**, unless candidate service design requires it; contracts and use case needed first. |
| Keep application, pipeline and interview lifecycle together until transaction/write maps are reviewed. | Application and interview import each other; `Interview` maps to `application_id`; status/history operations are transactional. | Split writes can violate lifecycle invariants and break screens/reports. | **Yes** if candidate touches this cluster. |
| Treat auth/company membership as common security authority, not data copied with each service. | Tenant resolution validates active company membership; company/security code imports auth heavily; many modules carry company IDs. | Divergent membership/role copies can permit cross-tenant access or stale access after removal. | **Yes** for any candidate carrying user/company resources. |
| Keep external provider calls outside long DB transactions and make them idempotent. | Payment, calendar, integration and webhook paths have network side effects; relational transaction cannot undo provider action. | Duplicate charges, stale calendar events, missed deliveries or unreconciled states. | **Before extracting those workflows.** |
| Use outbox/inbox as a local durability mechanism; introduce broker only for an actual second process. | Transactional publisher persists outbox and webhook delivery, then uses Spring `ApplicationEventPublisher`; local consumers exist. | Treating in-process event dispatch as distributed delivery can lose or duplicate effects at process boundaries. | **No** for unrelated candidates; **yes** for event-consuming candidate. |
| Do not activate the company onboarding saga as evidence of a distributed workflow. | Persisted coordinator/definition exists, but no normal onboarding application-source call to `startSaga` was found. | Unnecessary orchestration and compensation can complicate a currently local transaction. | **No**, unless a multi-owner workflow is approved. |

## Proposed decisions requiring human approval

1. **Module candidate:** choose one business context only after the ownership map is complete. Possible candidates are externally measured by scaling/release/fault-isolation need; current source evidence alone does not select one.
2. **Logical ownership:** approve authoritative writers for identity/user, company/membership, job/form, application/pipeline, interview/calendar, billing/payment, integration credentials, and audit records. The generated table inventory proposes package-level owners as hypotheses only.
3. **Migration model:** select migration engine/order/checksum policy; current 66 manually named scripts and `schema.sql` need reconciliation, clean baseline, compatibility policy, rollback and restore drill.
4. **Tenant identity:** define canonical user, company and membership IDs, how downstream authorization is evaluated, global-admin audit, background system principal, and tenant propagation for events/HTTP.
5. **Workflow/event contract:** identify a business event with a second process consumer, its schema/version, owner, idempotency, tenant, ordering and replay policy before broker selection.
6. **Payment and provider workflow:** finance/security owners must approve charge/refund idempotency, ledger writer, callback trust, reconciliation and compensation boundaries.
7. **Candidate service deployment target:** choose runtime/network/TLS identity and operational owner before deciding DNS versus registry or gateway shape.

## Conflicting or stale evidence to reconcile

- The prior audit stated 66 manual SQL scripts; the current source scan also counts 66. Their ordering, naming, idempotency and checksums still need verification.
- Documentation in the broader repository describes intended target microservices, service matrices, event catalogs and runbooks. These are design artifacts, not proof of current independent build/deployment or production execution. Treat source/configuration as current truth where they differ.
- The source tree has 265 modified tracked files and 545 untracked entries on `main`, none staged at the initial inspection. We cannot attribute all source to a clean release revision; establish a reviewed commit/tag before migration implementation.
- Candidate profile code is split between `candidate`, `user`, `profile` and `auth.User`; candidate package presence does not establish candidate data ownership.
- Job entities/forms and company job controllers span `jobs`, `company`, and adjacent modules; resolve which aggregate/package owns production job rows and lifecycle transitions.
- Audit's full Java suite and focused test reports are H2/local evidence; they do not prove PostgreSQL, Redis, Docker, browser E2E or production semantics.

## Missing information and blockers

- Complete entity-to-table and SQL reconciliation, including implicit Hibernate table names, schema-only tables, constraints, triggers/views, dynamic SQL, native queries and FK delete rules.
- Per-service-method read/write sets and cross-module repository consumer graph. The generated inventory identifies repository candidates and lexical consumer files but intentionally does not claim a reader vs writer where execution was not proven.
- Exact transaction table sets and propagation for payment/webhook/calendar/provider actions; `ApplicationEventPublisher` commit timing and listener exception semantics for every event path.
- Table/aggregate owner agreement, tenant/data classification, retention/deletion rules, operational SLO/scaling evidence and support/on-call owner for a candidate context.
- Route-by-route authorization and tenant matrix, including async executors/schedulers and internal service identity/TLS.
- Null-tenant and null-resource-company policy: `TenantDataIsolationGuard` currently allows both a null resource company ID and a non-global call with no current tenant; enumerate intended public/global exceptions and prove all other callers fail closed.
- Migration baseline, backup/restore, forward repair, cutover, write-freeze/reverse-reconciliation plan, and disposable PostgreSQL rehearsal.

## Exact questions to resolve before Module 06

1. Which single business capability needs independent deployment now, and what measured release, scaling, fault-isolation or security requirement proves it?
2. Who is the named business/data owner for every table the candidate reads or writes? Which candidate tables have a second writer today?
3. Which services, controllers, scheduled jobs, listeners, repositories, JPQL/native queries and UI routes access those tables?
4. Which operations currently update multiple contexts in one transaction? Which invariants must remain atomic after extraction?
5. What is the candidate's authoritative tenant key and user/membership source? What proves permission to access each company resource after the call crosses a process boundary?
6. Which routes/events must remain compatible with existing JavaScript clients and provider callbacks during rollout?
7. How will data be initialized, backfilled, validated, cut over, restored and reconciled without dual authoritative writers or lost/duplicated updates?
8. Which external calls require idempotency, retries, event outbox, inbox dedupe, or operator repair? What is the failure owner and SLO?
9. How will the candidate build and test independently without booting unrelated contexts, and what remains shared library code versus a versioned contract?
10. Which platform gives stable network identity, TLS/mTLS, secret rotation, logs/traces/metrics, health checks, rollback and on-call support?
11. Which migration tool/process will own the schema history and verify fresh install, upgrade and recovery against PostgreSQL?
12. Which user/security/data owners approve tenant semantics, API/event compatibility, migration and rollback risks?

## WS1.1 verification addendum (2026-10-22)

This addendum preserves the decisions below and records source-backed verification for the tenant guard and candidate application submission. See [tenant isolation verification](ws1-tenant-isolation-verification.md), [workflow ownership trace](ws1-workflow-ownership-trace.md), and [extraction risk assessment](ws1-extraction-risk-assessment.md).

### Resolved findings

- `TenantDataIsolationGuard` is fail-open as a helper for null resource owner and a non-global caller with no tenant context. Its only production integration found is `CacheAsideService`; that dependency is optional, null owner skips the check, and no production call sites of the cache service were found. Therefore this review finds a **latent unsafe abstraction, not a confirmed reachable production authorization gap**. Do not make the guard-only test result equivalent to route exploitability.
- The selected application submit endpoint is authenticated. Controller passes the principal username; service resolves that user, obtains company ID from the persisted job, and validates a requested resume against the same user. Candidate eligibility is not hiring-company membership, so this workflow is intentionally cross-company/global-to-published-job and does not call the tenant guard.
- `JobApplicationServiceImpl.applyForJob` is transactional and writes `job_applications`, `application_status_history`, and `job_postings.applications_count`; the required transactional outbox call joins the transaction. Notification/provider and cache behavior require the qualifications in the workflow trace.
- `job_postings` is demonstrably shared: application increments it, while company and super-admin job services also write the same entity/table. The application entity and schema also couple application to interview through cascade/orphan removal and an interview FK with `ON DELETE CASCADE`.
- The application submission path is **not ready for extraction** on current evidence. This refines the earlier “candidate not yet selected” position: it is useful as a high-coupling trace, not an approved service candidate.

### Newly explicit questions / required follow-up evidence

- Define the `CacheAsideService` contract before any production caller uses it for tenant-owned data: shared/global vs tenant resource access, mandatory owner ID, missing-tenant behavior, and global-admin audit.
- Reconcile the actual deployed PostgreSQL catalog and every migration against the inspected `schema.sql`; specifically verify application uniqueness and job counter concurrency. V68's active duplicate index is non-unique, and `JobPosting` has no observed `@Version`; this is a concurrency risk, not a confirmed production duplicate/lost-update incident.
- Confirm whether optional dynamic form service absence is permitted in any runtime profile; otherwise a request could bypass dynamic form validation.
- Specify whether both `job_application.submitted` envelope and legacy `APPLICATION_STATUS_CHANGED` publication are intentional, and establish listener/webhook side effects, PII minimization, retries and deduplication.
- Name the authoritative owner and consistency model for `job_postings.applications_count`; trace its readers/reconciliation and all writes before considering service separation.
- Confirm current runtime call paths, deployment revision, live database constraints, transaction/listener configuration, and route-level security tests. This review is from a dirty working tree and lexical source search; it does not establish production runtime reachability.

The phase sequence is unchanged. This addendum does not authorize Module 06 or application/database extraction.

## WS1.2 application, pipeline, interview and counter addendum (2026-10-22)

This addendum records the expanded lifecycle/counter trace in [application lifecycle ownership review](ws1-application-lifecycle-ownership-review.md), [job counter consistency review](ws1-job-counter-consistency-review.md), and [pipeline/interview boundary review](ws1-pipeline-interview-boundary-review.md). Prior WS1 and WS1.1 evidence remains intact.

### Verified findings

- **Candidate status authorization gap:** `ApplicationPipelineController.PATCH /api/applications/{id}/status` calls `ApplicationPipelineServiceImpl.updateStatus`. The service proves record ownership via `findByIdAndUserId`, then accepts recruiter lifecycle targets such as SCREENING, OFFER, HIRED, and REJECTED without checking the actor's role. The controller has no method/class `@PreAuthorize`; the security filter only requires authentication. A candidate can call valid transitions sequentially to self-promote to HIRED. Proposed narrow role-aware fix and regression scenarios are documented; no source change was made, per task instruction to stop for review before code changes.
- **Job counter input integrity gap:** `RecruiterController.createJob` binds a full `JobPosting` JSON body and saves it after setting company/status without resetting `applicationsCount`. This contrasts with company and super-admin creation services, which set it to zero. An authorized recruiter can choose a forged initial count. Proposed DTO/server-set counter fix and test are documented; no source change was made.
- `JobApplicationServiceImpl.applyForJob` is the only discovered application-count incrementer. Withdrawal, rejection, candidate/admin deletion and legacy free-form application creation do not update/decrement the counter. V68 creates a partial lookup index on `(job_id,user_id)`, but it is non-unique; sequential duplicate prevention is application logic and concurrent duplicate submissions are not DB-enforced by the inspected migration.
- `JobPosting` is written by company job service, recruiter controller, super-admin job service, moderation, verification synchronization, and application submission. It has no observed `@Version`; multiple methods update fields on the shared row. There is no counter trigger, atomic SQL increment or scheduled reconciliation found in repository source.
- Application status has multiple route/service transition maps. Recruiter status service, candidate pipeline service, recruitment pipeline stage movement, and admin shortcuts differ in allowed transitions, history/event/notification effects, and validation. `RecruitmentPipelineServiceImpl` does not enforce a complete adjacency graph; `JobApplicationServiceImpl`/`ApplicationPipelineServiceImpl` do. Interviews require parent application status INTERVIEW but interview completion does not directly advance application status in the inspected code.
- Interview and Calendar are directly coupled by service calls, entity links and calendar-row writes. Interview mutations, history, calendar records and local outbox/event work share transactions; provider calendar/meeting calls can execute within the same service transaction and are not reversible by DB rollback.

### Updated blockers and review gate

- Review and approve the minimal authorization correction for candidate status mutation and test candidate vs recruiter/admin actor boundaries before changing source.
- Review and approve server ownership of `applicationsCount` and harden `RecruiterController.createJob` request binding; test that clients cannot supply counter values.
- Define counter semantics (all submitted attempts, active applications, or unique candidates), reapplication behavior after WITHDRAWN/REJECTED, and delete/retention behavior before deciding whether to add any unique constraint or decrement/reconciliation mechanism.
- Consolidate status transition policy and state-history/event contracts only after product roles/permissions are agreed; preserve candidate withdrawal and avoid implicitly treating candidate-owned status as recruiter action.
- Reconcile deployed PostgreSQL constraints, triggers and migration state; execute concurrency/rollback tests against disposable PostgreSQL before claiming DB guarantees.

No phase sequence change is justified: WS1 ownership/security decisions still gate Module 06. No code changes were made in WS1.2. At task start the branch was `main`; `git status --short --untracked-files=all` reported 1,016 entries, so this worktree cannot establish a clean release baseline.

## WS1.3 authorization and counter hardening update (2026-10-22)

The previously open WS1.2 code findings were addressed in [WS1.3](ws1-3-authorization-and-counter-hardening.md): `ApplicationPipelineServiceImpl.updateStatus` restricts the candidate-owned status route to `Role.USER` withdrawal, and `RecruiterController.createJob` sets `applicationsCount` to zero. The recruiter update path and company/Super Admin DTO paths were reviewed and preserve server-maintained counts. Focused service, HTTP integration, company counter, lifecycle, and persistence coverage passed: 77 tests, 0 failures/errors/skips, using H2 with Redis disabled.

The broader Java test suite passed: 4,622 tests, 0 failures, 0 errors, 3 skipped under H2 with Redis disabled. The fixes do not resolve counter concurrency, null-company tenant semantics, or the product decision on candidate reopening. Counter semantics and PostgreSQL validation remain gates; Module 06 is not ready to begin.

## WS1.4 counter consistency and PostgreSQL verification update (2026-10-22)

The [WS1.4 audit](ws1-4-counter-consistency-and-postgresql-verification.md) traced application creation, lifecycle, deletion, job writes, stored-counter readers, SQL schema, and the V68 index. The sole explicit increment remains `JobApplicationServiceImpl.applyForJob`; it uses an entity read/modify/save in a transaction. Application reopen and hard delete do not adjust the count; reapplication after WITHDRAWN/REJECTED can create a new row. These facts do not establish a canonical metric definition. Concurrent same-job increments can be lost, and concurrent same-candidate requests can create multiple active rows because the V68 partial index is not unique.

No PostgreSQL client/container or disposable database was available. No database was contacted and no test was run for WS1.4. H2 results from WS1.3 are not PostgreSQL evidence. Do not add a unique constraint, trigger, optimistic version, or counter repair until the product defines terminal/reopened/deleted/reapplied record treatment and the deployed PostgreSQL migration state is verified.

**Decision required at WS1.4:** select the counter population and lifecycle rules, name its authoritative writer and API meaning. Module 06 remains NO-GO pending approval and PostgreSQL verification.

## WS1.5 counter implementation update (2026-10-22)

The user approved cumulative successful job submissions, retaining a durable ledger through hard deletion, and replaying the original result for matching idempotency keys. Implementation now serializes submissions on the job row, records each successful application and count increment in one transaction, persists a key/request hash ledger without application/user/job foreign keys, and accepts optional idempotency keys on both submission routes. The manual V74.1 migration seeds one baseline per existing job using the greater of stored count and linked rows; this cannot reconstruct deleted history or validate prior forged values.

Focused H2 verification passed, including HTTP same-key replay and service behavior. PostgreSQL tooling/service was unavailable, so migration execution, row-lock concurrency, and rollback have not been verified. Ledger retention/privacy policy and historical baseline review also remain open. See [WS1.5 implementation report](ws1-5-counter-consistency-implementation.md). EA-15 is partially remediated; Module 06 stays NO-GO until disposable PostgreSQL verification and remaining data-governance review are complete.

## WS1.6 PostgreSQL verification update (2026-10-22)

The [WS1.6 verification](ws1-6-postgresql-migration-and-concurrency-verification.md) confirmed that no verified disposable PostgreSQL environment was available. V74.1 was inspected but not applied; H2 results do not verify PostgreSQL DDL, row locks, concurrency, migration repeatability, or transactional rollback. Focused idempotency regressions passed. The broad H2 suite completed 4,622 tests across 544 Surefire reports with 0 assertion failures, 2 errors, and 3 skipped; it exited 1. Both errors were `UnauthorizedException` in `PremiumSecurityAndAbusePreventionTest`. Six direct-PostgreSQL classes were excluded because their target databases were not verified disposable.

WS1.6 found that the shared API idempotency record set a 24-hour expiration but did not enforce it and had no cleanup caller. The service now expires response snapshots on access and runs hourly cleanup; the intended 24-hour cache window is unchanged. The durable application-submission ledger remains indefinitely retained and still needs an approved privacy/retention policy. EA-15 remains partial; Module 06 remains NO-GO pending disposable PostgreSQL verification, baseline review, and data-governance decisions.

## WS1.7 regression and PostgreSQL readiness update (2026-10-22)

The two WS1.6 errors were `UnauthorizedException`s in `PremiumSecurityAndAbusePreventionTest` before entitlement evaluation. Both methods passed alone and the full class passed alone. The tests installed authentication by mutating the current holder context but did not reset/clear it across methods. WS1.7 now installs a fresh context before each test and clears it afterward; test expectations and application authorization behavior are unchanged. The affected class passed 21/21, five related billing security classes passed 99/99, and the broad H2 suite passed 4,622 tests with 0 failures/errors and 3 skipped. Six direct-PostgreSQL classes (27 declared test methods) were intentionally not run.

WS1.7 found remaining idempotency policy/verification gaps: the exact expiry boundary has no fixed-clock test; cleanup's repository is scoped to the API cache table but deletes every expired status, not only completed response snapshots; concurrent cleanup/access behavior and scheduler error alerts are not integration-tested; and timestamp-without-time-zone values use the local JVM clock. The durable ledger retains numeric user/job/application identifiers and stable hashes indefinitely with no approved retention/erasure policy. After cache expiry, hard-deleted applications return not found rather than the original response, and the ledger key scope allows cross-job key reuse after the shared cache expires. These semantics require product/privacy-owner decisions; WS1.7 did not delete ledger history or change the 24-hour policy.

No Docker/PostgreSQL binaries or Testcontainers setup were available. V74.1 was not applied and no database was contacted. The safe PostgreSQL verification steps are documented in [WS1.7](ws1-7-regression-and-postgresql-readiness.md). EA-15 remains partial; Module 06 remains NO-GO.

## WS1.8 idempotency and ledger decisions still open (2026-10-22)

WS1.8 now tests the 24-hour cache at `expiry - 1ns` and exactly at expiry using a fixed clock. H2 repository coverage verifies that cleanup deletes expired PENDING, FAILED, and COMPLETED API records, including equality with the cutoff, while retaining a later expiry. Cleanup is hourly by default and transactional, but has no dedicated failure metric or alert. Whether PENDING/FAILED rows should be retained remains undecided.

The API cache identity is normalized key + operation + actor email and includes target job/request only in its hash. The durable ledger identity is job + applicant ID + SHA-256 key hash. As a result, a cross-job reuse conflicts during the cache TTL but may create a new submission after expiry. After hard deletion, exact cache replay is possible only while the 24-hour response snapshot remains; after expiry the ledger cannot reconstruct the deleted application and submission returns not found. Product must approve stable key scope and post-delete outcome. Privacy/product/legal owners must also approve ledger identifier/hash retention and erasure; WS1.8 records a proposal but sets no duration and deletes no ledger history.

Focused H2 tests passed (47 tests, no failures/errors/skips); the broad H2 run passed 4,599 tests with no failures/errors and 1 skipped across 539 reports. Six direct PostgreSQL classes (27 test methods) were excluded because they use fallback connection settings and some create/drop tables; an explicitly disposable host/database must be supplied and verified before running them. V74.1 remains unapplied. See [WS1.8](ws1-8-idempotency-contract-and-postgresql-readiness.md). EA-15 is still partial; **Module 06 remains NO-GO**.

## WS1.9 recruiter ownership decision (2026-10-22)

For recruiter application operations, tenant identity must come from persisted `JobApplication.jobId` → job company or persisted `JobApplication.companyId`; when both are present they must agree. Free-text company/job labels and the recruiter’s first/default company are not ownership evidence. The existing company access policy remains authoritative for company approval, actor status, and membership. Missing or inconsistent ownership fails closed for recruiters. Manual applications with a persisted company ID and no job remain supported when that company passes the existing policy. Explicit role-protected administrative routes retain their existing access.

WS1.9 implements this contract across the inspected application detail/list/status, interview, and recruitment-pipeline paths. Nine HTTP tests plus related application, pipeline, and admin tests passed: 73 focused tests, no failures/errors/skips. The broad H2 suite passed 4,614 tests with no failures/errors and 1 skipped (546 Surefire reports); that broad run preceded the two supplemental focused cases. No PostgreSQL connection or migration was used. Unowned legacy manual records remain inaccessible to recruiters pending a trusted ownership workflow. This closes EA-16 for the covered paths, not the broader exhaustive route review EA-04. **Module 06 remains NO-GO** because other mandatory readiness gates remain open.

## Readiness decision

The current evidence is **not strong enough to begin Module 06**. It is sufficient to retain named package areas as modular-monolith modules and identify high-coupling clusters. It is not sufficient to certify any package as an independent service or to name a database owner for every row.

The single safest next implementation task after WS1 review is to establish a reviewed ownership/call graph for one candidate context: service method → repository/table read/write → transaction → tenant authorization → event/provider effects. Do not start that implementation automatically; the context and owner must first be selected and approved.
