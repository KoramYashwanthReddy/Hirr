# Phase 1 — Architecture Dependencies and Remediation Plan

**Date:** 2026-10-22  
**Basis:** Live source/configuration review and the [40-module verification matrix](platform-verification-matrix.md).  
**Decision:** establish ownership and contracts before changing runtime topology. Keep HirrApp as a modular monolith during this work. Do not add service modules, a discovery product, a broker, or new saga flows until a bounded context and a real cross-process requirement are approved.

## 1. Current architecture evidence

- **Build/runtime:** branch `main`; one root Maven artifact (`com.hyrrapp:hyrrapp`), Java 21, one `HyrrAppApplication`, one executable JAR and one backend image definition. No Maven reactor or independently deployed business service is present.
- **Business boundaries:** packages separate business capabilities, but share one Spring context, security context, JPA persistence unit, transaction manager, datasource and release. Existing package boundaries are useful design seams, not independent service boundaries.
- **Data:** `application*.yaml` configures one PostgreSQL datasource. `schema.sql` and 66 manually named SQL files describe a shared schema. Entity/repository/FK ownership and cross-domain writes have not been completely mapped. Outbox/inbox and saga tables are part of this shared database.
- **Internal HTTP:** `InternalServiceEndpointResolver` supports explicit URLs, `hirrapp-{service}:8080` DNS convention in prod/staging and localhost fallback. `InternalRestClientFactory` sets connect/read timeouts and maps errors. Its interceptor propagates internal key, caller name, tenant, correlation and `traceparent`; `InternalServiceSecurityFilter` checks the shared internal key on `/internal/**`. `GatewayForwardingService` is the only production `createClient` caller found. Gateway route defaults target `local`; no remote business service was found in deployment config. No service registry product is configured.
- **Gateway:** `GatewayRouteRegistry`, route/security metadata, header sanitization and forwarding are implemented inside the backend process. It can represent remote destinations, but current deployment has no separate edge gateway or service targets. This is an in-process gateway capability, not independent gateway deployment evidence.
- **Messaging:** `EnterpriseEventBus` provides local subscriber dispatch, bounded executor-based async dispatch, post-commit dispatch, retry/idempotency/quarantine and event observability. The database outbox/inbox adds durable records, claim leases and deduplication; publishers currently dispatch to Spring listeners and webhook delivery. No Kafka/RabbitMQ or other independently deployed broker transport is configured.
- **Saga:** `DefaultSagaCoordinator` persists instances/steps/events, runs steps with compensation, leases and a scheduled stalled-saga recovery sweep. `CompanyOnboardingSagaDefinition` defines six steps and `DistributedSagaOrchestrationTest` exercises orchestration behavior. The only `startSaga` call sites in application source are the coordinator declaration/implementation; ordinary company onboarding does not call it. `SuperAdminSagaController` exposes metrics/list/detail/retry/cancel/compensate, not business saga initiation. This is a durable orchestration foundation, not an active cross-service business transaction.
- **Contracts/compatibility:** API DTOs, `/api/v1` routes, webhook signatures/versioning, `EventEnvelope` metadata (event/schema, aggregate, tenant, correlation, causation) and gateway route aliases provide useful contract components. A complete API/event catalog, compatibility guarantees, independent consumers and data cutover/rollback procedure are not established.
- **Tests and environment:** prior full Maven result is 4,631 tests, 0 failures/errors, 3 skipped (H2 PostgreSQL mode, Redis disabled); JS result is 380 passed. These tests do not establish PostgreSQL/Redis/broker/container behavior. Docker, `psql`, and `redis-cli` were unavailable. Module 39/40 tests include literal/mock checks and are not deployment certification.
- **Working tree:** current inspection on `main` found 265 modified tracked files and 545 untracked entries, none staged. Provenance is unclear; preserve the state and do not use it as a clean release baseline.

## 2. Confirmed architectural gaps and test defects

1. **No independent service build/release boundary (Module 06).** A single POM/JAR/image prevents independent compile, test, version and deployment gates.
2. **No service-owned database boundary or managed migration history (Module 13).** Shared JPA repositories/schema and manually named SQL scripts mean service extraction would otherwise retain cross-service table access or create dual-writer/data-loss risk.
3. **Messaging does not cross a process boundary today (Module 15).** Async event bus and outbox/inbox exist, but there is no configured broker adapter/deployment or independently running consumer. The implementation is more than “no event bus,” but it does not meet broker-backed distributed delivery needs.
4. **Service communication is scaffolded, not a deployed mesh (Module 08).** DNS/config resolution, HTTP client, auth and tenant/correlation propagation exist. Remote use is currently only reachable through the gateway code path; default routes are local and no independent service is declared. Production convention returns plain HTTP DNS URLs. Shared-key plus caller-name headers do not by themselves prove unique service identity or mutual authentication.
5. **Gateway is co-deployed (Module 09).** Remote forwarding is implemented, but there is no independent edge/gateway deployment, and current routes default to local. Do not replace it with another gateway product without a routing/security requirement.
6. **Saga infrastructure is present but no business initiation path is wired (Module 17).** Persistence, recovery and compensation code exist; no application-source caller starts the company-onboarding saga through normal onboarding. Tests do not demonstrate recovery against PostgreSQL, multiple processes or provider side effects.
7. **Saga runtime controls are only partly connected.** `SagaProperties` declares `enabled`, `pollIntervalMs`, retry backoff and retention settings. `DefaultSagaCoordinator` uses lease duration and max attempts, but the recovery worker has a fixed 30-second `@Scheduled` delay, and the declared `enabled`/poll interval/backoff/retention properties are not read there. This is a configuration-contract defect unless those fields are intentionally reserved; verify intended semantics and add property-driven tests before enabling the worker in a real distributed deployment.
8. **Contracts and legacy safety are incomplete (Modules 04/05).** No single compatibility inventory links current role-based UI calls, routes/DTOs, auth, events, and rollback semantics.
9. **Module 39/40 tests overstate their names.** Deployment/readiness assertions use local literals, mocks or file-content checks rather than reading live application configuration or running the packaged service. Replace these tests before treating them as deployment/go-live gates.

These are architecture/readiness defects, not evidence that the existing candidate/company/billing workflows are broadly broken. The green local suites remain useful for the configured code paths.

## 3. Findings that still need verification

- Complete producer/consumer, direct service/repository call and entity read/write map, including JPQL/native queries and all manual SQL scripts.
- Whether any current cross-domain workflow actually needs a distributed transaction. With one process/shared database, local ACID transactions are the default. External provider calls and independently persisted side effects may need idempotent workflows, but no extraction alone justifies a generic saga.
- Whether the gateway's remote forwarding path is reachable under production `SecurityConfig`, route configuration, header sanitization and tenant membership validation.
- Internal service identity semantics: caller header trust, shared-key rotation/scope, `/internal/**` authorization, TLS requirement, endpoint URL validation and prevention of tenant-header trust without authorization.
- Outbox/inbox transaction atomicity, claim-lock correctness, retry ordering, schema compatibility and failure behavior against PostgreSQL. Existing unit/H2 tests do not establish these production properties.
- Company onboarding saga persistence/compensation against real service methods, serialized context safety, restart recovery, fencing, duplicate execution and manual intervention.
- Intended runtime semantics for `SagaProperties`: determine whether `enabled`, configured polling interval, retry backoff and retention should control coordinator behavior, then test the chosen contract (including disabled scheduling and property-bound delay) rather than relying on defaults or literals.
- The order/checksum/idempotency of 66 SQL scripts and a supported upgrade/rollback strategy. Do not run them against production or user data as part of this plan.
- Browser/API contract completeness and whether existing smoke scripts are safe and isolated for execution.

## 4. Module dependencies and implementation order

| Order | Workstream / modules | Depends on | Decision gate |
|---:|---|---|---|
| 1 | Bounded contexts, dependency graph, transaction and tenant ownership — 02/03 | Current repository and domain-owner review | Named owners, allowed dependencies, entity/table writers, business invariants and one candidate boundary are agreed. |
| 2 | WS1.2 confirmed lifecycle authorization and server-owned counter remediation | Review/approve the documented findings; agree candidate status and counter semantics | Before Module 06, add actor-aware authorization for candidate status mutation and prevent client-supplied `applicationsCount`; verify candidate/recruiter/admin boundaries and that the create-job endpoint cannot set the counter. No remediation was implemented in WS1.2. |
| 3 | Build architecture — 06 | Workstream 1 plus WS1.2 security/data correctness gate | One candidate service has stable code/data ownership and a reason to deploy independently; otherwise retain one POM. |
| 4 | Data ownership and migration — 13 | Workstreams 1–3 | Single-writer plan, baseline/forward migration, backfill validation, rollback/reconciliation and backup/restore are proven. |
| 5 | API/event contracts and compatibility — 04/05 | Workstream 1; stable owner/data contract | Versioned route/event schemas, auth/tenant propagation and old-client compatibility tests are accepted. Prepare before network split. |
| 6 | Communication, gateway and discovery — 08/09/12 | Build boundary + contracts + identity policy | Choose explicit platform DNS or registry based on actual hosting; verify TLS, service auth, timeouts, correlation and error mapping. |
| 7 | Messaging and outbox/inbox — 15/16 | Event contracts + owner database + a cross-process consumer need | Select transport and delivery guarantees; verify durable publish, dedupe, retry, DLQ/replay and ordering on PostgreSQL/broker. Until then retain current in-process bus/outbox. |
| 8 | Saga/compensation — 17 | At least one real workflow crosses independent transactional owners | Define steps, idempotency, compensation/manual intervention and crash recovery; activate only via the business entry point after end-to-end tests. |
| 9 | Deployment and end-to-end verification — 39/40 | Selected service, owned data, contracts, auth and operations | Independently build/deploy/rollback and run browser/API, security, DB, Redis, messaging and recovery acceptance in isolated production-like infrastructure. |

Domain ownership must precede choosing services. Build structure is not itself an extraction. Service discovery and a broker are not prerequisites for a single deployable monolith; DNS or explicit configuration and in-process events may be sufficient until process boundaries exist. Saga work follows the same rule: no distributed participant boundary, no default need for distributed transaction orchestration.

## 5. Recommended workstreams and acceptance criteria

### WS1 — Boundary, dependency, data and transaction map

**Scope:** Modules 02/03, supported by Modules 12/13. No business behavior change.

**Likely evidence/files:** `src/main/java/com/hyrrapp/modules/**` services/repositories/entities/controllers; `src/main/resources/schema.sql`; `src/main/resources/db/manual/*.sql`; `SecurityConfig`; company membership/tenant policies; current component and ownership audits.

**Deliverables:** context map; source-to-source call/dependency graph; per-entity/table read/write owner and FK list; important transaction boundaries; API/event producers/consumers; tenant/auth ownership; deployable component map; candidate extraction and rejected candidates with reasons.

**Acceptance:** every table has one proposed writer; cross-context calls and shared transactions are enumerated; no package is called a service absent an artifact/process/deploy boundary; critical tenant and lifecycle invariants have named owners; at most one candidate is recommended and it has a measurable reason.

### WS2 — Conditional build boundary

**Scope:** Module 06, only after WS1 accepts a candidate.

**Likely files:** root `pom.xml`; future `services/<candidate>/pom.xml`; shared build conventions and CI workflow. Do not move application packages merely to make a Maven reactor look complete.

**Acceptance:** root and candidate build independently; candidate tests do not require the entire monolith context unless explicitly justified; artifact/version/configuration are independent; CI builds/tests both and the existing app behavior remains contract-compatible. No service module is created before the candidate gate passes.

### WS3 — Data ownership and safe migration

**Scope:** Module 13; depends on WS1/WS2.

**Likely files:** entity/repository ownership, `schema.sql`, 66 manual scripts, migration configuration/CI, and one candidate service's datasource. Inventory first; no SQL rewrite in this planning phase.

**Migration/rollback controls:** establish a clean schema/data baseline; checksum and order migrations; use expand-and-contract compatible schema changes; keep one authoritative writer; backfill with counts/checksums and tenant/privacy validation; use CDC/outbox or a bounded write freeze for cutover, not uncoordinated dual writers; test reverse routing plus reconciliation before cutover. If writes reach a new database, rollback requires reverse replication/events or write freeze and reconciliation, not simply switching the gateway back.

**Acceptance:** repeatable fresh install and upgrade on disposable PostgreSQL; migration failure/forward recovery; data parity and constraints verified; backup/restore and rollback/reconciliation rehearsed; application returns to old routing without lost/duplicated writes.

### WS4 — API/event contract and compatibility baseline

**Scope:** Modules 04/05, prepared before remote communication.

**Likely files:** controllers/DTOs under `modules/**`, `GatewayRouteRegistry`, static `src/main/resources/static/app/**` API clients, `EventEnvelope`, webhook/event schemas and Java/JS contract tests.

**Acceptance:** route/method/payload/status/error/auth matrix covers affected UI roles; event name/version/schema/tenant/correlation/causation/idempotency and owner are explicit; older client compatibility is tested; no changes to routes, frontend contracts, auth semantics or configured Free/Premium/Pro prices without a separate approved requirement.

### WS5 — Internal communication, gateway, discovery and observability

**Scope:** Modules 08/09/12; only after an independent service target exists.

**Likely files:** `common/communication/**`, `gateway/**`, correlation/tenant filters and `SecurityConfig`; deployment DNS/config.

**Acceptance:** a real caller uses the resolver against a disposable target; route and tenant authorization reject unauthorized requests; authenticated service identity cannot be spoofed by caller headers; internal TLS/secret rotation are exercised; timeouts/error mapping/trace fields are verified; routing preserves legacy URLs. Choose platform DNS if it supplies stable service names; adopt a registry only if target platform needs dynamic registry semantics.

### WS6 — Messaging and event reliability

**Scope:** Modules 15/16; defer broker selection until an event crosses a process boundary.

**Likely files:** `common/event/**`, `modules/automation/**`, `modules/eventbus/**`, webhook delivery, outbox/inbox migrations, scheduler/worker and CI infrastructure.

**Acceptance:** domain write and outbox row commit atomically; relay claims are safe across workers; event ID/version/schema and tenant are stable; consumer inbox deduplicates; retry/backoff/DLQ/replay and poison events are operable; crash-after-commit and publish-timeout scenarios recover on PostgreSQL plus selected broker. With no distributed consumer need, acceptance is to document current in-process semantics and keep it simple.

### WS7 — Saga orchestration

**Scope:** Module 17; only if WS1/WS3 identify a multi-owner workflow.

**Likely files:** `common/saga/**`, `CompanyOnboardingSagaDefinition`, company onboarding entry points, schema/manual saga migration, admin controller and integration tests.

**Acceptance:** business entry point starts saga with authorized tenant/actor; each step persists idempotently; process restart resumes from durable state; compensation is correct and safe; failed compensation reaches visible/manual intervention; multi-worker lease/fencing is verified; declared runtime properties have defined and tested behavior; real provider side effects are stubbed/sandboxed. Do not add a generic saga for steps that share one transaction/database.

### WS8 — Deployment and go-live verification

**Scope:** Modules 39/40 after prior gates.

**Likely files:** Dockerfile, Compose/CI, health/readiness, secrets, smoke/browser scripts, PostgreSQL/Redis/broker definitions and runbooks.

**Acceptance:** test assertions read actual config rather than local literals; secret values come from explicit CI/deployment inputs; image builds/runs non-root; PostgreSQL migrations and Redis behavior are tested; readiness/liveness are exercised; browser role journeys run against isolated data; rollback/restore, alerts and operations ownership are demonstrated. CI workflow status and Docker runtime must be observed, not inferred from YAML/test names.

## 6. Security and compatibility risks

- **Service identity:** a shared internal key and caller-name header can authenticate a key holder but do not necessarily prove a unique service identity. Define key scope/rotation and caller authorization; reject unauthorized caller/tenant combinations.
- **Transport:** production DNS resolution currently returns `http://...`; determine whether the platform supplies an authenticated encrypted mesh or configure HTTPS/mTLS. Do not forward raw credentials or untrusted tenant headers.
- **Gateway:** only forwards an allowlist of request headers, but verify path traversal/encoded path behavior, forwarded host/IP trust, auth before remote forwarding and error payload compatibility.
- **Data:** no second writer until ownership, migration ordering, tenant partitioning, PII retention and reconciliation are proven. Preserve audit history and soft-delete/privacy behavior.
- **Events:** schema evolution, delivery duplicates, ordering, stale replay and tenant propagation can change application/billing side effects. Preserve current route and plan behavior.
- **Saga:** a compensation is a new business action, not a database rollback; irreversible communications/payment actions need explicit treatment and operator visibility.
- **Working tree:** 810 pre-existing changed/untracked entries at inspection make it unsafe to attribute current source state to a clean revision. Baseline review is a gate before a production migration branch.

## 7. Controlled implementation in this phase

At the original phase-plan review, no Java, frontend, SQL, configuration, dependency or deployment code was changed. The subsequent WS1.5 code and schema work is recorded in the WS1.5 update below. Adding service infrastructure or wiring the company onboarding saga remains premature: authoritative table ownership and a workflow that crosses independent services are not established. The live matrix contains 36 PARTIAL, 2 FAIL and 2 BLOCKED modules at the earlier review snapshot.

The first implementation task after architecture agreement is **WS1: produce and review the bounded-context/read-write/transaction/tenant dependency map**, not create service scaffolding.

## 8. Verification actually executed

- Prior full Maven run: 4,631 tests, 0 failures, 0 errors, 3 skipped, 544 Surefire reports; H2 with Redis disabled. It does not verify PostgreSQL, Redis, broker or production behavior.
- Prior local JavaScript suite: 380 passed, 0 failed; no browser session was run.
- Focused Maven command `-Dtest=InternalServiceCommunicationTest,ApiGatewayArchitectureAndRoutingTest,EventBusAndMessagingPlatformTest,TransactionalOutboxAndInboxReliabilityTest,DistributedSagaOrchestrationTest test` exited 0: **65 tests, 0 failures, 0 errors, 0 skipped** (11 + 13 + 10 + 18 + 13 respectively). These tests exercise configured/local mechanisms, not independent remote services or production dependencies.
- Docker, `psql` and `redis-cli` are unavailable; Docker build, PostgreSQL/Redis runtime, broker, production secrets and operational recovery remain blocked.

**Focused architecture tests:** passed, 65/65.

## WS1.4 gate update (2026-10-22)

The [WS1.4 counter audit](ws1-4-counter-consistency-and-postgresql-verification.md) confirms that the job application counter is still an unresolved data invariant. Application submission performs a transactional entity read/modify/save increment, but application reopening/deletion and reapplication rules do not define a single count meaning. V68's active duplicate lookup index is non-unique, and PostgreSQL concurrency/deployed schema state were not verified because no disposable PostgreSQL environment was available.

**Gate:** Module 06 remains NO-GO. Resolve the count definition and lifecycle policy with the product owner, verify the supported migration order/catalog in disposable PostgreSQL, and test the selected write strategy under concurrent submissions before considering ownership/extraction. This does not change the modular-monolith recommendation or authorize a service module.

## WS1.5 implementation update (2026-10-22)

The product decision gate is resolved: `applications_count` is cumulative successful submissions, hard-delete history is retained in a durable ledger, and matching idempotency-key retries replay the original result. WS1.5 implements a per-job pessimistic lock, same-transaction counter/ledger/application writes, optional request idempotency on both application routes, a V74.1 manual baseline migration, and H2 regressions. Focused tests passed. PostgreSQL migration and concurrency verification remain unrun because no disposable PostgreSQL environment or client was available; historical baseline accuracy and ledger retention/privacy policy remain review items. EA-15 is partially remediated. Do not promote the count behavior to a PostgreSQL-verified guarantee or begin Module 06 until those gates are closed.

## WS1.6 PostgreSQL verification update (2026-10-22)

WS1.6 inspected the V74.1 SQL/entity mapping and submission/idempotency path and ran focused H2 tests plus a broad H2 suite excluding six direct-PostgreSQL integration classes. The broad suite completed 4,622 tests in 544 Surefire reports: 0 assertion failures, 2 `UnauthorizedException` errors in `PremiumSecurityAndAbusePreventionTest`, and 3 skipped; Maven exited 1. See the [WS1.6 report](ws1-6-postgresql-migration-and-concurrency-verification.md) for exact command and exclusions. No disposable PostgreSQL service/client was available; the migration was not applied and PostgreSQL locking/concurrency/rollback remain unverified. H2 does not close this gate.

WS1.6 also fixed the shared API idempotency cache's mismatch with its declared 24-hour expiry by enforcing expiry on access and scheduling hourly cleanup. The durable submission ledger's retention/privacy policy and historical baseline accuracy remain open. Module 06 remains NO-GO.

## WS1.7 regression and PostgreSQL readiness update (2026-10-22)

WS1.7 traced the two broad-run billing security errors to test context isolation. Fresh `SecurityContext` setup plus `@AfterEach` cleanup in `PremiumSecurityAndAbusePreventionTest` preserves fail-closed application behavior and the test expectations. The class passed 21/21; related billing security tests passed 99/99; and the broad H2 suite completed 4,622 tests, 0 failures/errors, 3 skipped, Maven exit 0. Six direct-PostgreSQL classes (27 declared methods) remained excluded because their target DBs were not verified disposable. See the [WS1.7 report](ws1-7-regression-and-postgresql-readiness.md).

The review identified unresolved expiry boundary/clock tests, cleanup behavior for expired non-completed records, lack of cleanup race/alert integration coverage, permanent ledger identifier/hash retention, and key/replay semantics across the 24-hour expiry and application deletion. Do not silently alter the approved TTL or erase durable history; obtain product/privacy decisions and close those tests on disposable PostgreSQL. No PostgreSQL client/container was available and V74.1 remains unapplied. **Module 06 remains NO-GO.**

## WS1.8 idempotency and PostgreSQL readiness update (2026-10-22)

WS1.8 added controllable-clock tests immediately before and at the 24-hour cache expiry, a transactional cleanup repository test over expired PENDING/FAILED/COMPLETED rows and an unexpired row, and a schedule-annotation check. Cleanup equality now matches the access boundary. Cleanup still removes all expired statuses; intended FAILED/PENDING status retention and cleanup failure alerting remain unresolved. The cache scope `(key, operation, actor email)` and ledger scope `(job, applicant, key hash)` diverge after expiry; application deletion also prevents ledger reconstruction of the original response. The report proposes stable scope and records ledger-retention options without approving a period or deleting records.

Focused H2 verification passed: 47 tests, no failures/errors/skips. The broad H2 run completed with 4,599 tests, 0 failures/errors, 1 skipped, 539 reports, Maven exit 0; six direct PostgreSQL classes (27 declared methods) remained excluded. The PostgreSQL classes contain fallback connection settings and some create/drop operations, and their target is not presumed disposable. V74.1 was not applied. EA-15 remains partial; **Module 06 remains NO-GO** pending product/privacy decisions, cleanup observability, baseline review, and verified disposable PostgreSQL migration/concurrency evidence.
