# HirrApp Production-Readiness Remediation Plan

**Assessment date:** 2026-10-25  
**Scope:** Repository evidence for the root Spring Boot application, the `services/` Maven reactor, service configuration, Docker Compose, CI declarations, and service tests.  
**Status:** Remediation plan; no production deployment or production approval is implied.

## 1. Executive decision

HirrApp is a substantial recruitment platform codebase with a modular Spring Boot monolith and an in-progress service extraction. It is **not yet production-ready as a microservices platform**, and the repository does not demonstrate LinkedIn-scale capacity or operations.

The highest-priority blockers are:

1. Billing routes permit unauthenticated access, tenant checks can be skipped when tenant context is absent, and checkout currently creates an active subscription and paid invoice without a verified payment-provider result.
2. Payment webhook signature verification is optional when the signature header is missing.
3. Applications can accept a versioned dynamic-form submission when the Jobs service is unavailable.
4. The 14 application modules in the services reactor are not all independently packaged and deployed: only three service Dockerfiles are present, and CI covers only the common library, gateway, notification, and billing.
5. The deployment description starts Kafka, but no Kafka client/listener/producer wiring was found in service POMs, source, or runtime configuration.
6. The microservices Compose stack points the core application, billing, and notification to the same PostgreSQL database. Several other service configurations default to in-memory H2, use Hibernate schema updates, or contain non-production credential fallbacks.

**Recommended approach:** Do not extract every business package into a service simply to increase the service count. First make billing and application validation safe, choose a supported architecture, and establish evidence-backed release gates. If a modular monolith is the near-term product target, support it explicitly and stop describing undeployed modules as production services. If autonomous services are a genuine requirement, deploy and operate them one bounded context at a time.

## 2. Evidence and limits

### Repository evidence gathered

- The root application has one `@SpringBootApplication` (`src/main/java/com/hyrrapp/HyrrAppApplication.java`) and its own root Maven build.
- `services/pom.xml` defines a reactor with 14 application modules plus `hyrrapp-common`.
- The service source has meaningful domain implementations and test coverage. The services reactor test command completed successfully on the assessment date: **372 tests, 0 failures, 0 errors, 0 skipped**.
- Only `hyrrapp-gateway`, `hyrrapp-notification-service`, and `hyrrapp-billing-service` have service Dockerfiles. The current microservices CI matrix includes those three plus `hyrrapp-common`.
- `docker-compose.microservices.yml` defines PostgreSQL, Redis, Kafka, the gateway, the core monolith, notification, and billing. The core, notification, and billing applications use the same PostgreSQL service/database in that Compose configuration.
- No Kafka client dependency, `@KafkaListener`, `KafkaTemplate`, or equivalent broker producer/consumer wiring was found in service POMs, source, or YAML. Event classes and contracts are not proof of broker delivery.
- Several service `application.yaml` files default to H2, `ddl-auto: update`, and fallback JWT/internal-service keys. Readiness details are set to `always` in service configurations.
- The worktree contains a large number of pre-existing modifications, deletions, and untracked files. Re-run the audit and acceptance checks from a reviewed commit before attributing every finding to a release.

### Not verified

The assessment did not verify a deployed environment, remote CI execution, production secret management, real payment provider, production database migration, Kafka delivery, live Redis behavior, browser journeys, load, multi-region operation, backup restoration, incident response, or production SLOs. A green local test suite is useful evidence but is not a production certification.

## 3. Readiness rating

The following provisional ratings measure **evidence of production microservice readiness**, not feature usefulness or business potential. A score of 5 would require independently operated services and production evidence, not just code or tests.

| Area | Rating / 5 | Current evidence and gap |
|---|---:|---|
| Product/domain implementation | 3.0 | Broad recruitment capabilities and substantial code exist. Real-provider and end-to-end production operation is not established. |
| Modular monolith foundation | 2.5 | One core Spring Boot runtime with domain packages; architectural boundaries are not comprehensively enforced. |
| Service implementation | 2.5 | The reactor contains 14 application modules; implementation depth and tests vary by module. |
| Independent build and deployment | 1.5 | Reactor builds, but only three service Dockerfiles and a partial CI matrix exist. |
| Data ownership and migrations | 1.0 | Shared database in the documented Compose topology; H2 defaults and `ddl-auto: update` remain; ownership and migration rollout are not demonstrated. |
| Service communication and events | 1.5 | Internal HTTP/resilience and event-contract foundations exist; Kafka is not wired to the services. |
| Security and tenant isolation | 1.0 | HMAC/JWT and some tenant tests exist, but the billing public boundary and optional webhook signature are blockers. |
| Automated tests | 3.0 | Service reactor passes 372 tests locally. No proof of production-like PostgreSQL, Kafka, complete CI coverage, or load testing. |
| Observability and SLOs | 1.5 | Actuator and metrics configuration exist; service-level dashboards, alert verification, trace continuity, and error budgets are not demonstrated. |
| Resilience and recovery | 1.5 | Timeout/retry/circuit-breaker code exists; cross-process failure, replay, restore, and recovery drills are not demonstrated. |
| Scale evidence | 0.5 | No representative workload benchmark, capacity model, latency SLO, or production traffic evidence was provided. |
| **Overall production microservice readiness** | **1.6 / 5** | **Early migration stage; do not treat as LinkedIn-scale or approve the current service topology for production.** |

### Service-level snapshot

Ratings below reflect the currently evidenced service module and deployment support, not an assertion that the corresponding feature is unusable.

| Service/module | Rating / 5 | Main limitation |
|---|---:|---|
| Gateway | 2.5 | Routing and resilience code/tests exist; only part of the service topology is deployed and verified. |
| Notification | 2.0 | Container and tests exist; no broker consumer was found and email is disabled by default. |
| Billing | 1.0 | Container and tests exist, but checkout and webhook trust behavior are production blockers. |
| Identity | 1.5 | Auth implementation/tests exist; no service image/CI coverage and unsafe fallback configuration remains. |
| Profile | 1.5 | Domain code/tests exist; no independently deployed service or production database ownership evidence. |
| Company | 1.5 | Domain code/tests exist; no image and service endpoint/configuration gaps remain. |
| Jobs | 1.5 | Domain code/tests exist; no image and default persistence is H2. |
| Applications | 1.0 | Domain code exists; form validation fails open when Jobs cannot be reached. |
| Interview | 1.5 | Domain code/tests exist; no independent deployment or live integration evidence. |
| Social | 1.5 | Domain code/tests exist; no image or production database ownership evidence. |
| Messaging | 1.5 | WebSocket/messaging code exists; multi-instance transport and deployment are unverified. |
| Recommendation | 2.0 | Relatively broad implementation and tests; no independent deployment, broker integration, or scale evidence. |
| Search | 1.5 | Search implementation exists; Elasticsearch is disabled by default and service deployment is absent. |
| Governance | 1.5 | Audit/governance implementation exists; independent deployment and operational evidence are absent. |
| Core backend | 2.0 | Substantial modular monolith; still a single coupled runtime and release unit. |

## 4. Priority definitions and release policy

- **P0 — Stop-ship:** Security, financial correctness, tenant isolation, or validation integrity. Complete before exposing affected routes to real users or accepting real payments.
- **P1 — Production foundation:** Runtime configuration, data durability, migrations, deployment and complete CI evidence. Complete before general production launch.
- **P2 — Operational maturity:** Observability, failure handling, event operations, and measured capacity. Complete before claiming reliable autonomous service operation or materially increasing traffic.
- **P3 — Scale evolution:** Evidence-led partitioning, specialized infrastructure, and multi-region improvements. Schedule only when workload/business requirements justify the operational cost.

No service is production-approved by this document. Release approval requires all applicable P0/P1 gates and an explicit production owner to sign off.

## 5. P0 — Resolve stop-ship correctness and security issues

### P0.1 Secure billing checkout and subscription reads

**Evidence:** `services/hyrrapp-billing-service/src/main/java/com/hyrrapp/billing/config/BillingSecurityConfiguration.java` permits `/api/v1/billing/**` without authentication. In `BillingController`, a tenant mismatch is rejected only when `InternalTenantContext.getCompanyId()` is non-null.

**Required changes**

- Require authenticated identity for user-initiated subscription and checkout endpoints. Keep only deliberately public operations (for example, plan catalog) public.
- Require an authenticated tenant/company context for all tenant-scoped reads and writes; missing context must be denied, not treated as authorization to proceed.
- Derive the company/tenant from trusted authenticated claims or a verified internal-service identity. Do not trust a caller-supplied `companyId` as the authorization source.
- Define separate, explicit authorization rules for end-user APIs, internal service APIs, and provider webhook APIs.
- Ensure direct service exposure cannot bypass the gateway's authentication/authorization controls.

**Acceptance criteria**

- Unauthenticated subscription reads and checkout return `401` or `403`; the public plan catalog remains available only if explicitly intended.
- Authenticated tenant A cannot read or modify tenant B's billing data.
- Missing, malformed, spoofed, or untrusted tenant identity is denied.
- Tests cover each endpoint directly against the service security filter chain, not only through gateway tests.

### P0.2 Make payment processing financially correct

**Evidence:** `BillingService.checkout` creates an active subscription and a `PAID` invoice immediately. The checkout path does not demonstrate a verified payment-provider confirmation before granting paid entitlements.

**Required changes**

- Separate checkout initiation from payment settlement. Initiation should create a pending order/session and redirect or return provider checkout details; it must not create paid invoices or active paid entitlements.
- Activate entitlements only after authentic provider confirmation, with amount, currency, merchant account, order, plan, and company matched to server-side expected values.
- Never trust a client-supplied plan price or payment amount. Use the persisted plan catalogue and validated provider records.
- Handle payment failure, pending, refund, cancellation, chargeback, duplicate event, and out-of-order webhook transitions explicitly.
- Make payment/idempotency uniqueness a database constraint and handle concurrent duplicate deliveries transactionally.
- Avoid exposing payment identifiers, customer secrets, or untrusted receipt URLs in API responses.

**Acceptance criteria**

- A direct checkout request without successful provider confirmation cannot create a paid invoice or paid subscription.
- A tampered amount, currency, plan, company, merchant, or transaction/order reference is rejected and produces no entitlement change.
- Duplicate and concurrent webhook deliveries produce one payment result and one subscription transition.
- Refund/reversal tests revoke or adjust entitlements according to the approved business policy.

### P0.3 Require webhook authenticity

**Evidence:** `BillingController.handlePaymentWebhook` verifies HMAC only when `X-Webhook-Signature` has text; missing signature bypasses verification. A development fallback secret is present in the controller configuration.

**Required changes**

- Reject missing signature, missing timestamp, malformed signature, expired timestamp, and unknown provider before processing.
- Use provider-specific official signature verification over the exact raw request bytes and provider-defined canonicalization. Do not use a development fallback secret in deployed profiles.
- Load signing secrets from the approved secret manager, support controlled key rotation, and ensure secrets are not logged.
- Persist a provider event ID and enforce replay/idempotency in the database. Verify provider account, event type, and transaction status before state transitions.
- If the service accepts multiple providers, use a separate verifier/secret/configuration per provider.

**Acceptance criteria**

- Missing/invalid/expired signature tests return `401`/`403` and make no database changes.
- Valid signatures are accepted only for their configured provider and expected account.
- Replay and concurrent-delivery tests confirm a single durable state transition.
- No production profile can start with a default webhook secret.

### P0.4 Fail closed on dynamic-form validation outage

**Evidence:** `services/hyrrapp-applications-service/src/main/java/com/hyrrapp/applications/service/impl/JobsServiceClientImpl.java` returns `valid=true` after a failed Jobs service request. `JobApplicationLifecycleServiceImpl` proceeds when it receives this result.

**Required changes**

- Treat unavailable/timeout/invalid-response validation as a retryable service failure (for example, `503`) and do not persist the application as valid.
- Remove success-shaped fallback behavior for required versioned forms.
- Keep the explicit no-form-version behavior only if the contract defines it as safe, and test that boundary separately.
- Add bounded timeout and resilience behavior with a visible error and metrics; do not retry non-idempotent submission indefinitely.

**Acceptance criteria**

- Jobs timeout, connection refusal, 5xx, malformed response, and null response cannot submit a versioned form.
- A valid response accepts and persists only sanitized answers.
- A definitive form-validation rejection remains a client validation error; an unavailable validator is surfaced as a retryable service error.
- Tests assert no application row/outbox event is written for unavailable or rejected validation.

### P0.5 Tighten error and privacy handling

- Replace broad catch-and-success or catch-and-empty behavior in service clients on authorization, payment, application, and data-integrity paths with explicit typed errors and safe logs.
- Ensure logs do not include payment secrets, authentication tokens, full application answers, resume contents, or unnecessary personal data.
- Return stable error contracts without stack traces, SQL details, or secret values.

**Acceptance criteria:** negative-path tests verify response status/body, no protected state mutation, and sanitized logs.

## 6. P1 — Make service runtime configuration safe

### P1.1 Remove insecure defaults and distinguish local from production

**Evidence:** Multiple service `application.yaml` files default to H2, `ddl-auto: update`, and fallback JWT/internal-service secrets. Several actuator health endpoints use `show-details: always`. `docker-compose.microservices.yml` includes fallback values for database, JWT, and internal-service keys.

**Required changes**

- Use a clearly named local/test profile for H2. Production must require PostgreSQL URL, credentials, signing key(s), and internal service credentials; missing settings should fail startup.
- Remove JWT/internal-service/webhook/integrity default secrets from all production-capable configs and Compose definitions. Do not share one static internal key across every service.
- Use service-specific identities and least-privilege credentials. Prefer short-lived workload identity/mTLS where the deployment platform supports it; otherwise use rotated, scoped secrets over TLS.
- Disable actuator detail disclosure on public interfaces. Expose only intended health/metrics endpoints; protect any diagnostic details behind authenticated internal access.
- Externalize CORS, email, payment, search, and storage settings. Verify they are not silently disabled when a production feature is required.
- Define profile-specific validation so a development profile cannot be activated accidentally in production.

**Acceptance criteria**

- Production-profile startup fails when required credentials or external dependencies are unset or weak.
- A source/config scan detects no active default signing secrets or plaintext credentials.
- Anonymous health responses disclose only approved status information.
- Compose and deployment manifests contain no fallback production secrets.

### P1.2 Correct service endpoint inventory and deployment topology

**Evidence:** The gateway configuration lists many service endpoints, but only gateway, notification, and billing have Dockerfiles. Jobs runs on port `8093`; company configuration defaults its Jobs URL to `8087`. Search and Recommendation also default Jobs URLs to `8081`. The Compose microservices topology runs the core monolith alongside billing and notification.

**Required changes**

- Choose and document one supported deployment mode:
  - **Modular monolith mode:** Deploy only the core application and its required infrastructure. Label service modules as extraction work-in-progress; do not advertise them as independently deployed.
  - **Service mode:** Provide a container/build/pipeline/deployment for every service that the gateway routes to, or remove unsupported routes/modules from the production topology.
- Use one canonical service name, port, base path, and environment-variable key per service. Validate URLs and route targets at startup.
- Resolve and correct service address defaults, including the Jobs port mismatch. Prefer environment-provided platform DNS names over inconsistent localhost fallbacks in deployed environments.
- Model readiness dependencies and graceful shutdown. Avoid a startup cycle where the gateway requires every optional service to be ready.
- Specify network segmentation, ingress exposure, TLS termination, egress restrictions, and internal-only routes.

**Acceptance criteria**

- A clean deployment build produces every declared production image from a pinned source revision.
- Each gateway route resolves to the intended running service and has an automated smoke test.
- No route silently points to an unrelated service or wrong port.
- Only intended edge endpoints are publicly exposed; direct backend access is restricted by network policy and service authorization.

### P1.3 Establish authoritative data ownership and migration governance

**Evidence:** The Compose topology directs core, billing, and notification to the same PostgreSQL database. Other service configs may default to individual H2 databases. Hibernate schema updates are enabled in multiple service configs. This does not establish production per-service ownership.

**Required changes**

- Do not attempt database-per-service mechanically. First choose the modular monolith or service extraction path.
- For a modular monolith, document module ownership and enforce one writer per aggregate/table while keeping the shared transaction boundary explicit.
- For every extracted service, define its owned tables/schema, database role, migration owner, backup policy, and data export/import/rollback plan. Other services must use API/events rather than directly reading or writing owned tables.
- Introduce versioned, ordered migrations (Flyway, Liquibase, or an approved equivalent); disable Hibernate schema mutation in production.
- Use expand/contract migrations and backward-compatible deployment sequencing. Document forward recovery; do not assume a down migration is always safe.
- Add PostgreSQL integration tests for actual migrations, constraints, locking, isolation, and concurrent idempotency.

**Acceptance criteria**

- An approved entity/table/read/write and cross-context transaction map exists.
- Production migration runs are repeatable, ordered, observable, and tested against PostgreSQL.
- Application startup does not mutate production schema through `ddl-auto: update`.
- Backup restoration and a schema rollback/forward-recovery drill are recorded before production data migration.

### P1.4 Expand CI to cover the declared product

**Evidence:** `.github/workflows/microservices-ci.yml` tests/packages only the common library, gateway, notification, and billing. The other service modules are not included in its matrix.

**Required changes**

- Add build/test/package validation for all 14 application modules, or narrow and clearly rename the workflow to match the actual supported service scope.
- Run tests from a clean checkout with the supported JDK/Maven wrapper. Cache dependencies without caching generated artifacts that can mask stale builds.
- Add PostgreSQL/Testcontainers integration coverage for migrations and persistence-dependent workflows. Add Kafka integration tests only after broker integration exists.
- Make critical dependency/image scanning findings fail the workflow according to a documented policy; `exit-code: '0'` currently makes Trivy findings informational.
- Add container build, non-root user, image provenance/SBOM, and deployment manifest validation for every deployable service.
- Add a protected release workflow with artifact promotion: deploy the exact tested immutable image, not a rebuilt tag.

**Acceptance criteria**

- Every declared deployable service has a green CI job for compile, tests, package, image build, and applicable integration checks.
- CI fails for P0 security regression, failing test, missing artifact, invalid migration, or policy-blocking vulnerability.
- Release artifacts are traceable to commit SHA and SBOM; production deploy is approval-gated and rollback-capable.

### P1.5 Define API compatibility and service ownership

- Publish an authoritative OpenAPI contract for each public/internal HTTP API; validate implementations and clients in CI.
- Maintain versioned event schemas only for events that are actually emitted and consumed.
- Set compatibility rules for request/response evolution, pagination, error envelopes, authentication, tenant propagation, and idempotency.
- Assign a technical owner and operational escalation path to every production service.

**Acceptance criteria:** API compatibility checks run in CI, owner/runbook links exist for every deployed service, and breaking changes are rejected or versioned.

## 7. P2 — Build reliable distributed-system operations

### P2.1 Implement events only where asynchronous delivery is required

Kafka is present in Compose but not integrated in service runtime code. Do not treat broker availability as event-driven architecture.

If the product requires cross-service asynchronous workflows:

- Select and document the broker and delivery guarantees; define retention, replication, authentication, encryption, quotas, partitioning, and ownership.
- Implement a transactional outbox relay from each producer's owned database and an inbox/idempotency record for each consumer.
- Define schema compatibility, event identity, tenant identity, ordering scope, retry/backoff, poison-message handling, dead-letter policy, replay, and reconciliation.
- Make consumers safe for duplicates and out-of-order events. Use explicit event versions and preserve privacy/minimization in payloads.
- Monitor outbox age, consumer lag, retry counts, dead-letter depth, and end-to-end event latency.

**Acceptance criteria**

- Integration tests prove committed domain state yields eventual delivery, rollback yields no event, duplicate delivery has one effect, and replay recovers from consumer failure.
- A broker outage produces bounded backpressure and a documented recovery process without silent loss.
- If the team chooses not to add Kafka now, remove or clearly mark the unused broker service and correct architecture documentation that claims Kafka workflows are active.

### P2.2 Establish observability and service-level objectives

- Define user-facing SLOs for sign-in, job search, application submission, billing, and notifications: availability, latency percentiles, and correctness.
- Emit structured logs with request/correlation/trace IDs and service name; never log sensitive payloads or credentials.
- Add distributed tracing across gateway and HTTP clients; if events are added, propagate trace context through the outbox and broker.
- Publish service, JVM, HTTP, DB-pool, cache, queue, and business metrics with bounded-cardinality labels.
- Create dashboards and actionable alerts tied to SLO burn rates, payment failures, queue lag, database saturation, and dependency availability.
- Separate liveness from readiness. Readiness should represent whether the instance can safely serve requests, without making optional dependencies cause unnecessary restart loops.

**Acceptance criteria**

- A staging request can be followed across gateway and downstream calls using one trace/correlation context.
- Each production service has an SLO dashboard, on-call alert, and runbook.
- Alert tests or tabletop exercises confirm the alert reaches its owning team and includes actionable context.

### P2.3 Exercise resilience and operational recovery

- Use bounded timeouts, capped retries with jitter, and circuit breakers only for appropriate operations. Do not retry non-idempotent payment/application writes without an idempotency key.
- Define bulkheads and concurrency limits for expensive downstream calls and background jobs.
- Test PostgreSQL, Redis, broker (if adopted), email provider, and downstream service outages.
- Establish database backup retention, encryption, restore validation, RPO/RTO targets, and data-loss reconciliation.
- Document deploy/rollback, schema sequencing, secret rotation, certificate expiry, incident triage, and customer communication.

**Acceptance criteria**

- Fault-injection tests show bounded latency and no duplicate financial/application state.
- Restore drill meets approved RPO/RTO and the application passes post-restore reconciliation.
- A rollback has been exercised using a known release artifact and compatible schema.

### P2.4 Add production-like security validation

- Run authorization and tenant-isolation tests against all public and internal routes, including object-level access and missing-tenant cases.
- Add dependency/container scanning, secret scanning, static analysis, and software supply-chain controls to required CI gates.
- Review gateway target allowlists, SSRF protections, request/response header handling, request size limits, rate limits, CORS, and abuse protections.
- Validate encryption in transit, database encryption/backups, key rotation, least-privilege DB roles, and audit retention.
- Create a documented privacy/data-retention inventory for profiles, resumes, messages, applications, and billing records.

**Acceptance criteria:** a security release checklist is reviewed for every production release; high-risk findings are fixed or formally accepted by an accountable owner.

## 8. P3 — Prove capacity before scaling architecture

- Define representative workloads, data volumes, tenant mix, burst profiles, and user journeys.
- Benchmark end-to-end gateway paths and direct service paths against explicit latency/error SLOs. Include database and cache saturation.
- Identify bottlenecks with profiling and query plans before adding shards, caches, replicas, search clusters, or more services.
- Set capacity limits, autoscaling signals, queue/backpressure policies, and graceful degradation for recommendations/search/notifications.
- Run progressive traffic rollout and rollback drills. Add multi-region or disaster-recovery topology only for an approved availability requirement.

**Acceptance criteria**

- A repeatable benchmark records workload, dataset, environment, p50/p95/p99 latency, error rate, throughput, resource use, and known limits.
- The system sustains the agreed peak plus safety margin without violating SLOs or losing/duplicating writes.
- Scaling decisions are supported by measured bottlenecks and cost/operational trade-off.

## 9. Service-by-service action checklist

This matrix lists the minimum next production-readiness work. Service deployment is conditional on the architecture decision in Section 10.

| Service | Required next actions |
|---|---|
| Gateway | Correct and validate all service URLs; decide edge-only responsibilities; enforce auth/tenant policy; verify route allowlist, rate limits, body/header limits, TLS and readiness; add smoke tests against every deployed target. |
| Identity | Remove fallback signing keys; require production configuration; define key rotation and token issuer/audience policy; validate refresh/session revocation, rate limiting, account recovery, and audit; add image, CI, and PostgreSQL migration tests if extracted. |
| Profile | Define profile/resume ownership and sensitive-data retention; remove H2 production fallback; restrict document access; add migration, backup, authorization, and upload-size/type tests; add image and full CI coverage if extracted. |
| Company | Require trusted tenant context; correct Jobs endpoint configuration; define membership/role invariants and tenant lifecycle; add PostgreSQL constraints/concurrency tests and deployment/CI if extracted. |
| Jobs | Use production PostgreSQL and versioned migrations; correct endpoint routing; enforce publication/quota/form invariants; test idempotency and concurrent quota updates; add image/CI if extracted. |
| Applications | Fail closed on required form validation outages; test status transitions, duplicate submissions, withdrawal, and transactional outbox boundaries; add PostgreSQL concurrency/migration tests and image/CI if extracted. |
| Interview | Define application/interview ownership and authorization; test double-booking under PostgreSQL concurrency; exercise calendar provider retries/reconciliation; add image/CI if extracted. |
| Social | Define graph/block/privacy semantics and tenant/user authorization; use durable production storage; test duplicate follows, blocks, and visibility rules; add image/CI if extracted. |
| Messaging | Choose a multi-instance WebSocket delivery/backplane strategy; enforce conversation membership and tenant/privacy rules; add reconnect, ordering, rate, retention, and load tests; add image/CI if extracted. |
| Recommendation | Separate candidate/job reads from owned state; validate feedback and ranking quality with offline datasets; measure latency/cost; add model/ranking versioning and privacy controls; add image/CI if extracted. |
| Search | Decide whether PostgreSQL projection search is sufficient or Elasticsearch is required; if enabled, implement indexing/reconciliation and outage fallback; test query authorization and relevance; add image/CI if extracted. |
| Notification | Add durable event source only if required; verify email provider configuration, retry/idempotency, bounce/complaint handling, consent, and delivery metrics; add deployment and CI coverage for provider failures. |
| Billing | Complete all P0 actions; add provider-specific verification, amount/currency reconciliation, immutable payment ledger, refund/chargeback transitions, unique constraints, reconciliation, audit, and finance runbooks. |
| Governance | Protect audit integrity keys; define retention/access; test tamper evidence and append-only behavior; ensure audit failures have a safe, explicit policy; add image/CI if extracted. |
| Common library | Keep it limited to stable technical contracts/utilities; avoid sharing domain entities or business rules that prevent independent evolution; add compatibility tests and versioning rules. |
| Core monolith | Keep it as the supported target until a bounded context has an evidenced reason to split; enforce module boundaries and table writers; keep its deployment and migration path tested. |

## 10. Architecture decision required before further extraction

Choose and record one near-term operating model:

### Option A — Production-grade modular monolith (recommended until extraction need is proven)

- Treat the root application as the only production business runtime.
- Keep domain modules in-process and use local transactions where appropriate.
- Define module API and data ownership boundaries, restrict cross-module writes, and add architecture tests.
- Remove or mark as experimental the service deployments, route entries, and event documentation that imply functionality not actually deployed.
- Operate PostgreSQL, Redis, the core application, and frontend assets as one coherent release with tested migrations and rollback.

### Option B — Gradual autonomous services

- Start with one business boundary that has a measured need for independent scaling, release cadence, or fault isolation.
- Establish its owner, data store/schema, migration pipeline, API/event contracts, security identity, observability, runbook, CI, image, deployment, and rollback before moving traffic.
- Keep a compatibility facade at the edge and migrate reads/writes deliberately; avoid dual-writer ambiguity.
- Extract the next boundary only after the first service meets its operational SLOs and has an exercised recovery path.

Do not combine shared database writes, local in-process assumptions, and claims of independent service ownership without explicitly documenting that transitional arrangement and its failure modes.

## 11. LinkedIn-scale comparison: use as a direction, not a claim

LinkedIn's exact current internal architecture and capacity are not fully public, so this plan does not infer or claim parity with it. The comparison is to publicly understood operating practices of large internet platforms:

| Capability | HirrApp repository evidence | Evidence expected before claiming large-platform readiness |
|---|---|---|
| Independently operated services | 14 application modules; three service Dockerfiles | Every production service has an owner, independently tested artifact, deployment, rollback, and on-call path. |
| Data ownership | Shared PostgreSQL in the current service Compose topology; H2 defaults in several modules | Explicit ownership, isolated write authority, safe migrations, restore-tested data durability. |
| Event-driven workflows | Event contracts and Kafka Compose broker | Real producer/consumer integration, delivery/replay semantics, schema governance, lag/DLQ operations. |
| Reliability | Resilience code and health endpoints | Measured SLOs, failure-injection results, incident process, tested recovery and no silent fail-open behavior. |
| Scale | No representative capacity benchmark supplied | Reproducible workload/capacity tests and measured limits under production-like data. |
| Release safety | Partial CI service matrix | Complete required checks, immutable artifacts, progressive rollout, automated rollback signals. |

**Target the practices, not the service count.** A smaller, well-operated modular monolith is more production-ready than many nominal services without ownership, isolated data, or operational evidence.

## 12. Production acceptance gates

Do not call the platform production-ready until all applicable gates below are evidenced in a release record.

### Security and correctness

- [ ] Billing checkout cannot grant paid entitlements without verified provider settlement.
- [ ] Missing/invalid webhook signatures and replayed payment events are rejected or safely deduplicated.
- [ ] Billing routes require identity and trusted tenant context; cross-tenant and missing-context requests are denied.
- [ ] Required form validation fails closed when Jobs is unavailable.
- [ ] Every public/internal endpoint has an authorization owner and negative tests.
- [ ] Production secrets are required, rotated, scoped, and absent from source/default config/logs.

### Build, deployment, and data

- [ ] The supported architecture mode is recorded and matches README, Compose, gateway routes, CI, and operations documentation.
- [ ] Every declared deployable service has an immutable image, complete CI, health/readiness checks, and rollback procedure.
- [ ] Production uses PostgreSQL and versioned migrations; Hibernate schema mutation is disabled.
- [ ] Database ownership, access roles, backups, restore validation, and RPO/RTO are approved.
- [ ] Endpoint/service discovery configuration is validated in a production-like environment.
- [ ] TLS, ingress/network policy, secrets injection, and egress controls are verified.

### Operations and performance

- [ ] SLOs, dashboards, alerts, trace propagation, and runbooks exist for each deployed service.
- [ ] Dependency outage, restart, duplicate request, retry, and recovery tests pass.
- [ ] Backup restore and release rollback drills meet approved objectives.
- [ ] Representative load tests meet approved latency/error/throughput objectives with headroom.
- [ ] On-call owner, escalation path, incident communication, and data/privacy retention are defined.

### Release evidence

- [ ] CI is green from a reviewed commit and reports the actual service matrix.
- [ ] SBOM and security scan are attached to the exact released artifact.
- [ ] Test results distinguish unit, PostgreSQL integration, broker integration, browser E2E, and load tests.
- [ ] Production deployment is progressive/observable and has a tested stop/rollback decision.

## 13. Verification commands

Run commands from the repository root with the checked-in Maven wrapper on Windows:

```powershell
# Current service reactor tests
.\mvnw.cmd -f services\pom.xml clean test -B

# Build/package the services reactor
.\mvnw.cmd -f services\pom.xml clean package -DskipTests -B

# Core application tests (run after confirming the intended profile and runtime cost)
.\mvnw.cmd test
```

These commands verify build/test behavior only. They do not replace PostgreSQL, Redis, broker, browser, deployment, backup/restore, security, or load validation. Do not run production migrations against a developer database as part of verification.

## 14. Suggested implementation order

1. **Release block:** Fix billing authorization, provider confirmation, mandatory signature verification, and application form fail-open behavior. Add regression tests before changing deployment.
2. **Configuration baseline:** Remove defaults and enforce production startup validation; protect actuator details; correct endpoint/port configuration.
3. **Architecture decision:** Approve modular monolith or gradual extraction and update deployment claims to match.
4. **Data and release safety:** Define owners/migrations; complete CI coverage; build and smoke-test all declared deployable artifacts.
5. **Operations:** Add SLOs, tracing, alert/runbook, restore and rollback evidence.
6. **Events and scaling:** Integrate Kafka only if justified; then validate delivery semantics. Benchmark real workflows before scaling/partitioning.

Track each item as a ticket with an accountable owner, code/config change, regression tests, deployment evidence, and acceptance criteria from this plan. Re-rate readiness only after the evidence exists; implementation presence alone does not increase a production-readiness score.

