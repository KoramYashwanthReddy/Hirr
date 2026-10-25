# MODULE 49 — BASELINE AUDIT

## 1. Architecture Baseline and Service Boundaries

HirrApp is currently architected as a **modular monolith** with clear domain module boundaries evolving towards microservices. It is built on Java 21 and Spring Boot, packaged as a single deployable runnable artifact (`careertrack-backend`).

### Verified Core Modules
- `com.hyrrapp.modules.jobs`: Job management, job form definitions, public job discovery, and application submission endpoints.
- `com.hyrrapp.modules.applications`: Candidate submissions, lifecycle pipeline, stage reviews, and recruiter processing.
- `com.hyrrapp.modules.company`: Company profile, verification reviews, and employer branding.
- `com.hyrrapp.modules.superadmin`: Platform governance, tenant controls, system observability, and resilience administration.
- `com.hyrrapp.modules.subscription`: Tier-based entitlements, feature limits, and billing states.
- `com.hyrrapp.modules.governance`: Audit logging, tenant isolation controls, feature flags, and compliance checks.
- `com.hyrrapp.modules.notifications`: Notification dispatch, event subscriptions, and transactional emails.

### Verification of Architecture Reality
- **Deployment Model**: Monolithic runtime packaging (`jar`) deployed on a shared JVM instance.
- **Database Model**: Single shared PostgreSQL schema backing all JPA entities. Services communicate in-memory via Spring ApplicationContext injection, transactional services, and local event publishing.
- **Messaging/Events**: In-process Spring ApplicationEvents and transactional outbox patterns, with Kafka/Redis abstraction layers designed for external event bus offload.

---

## 2. Existing Observability Infrastructure

Prior to Module 49, HirrApp had established initial observability utilities under `com.hyrrapp.common.observability` and `com.hyrrapp.security.CorrelationFilter`:
- **Micrometer**: Spring Boot Actuator integration providing JVM, HTTP, and database pool gauges.
- **Correlation Propagation**: `CorrelationFilter` and `HttpTracePropagator` capturing `X-Correlation-ID`, `X-Request-ID`, and W3C `traceparent`.
- **MDC Logging Context**: Logback MDC populated with `correlationId`, `traceId`, `spanId`, and `tenantId`.
- **Identified Gap in Baseline**:
  - Missing headers generated mismatched correlation ID and request ID in `CorrelationFilter`.
  - Sensitive PII (passwords, JWT bearer tokens, emails) could inadvertently leak in telemetry logs without a standardized masking engine.
  - Health checks conflated liveness and readiness, causing the pod to fail liveness probes if Redis had intermittent timeouts.

---

## 3. Existing Contract-Testing Tools & Guardrails

- **API Envelopes**: Standardized response format via `ApiResponse<T>` and RFC-7807 compliant `ErrorResponse`.
- **CloudEvents Envelope**: Standardized event format via `EventEnvelope<T>` containing `eventId`, `eventType`, `aggregateId`, `tenantId`, `source`, `timestamp`, and `data`.
- **Guardrail Test Coverage**:
  - `EnterpriseApiAndEventContractTest` and `Module04ApiAndEventContractGuardrailTest` verify serialization backward-compatibility and schema evolution.
  - `Module49DistributedObservabilityAndResilienceTest` adds verified contract tests ensuring additive response field tolerance, tenant isolation, and strict null/empty error structure compliance.

---

## 4. Existing Resilience Mechanisms

HirrApp contains an enterprise resilience library under `com.hyrrapp.common.communication.resilience`:
- `CircuitBreaker`: Thread-safe state machine (`CLOSED`, `OPEN`, `HALF_OPEN`) with configurable failure rate thresholds, half-open trial calls, ring-buffer sliding window, and fallback execution.
- `Bulkhead`: Semaphore-based concurrency isolation preventing thread starvation across slow external integrations (e.g., ATS providers, payment gateways).
- `RetryPolicy`: Exponential backoff with jitter and idempotency guards, avoiding retry storms.
- `CacheAsideService`: Safe degradation when Redis is offline or degraded, serving cached entries or falling back to database retrieval gracefully without throwing exceptions to callers.

---

## 5. Existing Benchmark & Performance Capabilities

Prior to Module 49, performance tests existed primarily as unit assertions with tight execution bounds (e.g., `Module38PerformanceAndScalabilityTest`).
Module 49 establishes:
- `BenchmarkExecutionService` and `BenchmarkResult`: A fully isolated, in-memory reproducible benchmarking harness measuring throughput (ops/sec), median (P50), P90, P95, and P99 latency percentiles, error rates, and GC impact without touching PostgreSQL port 5432.
- Super Admin operational endpoints for triggered safe benchmarks on critical paths (job search, application retrieval, entitlement checks).

---

## 6. Implementation Plan for Module 49

1. **Observability Alignment**:
   - Align `safeCorrelationId` and `safeRequestId` generation in `CorrelationFilter.java` so log correlation is 100% consistent.
   - Enforce sensitive data redaction in traces and logs.
   - Decouple liveness from readiness probes via `HyrrAppLivenessProbeIndicator` and `HyrrAppObservabilityHealthIndicator`.
2. **Contract Testing**:
   - Comprehensive test suite for `ApiResponse`, `ErrorResponse`, and `EventEnvelope` covering backward-compatibility, additive fields, and tenant isolation.
3. **Resilience Engineering**:
   - Verify circuit breaker state transitions, automatic half-open trial recovery, bulkhead isolation rejections, and bounded retry policies with jitter.
4. **Performance Baselines**:
   - Run reproducible benchmarks calculating exact latency percentiles (P50, P90, P95, P99) and ops/sec.
5. **Operational UX & Admin Endpoints**:
   - Implement `SuperAdminObservabilityAndResilienceController` exposing live SLO budgets, circuit breaker management, and on-demand benchmark evaluation.
