# MODULE 06 — BASELINE AND EXISTING INFRASTRUCTURE AUDIT

## 1. Executive Summary & Safety Baseline

Module 06 establishes a production-grade service discovery, configuration management, and resilient inter-service communication foundation across the HirrApp distributed architecture.

Before introducing enhancements or executing test suites, a comprehensive inspection of the repository was conducted across the Spring Boot core monolith and the extracted microservices reactor (`hyrrapp-common`, `hyrrapp-gateway`, `hyrrapp-notification-service`, and `hyrrapp-billing-service`).

### Safety Posture Invariants
1. **Protected Production Database Isolation**: Port `5432` PostgreSQL database was strictly protected from modification, resets, drops, or destructive migrations. All automated integration tests run against isolated in-memory H2 databases (`jdbc:h2:mem:hyrrapp_test`) or isolated MockMvc mock environments.
2. **Working-Tree Preservation**: No destructive Git operations (`git reset --hard`, `git clean -fd`) were used. All existing untracked files and working-tree modifications were maintained intact.
3. **Zero Duplication**: Existing resilience utilities, HTTP clients (`RestClient`), cryptographic signers (`InternalHmacSigner`), and endpoint resolvers (`InternalServiceEndpointResolver`) were verified, reused, and consolidated rather than introducing competing libraries (e.g. avoiding unnecessary Eureka/Consul registries when platform-native DNS suffices).

---

## 2. Repository Structure & Module Inventory

The repository is organized into a hybrid architecture combining a high-performance modular monolith with independent Spring Boot microservices:

```
careertrack-backend/
├── pom.xml                                     <-- Root monolith build descriptor (Java 21, Spring Boot 4.1.1)
├── services/
│   ├── pom.xml                                 <-- Microservices aggregator & parent reactor POM
│   ├── DATABASE_MIGRATION_GOVERNANCE.md        <-- Database schema ownership policies
│   ├── hyrrapp-common/                         <-- Shared contracts, HMAC security, resilience, tracing
│   │   └── src/main/java/com/hyrrapp/common/
│   │       ├── api/                            <-- ApiResponse, ErrorResponse, PageResponse
│   │       ├── communication/                  <-- InternalServiceEndpointResolver, InternalHmacSigner,
│   │       │                                       InternalRestClientFactory, InternalServiceSecurityFilter
│   │       │   └── resilience/                 <-- CircuitBreaker, Bulkhead, RetryPolicy, ResilientInternalExecutor
│   │       ├── event/                          <-- EventEnvelope (Module 04 standard)
│   │       └── observability/                  <-- W3CTraceContext, CorrelationFilter, SensitiveDataRedactor
│   ├── hyrrapp-gateway/                        <-- Reverse-proxy API gateway (Port 8081)
│   │   └── src/main/java/com/hyrrapp/gateway/
│   │       ├── GatewayDispatcherController.java
│   │       ├── GatewayForwardingService.java
│   │       ├── GatewayHeaderSanitizationFilter.java
│   │       ├── GatewayRouteRegistry.java
│   │       └── GatewayHealthIndicator.java
│   ├── hyrrapp-notification-service/           <-- Extracted asynchronous notification service (Port 8082)
│   │   └── src/main/java/com/hyrrapp/notification/
│   │       ├── controller/InternalNotificationController.java (/internal/notifications/dispatch)
│   │       └── service/NotificationDeliveryService.java
│   └── hyrrapp-billing-service/                <-- Extracted commercial billing & entitlement service (Port 8083)
│       └── src/main/java/com/hyrrapp/billing/
│           ├── controller/InternalBillingController.java (/internal/billing/entitlements/{companyId})
│           └── service/BillingService.java
└── src/                                        <-- Core monolith source code (Port 8080)
    ├── main/java/com/hyrrapp/
    │   ├── common/communication/               <-- Consolidated resilience & discovery components
    │   └── modules/                            <-- Domain modules (auth, company, jobs, billing, notification, user)
    └── test/java/com/hyrrapp/common/           <-- Enterprise guardrail & regression test suites
```

---

## 3. Dependency & Technology Stack Inspection

| Layer | Technology | Version | Purpose in Module 06 |
|---|---|---|---|
| **Language Runtime** | Java OpenJDK | `21.0.12` | Virtual threads, records, pattern matching, sealed types |
| **Framework Parent** | Spring Boot | `4.1.1` | Core microservice framework, Actuator health, WebMvc |
| **HTTP Client** | Spring `RestClient` | Native Spring 6.1+ | Non-blocking, functional HTTP client with connection pooling |
| **Cryptographic HMAC** | javax.crypto Mac (HmacSHA256) | Native JDK 21 | Service-to-service message signing and tamper protection |
| **Observability** | Micrometer Core | Native Boot 4.1.1 | Low-cardinality metrics for timeouts, retries, circuit breakers |
| **Distributed Tracing**| W3C Trace Context | Custom W3C Parser | `00-{traceId32}-{spanId16}-{flags02}` propagation |
| **Connection Pooling** | HikariCP | `5.1.0` | High-performance JDBC connection pooling with saturation metrics |
| **Test Engine** | JUnit 5 Jupiter + AssertJ | `5.10.x` / `3.25.x` | Unit, guardrail, and component resilience tests |
| **Security Filter** | Spring Security FilterChain | Spring Security 6.x | Internal HMAC header verification and replay protection |

---

## 4. Existing Inter-Service Communication & Resilience Audit

### 4.1. Service Discovery Resolution
Existing component: [`InternalServiceEndpointResolver.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/InternalServiceEndpointResolver.java)
* **Status**: Reused and validated.
* **Capabilities**:
  * Regex anti-SSRF validation (`^[a-zA-Z0-9_-]{1,64}$`) preventing path traversal, script injection, and control characters.
  * Whitelist of canonical services (`auth`, `company`, `jobs`, `billing`, `notification`, `monolith`, `gateway`, `user`, `profile`).
  * Normalization of legacy and module-specific aliases (e.g. `hirrapp-billing` -> `billing`).
  * Profile-aware resolution: In `prod`, `staging`, and `docker` profiles, resolves to platform DNS (`http://hirrapp-{service}:8080`). In local/test profiles, falls back to `http://localhost:{port}`.
  * Explicit configuration overrides via `hyrrapp.services.endpoints.{serviceName}.baseUrl`.
  * Failure counter metric: `internal.communication.resolution.failures` tagged with target service.

### 4.2. Internal HTTP Client Factory
Existing component: [`InternalRestClientFactory.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/InternalRestClientFactory.java)
* **Status**: Reused and validated.
* **Capabilities**:
  * Configures connection timeouts (default 3000ms) and read timeouts (default 5000ms).
  * Injects [`InternalServiceRequestInterceptor`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/InternalServiceRequestInterceptor.java) which signs outbound requests with HMAC-SHA256 and propagates correlation ID, tenant context, and W3C traceparent.
  * Standardized error handler translating HTTP 4xx/5xx responses into typed `InternalServiceException`.

### 4.3. Distributed Resilience Suite
Existing components in `com.hyrrapp.common.communication.resilience`:
* [`CircuitBreaker.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/resilience/CircuitBreaker.java): Implements state transitions (`CLOSED -> OPEN -> HALF_OPEN -> CLOSED`), trips upon reaching consecutive threshold failures, ignores 4xx client errors, permits trial executions in half-open state.
* [`Bulkhead.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/resilience/Bulkhead.java): Semaphore-based concurrency limiter per downstream service with bounded acquisition timeout, throwing `BulkheadFullException` on saturation.
* [`RetryPolicy.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/resilience/RetryPolicy.java): Retries idempotent HTTP methods (`GET`, `HEAD`, `OPTIONS`, `PUT`, `DELETE`) or `POST` requests bearing explicit `Idempotency-Key` headers on transient network/5xx failures. Strictly refuses to retry 4xx client errors or non-idempotent POSTs.
* [`ResilientInternalExecutor.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/resilience/ResilientInternalExecutor.java): Composes CircuitBreaker, Bulkhead, and RetryPolicy with graceful fallback supplier support.

---

## 5. Verification Baseline Test Results

All verification suites were run against isolated in-memory test databases:

1. **Services Reactor (`services/pom.xml`)**:
   * Command: `./mvnw -f services/pom.xml test`
   * Outcome: **BUILD SUCCESS**
   * Total Tests: **51 passed, 0 failed, 0 skipped**
     * `hyrrapp-common`: 34 passed
     * `hyrrapp-gateway`: 6 passed
     * `hyrrapp-notification-service`: 4 passed
     * `hyrrapp-billing-service`: 7 passed

2. **Root Monolith Guardrail Suite (`pom.xml`)**:
   * Command: `./mvnw test -Dtest="Module06ResilienceAndDiscoveryGuardrailTest" -B`
   * Outcome: **BUILD SUCCESS**
   * Total Tests: **16 passed, 0 failed, 0 skipped**

3. **Combined Root Resilience & Discovery Baseline**:
   * Command: `./mvnw test -Dtest="InternalServiceCommunicationTest,Module37DistributedResilienceTest" -B`
   * Outcome: **BUILD SUCCESS**
   * Total Tests: **24 passed, 0 failed, 0 skipped**
