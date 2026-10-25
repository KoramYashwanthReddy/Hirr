# PHASE A — OBSERVABILITY BASELINE & COMPONENT INVENTORY

## 1. Baseline Assessment Overview

Before implementing improvements for Module 05, the existing codebase was thoroughly inspected across both the monolithic core and extracted microservices (`hyrrapp-gateway`, `hyrrapp-notification-service`, `hyrrapp-billing-service`, and `hyrrapp-common`).

This baseline report captures the confirmed state of observability tooling, capabilities present prior to Module 05, identified gaps, and architectural resolutions.

---

## 2. Component Inventory

| Observability Dimension | Monolith Implementation | Extracted Services Implementation | Baseline Status | Confirmed Gap Prior to Module 05 |
|---|---|---|---|---|
| **Spring Boot Actuator** | Configured via `spring-boot-starter-actuator` in root `pom.xml`. Exposure restricted to `/actuator/health` in `application.properties`. | Configured in `services/hyrrapp-gateway`, `hyrrapp-notification`, and `hyrrapp-billing`. | **Present** | Management endpoints lacked standardized security headers; extracted services lacked unified custom health contributor in `hyrrapp-common`. |
| **Micrometer Core & Prometheus** | `micrometer-core` present; `HttpRequestObservabilityMetrics` registered. | `hyrrapp-common` lacked `micrometer-core` dependency; services had no inter-service communication metrics. | **Partial** | Missing internal REST call timers, timeout counters, and transactional outbox backlog metrics. |
| **Request Correlation & MDC** | `CorrelationFilter` handled `X-Request-ID` and `X-Correlation-ID`. MDC cleared post-request. | `InternalServiceSecurityFilter` validated HMAC but did not extract or echo correlation/trace IDs. | **Partial** | Extracted services did not propagate `X-Correlation-ID` downstream or echo it in responses. |
| **W3C Distributed Tracing** | `W3CTraceContext` existed in monolith `com.hyrrapp.common.observability.correlation`. | `hyrrapp-common` did not have `W3CTraceContext`; gateway did not forward `traceparent`. | **Absent in Services** | Trace context was severed when requests traversed from `hyrrapp-gateway` to downstream microservices. |
| **Internal REST Client Instrumentation** | Custom `InternalRestClientFactory` configured timeouts and HMAC headers. | `InternalServiceRequestInterceptor` injected HMAC and `X-Caller-Service`, but no trace context or metrics. | **Partial** | No metrics recorded for downstream REST call duration, timeouts, or retries. |
| **Database & HikariCP Metrics** | Spring Boot automatically instruments HikariCP pools when Actuator and Micrometer are active. | Microservices configure independent H2/PostgreSQL Hikari pools with `poolName` set. | **Present** | Health checks did not isolate non-blocking DB connectivity testing with timeouts. |
| **Transactional Outbox Observability** | Outbox polling job existed (`TRANSACTIONAL_OUTBOX_PUBLISH`). | Microservices had basic inbox/outbox tables without backlog or oldest-event age gauges. | **Partial** | Engineers could not monitor outbox queue lag or detect stuck event deliveries. |
| **Sensitive Data Redaction** | `SensitiveDataRedactor` scrubbed passwords, JWTs, and emails. | Missing in `hyrrapp-common`; unquoted key-value query strings (`password=...`) and credit card numbers were unredacted. | **Partial** | Risk of log leakage for query strings, payment cards, CVVs, and raw database exception traces. |

---

## 3. Confirmed Gaps and Implemented Resolutions

### Gap 1: Inconsistent W3C Trace Context Across Service Boundaries
* **Issue:** While the monolith had an initial `W3CTraceContext`, `hyrrapp-common` lacked this utility. As a result, microservices (`hyrrapp-gateway`, `hyrrapp-notification`, `hyrrapp-billing`) could not parse or create W3C spans.
* **Resolution:** Replicated and hardened [W3CTraceContext.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/observability/correlation/W3CTraceContext.java) in `hyrrapp-common`. Instrumented `GatewayForwardingService`, `InternalServiceRequestInterceptor`, and `InternalServiceSecurityFilter` to extract, create child spans, and forward the canonical `traceparent` header.

### Gap 2: Absence of Operational Metrics for Inter-Service REST Calls
* **Issue:** When an internal HTTP call timed out or failed, no metrics counter or timer recorded the event with bounded service-level tags.
* **Resolution:** Implemented [InternalCommunicationMetrics.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/observability/metrics/InternalCommunicationMetrics.java) across `hyrrapp-common` and monolith. Integrated metrics collection into `InternalRestClientFactory` and `InternalServiceRequestInterceptor` with strict bounded tags (`caller`, `target_service`, `status_class`, `outcome`).

### Gap 3: Missing Backlog and Dead-Letter Observability for Transactional Outbox
* **Issue:** Outbox publishers had no mechanism to report gauge metrics for pending events or oldest event age, preventing alerts on accumulating backlogs.
* **Resolution:** Implemented [OutboxObservabilityMetrics.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/observability/metrics/OutboxObservabilityMetrics.java) providing real-time `hyrrapp.outbox.backlog` and `hyrrapp.outbox.oldest_event_age_seconds` gauges, plus dispatch, retry, and quarantine counters.

### Gap 4: Sensitive Data Leaks in Unquoted Query Logs and Exception Messages
* **Issue:** Exception messages containing JDBC connection URLs (`jdbc:postgresql://host:5432/db?password=...`) or raw SQL errors could leak internal credentials and database topology into application logs.
* **Resolution:** Enhanced [SensitiveDataRedactor.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/observability/logging/SensitiveDataRedactor.java) with `UNQUOTED_PARAM_PATTERN`, credit card number masks, CVV masks, and `sanitizeExceptionMessage(...)` which automatically strips PostgreSQL/Hibernate connection strings and replaces raw SQL errors with safe operational descriptions.

### Gap 5: Coupled Liveness and Readiness
* **Issue:** In simple Actuator configurations, a temporary DB hiccup could report the entire service down, prompting container orchestrators (Kubernetes / Docker) to kill and restart the process, exacerbating transient outages.
* **Resolution:** Implemented [ServiceDependencyHealthIndicator.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/observability/health/ServiceDependencyHealthIndicator.java) with explicit 2-second non-blocking connectivity probes (`conn.isValid(2)`). If the database is unreachable, readiness fails (traffic is paused) while liveness remains UP (process survives without restart looping).
