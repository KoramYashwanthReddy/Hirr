# MODULE 05 — OBSERVABILITY, DISTRIBUTED TRACING & SERVICE HEALTH

## 1. Executive Summary

Module 05 establishes comprehensive, enterprise-grade observability, distributed tracing context propagation, low-cardinality operational metrics, sanitized structured logging, and robust service health semantics across the HirrApp distributed architecture.

The platform comprises the Spring Boot core monolith and independent microservices (`hyrrapp-gateway`, `hyrrapp-notification-service`, `hyrrapp-billing-service`, supported by shared library `hyrrapp-common`). Module 05 builds directly upon Module 04's API contracts, event envelopes, and HMAC security foundations, ensuring that engineers can rapidly answer:
* Which service handled each request.
* Which downstream dependency or internal call failed or timed out.
* How distributed requests traversed service boundaries via W3C trace context.
* Whether background jobs or transactional outbox events are accumulating.
* Whether services are healthy, live, and ready to accept traffic.
* Whether database connection pools or external integrations are degraded.

All observability components strictly enforce sensitive data redaction (zero leak of credentials, tokens, CVVs, passwords, or PII) and bounded metric label cardinality (protecting Prometheus time-series registries from explosion).

---

## 2. Architectural Decisions Summary

| ADR ID | Decision Title | Scope | Summary & Rationale |
|---|---|---|---|
| **ADR-05-01** | Standardized W3C Traceparent Context | Distributed Tracing | Uses W3C Trace Context recommendation (`00-{traceId32}-{spanId16}-{flags02}`) across gateway forwarding, internal REST clients, and asynchronous event envelopes. |
| **ADR-05-02** | Zero-Leak Sensitive Data Redaction | Structured Logging | Centralizes `SensitiveDataRedactor` across logs, traces, and exception sanitization. Scrubs JWTs, passwords, OTPs, API keys, CVVs, credit cards, and database URLs. |
| **ADR-05-03** | Strict Low-Cardinality Metric Labeling | Micrometer Metrics | Normalizes URIs to static route templates (`/api/jobs/{id}`) and restricts labels to bounded alphabetic sets. Never tags metrics with user IDs, emails, or raw UUIDs. |
| **ADR-05-04** | Decoupled Liveness vs Readiness Health Probes | Service Health | Isolates process liveness (is the JVM responsive?) from service readiness (is the authoritative DB reachable?). Prevents temporary DB hiccups from causing cascading container restart loops. |
| **ADR-05-05** | Safe Fail-Open Observability Interceptors | Reliability | Metrics recording, trace parsing, and MDC logging fail open (`try-catch` with trace logs) so instrumentation failures never abort critical business transactions. |
| **ADR-05-06** | Asynchronous Context Propagation | Worker Threads | `MdcTaskDecorator` captures MDC and correlation attributes from submitting threads and attaches them to async task executions, guaranteeing post-execution cleanup. |

---

## 3. Documentation Suite Navigation

| Document | Purpose & Key Topics |
|---|---|
| [1. Observability Baseline](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/observability-metrics-and-tracing/observability-baseline.md) | Source-backed inventory of Actuator, Micrometer, HikariCP, and identified gaps. |
| [2. Structured Logging](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/observability-metrics-and-tracing/structured-logging.md) | Standard fields, log levels, correlation IDs, sensitive data scrubbing, and injection prevention. |
| [3. Distributed Tracing](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/observability-metrics-and-tracing/distributed-tracing.md) | W3C traceparent lifecycle, gateway propagation, internal REST client headers, and async spans. |
| [4. Metrics Catalog](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/observability-metrics-and-tracing/metrics-catalog.md) | Application, HikariCP, internal communication, outbox backlog, and delivery metrics. |
| [5. Health & Readiness](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/observability-metrics-and-tracing/health-and-readiness.md) | Health indicators, liveness vs readiness semantics, actuator endpoint protection. |
| [6. Alerting & SLIs](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/observability-metrics-and-tracing/alerting-and-sli.md) | SLIs, SLO targets, and Prometheus alerting rules for production monitoring. |
| [7. Failure Diagnostics](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/observability-metrics-and-tracing/failure-diagnostics.md) | Diagnosing timeouts, outbox accumulation, auth failures, and DB saturation safely. |
| [8. Verification Results](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/observability-metrics-and-tracing/verification-results.md) | Automated test execution evidence across monolith and services reactor. |
| [9. Module 05 Acceptance Matrix](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/observability-metrics-and-tracing/acceptance-matrix.md) | Line-by-line verification against all Module 05 technical requirements. |

---

## 4. Verification & Testing Status

| Scope | Location | Tests Run | Failures | Errors | Result |
|---|---|---|---|---|---|
| Services Reactor (`hyrrapp-common`) | `services/hyrrapp-common/` | 18 | 0 | 0 | **PASSED** |
| Services Reactor (`hyrrapp-gateway`) | `services/hyrrapp-gateway/` | 6 | 0 | 0 | **PASSED** |
| Services Reactor (`hyrrapp-notification`) | `services/hyrrapp-notification-service/` | 4 | 0 | 0 | **PASSED** |
| Services Reactor (`hyrrapp-billing`) | `services/hyrrapp-billing-service/` | 7 | 0 | 0 | **PASSED** |
| Root Monolith Shared Observability | `src/test/` | 10 | 0 | 0 | **PASSED** |
| Root Monolith Module 05 Guardrails | `src/test/` | 6 | 0 | 0 | **PASSED** |
| PostgreSQL Safety Protection | Port 5432 Guard | - | - | - | **PROTECTED (H2 Isolated)** |
| **Total Automated Tests** | **Full System** | **51** | **0** | **0** | **100% SUCCESS** |
