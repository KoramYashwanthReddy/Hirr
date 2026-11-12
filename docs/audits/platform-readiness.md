# Cross-cutting platform readiness audit

**Evidence date:** 2026-11-12  
**Method:** Static review of source/configuration, deployment manifests, scripts and CI; no tests, builds, cluster, restore drill, penetration test, or live provider call was run.  
**Scope:** Concerns not owned by one business feature. Feature-level findings are in `features/`, service boundaries in `services/`, and browser journeys in `ui/`.

## Current-to-target system flow

```mermaid
flowchart LR
    Current[Current repository] --> Core[Core modular Spring app]
    Current --> Reactor[Optional service reactor]
    Current --> UI[Static workspaces + React app]
    Core --> PG[(PostgreSQL)]
    Reactor --> PG
    Reactor --> Kafka[(Kafka / OpenSearch profile)]
    UI --> Proxy[Frontend proxy / gateway]
    Proxy --> Core
    Proxy -. selected routing .-> Reactor
```

```mermaid
flowchart TB
    Release[Known source commit] --> Supply[Build, scan, sign and digest]
    Supply --> Stage[Production-like staging]
    Stage --> E2E[Role / tenant / browser journeys]
    E2E --> Migration[Backward-compatible migration]
    Migration --> Deploy[Immutable artifacts and controlled rollout]
    Deploy --> Observe[SLO, error, queue, DB, webhook, storage signals]
    Observe --> Decision{Release criteria met?}
    Decision -->|Yes| Operate[On-call, support and recovery]
    Decision -->|No| Rollback[Rollback / feature flag / restore]
```

## Confirmed static risks to close first

| Risk | Current repository evidence | Required change/evidence | Priority |
|---|---|---|---|
| Migration job does not apply versioned migrations | `deploy/k8s/10-migration-job.yaml` starts the application with Hibernate validation and SQL init off; versioned SQL is in `src/main/resources/db/manual/` | One migration authority; job applies it; prove clean install, supported upgrade, rolling compatibility and rollback | P0 |
| Backup can report false success | `scripts/backup/backup-all.sh` writes dummy dump if `pg_dump` missing; PowerShell backup/restore have simulated-success fallbacks | Production backup/restore must fail closed; validate format, size, manifest/checksum and perform isolated restore | P0 |
| Uploaded file storage is ephemeral/mismatched | Backend pod uses `emptyDir`; ConfigMap points documents to `/app/data/documents`, CronJob archives `/app/data/storage` | Durable encrypted storage; same canonical paths; backup both DB and files to separate failure domain; restore together | P0 |
| Browser E2E dependency isn't portable | Playwright not declared in `frontend/package.json`; E2E test fallback names a local Windows npm cache path | Pin reproducible browser dependency/install; remove developer-specific path; make CI artifact evidence deterministic | P0 |
| Deployment profiles disagree | Core Compose, reactor Compose and Kubernetes deploy different parts; both core and reactor domains exist | Select launch topology, document route/data owner, and make ingress/gateway/proxy/deploy agree | P0 |
| Production manifest is a template | Secret placeholders; snapshot/local images and `latest`; DB/Redis referenced but not provisioned in included Kustomize set | Render target manifests with externally managed secrets and immutable digests; record external dependency ownership | P0 |
| Security scan findings don't fail release | Trivy steps set `exit-code: '0'` for high/critical scans | Define severity exception policy and enforce the agreed blocking threshold | P1 |
| Personal default mail identity exists | `src/main/resources/application.yaml` has personal-mail fallback | Remove personal runtime default; validate enabled providers and sender identity | P1 |
| Broad CSP allowances | `SecurityConfig.java` includes `unsafe-inline`, `unsafe-eval`, broad HTTPS source | Inventory script needs; tighten CSP and validate payment/OAuth pages | P1 |
| HTML sink inventory is large | Existing audit counted 3,444 `innerHTML` assignment matches in static workspaces | Trace tainted data to sinks, use safe DOM/rendering or justified sanitization, add regression coverage | P1 |
| Shared database role in local reactor profile | Reactor Compose sets same `postgres` DB user for core and services | If this topology is retained, use least privilege and define owner/schema boundary; verify production identity separately | P1 |

Static evidence paths are listed in the corresponding feature/service/UI audit files. Risk closure requires current environment evidence, not only code presence.

## Shared platform workstreams

### Security, identity and privacy

```mermaid
flowchart LR
    Request[Untrusted request / event] --> Identity[Verify principal / service identity]
    Identity --> Policy[Role + tenant + resource + consent policy]
    Policy --> Domain[Domain operation]
    Domain --> Data[Minimized, encrypted, retained data]
    Data --> Audit[Safe audit event]
    Audit --> Privacy[Export / correction / deletion / legal hold]
    Privacy --> Dependents[Search, cache, files, providers, backups]
```

- Verify auth/authorization on all REST, websocket, internal, scheduled, event, export, search, download and webhook paths.
- Exercise cross-tenant denial with adversarial IDs and role changes, including cached/async access.
- Establish sensitive-data classification, access review, encryption/key rotation, redaction and breach response.
- Unify consent, access/export/correction/deletion, retention, legal hold and propagation across domains/providers.
- Treat SSO, MFA, SCIM, regional data residency and customer audit export as segment-dependent requirements, not blanket assumptions.

### Persistence, schema and recovery

- Choose migration authority; eliminate ambiguity between `schema.sql`, Spring SQL init, manual versioned SQL, and the Kubernetes Job.
- Test all supported upgrade paths, expand/contract rolling deploys, constraints, lock duration and rollback/forward-fix.
- Define ownership, database roles, tenant predicates, indexes, pool budget, retention, archival and data reconciliation.
- Use fail-closed backup tooling, encrypted/immutable off-cluster copies, manifests/checksums, alerting and restore drills for DB and documents.
- Define RPO/RTO and prove them with measured recovery; the presence of scripts/CronJobs is not evidence of recoverability.

### CI, supply chain and delivery

- Run full relevant unit/integration/contract/migration/security/UI test suites on a controlled schedule; gate critical checks on PR/release.
- Make test tooling reproducible via lockfiles and pinned browser/tool versions; avoid hard-coded developer paths.
- Set blocking vulnerability policy, reviewed exceptions/expiry, secret scanning, IaC checks, SBOM/provenance/signatures and image digest promotion.
- Deploy the artifact that passed CI; use canary/rolling controls, readiness checks, feature flags, rollback and release evidence.
- Reconcile Maven/POM, npm lock, Dockerfiles, Compose, Kustomize, ingress and gateway route ownership.

### Observability, capacity and support

- Set service/user-journey SLOs, error budgets, alert owners, paging hours, severity policy and incident communication.
- Use structured logs, correlation/trace context, latency/error/traffic/saturation, DB pool, queue age/lag, webhook delivery and document processing metrics.
- Redact credentials/PII in API logs, access logs, error traces, events, analytics and diagnostic bundles.
- Load test search, ingestion, application submit, interview scheduling, billing webhook, realtime, exports and peak traffic with representative data.
- Document outage modes, provider timeout/retry limits, DLQ/replay, maintenance, rollback, customer support and post-incident review.

## Release decision visual

```mermaid
flowchart TD
    P0{Migration + storage + backup proven?}
    P0 -->|No| Stop[Do not launch with real customer data]
    P0 -->|Yes| Security{Identity, tenant and privacy tested?}
    Security -->|No| Stop
    Security -->|Yes| Delivery{Immutable deploy + rollback evidence?}
    Delivery -->|No| Stop
    Delivery -->|Yes| Journeys{Critical role journeys pass in staging?}
    Journeys -->|No| Scope[Reduce scope or fix blockers]
    Journeys -->|Yes| Operate{SLO, alert, support and on-call ready?}
    Operate -->|No| Scope
    Operate -->|Yes| Launch[Approve scoped release with evidence]
```

## Scope and limitations

This audit does not establish legal compliance, security certification, availability, production traffic, test pass status, current vulnerabilities, or market leadership. Those need target-market requirements, customer discovery, runtime and security verification, and measured product outcomes.
