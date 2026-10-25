# HIRRAPP — MODULE 06: SERVICE DISCOVERY, DYNAMIC CONFIGURATION & RESILIENT INTER-SERVICE COMMUNICATION

## 1. Executive Summary

Module 06 delivers a production-grade, highly resilient inter-service communication, discovery, and configuration architecture across the HirrApp Spring Boot core monolith, reverse-proxy API Gateway, and extracted microservices (`hyrrapp-common`, `hyrrapp-gateway`, `hyrrapp-notification-service`, `hyrrapp-billing-service`).

Building directly upon Module 04's API and event contracts and Module 05's observability and distributed tracing foundations, Module 06 guarantees:
1. **Platform-Native Service Discovery**: Eliminates complex, failure-prone external registries (e.g. Eureka/Consul) by leveraging native container DNS with anti-SSRF canonical service name resolution.
2. **Layered Distributed Resilience**: Seamlessly orchestrates explicit timeouts, bounded retries with full jitter, circuit breakers with half-open trial execution, and semaphore bulkheads with graceful fallback handling.
3. **Zero-Trust Inter-Service Security**: Enforces cryptographic HMAC-SHA256 message signing, timestamp skew validation (<300s), and anti-replay nonce deduplication across all internal service calls.
4. **Multi-Tenant Context Preservation**: Ensures tenant isolation across concurrent requests and prevents cross-tenant data leakage or spoofing.
5. **Decoupled Service Health Semantics**: Distinguishes process liveness from dependency readiness, preventing cascading container restarts while supporting 30-second graceful connection draining.

---

## 2. Architecture Decisions & Policies Summary

| ADR ID | Title | Scope | Key Architecture Invariant |
|---|---|---|---|
| **ADR-06-01** | Platform-Native DNS Discovery | Service Discovery | Adopts container DNS (`hirrapp-{service}:8080`) over Eureka/Consul; prevents operational bloat; enforces anti-SSRF canonical service whitelist. |
| **ADR-06-02** | Immutable Configuration Deployments | Config Management | Rejects runtime dynamic refresh for cryptographic keys to avoid desynchronization race conditions; uses zero-downtime rolling updates. |
| **ADR-06-03** | Bounded Retries with Full Jitter | Resilience Policy | Limits retries to 3 attempts with exponential backoff & jitter; strictly forbids retrying 4xx client errors or non-idempotent POSTs without `Idempotency-Key`. |
| **ADR-06-04** | Circuit Breaker State Machine | Failure Recovery | Transitions `CLOSED -> OPEN` after 5 consecutive 5xx/network failures; fast-fails for 10s; validates recovery via 3 trial calls in `HALF_OPEN`. |
| **ADR-06-05** | Bulkhead Concurrency Limiter | Thread Isolation | Bounds concurrent calls to 25 per downstream service with 250ms acquisition wait, preventing a slow dependency from exhausting caller resources. |
| **ADR-06-06** | Zero-Trust HMAC & Anti-Replay | Inter-Service Security | Re-verifies HMAC-SHA256 signatures, timestamps, and unique nonces at each service boundary; gateway strips spoofed headers at ingress. |

---

## 3. Documentation Suite Navigation

| Document | Purpose & Key Topics |
|---|---|
| [1. Baseline & Existing Infrastructure](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/resilience-and-configuration-management/baseline-and-existing-infrastructure.md) | Inspection of POMs, ports, entry points, dependencies, and database safety baseline. |
| [2. Service Catalog & Boundaries](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/resilience-and-configuration-management/service-catalog-and-communication-boundaries.md) | Canonical service identities, listening ports, health endpoints, and database ownership. |
| [3. Service Discovery Strategy](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/resilience-and-configuration-management/service-discovery.md) | Multi-environment DNS resolution, alias mapping, anti-SSRF validation, and DNS TTL. |
| [4. Configuration Management](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/resilience-and-configuration-management/configuration-management.md) | Precedence order, typed `@ConfigurationProperties`, profiles, and rolling deployment model. |
| [5. Configuration Security](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/resilience-and-configuration-management/configuration-security.md) | Zero-leak secret handling, environment injection, log masking, and entropy validation. |
| [6. Resilient Communication](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/resilience-and-configuration-management/resilient-communication.md) | Orchestration of timeouts, retries, circuit breakers, bulkheads, and fallback suppliers. |
| [7. Timeout & Retry Policy](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/resilience-and-configuration-management/timeout-and-retry-policy.md) | Connect/read timeouts, exponential backoff with full jitter formula, and idempotency rules. |
| [8. Circuit Breaker & Bulkhead Policy](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/resilience-and-configuration-management/circuit-breaker-and-bulkhead-policy.md) | State machine transitions, failure thresholds, half-open permits, and semaphore limits. |
| [9. Security & Tenant Isolation](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/resilience-and-configuration-management/security-and-tenant-isolation.md) | HMAC-SHA256 signing, replay nonce guards, ingress header sanitization, and thread safety. |
| [10. Observability Integration](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/resilience-and-configuration-management/observability-integration.md) | W3C `traceparent` propagation, low-cardinality Micrometer metrics, and error attribution. |
| [11. Health-Aware Routing](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/resilience-and-configuration-management/health-aware-routing.md) | Decoupled liveness vs readiness, non-blocking health indicators, and graceful draining. |
| [12. Verification Results](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/resilience-and-configuration-management/verification-results.md) | Complete automated test execution evidence across microservices reactor and root monolith. |
| [13. Operational Readiness](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/resilience-and-configuration-management/operational-readiness.md) | Docker Compose topology, Kubernetes readiness, and production alerting playbook. |
| [14. Final Acceptance Matrix](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/resilience-and-configuration-management/acceptance-matrix.md) | Line-by-line requirement status, changes made, and test evidence. |

---

## 4. Reconciled Automated Test Verification

All tests were executed against isolated in-memory test databases without touching the protected PostgreSQL instance on port `5432`:

```
========================================================================================
HIRRAPP MODULE 06 — AUTOMATED TEST SUITE RECONCILIATION
========================================================================================
1. Services Reactor (`services/pom.xml`):
   • hyrrapp-common (Contracts, HMAC, Resilience):    34 passed / 0 failed / 0 skipped
   • hyrrapp-gateway (Routing, Header Sanitization):    6 passed / 0 failed / 0 skipped
   • hyrrapp-notification-service (Delivery, DB):      4 passed / 0 failed / 0 skipped
   • hyrrapp-billing-service (Pricing, Idempotency):   7 passed / 0 failed / 0 skipped
   Subtotal Reactor Tests:                            51 passed / 0 failed / 0 skipped

2. Root Monolith Guardrail & Regression Suites (`pom.xml`):
   • Module06ResilienceAndDiscoveryGuardrailTest:     16 passed / 0 failed / 0 skipped
   • ConfigurationBaselineAndValidationTest:          17 passed / 0 failed / 0 skipped
   • InternalServiceCommunicationTest:                12 passed / 0 failed / 0 skipped
   • Module37DistributedResilienceTest:               12 passed / 0 failed / 0 skipped
   Subtotal Root Monolith Tests:                      57 passed / 0 failed / 0 skipped

========================================================================================
TOTAL AUTOMATED TESTS VERIFIED:                      108 PASSED / 0 FAILED / 0 SKIPPED
BUILD STATUS:                                        100% SUCCESS (EXIT CODE 0)
========================================================================================
```

---

## 5. Known Limitations & External Blockers

1. **External Payment Provider Webhook Delivery**: Live third-party webhooks from Razorpay or Stripe require external network routing / public URLs (e.g. ngrok or AWS API Gateway). In test suites, these are simulated using mock HMAC cryptographic signatures.
2. **Prometheus / Grafana Centralized Dashboards**: Metrics are emitted via Micrometer `SimpleMeterRegistry` and exposed on `/actuator/prometheus`. Centralized time-series visualization requires a running Prometheus scraper.
3. **Distributed Trace Backend (Jaeger / Zipkin)**: Traces are fully populated with W3C `traceparent` headers and logged in structured MDC JSON format; visualization requires an external OpenTelemetry collector.

---

## 6. Module 07 Readiness

Module 06 establishes all prerequisites for Module 07:
* Service identities and endpoints are canonicalized and protected against SSRF.
* Inter-service HTTP calls are protected by timeouts, retries, circuit breakers, and bulkheads.
* Multi-tenant context and W3C traceparents propagate seamlessly across microservices.
* Secret keys and configuration are verified and validated at startup.
