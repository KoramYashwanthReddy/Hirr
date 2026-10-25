# Module 08 — Service Runtime Baseline & Inventory

**Project:** HirrApp Enterprise Microservices Migration  
**Module:** 08 of 50 — Service Runtime Template & Health Contracts  
**Phase:** Phase B — Build Foundation & Shared Platform (Final Module of Phase B)  
**Status:** IMPLEMENTED & VERIFIED  

---

## 1. Executive Summary

As the concluding milestone of **Phase B — Build Foundation & Shared Platform**, **Module 08 — Service Runtime Template & Health Contracts** establishes a production-grade, standardized runtime baseline for existing and future HirrApp services. 

Prior to this module, HirrApp operated with a monolithic core and three early microservice modules (`hyrrapp-gateway`, `hyrrapp-notification-service`, `hyrrapp-billing-service`). While basic Spring Boot dependencies were in place, runtime configurations for Actuator health probes, liveness vs. readiness semantics, graceful shutdown intervals, diagnostic information sanitization, and request correlation lacked a unified specification and programmatic enforcement across the reactor.

Module 08 delivers:
1. A **canonical service runtime reference standard** detailing entry points, packaging, port assignments, and configuration properties.
2. Formal **Liveness and Readiness health contracts**, ensuring that liveness probes never depend on transient external dependencies (database, Redis, Kafka) to prevent cascading restart loops, while readiness probes rigorously verify authoritative dependencies with bounded probe timeouts.
3. Strict **Actuator endpoint exposure controls** restricting web-exposed endpoints to `health`, `info`, and `metrics`, with production manifests configured to `show-details: when_authorized`.
4. Standardized **graceful shutdown behavior** (`server.shutdown: graceful` and `spring.lifecycle.timeout-per-shutdown-phase: 30s`) coordinated with container signal handling.
5. End-to-end **request correlation and W3C distributed tracing context propagation** via `CorrelationAndTraceFilter`, `CorrelationContext`, and `W3CTraceContext`, accompanied by automated thread context cleanup to prevent memory leaks.
6. A **comprehensive automated test suite** (`ServiceRuntimeAndHealthContractsTest.java`) ensuring deterministic verification across the microservices reactor without accessing the protected PostgreSQL database on port `5432`.

---

## 2. Service Inventory & Runtime Matrix

The current HirrApp repository consists of the following independently buildable runtime services:

| Service Name | Artifact ID | Primary Port | Authoritative DB | Actuator Base | Liveness Probe | Readiness Probe | Shutdown Mode | Correlation Filter |
| :--- | :--- | :---: | :--- | :--- | :--- | :--- | :---: | :---: |
| **HirrApp Monolith** | `hyrrapp` | `8080` (or `8081` in reactor) | PostgreSQL (`hyrrapp`) | `/actuator` | `livenessState` | `readinessState,db` | `graceful` (30s) | Configured |
| **HirrApp Edge Gateway** | `hyrrapp-gateway` | `8080` | None (Stateless) | `/actuator` | `livenessState` | `readinessState,gateway` | `graceful` (30s) | `GatewayHeaderSanitizationFilter` |
| **HirrApp Notification** | `hyrrapp-notification-service` | `8082` | PostgreSQL (`notification_db`) | `/actuator` | `livenessState` | `readinessState,db` | `graceful` (30s) | `InternalServiceSecurityFilter` |
| **HirrApp Billing** | `hyrrapp-billing-service` | `8083` | PostgreSQL (`billing_db`) | `/actuator` | `livenessState` | `readinessState,db` | `graceful` (30s) | `InternalServiceSecurityFilter` |
| **Common Platform Lib** | `hyrrapp-common` | N/A (Shared JAR) | None (Zero Persistence) | N/A | N/A | `ServiceDependencyHealthIndicator` | N/A | `CorrelationAndTraceFilter` |

---

## 3. Findings from Runtime Inspection

### 3.1 Health Endpoints and Probes
* **Finding:** While all services imported `spring-boot-starter-actuator`, early YAML manifests lacked explicit health groups separating liveness from readiness. In some instances, database failure could mark the entire process dead rather than unready, risking Kubernetes container restart cascades.
* **Remediation:** Configured explicit `group.liveness.include: livenessState` and `group.readiness.include: readinessState,db` (or `readinessState,gateway`).

### 3.2 Actuator Exposure and Sensitive Information Leakage
* **Finding:** Local development manifests used `management.endpoint.health.show-details: always`. If deployed to staging or production without profile overrides, unauthenticated users could inspect internal database connection status, table details, or IP addresses.
* **Remediation:** Standardized `management.endpoint.health.show-details: when_authorized` with `roles: "ADMIN,SUPER_ADMIN"` across all `application-prod.yaml` files. Verified that health responses strip usernames, passwords, and connection strings.

### 3.3 Graceful Shutdown Configuration
* **Finding:** Although the monolith configured `server.shutdown: graceful`, child microservices required explicit alignment with the 30-second shutdown phase timeout to allow in-flight HTTP requests and database connection pool drains to complete prior to `SIGKILL`.
* **Remediation:** Standardized `server.shutdown: graceful` and `spring.lifecycle.timeout-per-shutdown-phase: 30s` across all microservice configurations.

### 3.4 Request Correlation and Context Propagation
* **Finding:** As services communicate via REST and internal HMAC calls, request traces could be lost if incoming headers (`X-Correlation-ID`, `X-Request-ID`, `traceparent`) were malformed or missing.
* **Remediation:** Validated `CorrelationAndTraceFilter` and `CorrelationContext.sanitizeOrGenerate()`. Tested that dangerous CRLF / header-injection attempts are stripped, W3C traceparents are properly parsed with child span creation, and MDC thread contexts are guaranteed to be cleared in `finally` blocks.

---

## 4. Protected Database Compliance

All runtime inspections and automated tests were conducted under strict enforcement of the **Protected Database Rule**:
* The host PostgreSQL database running on port `5432` was **never accessed, connected to, or modified**.
* All automated unit and slice tests execute against in-memory H2 instances (`jdbc:h2:mem:...;MODE=PostgreSQL`) or mocked DataSource providers.
