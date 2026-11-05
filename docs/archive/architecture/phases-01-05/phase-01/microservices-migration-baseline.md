# Module 01: Microservices Migration Baseline & Roadmap Strategy

## 1. Current-State Summary

The HirrApp codebase is situated in an advanced transitional phase:
- **Build Topology**: Dual-mode setup with a monolithic Maven project (`pom.xml`) and a standalone 16-module microservices reactor (`services/pom.xml`). Both compile cleanly and pass their respective test suites without circular dependencies.
- **Microservices Extraction**: 15 microservices have been established in `services/`, each featuring its own application entry point, Spring Security filter chain, localized JPA configuration, and unit/integration test suites (435 passing tests).
- **Runtime Transition**: In production/staging, the system currently deploys a hybrid topology where the Edge Gateway (`hyrrapp-gateway`) routes selected traffic (`/api/v1/billing/**`, `/api/v1/notifications/**`) to extracted microservices, while delegating the remainder to the core monolith kernel (`hyrrapp-core-backend`).
- **Data Persistence**: Tables are segregated logically, but physical database separation has not been completed. All services share `hyrrapp_services` in Docker Compose, and physical foreign keys link core tables in `schema.sql`.

---

## 2. Evidence-Based Readiness Assessment

| Dimension | Status | Evidence / Findings |
|:---|:---:|:---|
| **1. Service Boundaries** | **PASS** | Strict decoupling verified: zero cross-service imports in `services/*`, clean domain package structures. |
| **2. Independent Builds** | **PASS** | `services/pom.xml` builds 16 modules independently in 44.1s; root `pom.xml` compiles 683 test classes in 45.0s. |
| **3. Independent Deployments** | **PARTIAL** | Each service has a dedicated `Dockerfile` and `application.yaml`, but Docker Compose groups them under a shared database container. |
| **4. Data Ownership** | **PARTIAL** | Services own dedicated tables (`notification_events`, `billing_plans`), but physical foreign keys exist across core tables in monolith `schema.sql`. |
| **5. API Contracts** | **PASS** | Standardized `ApiResponse<T>`, `ErrorResponse`, and `PageResponse<T>` envelopes across all services. |
| **6. Event-Driven Communication** | **PARTIAL** | Monolith uses in-process `EnterpriseEventBus`. Outbox/inbox JPA tables exist, but production Kafka listener bindings are incomplete. |
| **7. Authentication & IAM** | **PASS** | Stateless JWT authentication, role checks, and constant-time HMAC-SHA256 inter-service signatures verified. |
| **8. Tenant Isolation** | **PASS** | `TenantContextFilter`, `X-Company-ID` validation, and tenant security audit logging verified end-to-end. |
| **9. Configuration Management** | **PASS** | Externalized YAML configuration with environment variable defaults (`${VAR:default}`) and secret hygiene checks. |
| **10. Observability** | **PARTIAL** | Health endpoints (`/actuator/health`), W3C trace correlation (`X-Correlation-ID`), and logback configurations exist; distributed OpenTelemetry collector tracing pending. |
| **11. Reliability** | **PARTIAL** | Circuit breakers and retry policies implemented in `hyrrapp-common`; asynchronous Kafka replay required for full fault tolerance. |
| **12. Testing Baseline** | **PASS** | 435 microservices tests + 11 architecture guardrail tests + 685 frontend tests passing cleanly (1,131 total passing tests). |
| **13. Deployment Automation** | **PASS** | Complete multi-stage Dockerfiles, Docker Compose, Kubernetes manifests, and GitHub Actions CI/CD workflows exist. |
| **14. Database Migration Safety** | **PARTIAL** | 119 versioned migration scripts and `migration_ledger_records` exist; formal Flyway/Liquibase CI runner pending. |
| **15. Frontend Integration** | **PASS** | 331 HTML views, 596 JS modules, zero frontend framework baggage, honest empty states, and client error scrubbing. |
| **16. Operational Recovery** | **PARTIAL** | Database backup/recovery scripts in `scripts/backup/` and `scripts/recovery/`; automated multi-region failover pending. |

---

## 3. Mandatory Service Extraction Constraints

1. **Logical Foreign Keys Only**: Microservices must never declare SQL foreign key constraints referencing tables owned by other services. All inter-service references must be stored as raw scalar IDs (`companyId: Long`, `userId: Long`, `jobId: Long`).
2. **Single-Writer Principle**: A table may be written to exclusively by its owning microservice. Read access by other domains must occur via public/internal REST APIs or synchronized read-model event projections.
3. **Internal Cryptographic Ingress**: All non-public APIs (`/internal/**`) must require signed HMAC-SHA256 headers with verified timestamps within a 5-minute replay window.
4. **Tenant Isolation Invariant**: Tenant context (`tenantId` / `companyId`) must be propagated across all inter-service HTTP headers and Kafka event metadata.
5. **Fail-Open Cache & Rate Limiting**: The failure of Redis must never cause database write operations or primary business transactions to abort.

---

## 4. Recommended Implementation Sequence for Modules 2–50

The frozen 50-module roadmap should be executed in four disciplined phases:

```
Phase 1 (Modules 2–12): Edge, Security & Platform Foundation
  └── Gateway hardening, JWT validation, rate limiting, and core service templates.
Phase 2 (Modules 13–24): Auxiliary Satellites & Asynchronous Messaging
  └── Notification, Billing, and Social services extraction; Kafka broker binding.
Phase 3 (Modules 25–40): Core Recruitment Domain Decoupling
  └── Identity, Company, Jobs, Applications, and Interviews independent data separation.
Phase 4 (Modules 41–50): Intelligence, Governance & Full Monolith Decommissioning
  └── Recommendations, Search, Platform Governance, and Monolithic Kernel cutover.
```

### Detailed Phase Breakdown:
- **Modules 2–6**: Edge API Gateway routing, header sanitization, circuit breakers, and upstream error translation.
- **Modules 7–12**: Shared library contracts, inter-service HMAC security, correlation context, and Redis rate limiting.
- **Modules 13–18**: Identity Service and Candidate Profile Service extraction with dedicated database schemas.
- **Modules 19–24**: Company & Workspace Management Service, team member access, and enterprise verification.
- **Modules 25–30**: Jobs Service extraction, dynamic job form engine, and job lifecycle state machine.
- **Modules 31–36**: Applications Service extraction, ATS pipeline stages, and duplicate submission cooldowns.
- **Modules 37–40**: Interview & Scheduling Service extraction, calendar sync, and double-booking prevention.
- **Modules 41–44**: Social Networking & Messaging Services extraction (STOMP WebSocket chat).
- **Modules 45–48**: AI Recommendation & Search Services extraction (Elasticsearch indexing).
- **Modules 49–50**: Governance, Super Admin, final production cutover, and decommissioning of the monolithic kernel.

---

## 5. Major Migration Risks & Mitigation Strategy

| Risk | Impact | Architectural Mitigation Strategy |
|:---|:---|:---|
| **Data Synchronization Drift** | Inconsistencies between monolithic database and extracted services during cutover. | Implement dual-write transactional outbox with change-data-capture (CDC) and reconciliation ledgers (`migration_ledger_records`). |
| **Cascading Gateway Timeouts** | Gateway latency spikes if downstream microservice slows down. | Enforce per-route circuit breakers (Resilience4j) with fast-fail HTTP 504/502 responses and degraded fallbacks. |
| **Distributed Transaction Failures** | Cross-service workflows (e.g. Job Posting + Quota Consumption) fail midway. | Implement Saga Orchestrator (`com.hyrrapp.common.saga.DefaultSagaCoordinator`) with explicit compensating transactions. |
| **Host Port 5432 Contamination** | Migration or test scripts inadvertently mutating local developer database. | Enforce port isolation in CI and local Docker Compose (`port 5433` for services; port `5432` fail-closed). |

---

## 6. Acceptance Criteria for Future Phases

Prior to declaring any subsequent module complete, the implementation must satisfy:
1. **Independent Build**: The modified service compiles cleanly via its own Maven POM.
2. **Dedicated Test Suite**: 100% of the service's unit and integration tests pass without relying on an external persistent database.
3. **Architecture Guardrails**: Zero cross-service package imports, zero foreign keys to external tables, and HMAC validation on internal endpoints.
4. **CI/CD Integration**: The build passes within GitHub Actions (`ci-cd.yml`) and container security standards (non-root `10001:10001` user).
5. **Zero Disruption to Preserved Code**: Monolith functionality remains intact until formal traffic cutover via the Gateway.

---

## 7. Unverified Items & Blockers

1. **Multi-Node Kafka Cluster Under Load**: Evaluated via single-broker Compose configuration; high-throughput partition rebalancing under production load remains unverified.
2. **Third-Party OAuth2 Providers**: Google and GitHub SSO redirection verified via unit mocks; live consent callbacks require production client secrets.
3. **High-Concurrency Distributed Redis Lock Eviction**: Tested under single-instance Redis; Redis Sentinel or Cluster auto-failover was not verified.

