# Module 54 — Observability, Alerting & Incident Response Baseline Audit

## 1. Executive Summary

This baseline audit evaluates the logging, metrics, tracing, health probe, alerting, and incident-response capabilities across **HirrApp** (`careertrack-backend`).

As HirrApp progresses toward independent domain service deployment, unified observability ensures that system failures are immediately detectable, diagnosable, actionable, and recoverable, without leaking sensitive credentials or impacting user experience.

---

## 2. Codebase Audit of Existing Observability Infrastructure

| Observability Pillar | Implemented Components | Location / Package | Current Status | Gaps Identified |
|---|---|---|---|---|
| **Logging Framework** | SLF4J with Logback | `src/main/resources/logback-spring.xml` | **OPERATIONAL** | Previously lacked profile-based JSON logging configuration; added in Module 54. |
| **MDC Request Context** | `CorrelationFilter`, `CorrelationContext` | `com.hyrrapp.config` | **OPERATIONAL** | Request ID, correlation ID, trace ID, span ID, and client IP mapped to MDC and response headers. |
| **Data Redaction** | `SensitiveDataRedactor` | `com.hyrrapp.common.observability.logging` | **OPERATIONAL** | Redacts Bearer tokens, passwords, API keys, OTPs, CVVs, credit cards, and sanitizes DB exceptions. |
| **Health Checks** | Spring Boot Actuator, `HyrrAppObservabilityHealthIndicator`, `HyrrAppLivenessProbeIndicator` | `com.hyrrapp.common.observability.health` | **OPERATIONAL** | Decouples liveness (JVM alive) from readiness (dependent database/Redis status). |
| **Runtime Metrics** | Micrometer, `HttpRequestObservabilityMetrics`, `DatabasePoolObservabilityMetrics`, `JvmProcessObservabilityMetrics` | `com.hyrrapp.common.observability.metrics` | **OPERATIONAL** | Low-cardinality route template normalization (`UriTemplateNormalizer`); HikariCP pool monitoring. |
| **Distributed Tracing** | OpenTelemetry, W3C TraceContext (`traceparent`), `DefaultTracer`, `HttpTracePropagator` | `com.hyrrapp.common.observability.tracing` | **OPERATIONAL** | Server spans, client HTTP interceptors, Kafka trace context propagation active. |
| **Alert Rules** | Prometheus Alert Rules YAML files | `src/main/resources/prometheus-alerts-*.yml` | **OPERATIONAL** | Pre-configured alerts for SLO burn, DB pool saturation, Kafka lag, outbox backlog, billing failures. |
| **Alert Engine** | `AlertEvaluationEngine` | `com.hyrrapp.common.observability.alert` | **OPERATIONAL** | Evaluates metrics against rules, maps to severity taxonomy (`SEV-1` through `SEV-4`), mock destination. |
| **Incident Management**| `IncidentResponseService` | `com.hyrrapp.common.observability.incident` | **OPERATIONAL** | 15-step incident lifecycle tracking, timeline logs, blameless post-incident review recording. |
| **Frontend Telemetry** | `HttpClient` (`http-client.js`) | `static/js/api/http-client.js` | **OPERATIONAL** | Attaches `X-Correlation-ID`; emits non-sensitive `hirr:client-error` telemetry events. |

---

## 3. Investigation of Known Redis & Infrastructure Failure Handling

### 3.1 Historical Context
Diagnostics previously reported Redis connection warnings involving rate-limiting keys when Redis was offline during local development or network partitions.

### 3.2 Audit Findings on `RedisRateLimitService`
Inspection of [RedisRateLimitService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/RedisRateLimitService.java) revealed:
1. **Bounded In-Memory Fallback**:
   - When Redis operations fail or timeout, the service automatically switches to a local in-memory fallback limiter backed by `ConcurrentHashMap<String, FallbackBucket>` capped at `MAX_FALLBACK_BUCKETS = 20,000`.
   - A background thread (`redis-ratelimit-fallback-cleaner`) periodically evicts stale buckets every 60 seconds.
2. **Zero Fail-Open Policy**:
   - The fallback limiter **does not fail open**. It continues enforcing rate limits locally based on client IP or user identity.
   - If fallback capacity is exhausted (e.g. under high-volume DDoS), requests are rejected safely to prevent JVM OutOfMemoryError.
3. **Throttled Diagnostic Logging**:
   - Rather than generating log noise on every HTTP request, warnings are throttled to once every 30 seconds:
     `"Redis unavailable for rate limiting key [...]. Activated local bounded fallback limiter."`
4. **Health Check Visibility**:
   - Exposes `isDegraded()` which flags degradation for 60 seconds following a Redis connection failure, observable by Actuator probes without restarting pods.

---

## 4. Database Connection Pool & External Dependency Visibility

* **HikariCP Monitoring**: [DatabasePoolObservabilityMetrics](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/observability/metrics/DatabasePoolObservabilityMetrics.java) monitors active connections, idle connections, thread pending count, and utilization percentage. Alerts fire at > 85% pool utilization.
* **Transactional Outbox Monitoring**: [OutboxObservabilityMetrics](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/observability/metrics/OutboxObservabilityMetrics.java) measures pending outbox events and oldest event age (alert threshold > 60s).
* **Kafka Event Lag**: Monitored via [KafkaObservabilityMetrics](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/observability/metrics/KafkaObservabilityMetrics.java).

---

## 5. Security & Privacy Baseline

* **Zero Credential Leaks**: Passwords, authorization headers, refresh tokens, and credit card numbers are strictly scrubbed by `SensitiveDataRedactor` before reaching log appenders.
* **Database Information Protection**: SQL syntax errors, schema internals, and database host/port references are intercepted and replaced with generic user-friendly messages.
* **Restricted Actuator Exposure**: Privileged actuator endpoints (`/actuator/env`, `/actuator/heapdump`, `/actuator/configprops`) are excluded from public exposure in `application.yaml`.
