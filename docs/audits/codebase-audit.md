# Codebase enterprise-readiness assessment

**Assessment date:** 2026-11-12  
**Scope:** Static review of the repository worktree, including core backend, service reactor, both frontend surfaces, tests, CI, deployment configuration, and engineering documentation.  
**Overall rating: 5.1 / 10 — substantial product implementation, not yet demonstrated as enterprise-production-ready.**

This is an engineering maturity assessment, not a security certification or proof that deployed environments behave like this repository. Ratings reflect visible implementation and verification evidence. No tests, builds, scans, or live deployments were run for this review. A large test suite is evidence of investment, not a passing result or coverage measurement.

## Rating scale and method

Each score is out of 10. The weighted overall score uses functionality and boundaries (30%), security and data integrity (25%), test and verification evidence (20%), operability and deployment (15%), and API/UI/documentation contracts (10%). Feature scores are comparative desk-review estimates against the same criteria; they are not coverage percentages. Scores are rounded to the nearest 0.5. A feature with unverified authorization, failure recovery, or production deployment cannot receive a high enterprise-readiness score from static evidence alone.

| Score | Meaning |
|---|---|
| 9–10 | Enterprise-ready evidence across implementation, security, failure handling, tests, and operations |
| 7–8.5 | Strong implementation with bounded, understood gaps |
| 5–6.5 | Useful implementation, but material production controls or verification remain |
| 3–4.5 | Partial, thin, duplicated, or weakly verified capability |
| 0–2.5 | Placeholder, absent, or not credibly operational |

## Executive assessment

The repository has broad product coverage and serious engineering scaffolding: Java 21/Spring, PostgreSQL and Redis profiles, 15 service projects, 43 feature guides, Kubernetes manifests, CI workflows, security/configuration guardrails, and substantial backend and frontend test source. The core is a large modular application, while the optional service reactor is only partly represented in its compose runtime. Two independently maintained UI surfaces also increase route, auth, and contract drift risk.

The strongest enterprise blocker found in this static pass is password reset handling in `AuthServiceImpl`: reset tokens live only in process memory, reset links are hard-coded to localhost, and the response returns the reset token/link. This makes the workflow unsuitable for multi-instance production and exposes a credential-reset capability to the requester. It needs immediate security review and correction. This finding alone does not prove exploitability in a deployed environment, but the code path is directly present.

The most important architecture blocker is topology ambiguity: 15 reactor projects exist, but `docker-compose.microservices.yml` starts the gateway, core, notification, billing, and search services, while sharing one PostgreSQL database. It does not establish that all domain services are deployed, independently isolated, or receiving production traffic. Treat this as a transitional hybrid architecture until migration boundaries and the production route map are evidenced.

## Area ratings

| Area | Rating | Assessment |
|---|---:|---|
| Product/domain breadth | 7.5 | Many implemented workflows and domain modules; breadth is materially stronger than verified operational depth. |
| Core backend modularity | 5.5 | Clear domain folders and DTO/service/repository patterns exist, but the 6,613-file core module tree is very large and several capabilities are thin or overlapping. |
| Service decomposition and runtime alignment | 4.0 | 15 service projects and gateway exist; compose starts a subset, shares PostgreSQL, and the core remains active. Ownership and cutover are not evidenced as complete. |
| Authentication and authorization | 3.5 | Security configuration, token providers, secret validation, and auth tests exist; reset-token lifecycle and response exposure are critical weaknesses. Per-operation tenant isolation still needs explicit test evidence. |
| Persistence and data integrity | 5.0 | PostgreSQL/JPA is established and schema artifacts exist; static evidence does not demonstrate consistently versioned migration/upgrade paths, transactional outbox use, or idempotency across state-changing workflows. |
| Backend test evidence | 5.5 | 1,013 core Java test files and 230 service test files are present; this count does not prove assertions, execution, isolation, or coverage. CI selects a named subset rather than visibly running the complete backend suite. |
| Frontend architecture and quality | 5.0 | React/TypeScript and role-based HTML/JS workspaces both exist; 1,463 UI files and 197 frontend test files indicate breadth, while duplicated surfaces raise consistency, accessibility, and auth-contract costs. |
| CI and release controls | 6.0 | Multiple workflows cover build, contracts, containers, smoke/E2E and service release; this review did not run them, and current workflow evidence does not establish a full release audit trail or successful current-commit result. |
| Deployment and operations | 5.5 | Docker and Kubernetes assets, health checks, autoscaling, backup and network controls exist; production topology, restore drills, SLOs, and verified rollback evidence are not established by the repository alone. |
| Observability and resilience | 5.5 | Actuator/Micrometer, alerts, correlation and resilience code/tests are present; measured service-level objectives and production telemetry evidence are absent from this review. |
| API and feature documentation | 6.5 | All 43 feature folders contain the six expected guide files; many improvement plans repeat generic backlog items, and cross-document claims should be checked against actual routes and active profile. |

## Individual feature ratings

These rate each documented capability as a feature, including its implementation depth and visible production evidence. A feature guide does not imply that its reactor service is independently deployed. `Core Java` is a source-file count under `src/main/java/com/hyrrapp/modules/<feature>` with hyphens removed; it is a size signal only. In particular, exceptionally large counts can include generated or highly fragmented code and do not increase the rating by themselves. Feature-level test counts were not recomputed here because test names and package placement do not reliably identify all tests that exercise a capability.

| Feature | Rating | Static assessment |
|---|---:|---|
| Analytics | 5.0 | Functional surface and DTOs exist; operational analytics correctness, privacy controls, and query budgets need measured proof. |
| Anomaly | 4.5 | Detection/governance structure exists, but decision quality, false-positive handling, and monitoring evidence are limited. |
| Application | 6.0 | Core hiring workflow has substantial controllers, services, persistence, and tests; lifecycle concurrency, tenant scope, and event consistency need proof. |
| Auth | 3.5 | Broad auth and 2FA implementation, but the reset flow has critical token lifecycle and response exposure concerns (see P0). |
| Automation | 5.0 | Workflow/scheduler implementation exists; safe retries, duplicate execution protection, and operator recovery need stronger evidence. |
| Billing | 5.0 | Extensive implementation and test footprint; unusually large module means complexity and payment/ledger correctness require focused audit and replay testing. |
| Cache | 4.5 | Redis/cache abstractions exist; invalidation, tenant-key isolation, outage behavior, and consistency guarantees need explicit tests. |
| Calendar | 5.5 | Scheduling and participant workflows are represented; provider timeouts, timezone edge cases, and duplicate webhook/event handling need proof. |
| Candidate | 5.5 | Candidate profile/discovery workflows have broad implementation; privacy, export/deletion, and role-boundary evidence remain important. |
| Communications | 4.5 | Thin shared communication boundary; delivery guarantees and ownership relative to email/notification/messaging need clarification. |
| Company | 6.0 | Broad company/team/verification domain with persistence and DTO structure; tenant-membership authorization and review auditability need systematic evidence. |
| Dashboard | 4.5 | Small aggregation surface; freshness, authorization filtering, and query scaling are not demonstrated by source counts. |
| Duplicate | 4.5 | Detection surface exists; false-positive review, deduplication integrity, and safe mutation semantics need proof. |
| Email | 5.0 | Templates and delivery integration are present; retry, suppression, bounce handling, and privacy-safe logs need production evidence. |
| Evaluation | 5.0 | Evaluation models and APIs exist; reviewer permissions, immutable history, and decision audit requirements need verification. |
| Event bus | 3.5 | Core module footprint is very small relative to the documented event architecture; transactional delivery and recovery must be confirmed at owning boundaries. |
| Feature flags | 5.0 | Configuration/persistence surface is substantial; targeting, cache invalidation, audit trail, and safe fallback behavior need proof. |
| Follow | 4.5 | Basic social follow capability exists; abuse controls, privacy visibility, and high-cardinality scaling are unverified. |
| Fraud governance | 4.5 | Governance structures exist; explainability, case audit history, and human override controls need evidence. |
| Fraud queue | 4.5 | Queue/case surface exists; durable prioritization, assignment, and recovery workflows need verification. |
| Fraud ring | 4.5 | Graph/ring capability is represented; data quality, confidence thresholds, and review safeguards remain unclear. |
| Hiring manager | 4.5 | Thin domain surface; permission inheritance and separation from recruiter workflows need contract-level evidence. |
| Identity | 5.0 | Provider identity/linking and credential encryption structures exist; provider-call timeouts and secrets lifecycle need focused review. |
| Integration | 5.0 | Broad external integration surface; provider-specific failure isolation, token rotation, and scope controls need verification. |
| Interview | 5.5 | Interview lifecycle is substantial; calendar consistency, participant access, and reschedule/cancel races need proof. |
| Interviewer | 4.0 | Thin facade-like module; independent domain ownership and authorization boundaries are not clear from its footprint. |
| Jobs | 6.0 | Major domain with meaningful implementation and tests; rating is provisional because multiple jobs/frontend files are uncommitted in this worktree. |
| Messaging | 5.0 | Persistence and service logic exist; abuse, retention, unread-state consistency, and tenant/privacy controls need validation. |
| Notification | 4.5 | Core module is small while a reactor service exists; delivery idempotency and shared ownership are unclear. |
| Persistence | 4.5 | Shared persistence abstractions are present but small; migration, transaction and schema ownership need a clearer demonstrated contract. |
| Preference | 4.5 | Basic preference domain exists; defaults, consent semantics, and downstream enforcement need evidence. |
| Recommendation | 5.5 | Significant implementation and UI test coverage exist; explainability, bias/fairness review, freshness, and bounded query behavior are unverified. |
| Recruiter | 3.5 | Core implementation is effectively a one-file surface; much capability appears to sit in recruitment/application/company, so ownership boundaries need consolidation. |
| Recruitment | 5.5 | Substantial pipeline implementation exists; transition invariants, audit history, and concurrent reviewer behavior need proof. |
| Referral | 4.5 | Very large source footprint and broad DTO/controller surface; complexity appears high relative to demonstrated test/operational evidence. |
| Resume intelligence | 5.0 | Document parsing and intelligence structures exist; untrusted-file safety, sensitive-data retention, and model/scoring validation require focused evidence. |
| Screening | 4.5 | Screening workflows are present but thin; policy versioning, explainable outcomes, and reviewer override audit need proof. |
| Search | 5.5 | Search service, Kafka/OpenSearch configuration, and contract tests exist; compose profile maturity, index recovery, stale visibility, and tenant filtering need validation. |
| Superadmin | 5.0 | Broad operations surface; privileged-access controls, step-up auth, immutable audit and break-glass procedures need explicit evidence. |
| User | 5.0 | Broad account management implementation; privacy/export/deletion and consistent identity ownership need validation. |
| Velocity | 4.5 | Rate/velocity domain structures exist; distributed limits, fail-open/closed choice, and key tenant isolation need measured tests. |
| Webhook | 5.0 | Webhook routes and services exist; signature freshness, durable idempotency, replay controls, and dead-letter recovery require proof per provider. |
| Websocket | 3.5 | Minimal core module surface; message authorization, session revocation, backpressure, and production scaling are not demonstrated. |

## High-priority findings

| Priority | Finding and evidence | Enterprise impact | Recommended action |
|---|---|---|---|
| P0 | `src/main/java/com/hyrrapp/modules/auth/service/impl/AuthServiceImpl.java` keeps reset tokens in an in-memory map, forms a localhost reset URL, includes token/link in the response, and logs the requested email. | Tokens disappear on restart and are not shared across replicas; response disclosure undermines the reset channel; localhost links break real deployments. | Replace with a durable, hashed, expiring, single-use reset-token flow; construct links from a validated public base URL; never return the secret; avoid logging email/token values. Add focused security tests before release. |
| P1 | Service reactor has 15 projects; compose starts only gateway, core, notification, billing, search plus infrastructure, and routes explicitly name only a subset. `docker-compose.microservices.yml` uses one shared PostgreSQL database. | Service ownership, data isolation, route coverage, and deployment claims can diverge; scaling a named service does not prove a complete microservice migration. | Publish the authoritative active route/service matrix and label each service as deployed, transitional, or library-only. Establish data ownership and a migration plan before treating the reactor as production topology. |
| P1 | Two browser surfaces are maintained: role workspaces in `frontend/app` and React/TypeScript in `frontend/src`; the rules explicitly warn they do not necessarily share routes, state, or auth. | Duplicate auth/API/UX behavior increases regression and authorization presentation drift. | Identify the live entry point per role and deployment profile; enforce shared API/auth contracts and route smoke checks. Decide whether both surfaces remain supported and document ownership. |
| P1 | CI contains substantial stages, but the primary workflow's fast backend test command selects named classes; source counts alone do not show full-suite execution or current-commit results. | Untested code paths or non-reproducible release claims may pass unnoticed. | Make CI test selection explicit by module and risk; publish full-suite/nightly ownership and archive commit/toolchain/profile/outcome evidence per `docs/quality/quality-gates.md`. |
| P1 | Feature docs exist in six-file sets, but improvement plans repeat generic test/idempotency/observability recommendations; several modules are extremely large (e.g. billing/referral) or extremely thin (event bus/recruiter/websocket). | Documentation coverage may overstate implementation maturity; high complexity obscures ownership and reviewability. | Replace generic backlogs with feature-specific acceptance gaps; prioritize domain boundary and complexity reviews with tests that prove the documented contracts. |
| P2 | Backend test inventory is large (1,013 core Java test files, 230 service tests), but this assessment did not execute tests and counts do not measure meaningful assertions or coverage. | Ratings may be optimistic if suites are stale, skipped, flaky, or weakly asserted. | Record test execution and coverage by module at CI; add tenant-isolation, replay/idempotency, provider-failure, migration-upgrade, and concurrency cases where missing. |
| P2 | `docs/README.md` linked the audit path before this report existed; this file now fills the expected location. | A broken source-of-truth index damages reviewability. | Keep the report's date/scope/verification status updated when a new audit is performed. |

## Verification limits and worktree state

- This review was static. No Maven, npm, Docker, Kubernetes, security scanner, load test, or live endpoint check was run.
- No pass/fail claim is made for any CI workflow or test suite.
- The shared worktree already contains uncommitted changes in jobs DTO/service/trust/search code and candidate-facing frontend files, plus new related tests and packages. Those files were not edited for this assessment. The Jobs score is provisional and should be revisited after those changes are reviewed and tested.
- This assessment rates repository evidence, not a running production deployment, cloud configuration, incident history, SLAs, or organizational controls.

## Recommended sequence

1. **Resolve the password-reset P0** and add tests proving secrets are never returned/logged, tokens are single-use and durable, and links use validated deployment configuration.
2. **Publish the actual runtime map** for core vs reactor, all gateway routes, active UI entry points, database ownership, and production profile. Mark unstarted services clearly.
3. **Establish release evidence**: run required core/service/frontend tests and migration/security gates in CI, report the exact commit and artifacts, and distinguish regular from scheduled suites.
4. **Prove cross-cutting controls** with tenant isolation, wrong-role/anonymous access, webhook replay, idempotency, provider timeout, restore, and rollback scenarios.
5. **Prioritize module-specific audits** for billing, referral, integration, auth, search, and resume intelligence due to financial/security/data sensitivity and implementation complexity.
6. **Re-rate features with measured evidence**, including executed test results, meaningful coverage, load/latency objectives, migration results, and deployed service ownership.
