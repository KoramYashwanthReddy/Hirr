# MODULE 06 — CENTRALIZED, ENVIRONMENT-AWARE CONFIGURATION

## 1. Configuration Architecture & Precedence Model

HirrApp implements a hierarchical, typed configuration architecture utilizing Spring Boot's `@ConfigurationProperties` mechanism combined with strict startup safety validation.

### Configuration Resolution Order (Highest to Lowest Precedence)
1. **Command-Line Arguments & JVM System Properties** (`-Dhyrrapp.services...`)
2. **OS Environment Variables** (e.g. `HYRRAPP_SERVICES_INTERNAL_SERVICE_KEY`)
3. **Deployment Orchestrator ConfigMaps & Secrets** (Kubernetes Secrets / Docker Compose `.env`)
4. **Profile-Specific Application Configuration** (`application-prod.yaml`, `application-staging.yaml`, `application-test.yaml`)
5. **Base Application Configuration** (`application.yaml` in root and extracted services)
6. **Code Defaults** (Declared default values in `@ConfigurationProperties` classes)

---

## 2. Typed Configuration Properties Catalog

The primary configuration namespace for internal communication and resilience is `hyrrapp.services`, encapsulated in [`InternalServiceProperties.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/InternalServiceProperties.java):

```yaml
hyrrapp:
  services:
    local-service-name: "hirrapp-monolith"
    internal-service-key: "${INTERNAL_SERVICE_KEY:internal-service-secret-key-min-32-chars-long}"
    default-connect-timeout-ms: 3000
    default-read-timeout-ms: 5000
    
    # Retry Policy
    retry-max-attempts: 3
    retry-initial-backoff-ms: 100
    retry-max-backoff-ms: 1000
    retry-backoff-multiplier: 2.0
    
    # Circuit Breaker Policy
    circuit-breaker-failure-threshold: 5
    circuit-breaker-open-duration-seconds: 10
    circuit-breaker-half-open-permits: 3
    circuit-breaker-slow-call-threshold-seconds: 3
    
    # Bulkhead Concurrency Limiter
    bulkhead-max-concurrent-calls: 25
    bulkhead-max-wait-duration-ms: 250
    
    # Target Service Endpoint Overrides
    endpoints:
      billing:
        base-url: "${BILLING_SERVICE_URL:http://hirrapp-billing:8080}"
        connect-timeout-ms: 2500
        read-timeout-ms: 4000
      notification:
        base-url: "${NOTIFICATION_SERVICE_URL:http://hirrapp-notification:8080}"
        connect-timeout-ms: 3000
        read-timeout-ms: 5000
```

---

## 3. Environment-Specific Configuration Profiles

### 3.1. Local Development (`application-dev.yaml` / default)
* Service URLs default to `http://localhost:{port}`.
* Safe mock secrets are permitted for local zero-dependency bootstrapping.
* In-memory H2 databases and local Redis mock fallbacks are activated if external infrastructure is absent.

### 3.2. Automated Testing (`application-test.yaml`)
* Active profile: `test`.
* Isolated in-memory H2 database (`jdbc:h2:mem:hyrrapp_test;DB_CLOSE_DELAY=-1`).
* Redis caching disabled (`app.redis.enabled: false`) using `NoOpCacheService` and `NoOpLockService`.
* Short backoff times (10ms) to allow rapid, deterministic resilience testing without test slowdown.

### 3.3. Containerized Staging & Production (`application-prod.yaml`)
* Endpoints resolve via platform DNS (`http://hirrapp-billing:8080`).
* Secrets MUST be injected via environment variables; startup validation fails immediately if dummy or weak keys (<16 chars) are detected.
* Production connection pooling: HikariCP bounds pool to 20 connections per instance with 30s max lifetime and 250ms leak detection threshold.

---

## 4. Startup Validation & Production Invariants

To prevent silent failures in production, [`InternalServiceProperties`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/InternalServiceProperties.java) executes `@PostConstruct` validation at boot time:

```java
@PostConstruct
public void validateConfiguration() {
    if (defaultConnectTimeoutMs <= 0) {
        throw new IllegalStateException("defaultConnectTimeoutMs must be positive, was: " + defaultConnectTimeoutMs);
    }
    if (defaultReadTimeoutMs <= 0) {
        throw new IllegalStateException("defaultReadTimeoutMs must be positive, was: " + defaultReadTimeoutMs);
    }
    if (retryMaxAttempts < 1) {
        throw new IllegalStateException("retryMaxAttempts must be >= 1, was: " + retryMaxAttempts);
    }
    if (circuitBreakerFailureThreshold < 1) {
        throw new IllegalStateException("circuitBreakerFailureThreshold must be >= 1, was: " + circuitBreakerFailureThreshold);
    }
    if (bulkheadMaxConcurrentCalls < 1) {
        throw new IllegalStateException("bulkheadMaxConcurrentCalls must be >= 1, was: " + bulkheadMaxConcurrentCalls);
    }
    if (internalServiceKey == null || internalServiceKey.trim().length() < 16) {
        throw new IllegalStateException("internalServiceKey must be configured and have a minimum length of 16 characters for HMAC security.");
    }
}
```

If any setting is invalid, the Spring `ApplicationContext` aborts startup immediately with an actionable error message, preventing unconfigured instances from entering the load balancer.

---

## 5. Dynamic Configuration Refresh Strategy

### 5.1. Evaluation of Runtime Refresh
Spring Cloud Config Server or Spring `@RefreshScope` offers dynamic runtime refresh. However, in an enterprise security and financial architecture:
* **HMAC Secret Keys**: Dynamic runtime refresh creates a dangerous race condition. If Service A rotates its key 200ms before Service B, all in-flight inter-service requests fail with HTTP 401 Unauthorized, aborting customer checkouts.
* **Database Connection Pools & HikariCP**: Resetting connection pools on the fly can disrupt active transactional outbox workers or abort database locks.
* **Circuit Breakers**: Refreshing circuit breaker state during an ongoing outage can clear the half-open state and cause thundering herd retries against a dying database.

### 5.2. Architectural Decision (ADR-06-02)
HirrApp mandates **Immutable Configuration with Rolling Deployments**:
1. Configuration changes are deployed via Kubernetes rolling updates or Docker Compose recreate.
2. The orchestrator spins up the new container with new environment variables, verifies `/actuator/health/readiness`, and seamlessly drains traffic from old containers.
3. This eliminates desynchronized HMAC keys and guarantees zero-downtime configuration updates without introducing dynamic refresh complexity.
