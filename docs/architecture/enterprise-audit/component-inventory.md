# HirrApp Component Inventory

**Evidence date:** 2026-10-22  
**Scope:** Repository-visible implementation and deployment definitions. Runtime and production state are not inferred from source presence.

## Runtime and deployment units

| Component | Responsibility and source | Runtime/build/deployment | Data and dependencies | Status |
|---|---|---|---|---|
| HirrApp backend | Spring application, API controllers, business modules, security and static role-specific frontends; `src/main/java/com/hyrrapp`, `src/main/resources/static/app` | One `@SpringBootApplication` (`HyrrAppApplication`), one root Maven project and executable JAR, one backend container (`Dockerfile`, `docker-compose.yml`) | Shared PostgreSQL/JPA and Redis; provider integrations are in-process | Implemented; runtime behavior insufficiently verified |
| PostgreSQL | Persistent application records and schema | Compose dependency, externalizable JDBC configuration | Shared schema (`schema.sql`, 66 scripts under `src/main/resources/db/manual`); no repository evidence of independent domain ownership | Implemented; migration execution/restore unverified |
| Redis | Cache, auth state, locks and invalidation | Compose dependency and shared Spring configuration | Shared Redis instance and key abstractions | Implemented; outage semantics not exercised |
| Web frontend | Role-oriented web experiences served as static assets | Packaged within the backend artifact; no independent frontend build/deployment manifest found | Same-origin `/api` calls in sampled clients | Implemented; browser E2E not run |
| CI workflow | Build/test/deployment automation declaration | `.github/workflows/ci-cd.yml`; execution status unavailable in this audit | Uses repository secrets and external GitHub Actions | Configured; live run unverified |

## Operational component details

| Component | Runtime entry point / artifact / deployment unit | Database and Redis | Internal and external dependencies | Authentication | Tests | Observability | Defects / verification status |
|---|---|---|---|---|---|---|---|
| Backend | `HyrrAppApplication`; root Maven `com.hyrrapp:hyrrapp` executable JAR; one Docker image | Shared PostgreSQL/JPA datasource and shared Redis clients | In-process module calls; SMTP, OAuth/calendar and payment adapters are declared in source | Spring Security, JWT, API-key and internal-service filters; route-wide behavior not exhaustively checked | Full Java suite: 4,631 tests, 0 failures/errors, 3 skipped (H2; Redis disabled) | Actuator health/metrics, correlation/logging code; alerting/traces not proven | One coupled runtime; shared persistence; production integration remains unverified |
| PostgreSQL | Compose `postgres` container for local stack; external DB configuration supported | Owns shared schema; no service-level schema ownership established | Backend via JDBC; image/volume defined in Compose | Database username/password env configuration; production secret injection not exercised | H2/JPA integration tests only; live PostgreSQL validation not run | Compose health check only; no production DB telemetry evidence | 66 manual SQL scripts; migration order, backup/restore unverified |
| Redis | Compose `redis` container; backend Spring Data/custom Redis abstractions | Shared cache/auth/lock/invalidation state | Backend; no broker role verified | Password can be configured; Compose Redis auth and outage behavior not tested | Redis-specific test files exist; execution against live Redis not verified | Health check in Compose; production Redis metrics/alerts unverified | Key ownership and stale/failure semantics need execution tests |
| Frontend assets | Static role apps under `src/main/resources/static/app`; packaged/deployed in backend image | No direct DB/Redis access | Same-origin API calls; external browser/provider behavior not tested | Uses backend authentication/session/JWT contracts | JavaScript tests exist; browser E2E not run | Browser telemetry not established | Coupled release with backend; complete API/role contract matrix absent |
| CI workflow | `.github/workflows/ci-cd.yml`; GitHub-hosted workflow, not a backend runtime artifact | No direct app DB/Redis ownership | GitHub Actions and configured secrets | Repository workflow permissions/secrets; live settings not inspected | Workflow declares Java/tests and E2E; no remote run inspected | Workflow logs only; no evidence of release dashboards/alerts | Pipeline success, branch protection and deployment gates unverified |

## Business capability map

All entries below are package groupings inside the single backend runtime, not separate services. “Code present” does not prove a complete or production-active workflow.

| Capability groups | Source area | Evidence/status |
|---|---|---|
| Identity, authentication, users, candidate/profile/resume | `modules/auth`, `identity`, `user`, `candidate` | Code and tests present; authorization coverage and external OAuth execution unverified |
| Company/tenant, jobs, job search, dynamic forms | `modules/company`, `jobs`, `search` | Code present; shared persistence and tenant policy remain in the same runtime |
| Applications, pipeline, interviews, calendar | `modules/application`, `interview`, `calendar` | Code present; cross-domain transactions/provider behavior need runtime verification |
| Email, notifications, websocket | `modules/email`, `notification`, `websocket` | Delivery/provider and retry code present; live delivery intentionally not exercised |
| Recommendations, automation, background jobs | `modules/recommendation`, `automation`, `jobs` | Scheduled workers and persisted event models present; broker-based inter-service delivery not established |
| Billing, payments, subscriptions, entitlements | `modules/billing`, `subscription` | Provider adapter/webhook code present; payment behavior and configured commercial rules not exercised |
| Administration, audit, integrations, analytics | `modules/superadmin`, `featureflag`, `webhook`, `integration`, `analytics` | Code present; production activation and full workflow coverage unverified |

## Architecture facts

- One root `pom.xml` and one Spring Boot entry point; no Maven reactor modules or separately packaged backend services were found.
- One Docker image contains the application. Compose defines that backend plus PostgreSQL and Redis; no independent deployment definition for domain services was found.
- Domain Java packages share one Spring application context and persistence configuration. A domain-to-table ownership map has not been verified.
- Persisted outbox/inbox, webhook recovery and scheduled processing code exist, but their end-to-end delivery guarantees have not been demonstrated by execution in this audit.
- Credentials and deployment secrets are represented as environment inputs. The Compose file previously supplied fixed production-profile database/JWT defaults; this audit removes those unsafe defaults and makes the internal service key explicit.

## Verification boundaries

The full Java suite passed (4,631 tests, 0 failures/errors, 3 skipped; H2 with Redis disabled). The local JavaScript suite passed 380 tests under Node 24.18.0. Browser E2E, live CI, Docker, production topology/secrets, PostgreSQL/Redis integration, provider accounts, rollback drills, traffic and SLOs are not evidenced. See the [40-module verification matrix](platform-verification-matrix.md) for module-level status and evidence.
